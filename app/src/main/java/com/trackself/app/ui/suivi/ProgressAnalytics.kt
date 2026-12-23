package com.trackself.app.ui.suivi

import androidx.compose.ui.graphics.Color
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.ui.components.ChartPoint
import com.trackself.app.ui.components.StackedBarBucket
import com.trackself.app.ui.components.StackedBarSegment
import com.trackself.app.ui.theme.AppColorPalette
import com.trackself.app.util.FormatUtils
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class AnalyticsTimeRange(val label: String, val months: Long?) {
    ALL("TOUT", null),
    ONE_YEAR("1A", 12L),
    SIX_MONTHS("6M", 6L),
    THREE_MONTHS("3M", 3L),
    ONE_MONTH("1M", 1L)
}

enum class AnalyticsGranularity(val label: String) {
    WEEK("SEM"),
    MONTH("MOIS")
}

data class AnalyticsFilterState(
    val timeRange: AnalyticsTimeRange,
    val granularity: AnalyticsGranularity
) {
    val isMonthEnabled: Boolean
        get() = timeRange != AnalyticsTimeRange.ONE_MONTH

    fun isGranularityEnabled(option: AnalyticsGranularity): Boolean =
        option != AnalyticsGranularity.MONTH || isMonthEnabled

    fun selectTimeRange(newRange: AnalyticsTimeRange): AnalyticsFilterState {
        val nextGranularity = if (
            newRange == AnalyticsTimeRange.ONE_MONTH &&
            granularity == AnalyticsGranularity.MONTH
        ) {
            AnalyticsGranularity.WEEK
        } else {
            granularity
        }
        return AnalyticsFilterState(timeRange = newRange, granularity = nextGranularity)
    }

    fun selectGranularity(newGranularity: AnalyticsGranularity): AnalyticsFilterState {
        return if (isGranularityEnabled(newGranularity)) {
            copy(granularity = newGranularity)
        } else {
            this
        }
    }
}

val defaultAnalyticsPalette: List<Color> = AppColorPalette.DEFAULT.dark.chartSeries

val muscleRegions: List<String> = listOf(
    "Épaules",
    "Pectoraux",
    "Dos",
    "Bras",
    "Jambes",
    "Abdos"
)

fun regionColor(
    region: String,
    palette: List<Color> = defaultAnalyticsPalette
): Color {
    val safePalette = palette.ifEmpty { defaultAnalyticsPalette }
    val idx = when (region) {
        "Pectoraux" -> 0
        "Dos" -> 1
        "Épaules" -> 2
        "Bras" -> 3
        "Jambes" -> 4
        "Abdos" -> 5
        else -> 6
    }
    return safePalette[idx % safePalette.size]
}

fun mapToMuscleRegion(muscleGroup: String): String? = when (muscleGroup) {
    "Pectoraux" -> "Pectoraux"
    "Dos" -> "Dos"
    "Épaules" -> "Épaules"
    "Biceps", "Triceps", "Avant-bras" -> "Bras"
    "Quadriceps", "Ischios / Fessiers", "Mollets", "Adducteurs", "Abducteurs" -> "Jambes"
    "Abdominaux" -> "Abdos"
    "Cardio" -> null
    else -> muscleGroup.takeIf { it.isNotBlank() }
}

fun mapToSubMuscle(exerciseName: String, muscleGroup: String): Pair<String, String>? {
    val lower = exerciseName.lowercase(Locale.FRANCE)
    return when (muscleGroup) {
        "Épaules" -> {
            val sub = when {
                lower.contains("arrière") || lower.contains("reverse") -> "Arrière d'épaule"
                lower.contains("latéral") -> "Faisceau latéral"
                else -> "Faisceau antérieur"
            }
            "Épaules" to sub
        }
        "Pectoraux" -> {
            val sub = when {
                lower.contains("incliné") -> "Faisceau supérieur"
                lower.contains("décliné") || lower.contains("dips") -> "Faisceau inférieur"
                else -> "Faisceau moyen"
            }
            "Pectoraux" to sub
        }
        "Dos" -> {
            val sub = when {
                lower.contains("vertical") || lower.contains("traction") || lower.contains("pull-over") ->
                    "Grand dorsal (Largeur)"
                lower.contains("shrug") || lower.contains("kelso") -> "Trapèzes"
                else -> "Milieu du dos (Épaisseur)"
            }
            "Dos" to sub
        }
        "Biceps", "Triceps", "Avant-bras" -> "Bras" to muscleGroup
        "Quadriceps", "Ischios / Fessiers", "Mollets" -> "Jambes" to muscleGroup
        "Adducteurs", "Abducteurs" -> "Jambes" to "Adducteurs / Abducteurs"
        "Abdominaux" -> {
            val sub = if (lower.contains("oblique")) "Obliques" else "Grand droit"
            "Abdos" to sub
        }
        "Cardio" -> null
        else -> mapToMuscleRegion(muscleGroup)?.let { it to muscleGroup }
    }
}

