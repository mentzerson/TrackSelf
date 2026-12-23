package com.trackself.app.workout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.trackself.app.TrackSelfApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.ceil

const val INACTIVITY_WARNING_MS = 15 * 60 * 1000L
const val INACTIVITY_AUTO_STOP_GRACE_MS = 10 * 60 * 1000L

private const val MINUTE_MS = 60 * 1000L
private const val MAX_CARDIO_MINUTES = 180
private const val CARDIO_WARNING_MARGIN_MINUTES = 10
private const val CARDIO_AUTO_STOP_MARGIN_MINUTES = 20

data class InactivityThresholds(
    val warningMs: Long = INACTIVITY_WARNING_MS,
    val autoStopMs: Long = INACTIVITY_WARNING_MS + INACTIVITY_AUTO_STOP_GRACE_MS
) {
    val graceMs: Long get() = autoStopMs - warningMs
}

/**
 * Nothing is entered during a cardio: the longest one still to do pushes the thresholds back.
 *
 * @param pendingCardioMinutes duration of each cardio not validated yet, 0 when unknown.
 */
fun computeInactivityThresholds(pendingCardioMinutes: List<Int>): InactivityThresholds {
    val default = InactivityThresholds()
    val longest = pendingCardioMinutes.maxOrNull()?.coerceIn(0, MAX_CARDIO_MINUTES) ?: return default
    return InactivityThresholds(
        warningMs = maxOf(default.warningMs, (longest + CARDIO_WARNING_MARGIN_MINUTES) * MINUTE_MS),
        autoStopMs = maxOf(default.autoStopMs, (longest + CARDIO_AUTO_STOP_MARGIN_MINUTES) * MINUTE_MS)
    )
}

/**
 * End of a workout stopped for inactivity: the time spent idle counts neither in its duration nor in
 * its date (a workout forgotten at 23:45 stays on that day).
 */
internal fun resolveInactivityEnd(startedAtMillis: Long, lastActivityAtMillis: Long): Long =
    maxOf(startedAtMillis, lastActivityAtMillis)

enum class WorkoutInactivityPhase {
    IDLE,
    MONITORING,
    AWAITING_CONFIRMATION,
    STOP_REQUESTED
}

data class WorkoutInactivityState(
    val phase: WorkoutInactivityPhase = WorkoutInactivityPhase.IDLE,
    val workoutName: String = "",
    val lastActivityAtMillis: Long = 0L,
    val warningShownAtMillis: Long = 0L,
    val autoStopAtMillis: Long = 0L,
    val remainingGraceSeconds: Int = 0,
    val warningMs: Long = INACTIVITY_WARNING_MS,
    val graceMs: Long = INACTIVITY_AUTO_STOP_GRACE_MS
)

fun evaluateInactivityState(
    state: WorkoutInactivityState,
    nowMillis: Long
): WorkoutInactivityState {
    return when (state.phase) {
        WorkoutInactivityPhase.IDLE,
        WorkoutInactivityPhase.STOP_REQUESTED -> state

        WorkoutInactivityPhase.MONITORING -> {
            val warningAt = state.lastActivityAtMillis + state.warningMs
            if (nowMillis < warningAt) {
                state
            } else {
                val autoStopAt = warningAt + state.graceMs
                if (nowMillis >= autoStopAt) {
                    state.copy(
                        phase = WorkoutInactivityPhase.STOP_REQUESTED,
                        warningShownAtMillis = warningAt,
                        autoStopAtMillis = autoStopAt,
                        remainingGraceSeconds = 0
                    )
                } else {
                    val remainingSec = ceil((autoStopAt - nowMillis) / 1000.0).toInt().coerceAtLeast(1)
                    state.copy(
                        phase = WorkoutInactivityPhase.AWAITING_CONFIRMATION,
                        warningShownAtMillis = warningAt,
                        autoStopAtMillis = autoStopAt,
                        remainingGraceSeconds = remainingSec
                    )
                }
            }
        }

        WorkoutInactivityPhase.AWAITING_CONFIRMATION -> {
            if (nowMillis >= state.autoStopAtMillis) {
                state.copy(
                    phase = WorkoutInactivityPhase.STOP_REQUESTED,
                    remainingGraceSeconds = 0
                )
            } else {
                val remainingSec = ceil((state.autoStopAtMillis - nowMillis) / 1000.0).toInt().coerceAtLeast(1)
                state.copy(remainingGraceSeconds = remainingSec)
            }
        }
    }
}

object WorkoutInactivityController {

    private const val ALARM_REQUEST_CODE = 4200
    private const val PREFS_NAME = "trackself_inactivity_watchdog"
    private const val KEY_PHASE = "phase"
    private const val KEY_WORKOUT_NAME = "workout_name"
    private const val KEY_LAST_ACTIVITY_AT = "last_activity_at"
    private const val KEY_WARNING_SHOWN_AT = "warning_shown_at"
    private const val KEY_AUTO_STOP_AT = "auto_stop_at"
    private const val KEY_WARNING_MS = "warning_ms"
    private const val KEY_GRACE_MS = "grace_ms"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(WorkoutInactivityState())
    val state: StateFlow<WorkoutInactivityState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var stopHandler: ((autoStopped: Boolean) -> Unit)? = null

