package com.trackself.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun nonFiniteWeightsDoNotCrash() {
        assertEquals("--", FormatUtils.formatWeight(Double.NaN))
        assertEquals("--", FormatUtils.formatWeight(Double.POSITIVE_INFINITY))
        assertEquals("--", FormatUtils.formatWeight(Double.NEGATIVE_INFINITY))
        assertEquals("", FormatUtils.formatWeightInput(Double.NaN))
        assertEquals("", FormatUtils.formatWeightInput(Double.POSITIVE_INFINITY))
        assertEquals("--", FormatUtils.formatDelta(Double.NaN))
        assertEquals("--", FormatUtils.formatDelta(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun tonnageComparisonHandlesNonFiniteAndNegative() {
        assertEquals("0 kg", FormatUtils.tonnageComparison(Double.NaN).formattedTonnage)
        assertEquals("0 kg", FormatUtils.tonnageComparison(Double.POSITIVE_INFINITY).formattedTonnage)
        assertEquals("0 kg", FormatUtils.tonnageComparison(-150.0).formattedTonnage)
    }

    @Test
    fun negativeDurationsClampToZero() {
        assertEquals("0s", FormatUtils.formatDurationShort(-5L))
        assertEquals("0:00", FormatUtils.formatTimer(-42L))
        assertEquals("0 sec", FormatUtils.formatRestDuration(-10))
    }
}
