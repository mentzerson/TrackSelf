package com.trackself.app.ui.navigation

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/** During a transition the current entry is only STARTED, so a second tap on Back is ignored. */
internal fun canPopBackStack(currentState: Lifecycle.State?, hasPreviousEntry: Boolean): Boolean =
    currentState == Lifecycle.State.RESUMED && hasPreviousEntry

/** Never pops the root destination, which would leave a blank screen. */
internal fun NavController.safePopBackStack(): Boolean =
    canPopBackStack(
        currentState = currentBackStackEntry?.lifecycle?.currentState,
        hasPreviousEntry = previousBackStackEntry != null
    ) && popBackStack()

/**
 * For screens that close themselves once some work is done (save, exit animation, workout stopped
 * for inactivity). The app may be in the background by then: the pop waits for [entry] to be
 * resumed instead of being dropped, which would leave the user on a finished screen.
 */
internal fun NavController.safePopWhenResumed(entry: NavBackStackEntry) {
    entry.lifecycleScope.launch {
        entry.lifecycle.withResumed { safePopBackStack() }
    }
}
