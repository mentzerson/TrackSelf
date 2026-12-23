package com.trackself.app.workout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.trackself.app.MainActivity
import com.trackself.app.R

object WorkoutInactivityNotificationHelper {

    const val CHANNEL_INACTIVITY = "workout_inactivity_alert"

    const val NOTIFICATION_ID_WARNING = 4201
    const val NOTIFICATION_ID_AUTO_STOPPED = 4202

    const val ACTION_ALARM_CHECK = "com.trackself.app.action.WORKOUT_INACTIVITY_CHECK"
    const val ACTION_KEEP_GOING = "com.trackself.app.action.WORKOUT_INACTIVITY_KEEP_GOING"
    const val ACTION_STOP_NOW = "com.trackself.app.action.WORKOUT_INACTIVITY_STOP_NOW"

    private const val REQUEST_CODE_KEEP_GOING = 4211
    private const val REQUEST_CODE_STOP_NOW = 4212
    private const val REQUEST_CODE_OPEN_WARNING = 4213
    private const val REQUEST_CODE_OPEN_AUTO_STOPPED = 4214

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_INACTIVITY,
            "Inactivité en séance",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Te demande si tu es toujours là après un long moment sans série enregistrée"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    fun showWarningNotification(context: Context, workoutName: String, idleMinutes: Int, graceMinutes: Int) {
        if (!RestTimerNotificationHelper.hasNotificationPermission(context)) return
        ensureChannel(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_WARNING,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val keepGoingIntent = actionPendingIntent(context, ACTION_KEEP_GOING, REQUEST_CODE_KEEP_GOING)
        val stopNowIntent = actionPendingIntent(context, ACTION_STOP_NOW, REQUEST_CODE_STOP_NOW)

        val suffix = if (workoutName.isNotBlank()) " ($workoutName)" else ""
        val body = "Aucune série entrée depuis $idleMinutes min$suffix. La séance s'arrêtera automatiquement dans $graceMinutes min."

        val notification = NotificationCompat.Builder(context, CHANNEL_INACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_dumbbell)
            .setContentTitle("Es-tu toujours là ?")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent)
            .addAction(0, "Oui", keepGoingIntent)
            .addAction(0, "Arrêter la séance", stopNowIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_WARNING, notification)
        }
    }

    fun showAutoStoppedNotification(context: Context, workoutName: String, savedSetsCount: Int) {
        val sessionSuffix = if (workoutName.isNotBlank()) " ($workoutName)" else ""
        val body = if (savedSetsCount > 0) {
            val plural = if (savedSetsCount > 1) "s" else ""
            "Tes $savedSetsCount série$plural validée$plural$sessionSuffix ont été enregistrées."
        } else {
            "Aucune série validée$sessionSuffix : la séance n'a pas été comptabilisée."
        }
        showStoppedNotification(context, "Séance arrêtée automatiquement", body)
    }

    /** Android closed the app during the workout: nothing is saved yet, but it can be resumed. */
    fun showInterruptedNotification(context: Context, workoutName: String, draftSetsCount: Int) {
        val sessionSuffix = if (workoutName.isNotBlank()) " ($workoutName)" else ""
        val sets = if (draftSetsCount > 1) "$draftSetsCount séries validées" else "$draftSetsCount série validée"
        showStoppedNotification(
            context = context,
            title = "Séance interrompue",
            body = "$sets$sessionSuffix. Ouvre TrackSelf pour reprendre ou terminer ta séance."
        )
    }

    private fun showStoppedNotification(context: Context, title: String, body: String) {
        if (!RestTimerNotificationHelper.hasNotificationPermission(context)) return
        ensureChannel(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_AUTO_STOPPED,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_INACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_dumbbell)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_AUTO_STOPPED, notification)
        }
    }

    fun cancelWarning(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_WARNING)
        }
    }

    fun cancelAutoStopped(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_AUTO_STOPPED)
        }
    }

    private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, WorkoutInactivityReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
