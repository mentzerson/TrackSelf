package com.trackself.app.ui.seance

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.util.parseTargetReps
import com.trackself.app.util.repHintForSet

/** Same defaults as an exercise added in the template editor. */
private const val ADDED_SETS = 3
private const val ADDED_REP_RANGE = "10,10,10"
private const val ADDED_REST_SECONDS = 150

private const val DEFAULT_CARDIO_TARGET = "15 min"

internal const val PICKER_ALL = "Tous"
internal const val PICKER_CARDIO = "Cardio"

internal val ExerciseEntity.isCardioExercise: Boolean
    get() = isCardio || muscleGroup == "Cardio"

/** Blocks added during the workout have a negative id: they match no row of the template. */
internal val ActiveExerciseBlock.isAddedMidWorkout: Boolean
    get() = templateExerciseId < 0L

internal enum class WorkoutFinishAction { CONFIRM_EMPTY, PROMPT_TEMPLATE_UPDATE, SAVE }

/** A workout without a template has nothing to update, whatever was changed. */
internal fun shouldPromptTemplateUpdate(templateId: Long?, changes: TemplateStructureChanges): Boolean =
    templateId != null && templateId > 0L && changes.hasChanged

internal fun resolveFinishAction(
    templateId: Long?,
    completedSets: Int,
    changes: TemplateStructureChanges
): WorkoutFinishAction = when {
    completedSets <= 0 -> WorkoutFinishAction.CONFIRM_EMPTY
    shouldPromptTemplateUpdate(templateId, changes) -> WorkoutFinishAction.PROMPT_TEMPLATE_UPDATE
    else -> WorkoutFinishAction.SAVE
}

/** Cardio is a single row whose minutes are kept in the reps. */
internal fun buildCardioRows(
    target: String,
    referenceSets: List<WorkoutSetLogEntity>
): List<ActiveSetRow> = listOf(
    ActiveSetRow(
        setNumber = 1,
        targetRepsHint = target.ifBlank { DEFAULT_CARDIO_TARGET },
        previousRepsHint = referenceSets.firstOrNull()?.reps?.takeIf { it > 0 }?.toString().orEmpty(),
        weightText = "0"
    )
)

internal fun buildAddedBlock(
    blockId: Long,
    exercise: ExerciseEntity,
    referenceSets: List<WorkoutSetLogEntity>,
    note: String
): ActiveExerciseBlock {
    val isCardio = exercise.isCardioExercise
    val target = if (isCardio) {
        ExerciseSeedData.parseCardioConfig(exercise.subMuscle).durationMinutes
            ?.let { "$it min" }
            ?: DEFAULT_CARDIO_TARGET
    } else {
        ADDED_REP_RANGE
    }
    return ActiveExerciseBlock(
        templateExerciseId = blockId,
        exerciseId = exercise.id,
        exerciseName = exercise.name,
        muscleGroup = exercise.muscleGroup,
        isCardio = isCardio,
        targetRepRange = target,
        targetCardioLabel = target,
        restSeconds = if (isCardio) 0 else ADDED_REST_SECONDS,
        note = note,
        sets = if (isCardio) {
            buildCardioRows(target, referenceSets)
        } else {
            buildStrengthRows(
                targetRepsHints = List(ADDED_SETS) { repHintForSet(target, it, ADDED_SETS) },
                referenceSets = referenceSets
            )
        }
    )
}

/** Same block, place and targets with another exercise. The sets restart from scratch. */
internal fun ActiveExerciseBlock.replacedBy(
    exercise: ExerciseEntity,
    referenceSets: List<WorkoutSetLogEntity>,
    note: String,
    isReplaced: Boolean
): ActiveExerciseBlock = copy(
    exerciseId = exercise.id,
    exerciseName = exercise.name,
    muscleGroup = exercise.muscleGroup,
    isCardio = exercise.isCardioExercise,
    note = note,
    sets = if (exercise.isCardioExercise) {
        buildCardioRows(targetCardioLabel, referenceSets)
    } else {
        buildStrengthRows(
            targetRepsHints = List(sets.size.coerceAtLeast(1)) { index ->
                sets.getOrNull(index)?.targetRepsHint ?: "8-12"
            },
            referenceSets = referenceSets
        )
    },
    isReplaced = isReplaced
)

internal fun countCompletedSets(block: ActiveExerciseBlock): Int = block.sets.count { it.isCompleted }

