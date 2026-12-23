package com.trackself.app.ui.seance

import com.trackself.app.workout.OverloadFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActiveSetOverloadTest {

    private val weighted = ActiveSetRow(
        setNumber = 1,
        targetRepsHint = "10",
        previousWeightHint = "60",
        previousRepsHint = "10",
        baselineWeightKg = 60.0,
        baselineReps = 10,
        isCompleted = true
    )

    @Test
    fun heavierSetWithFewerRepsIsNowDetected() {
        val result = evaluateProgressiveOverload(weighted.copy(weightText = "65", repsText = "8"))
        assertEquals(OverloadFactor.LOAD, result?.primaryFactor)
        assertEquals("+5 kg", result?.label)
    }

    @Test
    fun blankFieldsFallBackToThePreviousPerformance() {
        assertNull(evaluateProgressiveOverload(weighted))
        assertEquals("+1 rep", evaluateProgressiveOverload(weighted.copy(repsText = "11"))?.label)
    }

    @Test
    fun bodyweightSetWithBlankWeightIsEvaluated() {
        val bodyweight = weighted.copy(previousWeightHint = "", baselineWeightKg = 0.0)
        assertNull(evaluateProgressiveOverload(bodyweight))
        assertEquals("+2 reps", evaluateProgressiveOverload(bodyweight.copy(repsText = "12"))?.label)
    }

    @Test
    fun uncheckedSetOrSetWithoutReferenceIsIgnored() {
        val heavier = weighted.copy(weightText = "70", repsText = "10")
        assertNull(evaluateProgressiveOverload(heavier.copy(isCompleted = false)))
        assertNull(evaluateProgressiveOverload(heavier.copy(baselineWeightKg = null, baselineReps = null)))
    }
}