    private fun persistState(context: Context, state: WorkoutInactivityState) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (state.phase == WorkoutInactivityPhase.IDLE) {
                prefs.edit().clear().apply()
            } else {
                prefs.edit()
                    .putString(KEY_PHASE, state.phase.name)
                    .putString(KEY_WORKOUT_NAME, state.workoutName)
                    .putLong(KEY_LAST_ACTIVITY_AT, state.lastActivityAtMillis)
                    .putLong(KEY_WARNING_SHOWN_AT, state.warningShownAtMillis)
                    .putLong(KEY_AUTO_STOP_AT, state.autoStopAtMillis)
                    .putLong(KEY_WARNING_MS, state.warningMs)
                    .putLong(KEY_GRACE_MS, state.graceMs)
                    .apply()
            }
        }
    }

    private fun restoreIfNeeded(context: Context) {
        if (_state.value.phase != WorkoutInactivityPhase.IDLE) return
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val phaseName = prefs.getString(KEY_PHASE, null) ?: return
            val phase = WorkoutInactivityPhase.entries.firstOrNull { it.name == phaseName } ?: return
            if (phase == WorkoutInactivityPhase.IDLE) return
            _state.value = WorkoutInactivityState(
                phase = phase,
                workoutName = prefs.getString(KEY_WORKOUT_NAME, "").orEmpty(),
                lastActivityAtMillis = prefs.getLong(KEY_LAST_ACTIVITY_AT, 0L),
                warningShownAtMillis = prefs.getLong(KEY_WARNING_SHOWN_AT, 0L),
                autoStopAtMillis = prefs.getLong(KEY_AUTO_STOP_AT, 0L),
                remainingGraceSeconds = 0,
                warningMs = prefs.getLong(KEY_WARNING_MS, INACTIVITY_WARNING_MS),
                graceMs = prefs.getLong(KEY_GRACE_MS, INACTIVITY_AUTO_STOP_GRACE_MS)
            )
        }
    }

    private fun dispatchStop(appContext: Context, workoutName: String, autoStopped: Boolean) {
        RestTimerController.stop(appContext)
        val handler = stopHandler
        if (handler != null) {
            scope.launch {
                handler.invoke(autoStopped)
            }
        } else {
            // Process was killed before alarm/notification action woke the receiver. The validated
            // sets are only in the draft: it is kept, to be resumed from the Séance tab.
            val draftStore = (appContext as? TrackSelfApp)?.container?.workoutDraftStore
            val draftSets = draftStore?.currentDraft?.completedSets ?: 0
            if (draftSets > 0) {
                WorkoutInactivityNotificationHelper.showInterruptedNotification(
                    context = appContext,
                    workoutName = workoutName,
                    draftSetsCount = draftSets
                )
            } else {
                draftStore?.clear()
            }
            if (autoStopped && draftSets == 0) {
                WorkoutInactivityNotificationHelper.showAutoStoppedNotification(
                    context = appContext,
                    workoutName = workoutName,
                    savedSetsCount = 0
                )
            }
            val cleared = WorkoutInactivityState()
            _state.value = cleared
            persistState(appContext, cleared)
        }
    }

    fun setStopHandler(handler: ((autoStopped: Boolean) -> Unit)?) {
        stopHandler = handler
    }

    fun startSession(
        context: Context,
        workoutName: String,
        thresholds: InactivityThresholds = InactivityThresholds(),
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        cancelAlarm(appContext)
        WorkoutInactivityNotificationHelper.cancelWarning(appContext)
        WorkoutInactivityNotificationHelper.cancelAutoStopped(appContext)

        val newState = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.MONITORING,
            workoutName = workoutName,
            lastActivityAtMillis = nowMillis,
            warningShownAtMillis = 0L,
            autoStopAtMillis = 0L,
            remainingGraceSeconds = 0,
            warningMs = thresholds.warningMs,
            graceMs = thresholds.graceMs
        )
        _state.value = newState
        persistState(appContext, newState)
        scheduleAlarm(appContext, nowMillis + newState.warningMs)
        launchTicker(appContext)
    }

    /** The countdown keeps running from the last activity, only its length changes. */
    fun updateThresholds(context: Context, thresholds: InactivityThresholds) {
        val current = _state.value
        if (current.phase == WorkoutInactivityPhase.IDLE ||
            current.phase == WorkoutInactivityPhase.STOP_REQUESTED ||
            (current.warningMs == thresholds.warningMs && current.graceMs == thresholds.graceMs)
        ) {
            return
        }
        val appContext = context.applicationContext
        val updated = current.copy(warningMs = thresholds.warningMs, graceMs = thresholds.graceMs)
        _state.value = updated
        persistState(appContext, updated)
        // Already asking "Es-tu toujours là ?": the new length applies from the next activity
        if (updated.phase == WorkoutInactivityPhase.AWAITING_CONFIRMATION) return
        scheduleAlarm(appContext, updated.lastActivityAtMillis + updated.warningMs)
        launchTicker(appContext)
    }

    fun updateWorkoutName(workoutName: String, context: Context? = null) {
        val current = _state.value
        if (current.phase == WorkoutInactivityPhase.IDLE) return
        val updated = current.copy(workoutName = workoutName)
        _state.value = updated
        if (context != null) {
            persistState(context.applicationContext, updated)
        }
    }

    fun recordActivity(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        restoreIfNeeded(appContext)
        val current = _state.value
        if (current.phase == WorkoutInactivityPhase.IDLE ||
            current.phase == WorkoutInactivityPhase.STOP_REQUESTED
        ) {
            return
        }
        WorkoutInactivityNotificationHelper.cancelWarning(appContext)

        val updated = current.copy(
            phase = WorkoutInactivityPhase.MONITORING,
            lastActivityAtMillis = nowMillis,
            warningShownAtMillis = 0L,
            autoStopAtMillis = 0L,
            remainingGraceSeconds = 0
        )
        _state.value = updated
        persistState(appContext, updated)
        scheduleAlarm(appContext, nowMillis + current.warningMs)
        launchTicker(appContext)
    }

    fun confirmStillHere(context: Context) {
        recordActivity(context)
    }

    fun requestStopNow(context: Context, autoStopped: Boolean = false) {
        val appContext = context.applicationContext
        restoreIfNeeded(appContext)
        val current = _state.value
        if (current.phase == WorkoutInactivityPhase.IDLE ||
            current.phase == WorkoutInactivityPhase.STOP_REQUESTED
        ) {
            return
        }
        tickerJob?.cancel()
        tickerJob = null
        cancelAlarm(appContext)
        WorkoutInactivityNotificationHelper.cancelWarning(appContext)

        val updated = current.copy(
            phase = WorkoutInactivityPhase.STOP_REQUESTED,
            remainingGraceSeconds = 0
        )
        _state.value = updated
        persistState(appContext, updated)
        dispatchStop(appContext, updated.workoutName, autoStopped)
    }

    fun checkNow(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        restoreIfNeeded(appContext)
        val prev = _state.value
        val next = evaluateInactivityState(prev, nowMillis)
        if (next == prev) return

        _state.value = next
        persistState(appContext, next)

        if (prev.phase != WorkoutInactivityPhase.AWAITING_CONFIRMATION &&
            next.phase == WorkoutInactivityPhase.AWAITING_CONFIRMATION
        ) {
            WorkoutInactivityNotificationHelper.showWarningNotification(
                context = appContext,
                workoutName = next.workoutName,
                idleMinutes = (next.warningMs / MINUTE_MS).toInt(),
                graceMinutes = (next.graceMs / MINUTE_MS).toInt()
            )
            scheduleAlarm(appContext, next.autoStopAtMillis)
        } else if (prev.phase != WorkoutInactivityPhase.STOP_REQUESTED &&
            next.phase == WorkoutInactivityPhase.STOP_REQUESTED
        ) {
            tickerJob?.cancel()
            tickerJob = null
            cancelAlarm(appContext)
            WorkoutInactivityNotificationHelper.cancelWarning(appContext)
            dispatchStop(appContext, next.workoutName, autoStopped = true)
        }
    }

    fun stopSession(context: Context) {
        val appContext = context.applicationContext
        tickerJob?.cancel()
        tickerJob = null
        cancelAlarm(appContext)
        WorkoutInactivityNotificationHelper.cancelWarning(appContext)
        val cleared = WorkoutInactivityState()
        _state.value = cleared
        persistState(appContext, cleared)
        stopHandler = null
    }

    private fun launchTicker(appContext: Context) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val current = _state.value
                if (current.phase == WorkoutInactivityPhase.IDLE ||
                    current.phase == WorkoutInactivityPhase.STOP_REQUESTED
                ) {
                    break
                }
                val sleepMs = if (current.phase == WorkoutInactivityPhase.MONITORING) {
                    val warningAt = current.lastActivityAtMillis + current.warningMs
                    (warningAt - System.currentTimeMillis()).coerceAtLeast(1000L)
                } else {
                    1000L
                }
                delay(sleepMs)
                checkNow(appContext)
            }
        }
    }

    private fun scheduleAlarm(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = alarmPendingIntent(context)
        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.cancel(alarmPendingIntent(context))
        }
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WorkoutInactivityReceiver::class.java).apply {
            action = WorkoutInactivityNotificationHelper.ACTION_ALARM_CHECK
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
