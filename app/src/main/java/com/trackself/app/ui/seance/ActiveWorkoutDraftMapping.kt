package com.trackself.app.ui.seance

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.workout.ActiveWorkoutDraft
import com.trackself.app.workout.DraftBlock
import com.trackself.app.workout.DraftSet
import com.trackself.app.workout.DraftTemplateItem

internal fun buildActiveWorkoutDraft(
    templateId: Long,
    workoutTitle: String,
    startedAtMillis: Long,
    lastActivityAtMillis: Long,
    initialSnapshot: List<InitialTemplateItemSnapshot>,
    blocks: List<ActiveExerciseBlock>
): ActiveWorkoutDraft = ActiveWorkoutDraft(
    templateId = templateId.takeIf { it > 0L },
    workoutTitle = workoutTitle,
    startedAtMillis = startedAtMillis,
    lastActivityAtMillis = lastActivityAtMillis,
    hasTemplateStructureChanged = computeTemplateStructureChanges(templateId, initialSnapshot, blocks).hasChanged,
    initialItems = initialSnapshot.map { DraftTemplateItem(it.templateExerciseId, it.exerciseId) },
    blocks = blocks.map { block ->
        DraftBlock(
            blockId = block.templateExerciseId,
            exerciseId = block.exerciseId,
            isCardio = block.isCardio,
            targetReps = if (block.isCardio) block.targetCardioLabel else block.targetRepRange,
            restSeconds = block.restSeconds,
            note = block.note,
            isReplaced = block.isReplaced,
            sets = block.sets.map { row ->
                DraftSet(
                    setNumber = row.setNumber,
                    targetReps = row.targetRepsHint,
                    previousWeight = row.previousWeightHint,
                    previousReps = row.previousRepsHint,
                    weightInput = row.weightText,
                    repsInput = row.repsText,
                    isCompleted = row.isCompleted
                )
            }
        )
    }
)

/**
 * Blocks of the draft, without the exercises deleted from the library since then. The reference is
 * read again by set number, and only fills the hints that were not displayed yet.
 */
internal fun ActiveWorkoutDraft.restoreBlocks(
    exercisesById: Map<Long, ExerciseEntity>,
    referenceSets: Map<Long, List<WorkoutSetLogEntity>>
): List<ActiveExerciseBlock> = blocks.mapNotNull { block ->
    val exercise = exercisesById[block.exerciseId] ?: return@mapNotNull null
    val references = referenceSets[block.exerciseId].orEmpty()
    ActiveExerciseBlock(
        templateExerciseId = block.blockId,
        exerciseId = exercise.id,
        exerciseName = exercise.name,
        muscleGroup = exercise.muscleGroup,
        isCardio = block.isCardio,
        targetRepRange = block.targetReps,
        targetCardioLabel = block.targetReps,
        restSeconds = block.restSeconds,
        note = block.note,
        isReplaced = block.isReplaced,
        sets = block.sets.map { set ->
            val reference = if (block.isCardio) {
                buildCardioRows(set.targetReps, references).first()
            } else {
                buildStrengthRows(
                    targetRepsHints = listOf(set.targetReps),
                    referenceSets = references.filter { it.setNumber == set.setNumber }.map { it.copy(setNumber = 1) }
                ).first()
            }
            reference.copy(
                setNumber = set.setNumber,
                previousWeightHint = set.previousWeight.ifBlank { reference.previousWeightHint },
                previousRepsHint = set.previousReps.ifBlank { reference.previousRepsHint },
                weightText = set.weightInput,
                repsText = set.repsInput,
                isCompleted = set.isCompleted
            )
        }
    )
}

/** An exercise deleted from the library is not a change made by the user during the workout. */
internal fun ActiveWorkoutDraft.restoreInitialSnapshot(
    exercisesById: Map<Long, ExerciseEntity>
): List<InitialTemplateItemSnapshot> {
    val lostBlockIds = blocks.filter { it.exerciseId !in exercisesById }.map { it.blockId }.toSet()
    return initialItems
        .filter { it.blockId !in lostBlockIds }
        .map { InitialTemplateItemSnapshot(it.blockId, it.exerciseId) }
}