data class Last7DaysSummary(
    val days: List<LocalDate>,
    val trainedDays: Set<LocalDate>,
    val muscleSetsAll7Days: Map<String, Int>,
    val muscleSetsByDay: Map<LocalDate, Map<String, Int>>,
    val sessionsCount: Int
)

fun computeLast7DaysSummary(
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate = LocalDate.now()
): Last7DaysSummary {
    val zone = ZoneId.systemDefault()
    val startDay = today.minusDays(6L)
    val days = (6L downTo 0L).map { today.minusDays(it) }

    val trainedDays = mutableSetOf<LocalDate>()
    val all7Days = mutableMapOf<String, Int>()
    val byDay = mutableMapOf<LocalDate, MutableMap<String, Int>>()
    var sessionsCount = 0

    sessions.forEach { sws ->
        val date = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        if (date < startDay || date > today) return@forEach
        sessionsCount += 1
        trainedDays.add(date)
        val dayMap = byDay.getOrPut(date) { mutableMapOf() }
        sws.sets.forEach { set ->
            if (!set.isCompleted || set.muscleGroup == "Cardio") return@forEach
            all7Days[set.muscleGroup] = (all7Days[set.muscleGroup] ?: 0) + 1
            dayMap[set.muscleGroup] = (dayMap[set.muscleGroup] ?: 0) + 1
        }
    }

    return Last7DaysSummary(
        days = days,
        trainedDays = trainedDays,
        muscleSetsAll7Days = all7Days,
        muscleSetsByDay = byDay,
        sessionsCount = sessionsCount
    )
}

data class ConsistencyDayDetail(
    val date: LocalDate,
    val sessionNames: List<String>,
    val totalSets: Int,
    val durationMinutes: Int
)

data class ConsistencySummary(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val byDate: Map<LocalDate, ConsistencyDayDetail>,
    val trainingDaysLast12Months: Int,
    val currentWeekStreak: Int,
    val avgSessionsPerWeek: Double,
    val restDaysSinceLastWorkout: Int? = null,
    val displayMonths: List<YearMonth> = emptyList(),
    val displayYears: List<Int> = emptyList()
)

fun computeConsistencySummary(
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate = LocalDate.now()
): ConsistencySummary {
    val zone = ZoneId.systemDefault()
    val endDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val startDate = endDate.minusWeeks(51).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val twelveMonthsAgo = today.minusMonths(12)

    val groupedByDate = mutableMapOf<LocalDate, MutableList<WorkoutSessionWithSets>>()
    sessions.forEach { sws ->
        val d = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        groupedByDate.getOrPut(d) { mutableListOf() }.add(sws)
    }

    val byDate = groupedByDate.mapValues { (date, list) ->
        ConsistencyDayDetail(
            date = date,
            sessionNames = list.map { it.session.templateName }.distinct(),
            totalSets = list.sumOf { sws -> sws.sets.count { it.isCompleted }.coerceAtLeast(sws.session.totalSets) },
            durationMinutes = (list.sumOf { it.session.durationSeconds } / 60L).toInt().coerceAtLeast(1)
        )
    }

    val trainingDaysLast12Months = byDate.keys.count { !it.isBefore(twelveMonthsAgo) && !it.isAfter(today) }

    val activeWeeks = byDate.keys
        .filter { !it.isAfter(today) }
        .map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .toSet()

    val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    var streak = 0
    var cursor = if (currentWeekMonday in activeWeeks) currentWeekMonday else currentWeekMonday.minusWeeks(1)
    while (cursor in activeWeeks) {
        streak += 1
        cursor = cursor.minusWeeks(1)
    }

    val recentSessions = sessions.filter {
        val d = Instant.ofEpochMilli(it.session.finishedAt).atZone(zone).toLocalDate()
        !d.isBefore(twelveMonthsAgo) && !d.isAfter(today)
    }
    val earliestRecent = recentSessions.minOfOrNull {
        Instant.ofEpochMilli(it.session.finishedAt).atZone(zone).toLocalDate()
    }
    val avgPerWeek = if (earliestRecent == null) {
        0.0
    } else {
        val weeksSpan = ((ChronoUnit.DAYS.between(earliestRecent, today) / 7.0) + 1.0).coerceAtLeast(1.0)
        recentSessions.size / weeksSpan
    }

    val pastDates = byDate.keys.filter { !it.isAfter(today) }
    val lastWorkoutDate = pastDates.maxOrNull()
    val restDaysSinceLastWorkout = lastWorkoutDate?.let {
        ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0)
    }
    val earliestPastDate = pastDates.minOrNull()
    val currentYm = YearMonth.from(today)
    val firstYm = listOfNotNull(
        earliestPastDate?.let { YearMonth.from(it) },
        currentYm.minusMonths(11)
    ).minOrNull() ?: currentYm.minusMonths(11)
    val displayMonths = buildList {
        var ym = firstYm
        while (!ym.isAfter(currentYm)) {
            add(ym)
            ym = ym.plusMonths(1)
        }
    }
    val firstYear = minOf(earliestPastDate?.year ?: (today.year - 1), today.year - 1)
    val displayYears = (firstYear..today.year).toList()

    return ConsistencySummary(
        startDate = startDate,
        endDate = endDate,
        byDate = byDate,
        trainingDaysLast12Months = trainingDaysLast12Months,
        currentWeekStreak = streak,
        avgSessionsPerWeek = avgPerWeek,
        restDaysSinceLastWorkout = restDaysSinceLastWorkout,
        displayMonths = displayMonths,
        displayYears = displayYears
    )
}

