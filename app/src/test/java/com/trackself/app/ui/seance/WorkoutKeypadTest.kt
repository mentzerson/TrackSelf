package com.trackself.app.ui.seance

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutKeypadTest {

    @Test
    fun applyKeypadInputHandlesDigitsAndDecimalConstraints() {
        assertEquals("2", applyKeypadInput("", "2", allowDecimal = true))
        assertEquals("27.5", applyKeypadInput("27.", "5", allowDecimal = true))
        assertEquals("27.5", applyKeypadInput("27.5", ".", allowDecimal = true))
        assertEquals("0.", applyKeypadInput("", ".", allowDecimal = true))
        assertEquals("5", applyKeypadInput("0", "5", allowDecimal = false))
        assertEquals("8", applyKeypadInput("8", ".", allowDecimal = false))
        assertEquals("27.55", applyKeypadInput("27.55", "9", allowDecimal = true))
    }

    @Test
    fun applyKeypadBackspaceRemovesLastCharacter() {
        assertEquals("27.", applyKeypadBackspace("27.5"))
        assertEquals("", applyKeypadBackspace("8"))
        assertEquals("", applyKeypadBackspace(""))
    }

    @Test
    fun applyKeypadStepAdjustsWeightAndRepsWithFallbackAndZeroClamp() {
        assertEquals("30", applyKeypadStep("27.5", "", delta = 2.5, allowDecimal = true))
        assertEquals("25", applyKeypadStep("", "27.5", delta = -2.5, allowDecimal = true))
        assertEquals("0", applyKeypadStep("1", "", delta = -2.5, allowDecimal = true))
        assertEquals("9", applyKeypadStep("", "8", delta = 1.0, allowDecimal = false))
        assertEquals("0", applyKeypadStep("0", "", delta = -1.0, allowDecimal = false))
    }
}
