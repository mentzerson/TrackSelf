package com.trackself.app.workout

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.trackself.app.MainActivity
import com.trackself.app.R

object RestTimerNotificationHelper {

    private const val LEGACY_CHANNEL_ACTIVE = "rest_timer_active"
    const val CHANNEL_ACTIVE = "rest_timer_active_v2"
    const val CHANNEL_DONE = "rest_timer_done"

    private const val NOTIFICATION_BG_COLOR = 0xFF13101C.toInt()

    const val NOTIFICATION_ID_ACTIVE = 4101
    const val NOTIFICATION_ID_DONE = 4102

    const val ACTION_MINUS_15 = "com.trackself.app.action.REST_MINUS_15"
    const val ACTION_PLUS_15 = "com.trackself.app.action.REST_PLUS_15"
    const val ACTION_SKIP = "com.trackself.app.action.REST_SKIP"

    @Volatile
    private var channelsInitialized: Boolean = false

    fun formatCompactRestClock(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "$mins:${secs.toString().padStart(2, '0')}"
    }

    fun formatNotificationExerciseTitle(exerciseName: String): String =
        exerciseName.trim().ifEmpty { "Temps de repos" }

    fun formatNotificationSetLabel(setNumber: Int): String? =
        if (setNumber > 0) "série $setNumber" else null

    fun formatRestExerciseLabel(exerciseName: String, setNumber: Int): String {
        val cleanName = exerciseName.trim()
        return when {
            cleanName.isNotEmpty() && setNumber > 0 -> "$cleanName · série $setNumber"
            cleanName.isNotEmpty() -> cleanName
            setNumber > 0 -> "Série $setNumber"
            else -> "Temps de repos"
        }
    }

    fun computeNotificationTimerColor(accentColorArgb: Int): Int {
        val r = (accentColorArgb shr 16) and 0xFF
        val g = (accentColorArgb shr 8) and 0xFF
        val b = accentColorArgb and 0xFF
        val blendedR = (r + ((0xFF - r) * 36 + 50) / 100).coerceIn(0, 0xFF)
        val blendedG = (g + ((0xFF - g) * 36 + 50) / 100).coerceIn(0, 0xFF)
        val blendedB = (b + ((0xFF - b) * 36 + 50) / 100).coerceIn(0, 0xFF)
        return (0xFF shl 24) or (blendedR shl 16) or (blendedG shl 8) or blendedB
    }

    fun ensureChannels(context: Context) {
        if (channelsInitialized) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        runCatching {
            nm.deleteNotificationChannel(LEGACY_CHANNEL_ACTIVE)
        }

        val activeChannel = NotificationChannel(
            CHANNEL_ACTIVE,
            "Minuteur de repos",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Affiche le temps de repos en cours pendant la séance"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val doneChannel = NotificationChannel(
            CHANNEL_DONE,
            "Fin de repos",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerte lorsque le temps de repos est terminé"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannel(activeChannel)
        nm.createNotificationChannel(doneChannel)
        channelsInitialized = true
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildRunningNotification(context: Context, state: RestTimerState): Notification {
        ensureChannels(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val minusIntent = actionPendingIntent(context, ACTION_MINUS_15, 1)
        val plusIntent = actionPendingIntent(context, ACTION_PLUS_15, 2)
        val skipIntent = actionPendingIntent(context, ACTION_SKIP, 3)

        val exerciseLabel = formatRestExerciseLabel(state.exerciseName, state.setNumber)
        val exerciseTitle = formatNotificationExerciseTitle(state.exerciseName)
        val setLabel = formatNotificationSetLabel(state.setNumber)
        val clockText = formatCompactRestClock(state.remainingSeconds)
        val timerColor = computeNotificationTimerColor(state.accentColorArgb)

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_rest_timer_collapsed).apply {
            setTextViewText(R.id.rest_notif_exercise, exerciseTitle)
            if (setLabel != null) {
                setTextViewText(R.id.rest_notif_set, setLabel)
                setViewVisibility(R.id.rest_notif_set, View.VISIBLE)
            } else {
                setViewVisibility(R.id.rest_notif_set, View.GONE)
            }
            setTextViewText(R.id.rest_notif_countdown, clockText)
            setTextColor(R.id.rest_notif_countdown, timerColor)
        }
        val expandedViews = RemoteViews(context.packageName, R.layout.notification_rest_timer_expanded).apply {
            setTextViewText(R.id.rest_notif_exercise, exerciseTitle)
            if (setLabel != null) {
                setTextViewText(R.id.rest_notif_set, setLabel)
                setViewVisibility(R.id.rest_notif_set, View.VISIBLE)
            } else {
                setViewVisibility(R.id.rest_notif_set, View.GONE)
            }
            setTextViewText(R.id.rest_notif_countdown, clockText)
            setTextColor(R.id.rest_notif_countdown, timerColor)
        }

        return NotificationCompat.Builder(context, CHANNEL_ACTIVE)
            .setSmallIcon(R.drawable.ic_stat_dumbbell)
            .setSubText("Repos")
            .setContentTitle(exerciseLabel)
            .setContentText("Repos · $clockText")
            .setShowWhen(false)
            .setColor(NOTIFICATION_BG_COLOR)
            .setColorized(true)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)
            .addAction(0, "-15s", minusIntent)
            .addAction(0, "+15s", plusIntent)
            .addAction(0, "Passer", skipIntent)
            .build()
    }

    fun showRunningNotification(context: Context, state: RestTimerState) {
        if (!hasNotificationPermission(context)) return
        runCatching {
            val notification = buildRunningNotification(context, state)
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ACTIVE, notification)
        }
    }

    fun showFinishedNotification(context: Context, exerciseName: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        runCatching {
            val contentIntent = PendingIntent.getActivity(
                context,
                4,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val text = if (exerciseName.isNotBlank()) {
                "Prêt pour ta prochaine série ($exerciseName)"
            } else {
                "Prêt pour ta prochaine série !"
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_stat_dumbbell)
                .setContentTitle("Repos terminé !")
                .setContentText(text)
                .setAutoCancel(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(contentIntent)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_DONE, notification)
        }
    }

    fun cancelActive(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_ACTIVE)
        }
    }

    fun cancelFinished(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_DONE)
        }
    }

    fun cancelAll(context: Context) {
        cancelActive(context)
        cancelFinished(context)
    }

    private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, RestTimerActionReceiver::class.java).apply {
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
