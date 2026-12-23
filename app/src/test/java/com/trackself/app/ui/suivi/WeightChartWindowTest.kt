package com.trackself.app.ui.suivi

import com.trackself.app.data.db.BodyCheckInEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeightChartWindowTest {

    private val today = LocalDate.of(2026, 12, 23)

    private fun weighIn(daysAgo: Long, kg: Double?, createdAt: Long = 0L, id: Long = 0L) = BodyCheckInEntity(
        id = id,
        dateEpochDay = today.minusDays(daysAgo).toEpochDay(),
        createdAt = createdAt,
        weightKg = kg,
        isFullBilan = false
    )

    private fun daysAgo(entries: List<BodyCheckInEntity>) =
        entries.map { today.toEpochDay() - it.dateEpochDay }

    @Test
    fun windowsIncludeTheirBoundaryDayAndExcludeOlderWeighIns() {
        val daily = dailyWeighIns((0L..120L).map { weighIn(it, 70.0 + it) }, today)

        assertEquals((7L downTo 0L).toList(), daysAgo(weighInsInWindow(daily, WeightChartWindow.WEEK)))
        assertEquals((30L downTo 0L).toList(), daysAgo(weighInsInWindow(daily, WeightChartWindow.MONTH)))
        assertEquals((90L downTo 0L).toList(), daysAgo(weighInsInWindow(daily, WeightChartWindow.QUARTER)))
        assertEquals((120L downTo 0L).toList(), daysAgo(weighInsInWindow(daily, WeightChartWindow.ALL)))
    }

    @Test
    fun windowIsAnchoredOnLatestWeighInNotOnToday() {
        val daily = dailyWeighIns(listOf(20L, 23L, 27L, 28L).map { weighIn(it, 70.0) }, today)

        assertEquals(listOf(27L, 23L, 20L), daysAgo(weighInsInWindow(daily, WeightChartWindow.WEEK)))
    }

    @Test
    fun windowStartsAtTheTileBaselineWhenNoWeighInFallsOnTheBoundary() {
        val daily = dailyWeighIns(listOf(0L, 3L, 12L, 40L).map { weighIn(it, 70.0) }, today)

        assertEquals(listOf(12L, 3L, 0L), daysAgo(weighInsInWindow(daily, WeightChartWindow.WEEK)))
    }

    @Test
    fun plottedChangeAlwaysMatchesTheTile() {
        val checkIns = listOf(0L to 71.2, 2L to 71.9, 9L to 72.4, 33L to 74.0, 88L to 73.1, 130L to 76.5)
            .map { (day, kg) -> weighIn(day, kg) }
        val daily = dailyWeighIns(checkIns, today)
        val summary = computeWeightTrends(checkIns, today)

        mapOf(
            WeightChartWindow.WEEK to summary.delta7Days,
            WeightChartWindow.MONTH to summary.delta30Days,
            WeightChartWindow.QUARTER to summary.delta90Days,
            WeightChartWindow.ALL to summary.deltaAllTime
        ).forEach { (window, delta) ->
            val plotted = weighInsInWindow(daily, window)
            assertEquals(window.name, delta!!, plotted.last().weightKg!! - plotted.first().weightKg!!, 1e-9)
        }
    }

    @Test
    fun dailyWeighInsKeepsLatestEntryPerDayAndDropsFutureOrMissingWeights() {
        val daily = dailyWeighIns(
            listOf(
                weighIn(-1L, 99.0),
                weighIn(0L, 70.5, createdAt = 200L, id = 2L),
                weighIn(0L, 71.0, createdAt = 100L, id = 1L),
                weighIn(1L, null),
                weighIn(2L, 71.5, id = 3L)
            ),
            today
        )

        assertEquals(listOf(3L, 2L), daily.map { it.id })
    }

    @Test
    fun emptyAndSingleHistoriesAreReturnedAsIsForEveryWindow() {
        val single = dailyWeighIns(listOf(weighIn(200L, 70.0)), today)

        WeightChartWindow.entries.forEach { window ->
            assertTrue(weighInsInWindow(emptyList(), window).isEmpty())
            assertEquals(single, weighInsInWindow(single, window))
        }
        assertNull(weightWindowBaseline(emptyList(), 7L))
        assertNull(weightWindowBaseline(single, 7L))
    }

    @Test
    fun tappingTilesSwitchesWindowAndTappingTheActiveOneRestoresFullView() {
        assertEquals(WeightChartWindow.WEEK, WeightChartWindow.ALL.afterTap(WeightChartWindow.WEEK))
        assertEquals(WeightChartWindow.QUARTER, WeightChartWindow.WEEK.afterTap(WeightChartWindow.QUARTER))
        assertEquals(WeightChartWindow.ALL, WeightChartWindow.MONTH.afterTap(WeightChartWindow.ALL))
        WeightChartWindow.entries.forEach { assertEquals(WeightChartWindow.ALL, it.afterTap(it)) }
    }

    @Test
    fun axisDatePrecisionFollowsThePlottedSpan() {
        val day = today.toEpochDay()

        assertTrue(formatWeightAxisDate(day, 7L).startsWith("mer"))
        assertTrue(formatWeightAxisDate(day, 0L).startsWith("23 d"))
        assertTrue(formatWeightAxisDate(day, 90L).startsWith("23 d"))
        assertTrue(formatWeightAxisDate(day, 400L).endsWith("2026"))
    }
}
