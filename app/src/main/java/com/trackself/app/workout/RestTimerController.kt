package com.trackself.app.workout

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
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

data class RestTimerState(
    val isRunning: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val endTimeMillis: Long = 0L,
    val exerciseName: String = "",
    val setNumber: Int = 0,
    val accentColorArgb: Int = 0xFF8B5CF6.toInt()
)

fun computeAdjustedEndTime(
    currentEndTimeMillis: Long,
    nowMillis: Long,
    deltaSeconds: Int
): Long? {
    val updated = currentEndTimeMillis + deltaSeconds * 1000L
    return if (updated <= nowMillis) null else updated
}

object RestTimerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(RestTimerState())
    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    @Volatile
    var isAppInForeground: Boolean = true

    @Volatile
    var isSoundEnabled: Boolean = true

    private var tickerJob: Job? = null

    fun start(
        context: Context,
        durationSeconds: Int,
        exerciseName: String = "",
        accentColorArgb: Int = 0xFF8B5CF6.toInt(),
        setNumber: Int = 0
    ) {
        val appContext = context.applicationContext
        if (durationSeconds <= 0) {
            stop(appContext)
            return
        }

        val now = System.currentTimeMillis()
        val endTime = now + durationSeconds * 1000L
        val newState = RestTimerState(
            isRunning = true,
            remainingSeconds = durationSeconds,
            totalSeconds = durationSeconds,
            endTimeMillis = endTime,
            exerciseName = exerciseName,
            setNumber = setNumber,
            accentColorArgb = accentColorArgb
        )
        _state.value = newState
        RestTimerNotificationHelper.cancelFinished(appContext)

        startOrUpdateNotificationService(appContext, newState)
        launchTicker(appContext)
    }

    fun adjustBy(context: Context, deltaSeconds: Int) {
        val appContext = context.applicationContext
        val current = _state.value
        if (!current.isRunning) return

        val now = System.currentTimeMillis()
        val newEndTime = computeAdjustedEndTime(current.endTimeMillis, now, deltaSeconds)
        if (newEndTime == null) {
            stop(appContext)
            return
        }

        val newRemaining = ceil((newEndTime - now) / 1000.0).toInt().coerceAtLeast(1)
        val updated = current.copy(
            remainingSeconds = newRemaining,
            totalSeconds = maxOf(current.totalSeconds, newRemaining),
            endTimeMillis = newEndTime
        )
        _state.value = updated
        RestTimerNotificationHelper.showRunningNotification(appContext, updated)
    }

    fun stop(context: Context) {
        val appContext = context.applicationContext
        tickerJob?.cancel()
        tickerJob = null
        _state.value = RestTimerState()
        runCatching {
            appContext.stopService(Intent(appContext, RestTimerService::class.java))
        }
        RestTimerNotificationHelper.cancelAll(appContext)
    }

    fun refreshNotificationIfRunning(context: Context) {
        val appContext = context.applicationContext
        val current = _state.value
        if (current.isRunning && current.remainingSeconds > 0) {
            startOrUpdateNotificationService(appContext, current)
        }
    }

    private fun startOrUpdateNotificationService(context: Context, state: RestTimerState) {
        val startedService = runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RestTimerService::class.java)
            )
            true
        }.getOrDefault(false)

        if (!startedService || RestTimerNotificationHelper.hasNotificationPermission(context)) {
            RestTimerNotificationHelper.showRunningNotification(context, state)
        }
    }

    private fun launchTicker(appContext: Context) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val currentBeforeDelay = _state.value
                if (!currentBeforeDelay.isRunning) break
                val msUntilNext = currentBeforeDelay.endTimeMillis - System.currentTimeMillis()
                val sleepMs = if (msUntilNext <= 0L) {
                    0L
                } else {
                    ((msUntilNext % 1000L).takeIf { it > 0L } ?: 1000L).coerceIn(50L, 1000L)
                }
                if (sleepMs > 0L) {
                    delay(sleepMs)
                }
                val current = _state.value
                if (!current.isRunning) break

                val remainingMs = current.endTimeMillis - System.currentTimeMillis()
                if (remainingMs <= 0L) {
                    val finishedExercise = current.exerciseName
                    _state.value = RestTimerState()
                    runCatching {
                        appContext.stopService(Intent(appContext, RestTimerService::class.java))
                    }
                    RestTimerNotificationHelper.cancelActive(appContext)
                    vibrateShort(appContext)
                    if (isSoundEnabled) {
                        RestTimerSoundPlayer.play(appContext)
                    }
                    if (!isAppInForeground) {
                        RestTimerNotificationHelper.showFinishedNotification(appContext, finishedExercise)
                    }
                    break
                }

                val remainingSec = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
                if (remainingSec != current.remainingSeconds) {
                    val updated = current.copy(remainingSeconds = remainingSec)
                    _state.value = updated
                    RestTimerNotificationHelper.showRunningNotification(appContext, updated)
                }
            }
        }
    }

    private fun vibrateShort(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            }
        }
    }
}
