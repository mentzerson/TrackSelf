package com.trackself.app.workout

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat

class RestTimerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        RestTimerNotificationHelper.ensureChannels(this)
        val state = RestTimerController.state.value

        val notification = RestTimerNotificationHelper.buildRunningNotification(this, state)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        // Always satisfy the foreground service contract before stopping (prevents
        // ForegroundServiceDidNotStartInTimeException on rapid start -> stop races).
        val startedForeground = runCatching {
            ServiceCompat.startForeground(
                this,
                RestTimerNotificationHelper.NOTIFICATION_ID_ACTIVE,
                notification,
                serviceType
            )
            true
        }.getOrDefault(false)

        if (!startedForeground || !state.isRunning || state.remainingSeconds <= 0) {
            if (startedForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
            stopSelf()
        }

        return START_NOT_STICKY
    }
}
