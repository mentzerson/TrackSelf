package com.trackself.app.util

import com.trackself.app.data.db.WorkoutSetLogEntity

/** Cardio is logged as a set without load whose minutes are stored in `reps`. */
internal val WorkoutSetLogEntity.isCardioSet: Boolean
    get() = muscleGroup == "Cardio"

internal fun formatSetPerformance(set: WorkoutSetLogEntity): String =
    if (set.isCardioSet) "${set.reps} min" else "${FormatUtils.formatWeight(set.weightKg)} kg × ${set.reps}"

/** What replaces the tonnage of a session where nothing was lifted. */
internal data class NoLoadSummary(
    val title: String,
    val amount: Int,
    val unit: String,
    val label: String,
    val isCardio: Boolean
)

internal fun summarizeSessionWithoutLoad(sets: List<WorkoutSetLogEntity>): NoLoadSummary {
    val (cardio, strength) = sets.filter { it.isCompleted }.partition { it.isCardioSet }
    val minutes = cardio.sumOf { it.reps }
    if (minutes > 0) {
        return NoLoadSummary("J'AI BOUGÉ", minutes, "min", "Temps de cardio cumulé", isCardio = true)
    }
    val reps = strength.sumOf { it.reps }
    return NoLoadSummary(
        title = "J'AI ENCHAÎNÉ",
        amount = reps,
        unit = if (reps > 1) "reps" else "rep",
        label = "Répétitions sans charge",
        isCardio = false
    )
}

/** Tonnage of a session, or its cardio minutes / reps when nothing was lifted. */
internal fun formatSessionLoad(totalVolumeKg: Double, sets: List<WorkoutSetLogEntity>): String {
    if (totalVolumeKg > 0.0) return FormatUtils.tonnageComparison(totalVolumeKg).formattedTonnage
    val summary = summarizeSessionWithoutLoad(sets)
    return "${summary.amount} ${summary.unit}" + if (summary.isCardio) " de cardio" else ""
}
