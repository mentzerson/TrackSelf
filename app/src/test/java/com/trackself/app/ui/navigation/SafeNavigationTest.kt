package com.trackself.app.ui.navigation

import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeNavigationTest {

    @Test
    fun popsOnlyAResumedScreenThatIsNotTheRoot() {
        assertTrue(canPopBackStack(Lifecycle.State.RESUMED, hasPreviousEntry = true))
        assertFalse(canPopBackStack(Lifecycle.State.RESUMED, hasPreviousEntry = false))
        // Second tap: the transition is still running
        assertFalse(canPopBackStack(Lifecycle.State.STARTED, hasPreviousEntry = true))
        assertFalse(canPopBackStack(null, hasPreviousEntry = true))
    }
}
