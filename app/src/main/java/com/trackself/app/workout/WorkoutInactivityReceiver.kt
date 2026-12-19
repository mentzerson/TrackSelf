package com.trackself.app.workout

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WorkoutInactivityReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                when (action) {
                    WorkoutInactivityNotificationHelper.ACTION_ALARM_CHECK -> {
                        WorkoutInactivityController.checkNow(appContext)
                    }
                    WorkoutInactivityNotificationHelper.ACTION_KEEP_GOING -> {
                        WorkoutInactivityController.confirmStillHere(appContext)
                    }
                    WorkoutInactivityNotificationHelper.ACTION_STOP_NOW -> {
                        WorkoutInactivityController.requestStopNow(appContext, autoStopped = false)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}
