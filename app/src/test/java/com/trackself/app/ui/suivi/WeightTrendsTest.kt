package com.trackself.app.ui.suivi

import com.trackself.app.data.db.BodyCheckInEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeightTrendsTest {

    private fun weighIn(date: LocalDate, kg: Double): BodyCheckInEntity = BodyCheckInEntity(
        id = date.toEpochDay(),
        dateEpochDay = date.toEpochDay(),
        createdAt = date.toEpochDay() * 86_400_000L,
        weightKg = kg,
        isFullBilan = false
    )

    @Test
    fun computeWeightTrendsHandlesEmptyAndSingleEntry() {
        val today = LocalDate.of(2026, 12, 18)

        val empty = computeWeightTrends(emptyList(), today)
        assertNull(empty.selectedDayWeightKg)
        assertNull(empty.latestWeightKg)
        assertNull(empty.delta7Days)
        assertNull(empty.delta30Days)
        assertNull(empty.delta90Days)
        assertNull(empty.deltaAllTime)

        val single = computeWeightTrends(listOf(weighIn(today, 64.2)), today)
        assertEquals(64.2, single.selectedDayWeightKg!!, 0.001)
        assertEquals(64.2, single.latestWeightKg!!, 0.001)
        assertNull(single.delta7Days)
        assertNull(single.delta30Days)
        assertNull(single.delta90Days)
        assertNull(single.deltaAllTime)
    }

    @Test
    fun computeWeightTrendsComputesMultiPeriodDeltasAndExcludesFutureEntries() {
        val today = LocalDate.of(2026, 12, 18)
        val entries = listOf(
            weighIn(today.plusDays(3), 99.0), // future -> excluded
            weighIn(today, 65.0),
            weighIn(today.minusDays(7), 60.6),
            weighIn(today.minusDays(30), 52.2),
            weighIn(today.minusDays(90), 52.0),
            weighIn(today.minusDays(150), 53.2)
        )

        val summary = computeWeightTrends(entries, today)
        assertEquals(65.0, summary.selectedDayWeightKg!!, 0.001)
        assertEquals(65.0, summary.latestWeightKg!!, 0.001)
        assertEquals(4.4, summary.delta7Days!!, 0.001)
        assertEquals(12.8, summary.delta30Days!!, 0.001)
        assertEquals(13.0, summary.delta90Days!!, 0.001)
        assertEquals(11.8, summary.deltaAllTime!!, 0.001)
    }
}