data class StackedSeriesResult(
    val buckets: List<StackedBarBucket>,
    val legend: List<Pair<String, Color>>,
    val totalSets: Int
)

fun computeSetsByMuscleGroup(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    granularity: AnalyticsGranularity,
    today: LocalDate = LocalDate.now(),
    palette: List<Color> = defaultAnalyticsPalette
): StackedSeriesResult = computeStackedSets(
    sessions = sessions,
    range = range,
    granularity = granularity,
    today = today,
    classifier = { set -> listOfNotNull(mapToMuscleRegion(set.muscleGroup)) },
    colorResolver = { category, _ -> regionColor(category, palette) }
)

data class SubMuscleLineSeries(
    val key: String,
    val subMuscle: String,
    val muscleGroup: String,
    val values: List<Double>,
    val totalSets: Int,
    val color: Color
)

data class SubMuscleLineChartResult(
    val bucketLabels: List<String>,
    val bucketTooltipTitles: List<String>,
    val periodLabel: String,
    val series: List<SubMuscleLineSeries>,
    val totalSets: Int
)

private fun resolveSubMusclePairs(
    set: WorkoutSetLogEntity,
    exercisesById: Map<Long, ExerciseEntity>,
    regionFilter: String?
): List<Pair<String, String>> {
    val ex = exercisesById[set.exerciseId]
    val pairs = if (ex != null && ex.subMuscle.isNotBlank()) {
        val resolvedRegion = mapToMuscleRegion(ex.muscleGroup) ?: mapToMuscleRegion(set.muscleGroup)
            ?: return emptyList()
        ExerciseSeedData.parseSubMuscles(ex.subMuscle).map { resolvedRegion to it }
    } else {
        listOfNotNull(mapToSubMuscle(set.exerciseName, set.muscleGroup))
    }
    return if (regionFilter != null) {
        pairs.filter { it.first == regionFilter }
    } else {
        pairs
    }
}

fun computeSetsBySubMuscle(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    granularity: AnalyticsGranularity,
    regionFilter: String?,
    today: LocalDate = LocalDate.now(),
    palette: List<Color> = defaultAnalyticsPalette,
    exercises: List<ExerciseEntity> = emptyList()
): StackedSeriesResult {
    val safePalette = palette.ifEmpty { defaultAnalyticsPalette }
    val exercisesById = exercises.associateBy { it.id }
    return computeStackedSets(
        sessions = sessions,
        range = range,
        granularity = granularity,
        today = today,
        classifier = { set -> resolveSubMusclePairs(set, exercisesById, regionFilter).map { it.second } },
        colorResolver = { _, index -> safePalette[index % safePalette.size] }
    )
}

