package com.trackself.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class NumericKeypadTest {

    @Test
    fun applyNumericKeypadInputRespectsCustomMaxLengthAndDecimals() {
        assertEquals("12", applyNumericKeypadInput("12", "3", allowDecimal = false, maxLength = 2))
        assertEquals("10000", applyNumericKeypadInput("1000", "0", allowDecimal = false, maxLength = 6))
        assertEquals("75.4", applyNumericKeypadInput("75.", "4", allowDecimal = true, maxLength = 6))
        assertEquals("75.45", applyNumericKeypadInput("75.45", "6", allowDecimal = true, maxLength = 6, maxDecimals = 2))
    }

    @Test
    fun applyNumericKeypadStepRespectsMinMaxAndCustomDeltas() {
        assertEquals("75.6", applyNumericKeypadStep("75.5", delta = 0.1, allowDecimal = true, minValue = 20.0, maxValue = 300.0))
        assertEquals("20", applyNumericKeypadStep("20", delta = -0.1, allowDecimal = true, minValue = 20.0, maxValue = 300.0))
        assertEquals("300", applyNumericKeypadStep("300", delta = 0.5, allowDecimal = true, minValue = 20.0, maxValue = 300.0))
        assertEquals("8500", applyNumericKeypadStep("8000", delta = 500.0, allowDecimal = false, minValue = 0.0))
        assertEquals("59", applyNumericKeypadStep("55", delta = 5.0, allowDecimal = false, minValue = 0.0, maxValue = 59.0))
        assertEquals("75.1", applyNumericKeypadStep("", fallbackHint = "75", delta = 0.1, allowDecimal = true, minValue = 20.0, maxValue = 300.0))
    }

    @Test
    fun applyRepRangeKeypadInputAllowsSingleDashAndDigits() {
        assertEquals("8", applyRepRangeKeypadInput("", "8"))
        assertEquals("8-", applyRepRangeKeypadInput("8", "-"))
        assertEquals("8-", applyRepRangeKeypadInput("8-", "-"))
        assertEquals("", applyRepRangeKeypadInput("", "-"))
        assertEquals("8-12", applyRepRangeKeypadInput("8-1", "2"))
        assertEquals("12-150", applyRepRangeKeypadInput("12-15", "0"))
    }

    @Test
    fun applyRepRangeKeypadStepAdjustsRangesAndSingleValues() {
        assertEquals("9-13", applyRepRangeKeypadStep("8-12", 1))
        assertEquals("7-11", applyRepRangeKeypadStep("8-12", -1))
        assertEquals("1-4", applyRepRangeKeypadStep("1-5", -1))
        assertEquals("11", applyRepRangeKeypadStep("10", 1))
        assertEquals("8", applyRepRangeKeypadStep("", 1))
        assertEquals("AMRAP", applyRepRangeKeypadStep("AMRAP", 1))
    }
}
