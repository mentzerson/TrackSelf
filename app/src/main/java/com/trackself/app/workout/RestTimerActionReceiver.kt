package com.trackself.app.workout

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RestTimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            RestTimerNotificationHelper.ACTION_MINUS_15 -> RestTimerController.adjustBy(context, -15)
            RestTimerNotificationHelper.ACTION_PLUS_15 -> RestTimerController.adjustBy(context, +15)
            RestTimerNotificationHelper.ACTION_SKIP -> RestTimerController.stop(context)
        }
    }
}