fun computeSubMuscleLineSeries(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    granularity: AnalyticsGranularity,
    regionFilter: String?,
    today: LocalDate = LocalDate.now(),
    palette: List<Color> = defaultAnalyticsPalette,
    exercises: List<ExerciseEntity> = emptyList()
): SubMuscleLineChartResult {
    val zone = ZoneId.systemDefault()
    val safePalette = palette.ifEmpty { defaultAnalyticsPalette }
    val exercisesById = exercises.associateBy { it.id }
    val period = resolveAnalyticsPeriod(sessions, range, granularity, today, zone)
    val startDate = period.effectiveStartDate
    val bucketStarts = period.bucketStarts

    val countsByBucket = mutableMapOf<LocalDate, MutableMap<String, Int>>()
    val totalsByKey = mutableMapOf<String, Int>()
    val metaByKey = mutableMapOf<String, Pair<String, String>>() // key -> (region, subMuscle)

    sessions.forEach { sws ->
        val date = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        if (date.isBefore(startDate) || date.isAfter(today)) return@forEach
        val bucketKey = when (granularity) {
            AnalyticsGranularity.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            AnalyticsGranularity.MONTH -> date.withDayOfMonth(1)
        }
        val bucketMap = countsByBucket.getOrPut(bucketKey) { mutableMapOf() }
        sws.sets.forEach { set ->
            if (!set.isCompleted) return@forEach
            resolveSubMusclePairs(set, exercisesById, regionFilter).forEach { (region, subMuscle) ->
                val key = "$region::$subMuscle"
                metaByKey.putIfAbsent(key, region to subMuscle)
                bucketMap[key] = (bucketMap[key] ?: 0) + 1
                totalsByKey[key] = (totalsByKey[key] ?: 0) + 1
            }
        }
    }

    val bucketLabels = bucketStarts.map { bStart ->
        when (granularity) {
            AnalyticsGranularity.WEEK -> FormatUtils.formatShortDate(bStart.toEpochDay())
            AnalyticsGranularity.MONTH -> bStart.format(monthYearFormatter).replace(".", "")
        }
    }
    val bucketTooltipTitles = bucketStarts.map { bStart ->
        when (granularity) {
            AnalyticsGranularity.WEEK -> "Semaine du ${FormatUtils.formatShortDate(bStart.toEpochDay())}"
            AnalyticsGranularity.MONTH -> bStart.format(fullMonthFormatter)
                .replaceFirstChar { it.titlecase(Locale.FRANCE) }
        }
    }

    val orderedKeys = totalsByKey.keys.sortedWith(
        compareByDescending<String> { totalsByKey[it] ?: 0 }
            .thenBy { metaByKey[it]?.second ?: it }
    )

    val series = orderedKeys.mapIndexed { index, key ->
        val (region, subMuscle) = metaByKey[key] ?: ("" to key)
        val total = totalsByKey[key] ?: 0
        val values = bucketStarts.map { bStart ->
            (countsByBucket[bStart]?.get(key) ?: 0).toDouble()
        }
        SubMuscleLineSeries(
            key = key,
            subMuscle = subMuscle,
            muscleGroup = region,
            values = values,
            totalSets = total,
            color = safePalette[index % safePalette.size]
        )
    }

    val periodLabel = "Séries : ${FormatUtils.formatShortDate(startDate.toEpochDay())} – ${FormatUtils.formatShortDate(today.toEpochDay())}"

    return SubMuscleLineChartResult(
        bucketLabels = bucketLabels,
        bucketTooltipTitles = bucketTooltipTitles,
        periodLabel = periodLabel,
        series = series,
        totalSets = totalsByKey.values.sum()
    )
}

private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yy", Locale.FRANCE)
private val fullMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)

internal data class AnalyticsPeriod(
    val effectiveStartDate: LocalDate,
    val bucketStarts: List<LocalDate>
)

