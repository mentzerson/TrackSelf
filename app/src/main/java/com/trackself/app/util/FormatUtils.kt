package com.trackself.app.util

import androidx.annotation.DrawableRes
import com.trackself.app.R
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

object FormatUtils {
    private val frenchLocale = Locale.FRANCE
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", frenchLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", frenchLocale)
    private val numericDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", frenchLocale)
    private val intFormatter = NumberFormat.getIntegerInstance(frenchLocale)

    fun formatInt(value: Int): String = intFormatter.format(value)

    fun formatWeight(kg: Double): String {
        if (!kg.isFinite()) return "--"
        val rounded = (kg * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            "${rounded.toInt()}"
        } else {
            String.format(frenchLocale, "%.1f", rounded)
        }
    }

    fun formatWeightInput(kg: Double): String {
        if (!kg.isFinite() || kg <= 0.0) return ""
        val rounded = (kg * 100.0).roundToInt() / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }

    fun formatDelta(delta: Double, unit: String = ""): String {
        if (!delta.isFinite()) return "--"
        val sign = if (delta >= 0) "+" else ""
        val formatted = formatWeight(delta)
        return if (unit.isBlank()) "$sign$formatted" else "$sign$formatted $unit"
    }

    fun formatDurationShort(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return when {
            hours > 0 -> "${hours}h${minutes.toString().padStart(2, '0')}"
            minutes > 0 -> "${minutes}m${seconds.toString().padStart(2, '0')}"
            else -> "${seconds}s"
        }
    }

    fun formatTimer(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "$minutes:${seconds.toString().padStart(2, '0')}"
        }
    }

    fun formatRestDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val min = safe / 60
        val sec = safe % 60
        return when {
            min > 0 && sec > 0 -> "$min min ${sec.toString().padStart(2, '0')}"
            min > 0 -> "$min min"
            else -> "$sec sec"
        }
    }

    fun formatSleepDuration(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "--"
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return "${h}h${m.toString().padStart(2, '0')}"
    }

    fun formatShortDate(epochDay: Long): String {
        return LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)
    }

    fun formatFullDateFromMillis(timestamp: Long): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        return date.format(fullDateFormatter)
    }

    fun formatNumericDate(epochDay: Long): String {
        return LocalDate.ofEpochDay(epochDay).format(numericDateFormatter)
    }

    fun formatRelativeDay(epochDay: Long): String {
        val today = LocalDate.now()
        val target = LocalDate.ofEpochDay(epochDay)
        val diff = ChronoUnit.DAYS.between(target, today)
        return when (diff) {
            0L -> "Aujourd'hui"
            1L -> "Hier"
            in 2L..6L -> "Il y a $diff jours"
            else -> target.format(DateTimeFormatter.ofPattern("d MMM yyyy", frenchLocale))
        }
    }

    fun formatLastPerformed(timestamp: Long?): String {
        if (timestamp == null) return "Jamais faite"
        val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        return formatRelativeDay(date.toEpochDay())
    }

    /**
     * Epley estimated 1RM formula.
     */
    fun estimateOneRepMax(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }

    data class TonnageComparison(
        val formattedTonnage: String,
        val funLabel: String?,
        val emoji: String?,
        @DrawableRes val iconRes: Int?
    )

    /**
     * Fun real-world comparison for the post-workout hero card (inspired by Screenshot 1).
     * Nothing to compare when nothing was lifted (cardio, bodyweight): only the tonnage is set.
     */
    fun tonnageComparison(totalVolumeKg: Double): TonnageComparison {
        val safeVolume = if (totalVolumeKg.isFinite() && totalVolumeKg > 0.0) totalVolumeKg else 0.0
        if (safeVolume == 0.0) return TonnageComparison("0 kg", null, null, null)
        val formatted = if (safeVolume >= 1000.0) {
            val tonnes = safeVolume / 1000.0
            String.format(frenchLocale, "%.1f t", tonnes)
        } else {
            "${safeVolume.roundToInt()} kg"
        }

        val (label, emoji, iconRes) = when {
            safeVolume < 1000 -> Triple("À peu près le poids d'un piano à queue.", "🎹", R.drawable.emoji_apple_piano)
            safeVolume < 2500 -> Triple("À peu près le poids d'une voiture citadine.", "🚗", R.drawable.emoji_apple_car)
            safeVolume < 4500 -> Triple("À peu près le poids d'un gros 4x4.", "🚙", R.drawable.emoji_apple_suv)
            safeVolume < 7000 -> Triple("À peu près le poids d'un éléphant d'Afrique.", "🐘", R.drawable.emoji_apple_elephant)
            safeVolume < 10000 -> Triple("À peu près le poids d'un T-Rex.", "🦖", R.drawable.emoji_apple_trex)
            safeVolume < 15000 -> Triple("À peu près le poids d'un bus.", "🚌", R.drawable.emoji_apple_bus)
            safeVolume < 22000 -> Triple("À peu près le poids d'un semi-remorque.", "🚛", R.drawable.emoji_apple_truck)
            else -> Triple("À peu près le poids d'une baleine à bosse.", "🐋", R.drawable.emoji_apple_whale)
        }

        return TonnageComparison(formatted, label, emoji, iconRes)
    }
}
