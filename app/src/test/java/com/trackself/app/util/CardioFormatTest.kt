package com.trackself.app.util

import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.ui.suivi.exerciseMetricValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardioFormatTest {

    private fun set(muscleGroup: String, weightKg: Double, reps: Int) = WorkoutSetLogEntity(
        sessionId = 1L, exerciseId = 1L, exerciseName = "Exo", muscleGroup = muscleGroup,
        setNumber = 1, weightKg = weightKg, reps = reps, loggedAt = 1L
    )

    private val run = set("Cardio", 0.0, 15)

    @Test
    fun cardioSetsAreShownInMinutes() {
        assertEquals("15 min", formatSetPerformance(run))
        assertEquals("82,5 kg × 8", formatSetPerformance(set("Dos", 82.5, 8)))
        assertEquals("0 kg × 12", formatSetPerformance(set("Dos", 0.0, 12)))
    }

    @Test
    fun cardioProgressIsAlwaysADuration() {
        val sets = listOf(run, set("Cardio", 0.0, 20))
        (0..2).forEach { assertEquals(35.0, exerciseMetricValue(sets, it, isCardio = true), 0.0) }
    }

    @Test
    fun strengthMetricsAreUnchanged() {
        val sets = listOf(set("Dos", 100.0, 3), set("Dos", 90.0, 10))
        assertEquals(100.0, exerciseMetricValue(sets, 0, isCardio = false), 0.0)
        assertEquals(120.0, exerciseMetricValue(sets, 1, isCardio = false), 0.001)
        assertEquals(1200.0, exerciseMetricValue(sets, 2, isCardio = false), 0.0)
    }

    @Test
    fun zeroTonnageHasNoComparison() {
        listOf(0.0, -10.0, Double.NaN).forEach { volume ->
            val comparison = FormatUtils.tonnageComparison(volume)
            assertNull(comparison.funLabel)
            assertNull(comparison.iconRes)
        }
        assertNotNull(FormatUtils.tonnageComparison(500.0).funLabel)
    }

    @Test
    fun sessionWithoutLoadIsSummedUpByMinutesOrReps() {
        val cardio = summarizeSessionWithoutLoad(listOf(run, set("Cardio", 0.0, 30), set("Dos", 0.0, 12)))
        assertTrue(cardio.isCardio)
        assertEquals("45 min", "${cardio.amount} ${cardio.unit}")
        val bodyweight = summarizeSessionWithoutLoad(listOf(set("Dos", 0.0, 12), set("Dos", 0.0, 10)))
        assertFalse(bodyweight.isCardio)
        assertEquals("22 reps", "${bodyweight.amount} ${bodyweight.unit}")
    }

    @Test
    fun sessionLoadNeverShowsZeroKg() {
        assertEquals("15 min de cardio", formatSessionLoad(0.0, listOf(run)))
        assertEquals("12 reps", formatSessionLoad(0.0, listOf(set("Dos", 0.0, 12))))
        assertEquals("1,2 t", formatSessionLoad(1200.0, listOf(run, set("Dos", 100.0, 12))))
    }
}