internal fun resolveAnalyticsPeriod(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    granularity: AnalyticsGranularity,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault()
): AnalyticsPeriod {
    val earliest = sessions
        .map { Instant.ofEpochMilli(it.session.finishedAt).atZone(zone).toLocalDate() }
        .filter { !it.isAfter(today) }
        .minOrNull()

    return when (granularity) {
        AnalyticsGranularity.MONTH -> {
            val months = range.months
            if (months != null) {
                val lastYm = YearMonth.from(today)
                val firstYm = lastYm.minusMonths(months - 1L)
                val effectiveStartDate = firstYm.atDay(1)
                val bucketStarts = (0 until months.toInt()).map {
                    firstYm.plusMonths(it.toLong()).atDay(1)
                }
                AnalyticsPeriod(
                    effectiveStartDate = effectiveStartDate,
                    bucketStarts = bucketStarts
                )
            } else {
                val effectiveStartDate = earliest ?: today.minusMonths(2).withDayOfMonth(1)
                val firstYm = YearMonth.from(effectiveStartDate)
                val lastYm = YearMonth.from(today)
                val bucketStarts = buildList {
                    var cur = firstYm
                    while (!cur.isAfter(lastYm)) {
                        add(cur.atDay(1))
                        cur = cur.plusMonths(1)
                    }
                }
                AnalyticsPeriod(
                    effectiveStartDate = effectiveStartDate,
                    bucketStarts = bucketStarts
                )
            }
        }
        AnalyticsGranularity.WEEK -> {
            val months = range.months
            val effectiveStartDate = if (months != null) {
                today.minusMonths(months)
            } else {
                earliest ?: today.minusWeeks(11)
            }
            val firstMonday = effectiveStartDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val lastMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val bucketStarts = buildList {
                var cur = firstMonday
                while (!cur.isAfter(lastMonday)) {
                    add(cur)
                    cur = cur.plusWeeks(1)
                }
            }
            AnalyticsPeriod(
                effectiveStartDate = effectiveStartDate,
                bucketStarts = bucketStarts
            )
        }
    }
}

private fun computeStackedSets(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    granularity: AnalyticsGranularity,
    today: LocalDate,
    classifier: (WorkoutSetLogEntity) -> List<String>,
    colorResolver: (category: String, index: Int) -> Color
): StackedSeriesResult {
    val zone = ZoneId.systemDefault()
    val period = resolveAnalyticsPeriod(sessions, range, granularity, today, zone)
    val startDate = period.effectiveStartDate
    val bucketStarts = period.bucketStarts

    val countsByBucket = mutableMapOf<LocalDate, MutableMap<String, Int>>()
    val totalsByCategory = mutableMapOf<String, Int>()

    sessions.forEach { sws ->
        val date = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        if (date.isBefore(startDate) || date.isAfter(today)) return@forEach
        val bucketKey = when (granularity) {
            AnalyticsGranularity.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            AnalyticsGranularity.MONTH -> date.withDayOfMonth(1)
        }
        val bucketMap = countsByBucket.getOrPut(bucketKey) { mutableMapOf() }
        sws.sets.forEach { set ->
            if (!set.isCompleted) return@forEach
            classifier(set).forEach { category ->
                bucketMap[category] = (bucketMap[category] ?: 0) + 1
                totalsByCategory[category] = (totalsByCategory[category] ?: 0) + 1
            }
        }
    }

    val orderedCategories = totalsByCategory.entries
        .sortedByDescending { it.value }
        .map { it.key }
    val categoryColorMap = orderedCategories.mapIndexed { index, cat ->
        cat to colorResolver(cat, index)
    }.toMap()

    val buckets = bucketStarts.map { bStart ->
        val counts = countsByBucket[bStart].orEmpty()
        val label = when (granularity) {
            AnalyticsGranularity.WEEK -> FormatUtils.formatShortDate(bStart.toEpochDay())
            AnalyticsGranularity.MONTH -> bStart.format(monthYearFormatter).replace(".", "")
        }
        val tooltipTitle = when (granularity) {
            AnalyticsGranularity.WEEK -> "Semaine du ${FormatUtils.formatShortDate(bStart.toEpochDay())}"
            AnalyticsGranularity.MONTH -> bStart.format(fullMonthFormatter)
                .replaceFirstChar { it.titlecase(Locale.FRANCE) }
        }
        val segments = orderedCategories.mapNotNull { cat ->
            val count = counts[cat] ?: 0
            if (count <= 0) null
            else StackedBarSegment(
                label = cat,
                value = count.toDouble(),
                color = categoryColorMap.getValue(cat)
            )
        }
        StackedBarBucket(
            label = label,
            tooltipTitle = tooltipTitle,
            segments = segments
        )
    }

    val legend = orderedCategories.map { it to categoryColorMap.getValue(it) }
    val totalSets = totalsByCategory.values.sum()

    return StackedSeriesResult(
        buckets = buckets,
        legend = legend,
        totalSets = totalSets
    )
}

data class RadarAxisData(
    val region: String,
    val currentSets: Int,
    val previousSets: Int
)

