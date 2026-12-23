package com.trackself.app.workout

import com.trackself.app.util.FormatUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** One validated set, as seen by the engine. A bodyweight set has [weightKg] == 0. */
data class OverloadSet(val weightKg: Double, val reps: Int)

/** Declared in display priority order. */
enum class OverloadFactor { LOAD, ESTIMATED_1RM, REPS, VOLUME, SETS }

/**
 * @property factors every factor that improved, most relevant first.
 * @property loadDeltaKg gain on the top weight, or on the average weight when [isAverageLoad].
 * @property bestSetRepsDelta gain on the best set performed at (or above) the reference top weight.
 */
data class ProgressiveOverloadResult(
    val factors: List<OverloadFactor> = emptyList(),
    val loadDeltaKg: Double = 0.0,
    val isAverageLoad: Boolean = false,
    val oneRepMaxDeltaKg: Double = 0.0,
    val repsDelta: Int = 0,
    val bestSetRepsDelta: Int = 0,
    val volumeDeltaKg: Double = 0.0,
    val setsDelta: Int = 0
) {
    val isOverload: Boolean get() = factors.isNotEmpty()
    val primaryFactor: OverloadFactor? get() = factors.firstOrNull()

    /** Compact French label of the primary factor, empty without overload. */
    val label: String get() = primaryFactor?.let(::labelFor).orEmpty()

    fun labelFor(factor: OverloadFactor): String = when (factor) {
        OverloadFactor.LOAD ->
            if (isAverageLoad) "Moy. +${formatKg(loadDeltaKg, 1)} kg" else "+${formatKg(loadDeltaKg, 2)} kg"
        OverloadFactor.ESTIMATED_1RM -> "1RM +${formatKg(oneRepMaxDeltaKg, 1)} kg"
        OverloadFactor.REPS ->
            if (repsDelta > 0) "+${formatReps(repsDelta)}" else "Max +${formatReps(bestSetRepsDelta)}"
        OverloadFactor.VOLUME -> "Vol. +${FormatUtils.formatInt(volumeDeltaKg.roundToInt())} kg"
        OverloadFactor.SETS -> "+$setsDelta série${if (setsDelta > 1) "s" else ""}"
    }

    private fun formatReps(count: Int): String = "$count rep${if (count > 1) "s" else ""}"

    /** Keeps micro-plates readable (+1,25 kg) without any useless trailing zero. */
    private fun formatKg(value: Double, maxDecimals: Int): String =
        BigDecimal.valueOf(value)
            .setScale(maxDecimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .let { String.format(Locale.FRANCE, "%.${it.scale().coerceAtLeast(0)}f", it) }
}

/**
 * Single source of truth for "did this performance beat its reference?".
 *
 * The reference session is chosen upstream (see `WorkoutReference.kt`). Cardio must not be sent
 * here: its minutes are stored in `reps` and would be read as bodyweight repetitions.
 */
object ProgressiveOverloadEngine {
    private const val EPS = 0.05
    private const val MIN_AVERAGE_LOAD_GAIN_KG = 0.25
    private const val MIN_ONE_REP_MAX_GAIN_KG = 0.25
    private const val MIN_VOLUME_GAIN_KG = 1.0

    private val setLevelFactors =
        setOf(OverloadFactor.LOAD, OverloadFactor.ESTIMATED_1RM, OverloadFactor.REPS)

    /** Compares all the sets of an exercise. Sets without reps are ignored on both sides. */
    fun evaluateExercise(
        current: List<OverloadSet>,
        reference: List<OverloadSet>
    ): ProgressiveOverloadResult {
        val curr = Metrics.of(current) ?: return ProgressiveOverloadResult()
        val prev = Metrics.of(reference) ?: return ProgressiveOverloadResult()

        val isWeighted = prev.maxWeight > EPS && curr.maxWeight > EPS
        val isBodyweight = prev.maxWeight <= EPS && curr.maxWeight <= EPS
        val topLoadKept = curr.maxWeight >= prev.maxWeight - EPS
        val bestSetRepsDelta = curr.maxRepsAtOrAbove(prev.maxWeight) - prev.maxRepsAtOrAbove(prev.maxWeight)
        val moreReps = curr.totalReps > prev.totalReps

        val topLoadUp = curr.maxWeight > prev.maxWeight + EPS && (
            curr.bestOneRepMax >= prev.bestOneRepMax * 0.90 ||
                curr.totalVolume >= prev.totalVolume * 0.70 ||
                prev.maxRepsAtOrAbove(prev.maxWeight) <= 5
            )
        val averageLoadUp = topLoadKept &&
            curr.averageWeight > prev.averageWeight + MIN_AVERAGE_LOAD_GAIN_KG &&
            curr.totalVolume >= prev.totalVolume - EPS
        val oneRepMaxUp = isWeighted &&
            curr.bestOneRepMax > prev.bestOneRepMax + MIN_ONE_REP_MAX_GAIN_KG
        val repsUp = (moreReps || bestSetRepsDelta > 0) &&
            (isBodyweight || (topLoadKept && curr.averageWeight >= prev.averageWeight - EPS))
        val volumeUp = isWeighted &&
            curr.totalVolume > prev.totalVolume + MIN_VOLUME_GAIN_KG &&
            curr.maxWeight >= prev.maxWeight * 0.90 &&
            curr.averageWeight >= prev.averageWeight * 0.90
        val setsUp = curr.setCount > prev.setCount && topLoadKept && moreReps &&
            (!isWeighted || curr.totalVolume > prev.totalVolume)

        // At an unchanged top load, a higher 1RM only restates the extra reps: name the reps first.
        val repsExplainOneRepMax = moreReps && abs(curr.maxWeight - prev.maxWeight) <= EPS
        val factors = buildList {
            if (topLoadUp || averageLoadUp) add(OverloadFactor.LOAD)
            if (repsUp && repsExplainOneRepMax) add(OverloadFactor.REPS)
            if (oneRepMaxUp) add(OverloadFactor.ESTIMATED_1RM)
            if (repsUp && !repsExplainOneRepMax) add(OverloadFactor.REPS)
            if (volumeUp) add(OverloadFactor.VOLUME)
            if (setsUp) add(OverloadFactor.SETS)
        }

        return ProgressiveOverloadResult(
            factors = factors,
            loadDeltaKg = if (topLoadUp) {
                curr.maxWeight - prev.maxWeight
            } else {
                curr.averageWeight - prev.averageWeight
            },
            isAverageLoad = averageLoadUp && !topLoadUp,
            oneRepMaxDeltaKg = curr.bestOneRepMax - prev.bestOneRepMax,
            repsDelta = curr.totalReps - prev.totalReps,
            bestSetRepsDelta = bestSetRepsDelta,
            volumeDeltaKg = curr.totalVolume - prev.totalVolume,
            setsDelta = curr.setCount - prev.setCount
        )
    }

    /**
     * Compares one set with the reference set of the same index, under the same rules as
     * [evaluateExercise]. Volume alone never makes a single set an overload.
     */
    fun evaluateSet(current: OverloadSet, reference: OverloadSet): ProgressiveOverloadResult {
        val result = evaluateExercise(listOf(current), listOf(reference))
        return result.copy(factors = result.factors.filter { it in setLevelFactors })
    }

    private class Metrics private constructor(private val sets: List<OverloadSet>) {
        val setCount = sets.size
        val totalReps = sets.sumOf { it.reps }
        val totalVolume = sets.sumOf { it.weightKg * it.reps }
        val maxWeight = sets.maxOf { it.weightKg }
        val averageWeight = totalVolume / totalReps
        val bestOneRepMax = sets.maxOf { FormatUtils.estimateOneRepMax(it.weightKg, it.reps) }

        fun maxRepsAtOrAbove(weightKg: Double): Int =
            sets.filter { it.weightKg >= weightKg - EPS }.maxOfOrNull { it.reps } ?: 0

        companion object {
            fun of(sets: List<OverloadSet>): Metrics? = sets
                .filter { it.reps > 0 && it.weightKg.isFinite() }
                .takeIf { it.isNotEmpty() }
                ?.let(::Metrics)
        }
    }
}
