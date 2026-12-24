package com.trackself.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class AnimatedMetricBarTest {

    @Test
    fun clampKeepsFractionDrawable() {
        assertEquals(0.4f, clampBarFraction(0.4f), 0f)
        assertEquals(0f, clampBarFraction(-0.5f), 0f)
        assertEquals(1f, clampBarFraction(1.7f), 0f)
        assertEquals(0f, clampBarFraction(Float.NaN), 0f)
        assertEquals(1f, clampBarFraction(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, clampBarFraction(Float.NEGATIVE_INFINITY), 0f)
    }

    @Test
    fun fractionIsTheShareOfTheTotal() {
        assertEquals(0.5f, barFraction(45f, 90f), 0f)
        assertEquals(1f, barFraction(120f, 90f), 0f)
        assertEquals(0f, barFraction(-5f, 90f), 0f)
    }

    @Test
    fun invalidTotalGivesAnEmptyBar() {
        assertEquals(0f, barFraction(10f, 0f), 0f)
        assertEquals(0f, barFraction(0f, 0f, minFraction = 0.04f), 0f)
        assertEquals(0f, barFraction(10f, -3f), 0f)
        assertEquals(0f, barFraction(Float.NaN, 10f), 0f)
        assertEquals(0f, barFraction(10f, Float.NaN), 0f)
    }

    @Test
    fun smallSharesStayVisibleWithAMinimum() {
        assertEquals(0.04f, barFraction(1f, 100f, minFraction = 0.04f), 0f)
        assertEquals(0.04f, barFraction(0f, 100f, minFraction = 0.04f), 0f)
        assertEquals(0.3f, barFraction(30f, 100f, minFraction = 0.04f), 0f)
    }
}
