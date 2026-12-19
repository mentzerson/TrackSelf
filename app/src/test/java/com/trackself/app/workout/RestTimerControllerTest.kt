package com.trackself.app.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestTimerControllerTest {

    @Test
    fun computeAdjustedEndTimeAddsAndSubtractsFifteenSecondsCorrectly() {
        val now = 1_000_000L
        val endTime = now + 60_000L // 60s remaining

        assertEquals(now + 75_000L, computeAdjustedEndTime(endTime, now, +15))
        assertEquals(now + 45_000L, computeAdjustedEndTime(endTime, now, -15))
    }

    @Test
    fun computeAdjustedEndTimeReturnsNullWhenResultAtOrBeforeNow() {
        val now = 1_000_000L

        // Exactly 15s remaining -> -15s hits 0 -> null (stop timer)
        assertNull(computeAdjustedEndTime(now + 15_000L, now, -15))

        // Less than 15s remaining -> -15s goes negative -> null (stop timer)
        assertNull(computeAdjustedEndTime(now + 8_000L, now, -15))
    }

    @Test
    fun formatCompactRestClockFormatsMinutesAndPaddedSeconds() {
        assertEquals("0:42", RestTimerNotificationHelper.formatCompactRestClock(42))
        assertEquals("1:30", RestTimerNotificationHelper.formatCompactRestClock(90))
        assertEquals("1:05", RestTimerNotificationHelper.formatCompactRestClock(65))
        assertEquals("0:00", RestTimerNotificationHelper.formatCompactRestClock(0))
        assertEquals("0:00", RestTimerNotificationHelper.formatCompactRestClock(-5))
    }

    @Test
    fun formatRestExerciseLabelHandlesAllCombinations() {
        assertEquals(
            "Tirage poulie haute banc · série 1",
            RestTimerNotificationHelper.formatRestExerciseLabel("Tirage poulie haute banc", 1)
        )
        assertEquals(
            "Tirage poulie haute banc · série 1",
            RestTimerNotificationHelper.formatRestExerciseLabel("  Tirage poulie haute banc  ", 1)
        )
        assertEquals(
            "Développé couché",
            RestTimerNotificationHelper.formatRestExerciseLabel("Développé couché", 0)
        )
        assertEquals(
            "Série 3",
            RestTimerNotificationHelper.formatRestExerciseLabel("   ", 3)
        )
        assertEquals(
            "Temps de repos",
            RestTimerNotificationHelper.formatRestExerciseLabel("", 0)
        )
    }

    @Test
    fun formatNotificationExerciseTitleAndSetLabelHandleEdgeCases() {
        assertEquals(
            "Élévations Latérales Machine",
            RestTimerNotificationHelper.formatNotificationExerciseTitle("  Élévations Latérales Machine  ")
        )
        assertEquals(
            "Temps de repos",
            RestTimerNotificationHelper.formatNotificationExerciseTitle("   ")
        )
        assertEquals("série 1", RestTimerNotificationHelper.formatNotificationSetLabel(1))
        assertEquals("série 4", RestTimerNotificationHelper.formatNotificationSetLabel(4))
        assertNull(RestTimerNotificationHelper.formatNotificationSetLabel(0))
        assertNull(RestTimerNotificationHelper.formatNotificationSetLabel(-2))
    }

    @Test
    fun computeNotificationTimerColorBrightensElectricVioletToLavender() {
        val result = RestTimerNotificationHelper.computeNotificationTimerColor(0xFF7B5CFF.toInt())
        assertEquals(0xFFAB97FF.toInt(), result)
        assertEquals(0xFF, (result ushr 24) and 0xFF)
    }
}
