package com.trackself.app.util

import kotlin.math.roundToInt

fun parsePerSetReps(targetRepRange: String, targetSets: Int): List<String> {
    val count = targetSets.coerceAtLeast(1)
    val trimmed = targetRepRange.trim()
    if (trimmed.contains(',')) {
        val parts = trimmed.split(',').map { it.trim() }
        val fallback = parts.lastOrNull { it.isNotBlank() } ?: "10"
        return List(count) { idx -> parts.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: fallback }
    }
    if (trimmed.contains('-')) {
        val parts = trimmed.split('-')
        if (parts.size == 2) {
            val minVal = parts[0].trim().toIntOrNull()?.takeIf { it > 0 }
            val maxVal = parts[1].trim().toIntOrNull()?.takeIf { it > 0 }
            if (minVal != null && maxVal != null) {
                if (count == 1) return listOf(minVal.toString())
                return List(count) { idx ->
                    val v = minVal + ((maxVal - minVal) * idx.toDouble() / (count - 1)).roundToInt()
                    v.toString()
                }
            }
        }
    }
    if (trimmed.toIntOrNull()?.let { it > 0 } == true) {
        return List(count) { trimmed }
    }
    return List(count) { "10" }
}

fun serializePerSetReps(perSetReps: List<String>, targetSets: Int): String {
    val count = targetSets.coerceAtLeast(1)
    return (0 until count).joinToString(",") { idx ->
        perSetReps.getOrNull(idx)?.trim()?.takeIf { it.isNotBlank() } ?: "10"
    }
}

fun formatRepTargetSummary(targetRepRange: String): String {
    val trimmed = targetRepRange.trim()
    if (trimmed.contains(',')) {
        val nums = trimmed.split(',').mapNotNull { it.trim().toIntOrNull()?.takeIf { n -> n > 0 } }
        if (nums.isEmpty()) return trimmed.ifBlank { "10" }
        return if (nums.distinct().size == 1) "${nums.first()}" else nums.joinToString("-")
    }
    return trimmed.ifBlank { "8-12" }
}

private val FIRST_NUMBER_REGEX = Regex("""\d+""")

/**
 * Reps (or cardio minutes) assumed for a set validated without typing anything: the lower bound of
 * a range ("8-12", "10 à 12"), the number itself ("12 reps"), or 0 without any number ("AMRAP").
 */
fun parseTargetReps(target: String): Int =
    FIRST_NUMBER_REGEX.find(target)?.value?.toIntOrNull() ?: 0

fun repHintForSet(targetRepRange: String, setIndex: Int, targetSets: Int): String {
    val trimmed = targetRepRange.trim()
    if (trimmed.contains(',')) {
        return parsePerSetReps(trimmed, targetSets).getOrElse(setIndex) { "10" }
    }
    return trimmed.ifBlank { "8-12" }
}