data class MuscleDistributionRadarResult(
    val axes: List<RadarAxisData>,
    val totalCurrentSets: Int,
    val totalPreviousSets: Int,
    val hasPreviousPeriod: Boolean
)

val radarMuscleOrder: List<String> = listOf(
    "Dos",
    "Pectoraux",
    "Abdos",
    "Épaules",
    "Bras",
    "Jambes"
)

fun computeMuscleDistributionRadar(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    today: LocalDate = LocalDate.now()
): MuscleDistributionRadarResult {
    val zone = ZoneId.systemDefault()
    val months = range.months
    val hasPreviousPeriod = months != null
    val currentStart = if (months != null) today.minusMonths(months) else null
    val previousEnd = currentStart?.minusDays(1)
    val previousStart = if (months != null) today.minusMonths(months * 2L) else null

    val currentCounts = mutableMapOf<String, Int>()
    val previousCounts = mutableMapOf<String, Int>()

    sessions.forEach { sws ->
        val date = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        if (date.isAfter(today)) return@forEach

        val isCurrent = currentStart == null || !date.isBefore(currentStart)
        val isPrevious = !isCurrent &&
            previousStart != null &&
            previousEnd != null &&
            !date.isBefore(previousStart) &&
            !date.isAfter(previousEnd)

        if (!isCurrent && !isPrevious) return@forEach

        val targetMap = if (isCurrent) currentCounts else previousCounts
        sws.sets.forEach { set ->
            if (!set.isCompleted) return@forEach
            val region = mapToMuscleRegion(set.muscleGroup) ?: return@forEach
            targetMap[region] = (targetMap[region] ?: 0) + 1
        }
    }

    val axes = radarMuscleOrder.map { region ->
        RadarAxisData(
            region = region,
            currentSets = currentCounts[region] ?: 0,
            previousSets = previousCounts[region] ?: 0
        )
    }

    return MuscleDistributionRadarResult(
        axes = axes,
        totalCurrentSets = axes.sumOf { it.currentSets },
        totalPreviousSets = axes.sumOf { it.previousSets },
        hasPreviousPeriod = hasPreviousPeriod
    )
}

data class HoursTrainedResult(
    val points: List<ChartPoint>,
    val totalHours: Double,
    val avgHoursPerBucket: Double,
    val avgSessionMinutes: Int
)

fun computeHoursTrained(
    sessions: List<WorkoutSessionWithSets>,
    range: AnalyticsTimeRange,
    granularity: AnalyticsGranularity,
    today: LocalDate = LocalDate.now()
): HoursTrainedResult {
    val zone = ZoneId.systemDefault()
    val period = resolveAnalyticsPeriod(sessions, range, granularity, today, zone)
    val startDate = period.effectiveStartDate
    val bucketStarts = period.bucketStarts

    val secondsByBucket = mutableMapOf<LocalDate, Long>()
    val filteredSessions = sessions.filter { sws ->
        val date = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        !date.isBefore(startDate) && !date.isAfter(today)
    }

    filteredSessions.forEach { sws ->
        val date = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate()
        val bucketKey = when (granularity) {
            AnalyticsGranularity.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            AnalyticsGranularity.MONTH -> date.withDayOfMonth(1)
        }
        secondsByBucket[bucketKey] = (secondsByBucket[bucketKey] ?: 0L) + sws.session.durationSeconds
    }

    val points = bucketStarts.map { bStart ->
        val label = when (granularity) {
            AnalyticsGranularity.WEEK -> FormatUtils.formatShortDate(bStart.toEpochDay())
            AnalyticsGranularity.MONTH -> bStart.format(monthYearFormatter).replace(".", "")
        }
        val hours = (secondsByBucket[bStart] ?: 0L) / 3600.0
        ChartPoint(label = label, value = hours)
    }

    val totalSeconds = filteredSessions.sumOf { it.session.durationSeconds }
    val totalHours = totalSeconds / 3600.0
    val avgHoursPerBucket = if (points.isNotEmpty()) totalHours / points.size else 0.0
    val avgSessionMinutes = if (filteredSessions.isNotEmpty()) {
        ((totalSeconds / filteredSessions.size) / 60L).toInt()
    } else 0

    return HoursTrainedResult(
        points = points,
        totalHours = totalHours,
        avgHoursPerBucket = avgHoursPerBucket,
        avgSessionMinutes = avgSessionMinutes
    )
}
