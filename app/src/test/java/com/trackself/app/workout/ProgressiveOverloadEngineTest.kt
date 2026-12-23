package com.trackself.app.workout

import com.trackself.app.workout.OverloadFactor.ESTIMATED_1RM
import com.trackself.app.workout.OverloadFactor.LOAD
import com.trackself.app.workout.OverloadFactor.REPS
import com.trackself.app.workout.OverloadFactor.SETS
import com.trackself.app.workout.OverloadFactor.VOLUME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressiveOverloadEngineTest {

    private fun sets(vararg sets: Pair<Number, Int>): List<OverloadSet> =
        sets.map { (weight, reps) -> OverloadSet(weight.toDouble(), reps) }

    private fun straight(count: Int, reps: Int, weight: Number): List<OverloadSet> =
        List(count) { OverloadSet(weight.toDouble(), reps) }

    private fun evaluate(reference: List<OverloadSet>, current: List<OverloadSet>) =
        ProgressiveOverloadEngine.evaluateExercise(current = current, reference = reference)

    private fun evaluateSet(reference: Pair<Number, Int>, current: Pair<Number, Int>) =
        ProgressiveOverloadEngine.evaluateSet(
            current = OverloadSet(current.first.toDouble(), current.second),
            reference = OverloadSet(reference.first.toDouble(), reference.second)
        )

    private fun assertNoOverload(result: ProgressiveOverloadResult) {
        assertFalse("Unexpected factors: ${result.factors}", result.isOverload)
        assertNull(result.primaryFactor)
        assertEquals("", result.label)
    }

    @Test
    fun heavierLoadAtSameReps() {
        val result = evaluate(straight(3, 10, 60), straight(3, 10, 62.5))
        assertEquals(LOAD, result.primaryFactor)
        assertEquals("+2,5 kg", result.label)
        assertEquals(listOf(LOAD, ESTIMATED_1RM, VOLUME), result.factors)
    }

    @Test
    fun doubleProgressionIsALoadOverload() {
        val result = evaluate(straight(3, 12, 60), straight(3, 8, 65))
        assertEquals(listOf(LOAD), result.factors)
        assertEquals("+5 kg", result.label)
    }

    @Test
    fun abortedHeavierSetIsRejected() {
        assertNoOverload(evaluate(straight(3, 10, 80), straight(1, 2, 82.5)))
    }

    @Test
    fun heavierSingleAfterLowRepReferenceIsAccepted() {
        assertEquals(LOAD, evaluate(straight(3, 5, 100), straight(1, 1, 102.5)).primaryFactor)
    }

    @Test
    fun higherAverageLoadAtSameTopLoad() {
        val result = evaluate(sets(60 to 10, 60 to 10, 65 to 10), straight(3, 10, 65))
        assertEquals(LOAD, result.primaryFactor)
        assertTrue(result.isAverageLoad)
        assertEquals("Moy. +3,3 kg", result.label)
    }

    @Test
    fun higherOneRepMaxOnBestSet() {
        val result = evaluate(straight(3, 8, 80), sets(80 to 10, 80 to 7, 80 to 7))
        assertEquals(ESTIMATED_1RM, result.primaryFactor)
        assertEquals("1RM +5,3 kg", result.label)
        assertEquals("Max +2 reps", result.labelFor(REPS))
    }

    @Test
    fun moreRepsAtSameLoad() {
        val result = evaluate(straight(3, 10, 60), sets(60 to 11, 60 to 10, 60 to 10))
        assertEquals(REPS, result.primaryFactor)
        assertEquals("+1 rep", result.label)
        assertTrue(ESTIMATED_1RM in result.factors)
    }

    @Test
    fun moreRepsAtBrokenLoadIsRejected() {
        assertNoOverload(evaluate(straight(3, 8, 80), straight(3, 15, 40)))
    }

    @Test
    fun additionalSet() {
        val result = evaluate(straight(3, 10, 60), straight(4, 10, 60))
        assertEquals(listOf(REPS, VOLUME, SETS), result.factors)
        assertEquals("+1 série", result.labelFor(SETS))
    }

    @Test
    fun fakeVolumeAtBrokenLoadIsRejected() {
        assertNoOverload(evaluate(straight(3, 10, 100), straight(8, 10, 50)))
    }

    @Test
    fun volumeAtSlightlyLowerLoad() {
        val result = evaluate(straight(3, 8, 100), straight(4, 8, 95))
        assertEquals(listOf(VOLUME), result.factors)
        assertEquals("Vol. +640 kg", result.label)
    }

    @Test
    fun bodyweightExerciseProgressesOnRepsOnly() {
        val moreReps = evaluate(straight(3, 10, 0), sets(0 to 12, 0 to 10, 0 to 10))
        assertEquals(listOf(REPS), moreReps.factors)
        assertEquals("+2 reps", moreReps.label)

        val betterBestSet = evaluate(straight(3, 10, 0), sets(0 to 12, 0 to 9, 0 to 8))
        assertEquals(listOf(REPS), betterBestSet.factors)
        assertEquals("Max +2 reps", betterBestSet.label)

        assertNoOverload(evaluate(straight(3, 10, 0), sets(0 to 10, 0 to 9, 0 to 8)))
    }

    @Test
    fun addingWeightToABodyweightExerciseIsALoadOverload() {
        val result = evaluate(straight(3, 10, 0), straight(3, 8, 5))
        assertEquals(LOAD, result.primaryFactor)
        assertEquals("+5 kg", result.label)
        assertNoOverload(evaluate(straight(3, 8, 5), straight(3, 12, 0)))
    }

    @Test
    fun identicalEmptyOrZeroRepSetsAreNotAnOverload() {
        val reference = straight(3, 10, 60)
        assertNoOverload(evaluate(reference, reference))
        assertNoOverload(evaluate(emptyList(), reference))
        assertNoOverload(evaluate(reference, emptyList()))
        assertNoOverload(evaluate(reference, straight(3, 0, 80)))
        assertNoOverload(evaluate(straight(3, 0, 40), reference))
        assertNoOverload(evaluate(reference, reference + straight(1, 0, 100)))
    }

    @Test
    fun partialSessionIsOnlyAnOverloadWhenASetReallyImproves() {
        val reference = straight(3, 10, 60)
        assertNoOverload(evaluate(reference, straight(1, 10, 60)))
        assertNoOverload(evaluate(reference, straight(2, 10, 60)))
        // Only the heaviest set was validated: the higher average must not count.
        assertNoOverload(evaluate(sets(65 to 10, 60 to 10, 60 to 10), straight(1, 10, 65)))

        val heavier = evaluate(reference, straight(1, 10, 62.5))
        assertEquals(LOAD, heavier.primaryFactor)
        assertEquals("+2,5 kg", heavier.label)
    }

    @Test
    fun labelsKeepMicroPlatesAndDropTrailingZeros() {
        assertEquals("+1,25 kg", evaluate(straight(3, 10, 60), straight(3, 10, 61.25)).label)
        assertEquals("+10 kg", evaluate(straight(3, 10, 60), straight(3, 10, 70)).label)
        assertEquals("+2 séries", evaluate(straight(1, 10, 60), straight(3, 10, 60)).labelFor(SETS))
    }

    @Test
    fun setLevelEvaluation() {
        assertEquals(LOAD, evaluateSet(60 to 12, 65 to 8).primaryFactor)
        assertEquals(REPS, evaluateSet(60 to 10, 60 to 11).primaryFactor)
        assertEquals(ESTIMATED_1RM, evaluateSet(80 to 8, 75 to 12).primaryFactor)
        assertEquals(REPS, evaluateSet(0 to 10, 0 to 12).primaryFactor)
        assertNoOverload(evaluateSet(60 to 10, 60 to 10))
        assertNoOverload(evaluateSet(80 to 10, 82.5 to 2))
        assertNoOverload(evaluateSet(80 to 8, 40 to 15))
        // Higher set volume but lower load and 1RM
        assertNoOverload(evaluateSet(100 to 8, 92 to 10))
    }
}
