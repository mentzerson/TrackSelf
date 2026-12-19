package com.trackself.app.ui.suivi

import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StepsAnalyticsTest {

    private fun log(day: LocalDate, steps: Int, synced: Boolean = true): DailyHealthLogEntity {
        return DailyHealthLogEntity(
            dateEpochDay = day.toEpochDay(),
            steps = steps,
            syncedFromHealthConnect = synced
        )
    }

    private fun weighIn(day: LocalDate, weightKg: Double): BodyCheckInEntity {
        return BodyCheckInEntity(
            dateEpochDay = day.toEpochDay(),
            createdAt = day.toEpochDay() * 86_400_000L,
            isFullBilan = false,
            weightKg = weightKg
        )
    }

    @Test
    fun estimateStepNeatHandlesZeroAndCustomVsDefaultWeight() {
        val zero = estimateStepNeat(steps = 0, weightKg = 80.0)
        assertEquals(0, zero.kcalPerDay)
        assertEquals(0.0, zero.estimatedDistanceKm, 0.001)
        assertEquals(0, zero.tdeeSharePercent)
        assertFalse(zero.isWeightEstimated)

        val defaultWeight = estimateStepNeat(steps = 10_000, weightKg = null)
        assertTrue(defaultWeight.isWeightEstimated)
        assertEquals(DEFAULT_NEAT_WEIGHT_KG, defaultWeight.usedWeightKg, 0.001)
        assertEquals(428, defaultWeight.kcalPerDay)
        assertEquals(7.5, defaultWeight.estimatedDistanceKm, 0.001)
        assertTrue(defaultWeight.tdeeSharePercent in 1..99)

        val heavier = estimateStepNeat(steps = 10_000, weightKg = 90.0)
        assertFalse(heavier.isWeightEstimated)
        assertEquals(90.0, heavier.usedWeightKg, 0.001)
        assertEquals(513, heavier.kcalPerDay)
    }

    @Test
    fun computeStepsAnalyticsHandlesEmptyLogs() {
        val ref = LocalDate.of(2026, 12, 18)
        val summary = computeStepsAnalytics(
            dailyHealthLogs = emptyList(),
            checkIns = emptyList(),
            referenceDate = ref,
            stepGoal = 10_000
        )

        assertEquals(0, summary.todaySteps)
        assertEquals(0, summary.week.averageSteps)
        assertEquals(0, summary.month.averageSteps)
        assertEquals(0, summary.year.averageSteps)
        assertFalse(summary.usesSamsungHealthData)
        assertTrue(summary.isWeightEstimated)
    }

    @Test
    fun computeStepsAnalyticsComputesWeekMonthYearAndPrefersSamsungHealth() {
        val ref = LocalDate.of(2026, 12, 18)
        val logs = listOf(
            // Within 7 days
            log(ref, 10_000, synced = true),
            log(ref.minusDays(2), 8_000, synced = true),
            // Manual non-Samsung log that should be ignored when Samsung Health data exists
            log(ref.minusDays(1), 25_000, synced = false),
            // Within 30 days (outside 7 days)
            log(ref.minusDays(15), 12_000, synced = true),
            // Within 365 days (outside 30 days)
            log(ref.minusDays(100), 6_000, synced = true),
            // Outside 365 days (should be excluded from year)
            log(ref.minusDays(400), 20_000, synced = true),
            // Future date (should be excluded)
            log(ref.plusDays(1), 30_000, synced = true)
        )
        val checkIns = listOf(
            weighIn(ref.minusDays(10), 78.0),
            weighIn(ref.minusDays(1), 80.0),
            weighIn(ref.plusDays(2), 95.0) // future, ignored
        )

        val summary = computeStepsAnalytics(
            dailyHealthLogs = logs,
            checkIns = checkIns,
            referenceDate = ref,
            stepGoal = 10_000
        )

        assertTrue(summary.usesSamsungHealthData)
        assertEquals(80.0, summary.usedWeightKg, 0.001)
        assertFalse(summary.isWeightEstimated)

        assertEquals(10_000, summary.todaySteps)
        assertEquals(100, summary.todayGoalPercent)

        // Week: 10,000 + 8,000 over 2 recorded days => avg 9,000
        assertEquals(9_000, summary.week.averageSteps)
        assertEquals(2, summary.week.recordedDays)
        assertEquals(10_000, summary.week.bestDaySteps)

        // Month: 10,000 + 8,000 + 12,000 over 3 recorded days => avg 10,000
        assertEquals(10_000, summary.month.averageSteps)
        assertEquals(3, summary.month.recordedDays)
        assertEquals(12_000, summary.month.bestDaySteps)

        // Year: 10,000 + 8,000 + 12,000 + 6,000 over 4 recorded days => avg 9,000
        assertEquals(9_000, summary.year.averageSteps)
        assertEquals(4, summary.year.recordedDays)
        assertEquals(36_000L, summary.year.totalSteps)
        assertEquals(12_000, summary.year.bestDaySteps)
    }

    @Test
    fun computeStepsAnalyticsEvaluatesHasEnoughHistoryAtExactBoundaries() {
        val ref = LocalDate.of(2026, 12, 18)

        // Earliest is ref - 5 (only 6 days span): week should be false
        val span5 = computeStepsAnalytics(
            dailyHealthLogs = listOf(log(ref.minusDays(5), 7_000)),
            checkIns = emptyList(),
            referenceDate = ref,
            stepGoal = 10_000
        )
        assertFalse(span5.week.hasEnoughHistory)
        assertFalse(span5.month.hasEnoughHistory)
        assertFalse(span5.year.hasEnoughHistory)

        // Earliest is ref - 6: week true, month false
        val span6 = computeStepsAnalytics(
            dailyHealthLogs = listOf(log(ref.minusDays(6), 7_000)),
            checkIns = emptyList(),
            referenceDate = ref,
            stepGoal = 10_000
        )
        assertTrue(span6.week.hasEnoughHistory)
        assertFalse(span6.month.hasEnoughHistory)
        assertFalse(span6.year.hasEnoughHistory)

        // Earliest is ref - 29: week & month true, year false
        val span29 = computeStepsAnalytics(
            dailyHealthLogs = listOf(log(ref.minusDays(29), 7_000)),
            checkIns = emptyList(),
            referenceDate = ref,
            stepGoal = 10_000
        )
        assertTrue(span29.week.hasEnoughHistory)
        assertTrue(span29.month.hasEnoughHistory)
        assertFalse(span29.year.hasEnoughHistory)

        // Earliest is ref - 364: all three true
        val span364 = computeStepsAnalytics(
            dailyHealthLogs = listOf(log(ref.minusDays(364), 7_000)),
            checkIns = emptyList(),
            referenceDate = ref,
            stepGoal = 10_000
        )
        assertTrue(span364.week.hasEnoughHistory)
        assertTrue(span364.month.hasEnoughHistory)
        assertTrue(span364.year.hasEnoughHistory)
    }
}