/** Replacing an exercise restarts its sets: never lose validated ones without asking. */
internal fun requiresSwapConfirmation(block: ActiveExerciseBlock): Boolean = countCompletedSets(block) > 0

internal fun swapConfirmationMessage(block: ActiveExerciseBlock): String {
    val count = countCompletedSets(block)
    return when {
        block.isCardio -> "Ton cardio déjà validé sera effacé."
        count > 1 -> "$count séries déjà validées seront effacées."
        else -> "$count série déjà validée sera effacée."
    }
}

/** Minutes of each cardio still to do: what was typed, else the longest of the last one and the target. */
internal fun pendingCardioMinutes(blocks: List<ActiveExerciseBlock>): List<Int> = blocks
    .filter { it.isCardio }
    .flatMap { block -> block.sets.filter { !it.isCompleted } }
    .map { row ->
        row.repsText.toIntOrNull()
            ?: maxOf(row.previousRepsHint.toIntOrNull() ?: 0, parseTargetReps(row.targetRepsHint))
    }

/** Position in the list of the card holding this set, null when either is gone. */
internal fun findSetItemIndex(blocks: List<ActiveExerciseBlock>, blockId: Long, setNumber: Int): Int? =
    blocks.indexOfFirst { block ->
        block.templateExerciseId == blockId && block.sets.any { it.setNumber == setNumber }
    }.takeIf { it >= 0 }

/**
 * Scroll offset, inside its card, that brings the edited set to the upper third of the list. Null
 * when the set is already entirely visible in the upper two thirds: moving it would only distract.
 *
 * @param rowTop position of the set in the visible area, [rowOffsetInItem] its position in the card.
 */
internal fun resolveSetScrollOffset(
    rowTop: Int,
    rowHeight: Int,
    rowOffsetInItem: Int,
    viewportHeight: Int
): Int? {
    if (viewportHeight <= 0) return null
    if (rowTop >= 0 && rowTop + rowHeight <= viewportHeight * 2 / 3) return null
    return rowOffsetInItem - viewportHeight / 3
}

/** Keyboards add a space after a suggestion: it must not hide the results. */
internal fun matchesExerciseSearch(name: String, search: String): Boolean =
    name.contains(search.trim(), ignoreCase = true)

/**
 * @param cardioOnly null to mix strength and cardio (adding), otherwise the only type allowed
 *   (replacing). [category] is then ignored for cardio, which has no muscle group.
 */
internal fun filterPickerExercises(
    exercises: List<ExerciseEntity>,
    search: String,
    category: String,
    cardioOnly: Boolean?
): List<ExerciseEntity> {
    return exercises
        .filter { ex ->
            val isCardio = ex.isCardioExercise
            val matchesCategory = when {
                cardioOnly == true || category == PICKER_ALL -> true
                category == PICKER_CARDIO -> isCardio
                else -> !isCardio && ex.muscleGroup == category
            }
            (cardioOnly == null || cardioOnly == isCardio) &&
                matchesCategory &&
                matchesExerciseSearch(ex.name, search)
        }
        .distinctBy { it.name.trim().lowercase() to it.muscleGroup.trim().lowercase() }
}

internal sealed interface NewExerciseCheck {
    data object BlankName : NewExerciseCheck

    /** Already in the library: used as is instead of creating a duplicate. */
    data class Existing(val exercise: ExerciseEntity) : NewExerciseCheck
    data class Valid(val name: String, val muscleGroup: String) : NewExerciseCheck
}

/**
 * Same rule as the library (unique name within a muscle group), but also case insensitive on
 * accented letters, which SQLite's LOWER ignores.
 */
internal fun checkNewExercise(
    rawName: String,
    isCardio: Boolean,
    muscleGroup: String,
    exercises: List<ExerciseEntity>
): NewExerciseCheck {
    val name = rawName.trim()
    if (name.isEmpty()) return NewExerciseCheck.BlankName
    val group = if (isCardio) "Cardio" else muscleGroup
    val existing = exercises.firstOrNull { ex ->
        ex.name.trim().equals(name, ignoreCase = true) &&
            if (isCardio) ex.isCardioExercise else !ex.isCardioExercise && ex.muscleGroup == group
    }
    return existing?.let(NewExerciseCheck::Existing) ?: NewExerciseCheck.Valid(name, group)
}
