package com.trackself.app.ui.suivi

import com.trackself.app.data.db.BodyCheckInEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Time window shared by the "Tendances poids" tiles and the weight chart above them. */
internal enum class WeightChartWindow(
    val days: Long?,
    val tileLabel: String,
    val headerLabel: String?
) {
    WEEK(7L, "EN 7 JOURS", "7 jours"),
    MONTH(30L, "EN 30 JOURS", "30 jours"),
    QUARTER(90L, "EN 90 JOURS", "90 jours"),
    ALL(null, "AU TOTAL", null);

    /** Window to show after a tap on [tapped]: tapping the active tile goes back to the full view. */
    fun afterTap(tapped: WeightChartWindow): WeightChartWindow = if (tapped == this) ALL else tapped
}

/**
 * One weigh-in per day up to [referenceDate], oldest first. [checkIns] is expected newest first,
 * as returned by the DAO, so the latest entry of a day wins.
 */
internal fun dailyWeighIns(
    checkIns: List<BodyCheckInEntity>,
    referenceDate: LocalDate
): List<BodyCheckInEntity> {
    val refEpochDay = referenceDate.toEpochDay()
    return checkIns
        .filter { it.weightKg?.isFinite() == true && it.dateEpochDay <= refEpochDay }
        .distinctBy { it.dateEpochDay }
        .sortedBy { it.dateEpochDay }
}

/**
 * Weigh-in the latest one is compared to over [windowDays]. The window is anchored on the latest
 * weigh-in, not on today: the baseline is the last weigh-in at least [windowDays] older, or the
 * very first one when the history is shorter. Null when there is nothing to compare.
 */
internal fun weightWindowBaseline(
    dailyEntries: List<BodyCheckInEntity>,
    windowDays: Long
): BodyCheckInEntity? {
    if (dailyEntries.size < 2) return null
    val cutoff = dailyEntries.last().dateEpochDay - windowDays
    return dailyEntries.lastOrNull { it.dateEpochDay <= cutoff } ?: dailyEntries.first()
}

/**
 * Weigh-ins to plot for [window], from the tile's own baseline to the latest one, so the change
 * between the first and last points is always the value displayed on the tile.
 */
internal fun weighInsInWindow(
    dailyEntries: List<BodyCheckInEntity>,
    window: WeightChartWindow
): List<BodyCheckInEntity> {
    val days = window.days ?: return dailyEntries
    val baseline = weightWindowBaseline(dailyEntries, days) ?: return dailyEntries
    return dailyEntries.filter { it.dateEpochDay >= baseline.dateEpochDay }
}

private val weekdayAxisFormatter = DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)
private val dayAxisFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)
private val monthAxisFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRANCE)

/** X-axis date, whose precision follows the number of days actually plotted. */
internal fun formatWeightAxisDate(epochDay: Long, spanDays: Long): String {
    val formatter = when {
        spanDays in 1L..13L -> weekdayAxisFormatter
        spanDays > 365L -> monthAxisFormatter
        else -> dayAxisFormatter
    }
    return LocalDate.ofEpochDay(epochDay).format(formatter)
}
