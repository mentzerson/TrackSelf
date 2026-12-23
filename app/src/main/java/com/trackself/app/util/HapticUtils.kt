package com.trackself.app.util

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

private const val SELECTION_TICK_MILLIS = 18L

/**
 * Petit clic de sélection, perceptible même quand One UI coupe le retour tactile du système.
 *
 * Sans attributs, Android range toute vibration courte dans `USAGE_TOUCH`, soumise à ce même réglage :
 * elle est donc envoyée en `USAGE_MEDIA`. [view] sert de repli si l'appareil n'expose pas de vibreur.
 */
fun triggerSelectionHaptic(context: Context, view: View? = null) {
    val vibrated = runCatching {
        val vibrator = context.defaultVibrator()?.takeIf { it.hasVibrator() } ?: return@runCatching false
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
        } else {
            VibrationEffect.createOneShot(SELECTION_TICK_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
            )
        }
        true
    }.getOrDefault(false)

    if (!vibrated) {
        runCatching { view?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) }
    }
}

private fun Context.defaultVibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
