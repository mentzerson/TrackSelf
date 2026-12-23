package com.trackself.app.data.repository

import com.trackself.app.data.db.SessionRefRow
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.workout.OverloadFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutReferenceTest {

    private class Workout(val ref: SessionRefRow, val logs: List<WorkoutSetLogEntity>)

    private var nextLogId = 1L

    private fun workout(
        id: Long,
        day: Long,
        templateId: Long?,
        name: String,
        vararg sets: Pair<Double, Int>,
        exerciseId: Long = LATERAL_RAISE,
        setNumbers: List<Int> = sets.indices.map { it + 1 }
    ): Workout {
        val finishedAt = day * DAY_MS
        return Workout(
            ref = SessionRefRow(
                sessionId = id,
                templateId = templateId,
                templateName = name,
                finishedAt = finishedAt,
                totalVolumeKg = sets.sumOf { it.first * it.second }
            ),
            logs = sets.mapIndexed { index, (weight, reps) ->
                WorkoutSetLogEntity(
                    id = nextLogId++,
                    sessionId = id,
                    exerciseId = exerciseId,
                    exerciseName = "Exercice $exerciseId",
                    muscleGroup = "Épaules",
                    setNumber = setNumbers[index],
                    weightKg = weight,
                    reps = reps,
                    loggedAt = finishedAt
                )
            }
        )
    }

    private fun referenceSets(
        history: List<Workout>,
        templateId: Long?,
        name: String,
        evaluated: Workout? = null,
        exerciseId: Long = LATERAL_RAISE
    ): List<WorkoutSetLogEntity> {
        val candidates = history
            .filter { w -> w.logs.any { it.exerciseId == exerciseId && it.reps > 0 } }
            .map { it.ref }
        val sessionIds = selectReferenceSessions(candidates, templateId, name, evaluated?.ref)
            .map { it.sessionId }
        return pickReferenceSets(
            logs = history.flatMap { it.logs },
            referenceSessionIds = mapOf(exerciseId to sessionIds),
            performedSetNumbers = evaluated?.let { performedSetNumbers(it.logs) }
        )[exerciseId].orEmpty()
    }

    private fun progressed(history: List<Workout>, evaluated: Workout) = computeProgressedExercises(
        evaluated.logs,
        mapOf(LATERAL_RAISE to referenceSets(history + evaluated, UPPER, "Upper", evaluated))
    )

    private fun List<WorkoutSetLogEntity>.byNumber() = associate { it.setNumber to (it.weightKg to it.reps) }

    private fun List<WorkoutSetLogEntity>.asPairs() = map { it.weightKg to it.reps }

    private val upperDay1 = workout(1L, 1L, UPPER, "Upper", 12.0 to 12, 12.0 to 11, 12.0 to 10)
    private val lowerDay2 = workout(2L, 2L, LOWER, "Lower", 10.0 to 15)
    private val upperDay3 = workout(3L, 3L, UPPER, "Upper", 12.0 to 13, 12.0 to 12, 12.0 to 11)

    @Test
    fun upperKeepsItsThreeSetsAfterALowerWithOneSet() {
        val sets = referenceSets(listOf(upperDay1, lowerDay2), UPPER, "Upper")
        assertEquals(listOf(12.0 to 12, 12.0 to 11, 12.0 to 10), sets.asPairs())
        assertEquals(listOf(1, 2, 3), sets.map { it.setNumber })
    }

    @Test
    fun lowerKeepsItsSingleSetAfterAnUpperWithThreeSets() {
        val sets = referenceSets(listOf(upperDay1, lowerDay2, upperDay3), LOWER, "Lower")
        assertEquals(listOf(10.0 to 15), sets.asPairs())
    }

    @Test
    fun firstTimeInTemplateHasNoReference() {
        assertTrue(referenceSets(listOf(upperDay1, upperDay3), LOWER, "Lower").isEmpty())
    }

    @Test
    fun latestSessionOfTemplateContainingTheExerciseIsUsedWhenItWasSkipped() {
        val upperWithoutLateralRaise = workout(4L, 4L, UPPER, "Upper", 80.0 to 8, exerciseId = 99L)
        val sets = referenceSets(listOf(upperDay1, upperDay3, upperWithoutLateralRaise), UPPER, "Upper")
        assertEquals(upperDay3.logs, sets)
    }

    @Test
    fun sessionWithoutTemplateDoesNotPolluteTemplate() {
        val free = workout(4L, 2L, null, "Séance libre", 20.0 to 5)
        assertEquals(upperDay1.logs, referenceSets(listOf(upperDay1, free), UPPER, "Upper"))
    }

    @Test
    fun ephemeralSessionNeverMatchesATemplateCalledTheSameWay() {
        val free = workout(4L, 2L, null, EPHEMERAL_WORKOUT_NAME, 20.0 to 5)
        assertTrue(referenceSets(listOf(free), UPPER, EPHEMERAL_WORKOUT_NAME).isEmpty())
        assertEquals(free.logs, referenceSets(listOf(free), null, EPHEMERAL_WORKOUT_NAME))
    }

    @Test
    fun sessionWithoutTemplateFallsBackToLatestGlobalSession() {
        assertEquals(lowerDay2.logs, referenceSets(listOf(upperDay1, lowerDay2), null, "Séance libre"))
        assertEquals(lowerDay2.logs, referenceSets(listOf(upperDay1, lowerDay2), null, ""))
    }

    @Test
    fun legacySessionWithoutTemplateIdMatchesOnExactNameOnly() {
        val legacyUpper = workout(5L, 1L, null, "Upper", 11.0 to 12, 11.0 to 12)
        assertEquals(legacyUpper.logs, referenceSets(listOf(legacyUpper, lowerDay2), UPPER, "Upper"))
        assertTrue(referenceSets(listOf(legacyUpper), LOWER, "Lower").isEmpty())
        assertTrue(referenceSets(listOf(legacyUpper), UPPER, "upper").isEmpty())
    }

    @Test
    fun blankLegacyNameNeverMatchesATemplate() {
        val unnamed = workout(5L, 1L, null, "", 11.0 to 12)
        assertTrue(referenceSets(listOf(unnamed), UPPER, "").isEmpty())
    }

    @Test
    fun sameNameWithAnotherTemplateIdNeverMatches() {
        assertTrue(referenceSets(listOf(upperDay1), 77L, "Upper").isEmpty())
    }

    @Test
    fun evaluatedSessionIsComparedWithStrictlyOlderSessionOfSameTemplate() {
        val history = listOf(upperDay1, lowerDay2, upperDay3)
        assertEquals(upperDay1.logs, referenceSets(history, UPPER, "Upper", evaluated = upperDay3))
        assertTrue(referenceSets(history, UPPER, "Upper", evaluated = upperDay1).isEmpty())
        assertTrue(referenceSets(history, LOWER, "Lower", evaluated = lowerDay2).isEmpty())
    }

    @Test
    fun identicalTimestampsAreOrderedBySessionId() {
        val first = workout(10L, 5L, UPPER, "Upper", 12.0 to 10).ref
        val second = workout(11L, 5L, UPPER, "Upper", 12.0 to 11).ref
        val candidates = listOf(first, second)
        assertEquals(second, selectReferenceSession(candidates, UPPER, "Upper"))
        assertEquals(first, selectReferenceSession(candidates.reversed(), UPPER, "Upper", second))
        assertNull(selectReferenceSession(candidates, UPPER, "Upper", first))
    }

    @Test
    fun progressIsMeasuredAgainstTheReferenceAndNotTheAllTimeRecord() {
        val heavyLower = workout(6L, 2L, LOWER, "Lower", 20.0 to 5)
        val upperDay4 = workout(7L, 4L, UPPER, "Upper", 14.0 to 10, 12.0 to 10)
        val history = listOf(upperDay1, heavyLower, upperDay4)
        val reference = referenceSets(history, UPPER, "Upper", evaluated = upperDay4)

        val progressed = computeProgressedExercises(upperDay4.logs, mapOf(LATERAL_RAISE to reference))

        val item = progressed.single()
        assertEquals("Exercice $LATERAL_RAISE", item.exerciseName)
        assertEquals(14.0, item.bestWeightKg, 0.0)
        assertEquals(OverloadFactor.LOAD, item.overload.primaryFactor)
        assertEquals("+2 kg", item.overload.label)
    }

    @Test
    fun noProgressWithoutReferenceOrWithIdenticalSets() {
        assertTrue(computeProgressedExercises(lowerDay2.logs, emptyMap()).isEmpty())
        assertTrue(
            computeProgressedExercises(upperDay1.logs, mapOf(LATERAL_RAISE to upperDay1.logs)).isEmpty()
        )
    }

    @Test
    fun moreRepsAtTheSameWeightCountsAsProgress() {
        val item = computeProgressedExercises(
            upperDay3.logs,
            mapOf(LATERAL_RAISE to upperDay1.logs)
        ).single()
        assertEquals(OverloadFactor.REPS, item.overload.primaryFactor)
        assertEquals("+3 reps", item.overload.label)
        assertEquals(12.0, item.bestWeightKg, 0.0)
        assertEquals(13, item.bestReps)
    }

    @Test
    fun cardioMinutesAreNeverReadAsRepetitions() {
        val before = workout(8L, 1L, UPPER, "Upper", 0.0 to 15).logs.map { it.copy(muscleGroup = "Cardio") }
        val after = workout(9L, 2L, UPPER, "Upper", 0.0 to 30).logs.map { it.copy(muscleGroup = "Cardio") }
        assertTrue(computeProgressedExercises(after, mapOf(LATERAL_RAISE to before)).isEmpty())
    }

    @Test
    fun heavierExercisesAreListedBeforeOtherFactors() {
        val before = workout(8L, 1L, UPPER, "Upper", 60.0 to 10, exerciseId = 1L).logs +
            workout(8L, 1L, UPPER, "Upper", 60.0 to 10, exerciseId = 2L).logs +
            workout(8L, 1L, UPPER, "Upper", 60.0 to 10, exerciseId = 3L).logs
        val after = workout(9L, 2L, UPPER, "Upper", 60.0 to 11, exerciseId = 1L).logs +
            workout(9L, 2L, UPPER, "Upper", 62.5 to 10, exerciseId = 2L).logs +
            workout(9L, 2L, UPPER, "Upper", 65.0 to 10, exerciseId = 3L).logs
        val progressed = computeProgressedExercises(after, before.groupBy { it.exerciseId })
        assertEquals(listOf("Exercice 3", "Exercice 2", "Exercice 1"), progressed.map { it.exerciseName })
    }

    // --- Set by set persistence (setNumber is 1-based) ---

    @Test
    fun partialSessionKeepsTheOlderPerformanceOfTheSetsNotDone() {
        val partial = workout(4L, 4L, UPPER, "Upper", 14.0 to 12)
        val sets = referenceSets(listOf(upperDay1, partial), UPPER, "Upper")
        assertEquals(mapOf(1 to (14.0 to 12), 2 to (12.0 to 11), 3 to (12.0 to 10)), sets.byNumber())
        assertEquals(listOf(1, 2, 3), sets.map { it.setNumber })
    }

    @Test
    fun eachSetComesFromTheLastSessionInWhichItWasDone() {
        val onlyThird = workout(4L, 4L, UPPER, "Upper", 13.0 to 9, setNumbers = listOf(3))
        val onlyFirst = workout(5L, 5L, UPPER, "Upper", 15.0 to 8)
        val sets = referenceSets(listOf(onlyFirst, upperDay1, onlyThird), UPPER, "Upper")
        assertEquals(mapOf(1 to (15.0 to 8), 2 to (12.0 to 11), 3 to (13.0 to 9)), sets.byNumber())
    }

    @Test
    fun skippedFirstSetDoesNotShiftTheNextOne() {
        val onlySecond = workout(4L, 4L, UPPER, "Upper", 12.0 to 11, setNumbers = listOf(2))
        assertEquals(
            mapOf(2 to (12.0 to 11)),
            referenceSets(listOf(onlySecond), UPPER, "Upper").byNumber()
        )
    }

    @Test
    fun setsWithoutRepsNeverReplaceAPerformance() {
        val noReps = workout(4L, 4L, UPPER, "Upper", 12.0 to 0, 14.0 to 10)
        assertEquals(
            mapOf(1 to (12.0 to 12), 2 to (14.0 to 10), 3 to (12.0 to 10)),
            referenceSets(listOf(upperDay1, noReps), UPPER, "Upper").byNumber()
        )
    }

    @Test
    fun mergingSetsNeverCrossesTheTemplateBoundary() {
        val partialUpper = workout(4L, 4L, UPPER, "Upper", 14.0 to 10)
        val free = workout(5L, 5L, null, "Séance libre", 30.0 to 5, 30.0 to 5, 30.0 to 5, 30.0 to 5)
        val history = listOf(upperDay1, lowerDay2, partialUpper, free)
        assertEquals(
            mapOf(1 to (14.0 to 10), 2 to (12.0 to 11), 3 to (12.0 to 10)),
            referenceSets(history, UPPER, "Upper").byNumber()
        )
        assertEquals(mapOf(1 to (10.0 to 15)), referenceSets(history, LOWER, "Lower").byNumber())
    }

    @Test
    fun workoutWithoutTemplateMergesOnlySessionsSharingTheLatestOnesTemplate() {
        val free1 = workout(4L, 4L, null, "Séance libre", 20.0 to 8, 20.0 to 7)
        val free2 = workout(5L, 5L, null, "Séance libre", 22.0 to 8)
        assertEquals(
            mapOf(1 to (22.0 to 8), 2 to (20.0 to 7)),
            referenceSets(listOf(upperDay1, free1, free2), null, "").byNumber()
        )
    }

    @Test
    fun searchStopsAtTheSessionWindow() {
        val partials = (1..REFERENCE_SESSION_WINDOW).map { i ->
            workout(100L + i, 10L + i, UPPER, "Upper", 12.0 to 12)
        }
        assertEquals(
            setOf(1),
            referenceSets(listOf(upperDay1) + partials, UPPER, "Upper").byNumber().keys
        )
        assertEquals(
            setOf(1, 2, 3),
            referenceSets(listOf(upperDay1) + partials.drop(1), UPPER, "Upper").byNumber().keys
        )
    }

    @Test
    fun sameExerciseTwiceInATemplateKeepsBothBlocks() {
        val twice = workout(
            4L, 4L, UPPER, "Upper", 12.0 to 12, 12.0 to 11, 8.0 to 15, 8.0 to 14,
            setNumbers = listOf(1, 2, 1, 2)
        )
        assertEquals(4, referenceSets(listOf(twice), UPPER, "Upper").size)
        val same = workout(
            5L, 5L, UPPER, "Upper", 12.0 to 12, 12.0 to 11, 8.0 to 15, 8.0 to 14,
            setNumbers = listOf(1, 2, 1, 2)
        )
        assertTrue(progressed(listOf(twice), same).isEmpty())
    }

    @Test
    fun repeatingTheSamePerformanceAfterAPartialSessionIsNotProgress() {
        val partial = workout(4L, 4L, UPPER, "Upper", 12.0 to 13)
        val same = workout(5L, 5L, UPPER, "Upper", 12.0 to 13, 12.0 to 11, 12.0 to 10)
        assertTrue(progressed(listOf(upperDay1, partial), same).isEmpty())

        val better = workout(6L, 6L, UPPER, "Upper", 12.0 to 13, 12.0 to 12, 12.0 to 10)
        assertEquals("+1 rep", progressed(listOf(upperDay1, partial), better).single().overload.label)
    }

    @Test
    fun aSetDroppedLongAgoDoesNotHideProgress() {
        val fourSets = workout(4L, 4L, UPPER, "Upper", 12.0 to 10, 12.0 to 10, 12.0 to 10, 12.0 to 10)
        val threeSets = workout(5L, 5L, UPPER, "Upper", 12.0 to 10, 12.0 to 10, 12.0 to 9)
        val better = workout(6L, 6L, UPPER, "Upper", 12.0 to 10, 12.0 to 10, 12.0 to 10)
        assertEquals("+1 rep", progressed(listOf(fourSets, threeSets), better).single().overload.label)
    }

    private companion object {
        const val UPPER = 1L
        const val LOWER = 2L
        const val LATERAL_RAISE = 42L
        const val DAY_MS = 86_400_000L
    }
}
