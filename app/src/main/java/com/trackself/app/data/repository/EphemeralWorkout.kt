package com.trackself.app.data.repository

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.serializePerSetReps
import java.time.Instant
import java.time.ZoneId

/** Navigation / screen id of a workout started without any template. Stored as a null templateId. */
const val EPHEMERAL_TEMPLATE_ID = 0L

/** Name under which every workout without a template is saved. */
const val EPHEMERAL_WORKOUT_NAME = "Séance libre"

/**
 * Rows without a templateId are either ephemeral workouts or old imports, which are attached to a
 * template by name. The reserved name tells them apart, even if a template is also called that way.
 */
internal fun isEphemeralSession(templateId: Long?, templateName: String): Boolean =
    templateId == null && templateName == EPHEMERAL_WORKOUT_NAME

enum class SaveAsTemplateResult { SAVED, BLANK_NAME, DUPLICATE_NAME, NO_EXERCISE }

/** Null when [rawName] can be used for a new template. */
internal fun checkNewTemplateName(rawName: String, existingNames: List<String>): SaveAsTemplateResult? {
    val name = rawName.trim()
    return when {
        name.isEmpty() -> SaveAsTemplateResult.BLANK_NAME
        existingNames.any { it.trim().equals(name, ignoreCase = true) } -> SaveAsTemplateResult.DUPLICATE_NAME
        else -> null
    }
}

/** Depends only on the session, so saving it again from the history hits the duplicate name guard. */
internal fun defaultTemplateNameFor(finishedAt: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val day = Instant.ofEpochMilli(finishedAt).atZone(zone).toLocalDate()
    return "Séance du ${FormatUtils.formatShortDate(day.toEpochDay())}"
}

/**
 * Rebuilds the blocks of a finished workout, in order, with the reps performed as targets. The same
 * exercise done in two blocks stays in two blocks (setNumber restarts). Exercises deleted since then
 * are skipped, and rest times are not stored in the logs, so they take the default value.
 */
internal fun buildTemplateDraftsFromSession(
    sets: List<WorkoutSetLogEntity>,
    exercisesById: Map<Long, ExerciseEntity>
): List<TemplateExerciseDraft> {
    val blocks = mutableListOf<MutableList<WorkoutSetLogEntity>>()
    sets.filter { it.isCompleted }.sortedBy { it.id }.forEach { set ->
        val previous = blocks.lastOrNull()?.last()
        if (previous != null && previous.exerciseId == set.exerciseId && set.setNumber > previous.setNumber) {
            blocks.last().add(set)
        } else {
            blocks.add(mutableListOf(set))
        }
    }
    return blocks.mapNotNull { block ->
        val exercise = exercisesById[block.first().exerciseId] ?: return@mapNotNull null
        val isCardio = exercise.isCardio || exercise.muscleGroup == "Cardio"
        val reps = block.map { set -> set.reps.takeIf { it > 0 }?.toString().orEmpty() }
        TemplateExerciseDraft(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            muscleGroup = exercise.muscleGroup,
            isCardio = isCardio,
            targetSets = if (isCardio) 1 else block.size,
            targetRepRange = if (isCardio) {
                "${reps.first().ifEmpty { "15" }} min"
            } else {
                serializePerSetReps(reps, block.size)
            },
            restSeconds = if (isCardio) 0 else 150,
            // saveTemplate writes the note of cardio exercises back: keep the current one
            note = exercise.lastNote
        )
    }
}
