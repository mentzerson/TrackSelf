package com.trackself.app.ui.seance

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutDraftMappingTest {

    private val squat = ExerciseEntity(id = 1L, name = "Squat", muscleGroup = "Quadriceps")
    private val curl = ExerciseEntity(id = 2L, name = "Curl", muscleGroup = "Biceps")
    private val bike = ExerciseEntity(id = 3L, name = "Vélo", muscleGroup = "Cardio", isCardio = true)
    private val library = listOf(squat, curl, bike).associateBy { it.id }

    private fun log(exercise: ExerciseEntity, setNumber: Int, weight: Double, reps: Int) = WorkoutSetLogEntity(
        id = setNumber.toLong(), sessionId = 1L, exerciseId = exercise.id, exerciseName = exercise.name,
        muscleGroup = exercise.muscleGroup, setNumber = setNumber, weightKg = weight, reps = reps, loggedAt = 0L
    )

    private val references = mapOf(
        squat.id to listOf(log(squat, 1, 80.0, 10), log(squat, 3, 70.0, 12)),
        bike.id to listOf(log(bike, 1, 0.0, 30))
    )
    private val initial = listOf(InitialTemplateItemSnapshot(10L, squat.id), InitialTemplateItemSnapshot(11L, curl.id))

    private fun ActiveExerciseBlock.typing(index: Int, weight: String, reps: String, done: Boolean) = copy(
        sets = sets.mapIndexed { i, row ->
            if (i == index) row.copy(weightText = weight, repsText = reps, isCompleted = done) else row
        }
    )

    private val blocks = listOf(
        buildAddedBlock(10L, squat, references.getValue(squat.id), "Barre haute").typing(0, "82.5", "9", true),
        buildAddedBlock(11L, curl, emptyList(), "").typing(1, "12", "", false),
        buildAddedBlock(-2L, bike, references.getValue(bike.id), "Pente 3")
    )

    private fun draftOf(blocks: List<ActiveExerciseBlock>) = buildActiveWorkoutDraft(5L, "Full", 1_000L, 2_000L, initial, blocks)

    @Test
    fun restoredBlocksAreIdenticalReferenceIncluded() {
        val draft = draftOf(blocks)
        assertEquals(blocks, draft.restoreBlocks(library, references))
        assertEquals(initial, draft.restoreInitialSnapshot(library))
        assertEquals(listOf(80.0, null, 70.0), draft.restoreBlocks(library, references)[0].sets.map { it.baselineWeightKg })
    }

    @Test
    fun structureChangeIsKeptThroughTheDraft() {
        val draft = draftOf(blocks)
        assertTrue(draft.hasTemplateStructureChanged)
        assertTrue(
            computeTemplateStructureChanges(
                5L, draft.restoreInitialSnapshot(library), draft.restoreBlocks(library, references)
            ).hasChanged
        )
        assertFalse(draftOf(blocks.take(2)).hasTemplateStructureChanged)
    }

    @Test
    fun displayedHintsWinOverTheReferenceReadAgain() {
        val extra = ActiveSetRow(setNumber = 4, targetRepsHint = "10", previousWeightHint = "82.5", previousRepsHint = "9")
        val block = blocks[0].copy(sets = blocks[0].sets + extra)
        val restored = draftOf(listOf(block)).restoreBlocks(
            library, mapOf(squat.id to listOf(log(squat, 4, 60.0, 15)))
        ).single().sets.last()
        assertEquals("82.5", restored.previousWeightHint)
        assertEquals("9", restored.previousRepsHint)
        assertEquals(60.0, restored.baselineWeightKg)
    }

    @Test
    fun exerciseDeletedFromTheLibraryIsSkippedAndIsNotAStructureChange() {
        val draft = draftOf(blocks.take(2))
        val remaining = library - squat.id
        val restored = draft.restoreBlocks(remaining, references)
        assertEquals(listOf(11L), restored.map { it.templateExerciseId })
        assertFalse(computeTemplateStructureChanges(5L, draft.restoreInitialSnapshot(remaining), restored).hasChanged)
        assertTrue(draft.restoreBlocks(emptyMap(), emptyMap()).isEmpty())
    }

    @Test
    fun workoutWithoutTemplateHasNoTemplateId() {
        val draft = buildActiveWorkoutDraft(0L, "Séance libre", 1L, 1L, emptyList(), blocks)
        assertNull(draft.templateId)
        assertFalse(draft.hasTemplateStructureChanged)
    }

    // --- Swap confirmation (BUG-09) ---

    @Test
    fun swapIsConfirmedOnlyWhenSetsWouldBeLost() {
        assertEquals(0, countCompletedSets(blocks[1]))
        assertFalse(requiresSwapConfirmation(blocks[1]))
        assertFalse(requiresSwapConfirmation(blocks[1].copy(sets = emptyList())))
        assertTrue(requiresSwapConfirmation(blocks[0]))
        assertEquals("1 série déjà validée sera effacée.", swapConfirmationMessage(blocks[0]))
        val twoDone = blocks[0].typing(1, "80", "8", true)
        assertEquals(2, countCompletedSets(twoDone))
        assertEquals("2 séries déjà validées seront effacées.", swapConfirmationMessage(twoDone))
    }

    // --- Pending cardio (BUG-06) ---

    @Test
    fun pendingCardioUsesTheTypedDurationElseTheLongestKnown() {
        val cardio = blocks[2]
        assertEquals(listOf(30), pendingCardioMinutes(blocks))
        assertEquals(listOf(50), pendingCardioMinutes(listOf(cardio.typing(0, "0", "50", false))))
        assertEquals(emptyList<Int>(), pendingCardioMinutes(listOf(cardio.typing(0, "0", "50", true))))
        assertEquals(emptyList<Int>(), pendingCardioMinutes(blocks.take(2)))
        val noDuration = cardio.copy(sets = listOf(ActiveSetRow(setNumber = 1, targetRepsHint = "libre")))
        assertEquals(listOf(0), pendingCardioMinutes(listOf(noDuration)))
    }

    // --- Scroll above the keypad (BUG-25) ---

    @Test
    fun setIsMappedToTheCardThatHoldsIt() {
        assertEquals(0, findSetItemIndex(blocks, 10L, 3))
        assertEquals(2, findSetItemIndex(blocks, -2L, 1))
        assertNull(findSetItemIndex(blocks, 10L, 4))
        assertNull(findSetItemIndex(blocks, 99L, 1))
        assertNull(findSetItemIndex(blocks, 10L, 0))
        assertNull(findSetItemIndex(emptyList(), 10L, 1))
    }

    @Test
    fun setIsScrolledOnlyWhenHiddenOrTooLow() {
        assertNull(resolveSetScrollOffset(rowTop = 200, rowHeight = 100, rowOffsetInItem = 150, viewportHeight = 900))
        assertEquals(500, resolveSetScrollOffset(rowTop = 850, rowHeight = 100, rowOffsetInItem = 800, viewportHeight = 900))
        assertEquals(-200, resolveSetScrollOffset(rowTop = -20, rowHeight = 100, rowOffsetInItem = 100, viewportHeight = 900))
        assertNull(resolveSetScrollOffset(rowTop = 850, rowHeight = 100, rowOffsetInItem = 800, viewportHeight = 0))
    }
}
