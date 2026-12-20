package com.trackself.app.ui.seance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutStructureTest {

    private fun block(linkId: Long, exerciseId: Long, name: String = "Ex$exerciseId"): ActiveExerciseBlock =
        ActiveExerciseBlock(
            templateExerciseId = linkId,
            exerciseId = exerciseId,
            exerciseName = name,
            muscleGroup = "Pectoraux",
            restSeconds = 120,
            note = "",
            sets = listOf(ActiveSetRow(setNumber = 1, targetRepsHint = "8-12"))
        )

    @Test
    fun unchangedWorkoutReportsNoStructureChange() {
        val initial = listOf(
            InitialTemplateItemSnapshot(10L, 1L),
            InitialTemplateItemSnapshot(11L, 2L),
            InitialTemplateItemSnapshot(12L, 3L)
        )
        val current = listOf(block(10L, 1L), block(11L, 2L), block(12L, 3L))
        val changes = computeTemplateStructureChanges(templateId = 5L, initial, current)
        assertFalse(changes.hasChanged)
        assertEquals(0, changes.removedCount)
        assertEquals(0, changes.replacedCount)
        assertFalse(changes.orderChanged)
    }

    @Test
    fun replacingExerciseAToBAndBackToAReportsNoChange() {
        val initial = listOf(
            InitialTemplateItemSnapshot(10L, 1L),
            InitialTemplateItemSnapshot(11L, 2L)
        )
        val afterSwapToB = listOf(block(10L, 99L), block(11L, 2L))
        assertTrue(computeTemplateStructureChanges(5L, initial, afterSwapToB).hasChanged)
        assertEquals(1, computeTemplateStructureChanges(5L, initial, afterSwapToB).replacedCount)

        val afterSwapBackToA = listOf(block(10L, 1L), block(11L, 2L))
        val changes = computeTemplateStructureChanges(5L, initial, afterSwapBackToA)
        assertFalse(changes.hasChanged)
        assertEquals(0, changes.replacedCount)
    }

    @Test
    fun replacingThenRemovingCountsAsRemovalOnly() {
        val initial = listOf(
            InitialTemplateItemSnapshot(10L, 1L),
            InitialTemplateItemSnapshot(11L, 2L)
        )
        val current = listOf(block(11L, 2L))
        val changes = computeTemplateStructureChanges(5L, initial, current)
        assertTrue(changes.hasChanged)
        assertEquals(1, changes.removedCount)
        assertEquals(0, changes.replacedCount)
        assertFalse(changes.orderChanged)
    }

    @Test
    fun removingAllExercisesReportsFullRemoval() {
        val initial = listOf(
            InitialTemplateItemSnapshot(10L, 1L),
            InitialTemplateItemSnapshot(11L, 2L)
        )
        val changes = computeTemplateStructureChanges(5L, initial, emptyList())
        assertTrue(changes.hasChanged)
        assertEquals(2, changes.removedCount)
        assertEquals(0, changes.replacedCount)
        assertFalse(changes.orderChanged)
    }

    @Test
    fun removingAndReorderingDetectsBothChanges() {
        val initial = listOf(
            InitialTemplateItemSnapshot(10L, 1L),
            InitialTemplateItemSnapshot(11L, 2L),
            InitialTemplateItemSnapshot(12L, 3L)
        )
        val current = listOf(block(12L, 3L), block(10L, 1L))
        val changes = computeTemplateStructureChanges(5L, initial, current)
        assertTrue(changes.hasChanged)
        assertEquals(1, changes.removedCount)
        assertEquals(0, changes.replacedCount)
        assertTrue(changes.orderChanged)
    }
}
