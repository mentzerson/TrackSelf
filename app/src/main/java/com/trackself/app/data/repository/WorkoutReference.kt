package com.trackself.app.data.repository

import com.trackself.app.data.db.SessionRefRow
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.workout.OverloadSet
import com.trackself.app.workout.ProgressiveOverloadEngine

/** How far back a set that was not performed lately is searched for, in sessions per exercise. */
internal const val REFERENCE_SESSION_WINDOW = 20

/**
 * Single source of truth for "which past sessions make up the progressive overload reference?".
 * Returns them newest first, limited to [REFERENCE_SESSION_WINDOW].
 *
 * - [templateId] set: only sessions of that same template qualify. Rows without a templateId
 *   (old data / JSON imports) qualify only when they carry exactly the same [templateName], and
 *   ephemeral workouts never do.
 *   No match means no reference: never fall back to another template.
 * - [templateId] null: the workout has no template, so the latest session of any kind qualifies,
 *   followed only by the sessions sharing its template (sets of two templates are never mixed).
 * - [evaluated] set (summary / history): only sessions strictly older than it qualify, so a
 *   session is never compared with itself or with a later one.
 *
 * All-time records (Progrès tab) are intentionally NOT scoped and do not go through here.
 */
internal fun selectReferenceSessions(
    candidates: List<SessionRefRow>,
    templateId: Long?,
    templateName: String,
    evaluated: SessionRefRow? = null
): List<SessionRefRow> {
    val eligible = candidates
        .filter { it.matchesTemplate(templateId, templateName) }
        .filter { evaluated == null || sessionChronology.compare(it, evaluated) < 0 }
        .sortedWith(sessionChronology.reversed())
    val latest = eligible.firstOrNull() ?: return emptyList()
    return eligible
        .filter { templateId != null || it.sharesTemplateWith(latest) }
        .take(REFERENCE_SESSION_WINDOW)
}

/** The latest of [selectReferenceSessions]. */
internal fun selectReferenceSession(
    candidates: List<SessionRefRow>,
    templateId: Long?,
    templateName: String,
    evaluated: SessionRefRow? = null
): SessionRefRow? =
    selectReferenceSessions(candidates, templateId, templateName, evaluated).firstOrNull()

private val sessionChronology = compareBy<SessionRefRow>({ it.finishedAt }, { it.sessionId })

private fun SessionRefRow.matchesTemplate(templateId: Long?, templateName: String): Boolean = when {
    templateId == null -> true
    this.templateId != null -> this.templateId == templateId
    isEphemeralSession(this.templateId, this.templateName) -> false
    else -> templateName.isNotBlank() && this.templateName == templateName
}

private fun SessionRefRow.sharesTemplateWith(other: SessionRefRow): Boolean =
    if (other.templateId != null) {
        templateId == other.templateId
    } else {
        templateId == null && templateName == other.templateName
    }

/**
 * Rebuilds the reference of each exercise set by set, in set order: every setNumber comes from the
 * most recent session in which that very set was performed, so a skipped set neither erases an older
 * performance nor shifts the following ones.
 *
 * Sets sharing a setNumber within a session are all kept (same exercise twice in a template).
 *
 * @param referenceSessionIds sessions of each exercise, newest first.
 * @param performedSetNumbers when judging a finished workout, the sets it performed. Sessions older
 *   than the latest one then only fill those sets: a 4th set dropped weeks ago must not weigh
 *   against a 3-set workout.
 */
internal fun pickReferenceSets(
    logs: List<WorkoutSetLogEntity>,
    referenceSessionIds: Map<Long, List<Long>>,
    performedSetNumbers: Map<Long, Set<Int>>? = null
): Map<Long, List<WorkoutSetLogEntity>> {
    val performedLogs = logs
        .filter { it.isPerformed }
        .sortedBy { it.id }
        .groupBy { it.exerciseId to it.sessionId }
    return referenceSessionIds.mapValues { (exerciseId, sessionIds) ->
        val merged = sortedMapOf<Int, List<WorkoutSetLogEntity>>()
        sessionIds.forEach { sessionId ->
            val isLatest = merged.isEmpty()
            performedLogs[exerciseId to sessionId].orEmpty()
                .groupBy { it.setNumber }
                .filterKeys { setNumber ->
                    isLatest || performedSetNumbers == null ||
                        setNumber in performedSetNumbers[exerciseId].orEmpty()
                }
                .forEach { (setNumber, sets) -> merged.putIfAbsent(setNumber, sets) }
        }
        merged.values.flatten()
    }.filterValues { it.isNotEmpty() }
}

internal fun performedSetNumbers(sets: List<WorkoutSetLogEntity>): Map<Long, Set<Int>> = sets
    .filter { it.isPerformed }
    .groupBy({ it.exerciseId }, { it.setNumber })
    .mapValues { (_, setNumbers) -> setNumbers.toSet() }

private val WorkoutSetLogEntity.isPerformed: Boolean get() = isCompleted && reps > 0

/**
 * Exercises that beat their reference sets on at least one overload factor, strongest factor
 * first. Cardio is skipped: its minutes are stored in `reps`.
 */
internal fun computeProgressedExercises(
    sets: List<WorkoutSetLogEntity>,
    referenceSetsByExercise: Map<Long, List<WorkoutSetLogEntity>>
): List<ExerciseProgressItem> = sets
    .filter { it.isPerformed && it.muscleGroup != "Cardio" }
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
