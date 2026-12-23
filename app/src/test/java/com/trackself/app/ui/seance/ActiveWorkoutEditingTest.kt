package com.trackself.app.ui.seance

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.repository.EPHEMERAL_TEMPLATE_ID
import com.trackself.app.data.repository.EPHEMERAL_WORKOUT_NAME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutEditingTest {

    @Test
    fun exerciseSearchIgnoresSurroundingSpaces() {
        assertTrue(matchesExerciseSearch("Développé couché", "développé "))
        assertTrue(matchesExerciseSearch("Développé couché", "  couché  "))
        assertTrue(matchesExerciseSearch("Développé couché", "   "))
        assertFalse(matchesExerciseSearch("Développé couché", "squat"))
    }

    private val squat = ExerciseEntity(id = 1L, name = "Squat", muscleGroup = "Quadriceps", isBase = true)
    private val curl = ExerciseEntity(id = 2L, name = "Curl incliné", muscleGroup = "Biceps", lastNote = "Banc 45°")
    private val bike = ExerciseEntity(
        id = 3L, name = "Vélo", muscleGroup = "Cardio", subMuscle = "Zone 2 · 30 min", isCardio = true
    )
    private val walk = ExerciseEntity(id = 4L, name = "Marche", muscleGroup = "Cardio", isCardio = true)
    private val library = listOf(squat, curl, bike, walk)

    private val initial = listOf(InitialTemplateItemSnapshot(10L, squat.id))
    private val templateBlock = buildAddedBlock(10L, squat, emptyList(), "")

    private fun log(exercise: ExerciseEntity, setNumber: Int, weight: Double, reps: Int) = WorkoutSetLogEntity(
        id = setNumber.toLong(), sessionId = 1L, exerciseId = exercise.id, exerciseName = exercise.name,
        muscleGroup = exercise.muscleGroup, setNumber = setNumber, weightKg = weight, reps = reps, loggedAt = 0L
    )

    // --- Adding ---

    @Test
    fun addedStrengthBlockUsesEditorDefaultsAndReferenceBySetNumber() {
        val block = buildAddedBlock(-1L, curl, listOf(log(curl, 1, 12.5, 10), log(curl, 3, 10.0, 8)), "Banc 45°")
        assertFalse(block.isCardio)
        assertTrue(block.isAddedMidWorkout)
        assertEquals("10,10,10", block.targetRepRange)
        assertEquals(150, block.restSeconds)
        assertEquals("Banc 45°", block.note)
        assertEquals(listOf(1, 2, 3), block.sets.map { it.setNumber })
        assertEquals(listOf("10", "10", "10"), block.sets.map { it.targetRepsHint })
        assertEquals(listOf(12.5, null, 10.0), block.sets.map { it.baselineWeightKg })
        assertTrue(block.sets.none { it.isCompleted })
    }

    @Test
    fun addedCardioBlockHasOneRowAndTheDurationOfTheExercise() {
        val block = buildAddedBlock(-1L, bike, listOf(log(bike, 1, 0.0, 25)), "")
        assertTrue(block.isCardio)
        assertEquals("30 min", block.targetCardioLabel)
        assertEquals(0, block.restSeconds)
        assertEquals("25", block.sets.single().previousRepsHint)
        assertEquals("15 min", buildAddedBlock(-1L, walk, emptyList(), "").targetCardioLabel)
    }

    @Test
    fun addingStrengthOrCardioChangesATemplateWorkout() {
        listOf(curl, bike).forEach { exercise ->
            val blocks = listOf(templateBlock, buildAddedBlock(-1L, exercise, emptyList(), ""))
            val changes = computeTemplateStructureChanges(5L, initial, blocks)
            assertEquals(1, changes.addedCount)
            assertEquals(0, changes.removedCount)
            assertEquals(0, changes.replacedCount)
            assertFalse(changes.orderChanged)
            assertTrue(changes.hasChanged)
            assertEquals(WorkoutFinishAction.PROMPT_TEMPLATE_UPDATE, resolveFinishAction(5L, 1, changes))
        }
    }

    @Test
    fun addingToATemplateWithoutExerciseIsAChange() {
        val changes = computeTemplateStructureChanges(
            5L, emptyList(), listOf(buildAddedBlock(-1L, curl, emptyList(), ""))
        )
        assertTrue(changes.hasChanged)
        assertFalse(computeTemplateStructureChanges(5L, emptyList(), emptyList()).hasChanged)
    }

    @Test
    fun addingThenRemovingIsNotAChange() {
        assertFalse(computeTemplateStructureChanges(5L, initial, listOf(templateBlock)).hasChanged)
    }

    @Test
    fun addedBlockIdsAreUniqueAndNeverLookLikeTemplateLinks() {
        val vm = ActiveWorkoutViewModel()
        val ids = List(3) { vm.nextAddedBlockId() }
        assertEquals(3, ids.distinct().size)
        assertTrue(ids.all { it < 0L })
    }

    // --- Ephemeral workouts ---

    @Test
    fun ephemeralWorkoutStartsEmptyAndReady() {
        val vm = ActiveWorkoutViewModel()
        vm.initializeIfNeeded(EPHEMERAL_TEMPLATE_ID, null, null)
        assertEquals(EPHEMERAL_WORKOUT_NAME, vm.templateName)
        assertTrue(vm.blocks.isEmpty())
        assertTrue(vm.hasLoadedFromRepo)
    }

    @Test
    fun ephemeralWorkoutNeverPromptsForATemplateUpdate() {
        val added = buildAddedBlock(-1L, curl, emptyList(), "")
        val other = buildAddedBlock(-2L, bike, emptyList(), "")
        listOf(
            listOf(added),
            listOf(added, other),
            listOf(other, added),
            listOf(added.replacedBy(squat, emptyList(), "", isReplaced = false)),
            emptyList()
        ).forEach { blocks ->
            val changes = computeTemplateStructureChanges(EPHEMERAL_TEMPLATE_ID, emptyList(), blocks)
            assertFalse(changes.hasChanged)
            assertEquals(WorkoutFinishAction.SAVE, resolveFinishAction(EPHEMERAL_TEMPLATE_ID, 1, changes))
        }
        val changed = TemplateStructureChanges(1, 1, orderChanged = true, addedCount = 1)
        assertFalse(shouldPromptTemplateUpdate(null, changed))
        assertFalse(shouldPromptTemplateUpdate(EPHEMERAL_TEMPLATE_ID, changed))
        assertTrue(shouldPromptTemplateUpdate(5L, changed))
    }

    @Test
    fun finishingWithoutACompletedSetIsNeverSaved() {
        val none = computeTemplateStructureChanges(EPHEMERAL_TEMPLATE_ID, emptyList(), emptyList())
        assertEquals(WorkoutFinishAction.CONFIRM_EMPTY, resolveFinishAction(EPHEMERAL_TEMPLATE_ID, 0, none))
        val removed = computeTemplateStructureChanges(5L, initial, emptyList())
        assertEquals(WorkoutFinishAction.CONFIRM_EMPTY, resolveFinishAction(5L, 0, removed))
    }

    // --- Replacing ---

    @Test
    fun replacingKeepsThePlaceAndTargetsButRestartsTheSets() {
        val before = templateBlock.copy(
            restSeconds = 90,
            sets = templateBlock.sets.take(2).map { it.copy(weightText = "100", repsText = "5", isCompleted = true) }
        )
        val after = before.replacedBy(curl, listOf(log(curl, 1, 12.0, 9)), curl.lastNote, isReplaced = true)
        assertEquals(before.templateExerciseId, after.templateExerciseId)
        assertEquals(curl.id, after.exerciseId)
        assertEquals("Biceps", after.muscleGroup)
        assertEquals(90, after.restSeconds)
        assertEquals("Banc 45°", after.note)
        assertEquals(2, after.sets.size)
        assertEquals("12", after.sets.first().previousWeightHint)
        assertTrue(after.sets.none { it.isCompleted || it.weightText.isNotEmpty() })
        assertTrue(after.isReplaced)
    }

    // --- Picker and inline creation ---

    @Test
    fun pickerMixesTypesWhenAddingAndLocksThemWhenReplacing() {
        fun pick(search: String = "", category: String = PICKER_ALL, cardioOnly: Boolean? = null) =
            filterPickerExercises(library, search, category, cardioOnly)
        assertEquals(library, pick())
        assertEquals(listOf(bike, walk), pick(category = PICKER_CARDIO))
        assertEquals(listOf(curl), pick(category = "Biceps"))
        assertEquals(listOf(squat, curl), pick(cardioOnly = false))
        assertEquals(listOf(bike, walk), pick(cardioOnly = true))
        assertEquals(listOf(curl), pick(search = "  CURL "))
        assertTrue(pick(search = "curl", category = "Dos").isEmpty())
    }

    @Test
    fun newExerciseNameIsRequiredAndTrimmed() {
        assertEquals(NewExerciseCheck.BlankName, checkNewExercise("   ", false, "Dos", library))
        assertEquals(
            NewExerciseCheck.Valid("Rowing barre", "Dos"),
            checkNewExercise("  Rowing barre ", false, "Dos", library)
        )
        assertEquals(
            NewExerciseCheck.Valid("Rameur", "Cardio"),
            checkNewExercise("Rameur", true, "Dos", library)
        )
    }

    @Test
    fun duplicateNameReusesTheExistingExercise() {
        assertEquals(NewExerciseCheck.Existing(squat), checkNewExercise(" squat ", false, "Quadriceps", library))
        assertEquals(NewExerciseCheck.Existing(curl), checkNewExercise("CURL INCLINÉ", false, "Biceps", library))
        assertEquals(NewExerciseCheck.Existing(bike), checkNewExercise("vélo", true, "Cardio", library))
        // Same name in another muscle group, or as another type: a different exercise, as in the library
        assertEquals(NewExerciseCheck.Valid("Squat", "Dos"), checkNewExercise("Squat", false, "Dos", library))
        assertEquals(NewExerciseCheck.Valid("Squat", "Cardio"), checkNewExercise("Squat", true, "Quadriceps", library))
    }

    @Test
    fun createdExerciseIsUsedRightAwayForAddingAndReplacing() {
        val check = checkNewExercise(" Hack squat ", false, "Quadriceps", library) as NewExerciseCheck.Valid
        val created = ExerciseEntity(id = 99L, name = check.name, muscleGroup = check.muscleGroup)
        assertFalse(created.isBase)

        val added = buildAddedBlock(-1L, created, emptyList(), "")
        assertEquals("Hack squat", added.exerciseName)
        assertEquals(1, computeTemplateStructureChanges(5L, initial, listOf(templateBlock, added)).addedCount)

        val replaced = templateBlock.replacedBy(created, emptyList(), "", isReplaced = true)
        assertNotEquals(templateBlock.exerciseId, replaced.exerciseId)
        assertEquals(1, computeTemplateStructureChanges(5L, initial, listOf(replaced)).replacedCount)
    }
}
