package com.trackself.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class RepTargetsUtilsTest {

    @Test
    fun parsePerSetRepsHandlesCommaRangeSingleAndFallback() {
        assertEquals(listOf("8", "12"), parsePerSetReps("8,12", 2))
        assertEquals(listOf("8", "10", "12"), parsePerSetReps("8-12", 3))
        assertEquals(listOf("8"), parsePerSetReps("8-12", 1))
        assertEquals(listOf("10", "10", "10"), parsePerSetReps("10", 3))
        assertEquals(listOf("8", "12", "12"), parsePerSetReps("8,12", 3))
        assertEquals(listOf("10", "10"), parsePerSetReps("", 2))
    }

    @Test
    fun serializePerSetRepsJoinsValuesAndUsesFallbackForBlanks() {
        assertEquals("8,12", serializePerSetReps(listOf("8", "12"), 2))
        assertEquals("8,10,12", serializePerSetReps(listOf("8", "", "12"), 3))
        assertEquals("10,10", serializePerSetReps(emptyList(), 2))
    }

    @Test
    fun formatRepTargetSummaryPreservesSetOrderAndCount() {
        assertEquals("8-12", formatRepTargetSummary("8,12"))
        assertEquals("12-10", formatRepTargetSummary("12,10"))
        assertEquals("12-10-8", formatRepTargetSummary("12,10,8"))
        assertEquals("12-10-10", formatRepTargetSummary("12,10,10"))
        assertEquals("10", formatRepTargetSummary("10,10,10"))
        assertEquals("8-12", formatRepTargetSummary("8-12"))
        assertEquals("8-12", formatRepTargetSummary(""))
    }

    @Test
    fun repHintForSetReturnsPerSetValueOrLegacyRange() {
        assertEquals("8", repHintForSet("8,12", setIndex = 0, targetSets = 2))
        assertEquals("12", repHintForSet("8,12", setIndex = 1, targetSets = 2))
        assertEquals("10", repHintForSet("8,12", setIndex = 5, targetSets = 2))
        assertEquals("8-12", repHintForSet("8-12", setIndex = 0, targetSets = 3))
        assertEquals("8-12", repHintForSet("", setIndex = 0, targetSets = 3))
    }
}
