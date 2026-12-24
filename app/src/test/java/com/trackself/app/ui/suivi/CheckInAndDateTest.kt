package com.trackself.app.ui.suivi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun saveIsLockedWhileLoadingSavingOrCopyingAPhoto() {
        assertTrue(canSaveCheckIn(isLoaded = true, isSaving = false, pendingPhotoCopies = 0))
        assertFalse(canSaveCheckIn(isLoaded = true, isSaving = false, pendingPhotoCopies = 1))
        assertFalse(canSaveCheckIn(isLoaded = true, isSaving = true, pendingPhotoCopies = 0))
        assertFalse(canSaveCheckIn(isLoaded = true, isSaving = true, pendingPhotoCopies = 2))
        assertFalse(canSaveCheckIn(isLoaded = false, isSaving = false, pendingPhotoCopies = 0))
    }

    @Test
    fun saveUnlocksOnlyOnceEveryPhotoCopyHasSettled() {
        var pending = 2
        pending = pendingPhotoCopiesAfterSettled(pending)
        assertFalse(canSaveCheckIn(isLoaded = true, isSaving = false, pendingPhotoCopies = pending))
        pending = pendingPhotoCopiesAfterSettled(pending)
        assertTrue(canSaveCheckIn(isLoaded = true, isSaving = false, pendingPhotoCopies = pending))
        // An extra release never goes negative, so the next copy still locks the button
        pending = pendingPhotoCopiesAfterSettled(pending)
        assertEquals(0, pending)
        assertFalse(canSaveCheckIn(isLoaded = true, isSaving = false, pendingPhotoCopies = pending + 1))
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
