package com.trackself.app.ui.seance

import com.trackself.app.data.repository.TemplateExerciseDraft
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateEditorStateTest {

    private val bench = TemplateExerciseDraft(
        exerciseId = 1L, exerciseName = "Développé couché", muscleGroup = "Pectoraux", targetSets = 3,
        targetRepRange = "8-12", perSetReps = listOf("8", "10", "12"), restSeconds = 150, localKey = 1L
    )
    private val row = bench.copy(exerciseId = 2L, exerciseName = "Rowing", localKey = 2L)
    private val bike = TemplateExerciseDraft(
        exerciseId = 3L, exerciseName = "Vélo", muscleGroup = "Cardio", isCardio = true, targetSets = 1,
        targetRepRange = "30 min", restSeconds = 0, note = "Pente 3", localKey = 3L
    )
    private val initial = templateEditorSnapshot("Upper A", listOf(bench, row), listOf(bike))

    private fun isDirty(
        name: String = "Upper A",
        strength: List<TemplateExerciseDraft> = listOf(bench, row),
        cardio: List<TemplateExerciseDraft> = listOf(bike)
    ) = hasUnsavedChanges(initial, templateEditorSnapshot(name, strength, cardio))

    @Test
    fun untouchedTemplateHasNothingToSave() {
        assertFalse(isDirty())
        assertFalse(hasUnsavedChanges(null, initial))
        val blank = templateEditorSnapshot("", emptyList(), emptyList())
        assertFalse(hasUnsavedChanges(blank, blank))
    }

    @Test
    fun everyKindOfEditIsDetected() {
        assertTrue("rename", isDirty(name = "Upper B"))
        assertTrue("reorder", isDirty(strength = listOf(row, bench)))
        assertTrue(
            "set count",
            isDirty(strength = listOf(bench.copy(targetSets = 4, perSetReps = listOf("8", "10", "12", "12")), row))
        )
        assertTrue("target", isDirty(strength = listOf(bench.copy(perSetReps = listOf("8", "10", "15")), row)))
        assertTrue("rest", isDirty(strength = listOf(bench.copy(restSeconds = 90), row)))
        assertTrue("remove", isDirty(strength = listOf(bench)))
        assertTrue("add", isDirty(cardio = listOf(bike, bike.copy(exerciseId = 4L, localKey = 4L))))
        assertTrue("replace", isDirty(strength = listOf(bench, row.copy(exerciseId = 9L))))
        assertTrue("cardio duration", isDirty(cardio = listOf(bike.copy(targetRepRange = "45 min"))))
        assertTrue("cardio note", isDirty(cardio = listOf(bike.copy(note = "Pente 5"))))
    }

    @Test
    fun editUndoneByHandIsNotAChange() {
        assertFalse(isDirty(name = "Upper A "))
        // Once edited, the range is rewritten set by set
        assertFalse(isDirty(strength = listOf(bench.copy(targetRepRange = "8,10,12"), row)))
        // Removed then added again: same content under a new local key
        assertFalse(isDirty(strength = listOf(bench, row.copy(localKey = 12L))))
    }
}
