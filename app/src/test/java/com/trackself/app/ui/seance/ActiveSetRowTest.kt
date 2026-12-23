package com.trackself.app.ui.seance

import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.workout.OverloadSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActiveSetRowTest {

    private fun log(setNumber: Int, weightKg: Double, reps: Int) = WorkoutSetLogEntity(
        sessionId = 1L,
        exerciseId = 1L,
        exerciseName = "Crunch",
        muscleGroup = "Abdominaux",
        setNumber = setNumber,
        weightKg = weightKg,
        reps = reps,
        loggedAt = 0L
    )

    @Test
    fun rowsReadTheReferenceByNumberAndNotByPosition() {
        val rows = buildStrengthRows(
            targetRepsHints = List(3) { "8-12" },
            referenceSets = listOf(log(2, 40.0, 11), log(3, 42.5, 9))
        )
        assertEquals(listOf(1, 2, 3), rows.map { it.setNumber })
        assertEquals(listOf("", "11", "9"), rows.map { it.previousRepsHint })
        assertEquals(listOf(null, 40.0, 42.5), rows.map { it.baselineWeightKg })
        assertEquals("", rows[0].previousWeightHint)
        assertNull(rows[0].baselineReps)
    }

    @Test
    fun validatedRowWithoutAnyInputIsSavedWithTheLowerBoundOfItsTarget() {
        val row = ActiveSetRow(setNumber = 1, targetRepsHint = "8-12", isCompleted = true)
        assertEquals(OverloadSet(0.0, 8), row.toOverloadSet())
        assertEquals(OverloadSet(0.0, 0), row.copy(targetRepsHint = "AMRAP").toOverloadSet())
    }

    @Test
    fun typedRepsThenPreviousRepsTakePrecedenceOverTheTarget() {
        val row = ActiveSetRow(
            setNumber = 1,
            targetRepsHint = "8-12",
            previousWeightHint = "42.5",
            previousRepsHint = "11",
            isCompleted = true
        )
        assertEquals(OverloadSet(42.5, 11), row.toOverloadSet())
        assertEquals(OverloadSet(45.0, 9), row.copy(weightText = "45", repsText = "9").toOverloadSet())
    }
}
