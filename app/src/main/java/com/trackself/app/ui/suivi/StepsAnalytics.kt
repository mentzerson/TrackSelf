package com.trackself.app.ui.suivi

import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import java.time.LocalDate
import kotlin.math.roundToInt

internal const val DEFAULT_NEAT_WEIGHT_KG = 75.0
internal const val NEAT_KCAL_PER_STEP_PER_KG = 0.00057 // ~400 kcal for 10,000 steps at 70 kg, ~428 kcal at 75 kg
internal const val STRIDE_KM_PER_STEP = 0.00075 // ~0.75 m per step
internal const val SEDENTARY_TDEE_MULTIPLIER = 28.8 // ~BMR (24 kcal/kg/d) * 1.2 sedentary baseline before walking NEAT

internal data class StepsNeatEstimate(
    val kcalPerDay: Int,
    val estimatedDistanceKm: Double,
    val tdeeSharePercent: Int,
    val usedWeightKg: Double,
    val isWeightEstimated: Boolean
)

internal data class StepPeriodAverage(
    val label: String,
    val subtitle: String,
    val windowDays: Int,
    val averageSteps: Int,
    val totalSteps: Long,
    val recordedDays: Int,
    val bestDaySteps: Int,
    val goalPercent: Int,
    val hasEnoughHistory: Boolean,
    val neat: StepsNeatEstimate
)

internal data class StepsAnalyticsSummary(
    val referenceDate: LocalDate,
    val todaySteps: Int,
    val todayGoalPercent: Int,
    val todayNeat: StepsNeatEstimate,
    val week: StepPeriodAverage,
    val month: StepPeriodAverage,
    val year: StepPeriodAverage,
    val usesSamsungHealthData: Boolean,
    val usedWeightKg: Double,
    val isWeightEstimated: Boolean
)

internal fun estimateStepNeat(steps: Int, weightKg: Double?): StepsNeatEstimate {
    val validWeight = weightKg?.takeIf { it > 20.0 }
    val effectiveWeight = validWeight ?: DEFAULT_NEAT_WEIGHT_KG
    val safeSteps = steps.coerceAtLeast(0)
    val kcal = (safeSteps * NEAT_KCAL_PER_STEP_PER_KG * effectiveWeight).roundToInt()
    val distanceKm = safeSteps * STRIDE_KM_PER_STEP
    val estimatedTdee = (effectiveWeight * SEDENTARY_TDEE_MULTIPLIER) + kcal
    val tdeeSharePercent = if (kcal > 0 && estimatedTdee > 0.0) {
        ((kcal / estimatedTdee) * 100.0).roundToInt().coerceIn(1, 99)
    } else {
        0
    }
    return StepsNeatEstimate(
        kcalPerDay = kcal,
        estimatedDistanceKm = distanceKm,
        tdeeSharePercent = tdeeSharePercent,
        usedWeightKg = effectiveWeight,
        isWeightEstimated = validWeight == null
    )
}

internal fun computeStepsAnalytics(
    dailyHealthLogs: List<DailyHealthLogEntity>,
    checkIns: List<BodyCheckInEntity>,
    referenceDate: LocalDate,
    stepGoal: Int
): StepsAnalyticsSummary {
    val refEpochDay = referenceDate.toEpochDay()
    val latestWeight = checkIns
        .asSequence()
        .filter { it.weightKg != null && it.dateEpochDay <= refEpochDay }
        .sortedBy { it.dateEpochDay }
        .lastOrNull()
        ?.weightKg

    val positiveLogs = dailyHealthLogs
        .asSequence()
        .filter { it.dateEpochDay <= refEpochDay && it.steps > 0 }
        .toList()

    val hasSamsungHealthLogs = positiveLogs.any { it.syncedFromHealthConnect }
    val sourceLogs = if (hasSamsungHealthLogs) {
        positiveLogs.filter { it.syncedFromHealthConnect }
    } else {
        positiveLogs
    }
    val stepsByDay = sourceLogs.associate { it.dateEpochDay to it.steps }
    val earliestEpochDay = stepsByDay.keys.minOrNull()

    val todaySteps = stepsByDay[refEpochDay] ?: 0
    val todayGoalPercent = if (stepGoal > 0) ((todaySteps * 100f) / stepGoal.toFloat()).roundToInt() else 0
    val todayNeat = estimateStepNeat(todaySteps, latestWeight)

    fun buildPeriod(label: String, subtitle: String, windowDays: Int): StepPeriodAverage {
        val startEpochDay = refEpochDay - (windowDays - 1).toLong()
        val windowValues = stepsByDay.entries
            .asSequence()
            .filter { (day, _) -> day in startEpochDay..refEpochDay }
            .map { it.value }
            .toList()

        val recordedDays = windowValues.size
        val totalSteps = windowValues.sumOf { it.toLong() }
        val averageSteps = if (recordedDays > 0) (totalSteps.toDouble() / recordedDays.toDouble()).roundToInt() else 0
        val bestDaySteps = windowValues.maxOrNull() ?: 0
        val goalPercent = if (stepGoal > 0) ((averageSteps * 100f) / stepGoal.toFloat()).roundToInt() else 0
        val hasEnoughHistory = earliestEpochDay != null && earliestEpochDay <= startEpochDay

        return StepPeriodAverage(
            label = label,
            subtitle = subtitle,
            windowDays = windowDays,
            averageSteps = averageSteps,
            totalSteps = totalSteps,
            recordedDays = recordedDays,
            bestDaySteps = bestDaySteps,
            goalPercent = goalPercent,
            hasEnoughHistory = hasEnoughHistory,
            neat = estimateStepNeat(averageSteps, latestWeight)
        )
    }

    val usedWeight = latestWeight?.takeIf { it > 20.0 } ?: DEFAULT_NEAT_WEIGHT_KG

    return StepsAnalyticsSummary(
        referenceDate = referenceDate,
        todaySteps = todaySteps,
        todayGoalPercent = todayGoalPercent,
        todayNeat = todayNeat,
        week = buildPeriod(label = "Semaine", subtitle = "7 derniers jours", windowDays = 7),
        month = buildPeriod(label = "Mois", subtitle = "30 derniers jours", windowDays = 30),
        year = buildPeriod(label = "Année", subtitle = "365 derniers jours", windowDays = 365),
        usesSamsungHealthData = hasSamsungHealthLogs,
        usedWeightKg = usedWeight,
        isWeightEstimated = latestWeight == null || latestWeight <= 20.0
    )
}
