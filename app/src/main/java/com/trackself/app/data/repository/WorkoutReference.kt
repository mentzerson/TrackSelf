package com.trackself.app.data.repository

import com.trackself.app.data.db.SessionRefRow
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.workout.OverloadSet
import com.trackself.app.workout.ProgressiveOverloadEngine

/**
 * Single source of truth for "which past session is the progressive overload reference?".
 *
 * - [templateId] set: only sessions of that same template qualify. Rows without a templateId
 *   (old data / JSON imports) qualify only when they carry exactly the same [templateName].
 *   No match means no reference: never fall back to another template.
 * - [templateId] null: the workout has no template, so any session qualifies.
 * - [evaluated] set (summary / history): only sessions strictly older than it qualify, so a
 *   session is never compared with itself or with a later one.
 *
 * All-time records (Progrès tab) are intentionally NOT scoped and do not go through here.
 */
internal fun selectReferenceSession(
    candidates: List<SessionRefRow>,
    templateId: Long?,
    templateName: String,
    evaluated: SessionRefRow? = null
): SessionRefRow? = candidates
    .filter { it.matchesTemplate(templateId, templateName) }
    .filter { evaluated == null || sessionChronology.compare(it, evaluated) < 0 }
    .maxWithOrNull(sessionChronology)

private val sessionChronology = compareBy<SessionRefRow>({ it.finishedAt }, { it.sessionId })

private fun SessionRefRow.matchesTemplate(templateId: Long?, templateName: String): Boolean = when {
    templateId == null -> true
    this.templateId != null -> this.templateId == templateId
    else -> templateName.isNotBlank() && this.templateName == templateName
}

/** Keeps, for each exercise, only the sets logged in its reference session, in set order. */
internal fun pickReferenceSets(
    logs: List<WorkoutSetLogEntity>,
    referenceSessionIdByExercise: Map<Long, Long>
): Map<Long, List<WorkoutSetLogEntity>> = logs
    .filter { referenceSessionIdByExercise[it.exerciseId] == it.sessionId }
    .sortedWith(compareBy({ it.setNumber }, { it.id }))
    .groupBy { it.exerciseId }

/**
 * Exercises that beat their reference session on at least one overload factor, strongest factor
 * first. Cardio is skipped: its minutes are stored in `reps`.
 */
internal fun computeProgressedExercises(
    sets: List<WorkoutSetLogEntity>,
    referenceSetsByExercise: Map<Long, List<WorkoutSetLogEntity>>
): List<ExerciseProgressItem> = sets
    .filter { it.isCompleted && it.reps > 0 && it.muscleGroup != "Cardio" }
    .groupBy { it.exerciseId }
    .mapNotNull { (exerciseId, exerciseSets) ->
        val overload = ProgressiveOverloadEngine.evaluateExercise(
            current = exerciseSets.toOverloadSets(),
            reference = referenceSetsByExercise[exerciseId].orEmpty()
                .filter { it.isCompleted }
                .toOverloadSets()
        )
        if (!overload.isOverload) return@mapNotNull null
        ExerciseProgressItem(
            exerciseName = exerciseSets.first().exerciseName,
            bestWeightKg = exerciseSets.maxOf { it.weightKg },
            bestReps = exerciseSets.maxOf { it.reps },
            overload = overload
        )
    }
    .sortedWith(
        compareBy<ExerciseProgressItem> { it.overload.primaryFactor }
            .thenByDescending { it.overload.loadDeltaKg }
    )

private fun List<WorkoutSetLogEntity>.toOverloadSets(): List<OverloadSet> =
    map { OverloadSet(weightKg = it.weightKg, reps = it.reps) }
