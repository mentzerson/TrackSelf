package com.trackself.app.workout

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
                remainingGraceSeconds = 0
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
            // Process was killed before alarm/notification action woke the receiver.
            if (autoStopped) {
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
            remainingGraceSeconds = 0
        )
        _state.value = newState
        persistState(appContext, newState)
        scheduleAlarm(appContext, nowMillis + INACTIVITY_WARNING_MS)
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
            WorkoutInactivityNotificationHelper.showWarningNotification(appContext, next.workoutName)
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
