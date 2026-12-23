package com.trackself.app.data.repository

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EphemeralWorkoutTest {

    private val squat = ExerciseEntity(id = 1L, name = "Squat", muscleGroup = "Quadriceps")
    private val curl = ExerciseEntity(id = 2L, name = "Curl", muscleGroup = "Biceps")
    private val bike = ExerciseEntity(
        id = 3L, name = "Vélo", muscleGroup = "Cardio", isCardio = true, lastNote = "Pente 5"
    )
    private val byId = listOf(squat, curl, bike).associateBy { it.id }

    private var nextId = 1L
    private fun set(exercise: ExerciseEntity, setNumber: Int, reps: Int) = WorkoutSetLogEntity(
        id = nextId++, sessionId = 1L, exerciseId = exercise.id, exerciseName = exercise.name,
        muscleGroup = exercise.muscleGroup, setNumber = setNumber, weightKg = 50.0, reps = reps, loggedAt = 0L
    )

    @Test
    fun onlyTheReservedNameWithoutTemplateIsEphemeral() {
        assertTrue(isEphemeralSession(null, EPHEMERAL_WORKOUT_NAME))
        assertFalse(isEphemeralSession(null, "Upper"))
        assertFalse(isEphemeralSession(7L, EPHEMERAL_WORKOUT_NAME))
    }

    @Test
    fun templateKeepsBlocksOrderSetsAndReps() {
        val sets = listOf(
            set(curl, 1, 12), set(curl, 2, 10), set(squat, 1, 5), set(bike, 1, 20), set(curl, 1, 15)
        )
        val drafts = buildTemplateDraftsFromSession(sets.shuffled(), byId)
        assertEquals(listOf(2L, 1L, 3L, 2L), drafts.map { it.exerciseId })
        assertEquals(listOf(2, 1, 1, 1), drafts.map { it.targetSets })
        assertEquals(listOf("12,10", "5", "20 min", "15"), drafts.map { it.targetRepRange })
        assertEquals(listOf(150, 150, 0, 150), drafts.map { it.restSeconds })
    }

    @Test
    fun templateKeepsTheCardioNoteWhichIsWrittenBackOnSave() {
        assertEquals("Pente 5", buildTemplateDraftsFromSession(listOf(set(bike, 1, 0)), byId).single().note)
    }

    @Test
    fun exercisesDeletedSinceTheWorkoutAreSkipped() {
        val sets = listOf(set(squat, 1, 5), set(curl, 1, 10))
        assertEquals(listOf(2L), buildTemplateDraftsFromSession(sets, byId - 1L).map { it.exerciseId })
        assertTrue(buildTemplateDraftsFromSession(sets, emptyMap()).isEmpty())
    }

    @Test
    fun templateNameMustBeFilledAndUnique() {
        assertEquals(SaveAsTemplateResult.BLANK_NAME, checkNewTemplateName("  ", emptyList()))
        assertEquals(SaveAsTemplateResult.DUPLICATE_NAME, checkNewTemplateName(" upper ", listOf("Upper")))
        assertNull(checkNewTemplateName("Push", listOf("Upper")))
    }

    @Test
    fun savingTheSameSessionTwiceUnderTheSuggestedNameIsRefused() {
        val name = defaultTemplateNameFor(1_700_000_000_000L)
        assertTrue(name.startsWith("Séance du "))
        assertEquals(
            SaveAsTemplateResult.DUPLICATE_NAME,
            checkNewTemplateName(defaultTemplateNameFor(1_700_000_000_000L), listOf(name))
        )
    }
}
