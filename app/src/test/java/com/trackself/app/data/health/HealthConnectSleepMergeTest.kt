package com.trackself.app.data.health

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthConnectSleepMergeTest {

    @Test
    fun mergeIntervalsMinutesDoesNotDoubleCountOverlaps() {
        val minute = 60_000L
        val merged = mergeIntervalsMinutes(
            listOf(
                0L to 60L * minute,
                30L * minute to 90L * minute,
                90L * minute to 120L * minute
            )
        )
        assertEquals(120L, merged)
    }

    @Test
    fun mergeIntervalsMinutesSumsDisjointIntervalsAndIgnoresInvalidOnes() {
        val minute = 60_000L
        val merged = mergeIntervalsMinutes(
            listOf(
                10L * minute to 40L * minute,
                60L * minute to 90L * minute,
                50L * minute to 50L * minute,
                100L * minute to 80L * minute
            )
        )
        assertEquals(60L, merged)
    }
}
