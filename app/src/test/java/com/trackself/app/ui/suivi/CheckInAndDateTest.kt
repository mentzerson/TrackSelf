package com.trackself.app.ui.suivi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CheckInAndDateTest {

    @Test
    fun blankWeightIsSavedAsNoWeight() {
        assertNull(parseCheckInWeight(""))
        assertNull(parseCheckInWeight("   "))
        assertEquals(72.5, parseCheckInWeight("72.5")!!, 0.0)
        assertEquals(72.5, parseCheckInWeight(" 72,5 ")!!, 0.0)
    }

    @Test
    fun selectedDayFollowsMidnightOnlyWhenItWasToday() {
        val yesterday = LocalDate.of(2026, 12, 22)
        val today = yesterday.plusDays(1)
        assertEquals(today, selectedDateAfterDayChange(yesterday, yesterday, today))
        val picked = yesterday.minusDays(3)
        assertEquals(picked, selectedDateAfterDayChange(picked, yesterday, today))
        assertEquals(today, selectedDateAfterDayChange(today, today, today))
    }
}
