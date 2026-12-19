package com.trackself.app.workout

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutInactivityControllerTest {

    private val t0 = 1_000_000L

    @Test
    fun staysMonitoringBeforeWarningThreshold() {
        val state = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.MONITORING,
            workoutName = "Upper A",
            lastActivityAtMillis = t0
        )

        val evaluated = evaluateInactivityState(state, t0 + INACTIVITY_WARNING_MS - 1L)
        assertEquals(WorkoutInactivityPhase.MONITORING, evaluated.phase)
    }

    @Test
    fun transitionsToAwaitingConfirmationAtExactly15Minutes() {
        val state = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.MONITORING,
            workoutName = "Lower A",
            lastActivityAtMillis = t0
        )

        val evaluated = evaluateInactivityState(state, t0 + INACTIVITY_WARNING_MS)
        assertEquals(WorkoutInactivityPhase.AWAITING_CONFIRMATION, evaluated.phase)
        assertEquals(t0 + INACTIVITY_WARNING_MS, evaluated.warningShownAtMillis)
        assertEquals(t0 + INACTIVITY_WARNING_MS + INACTIVITY_AUTO_STOP_GRACE_MS, evaluated.autoStopAtMillis)
        assertEquals(600, evaluated.remainingGraceSeconds)
    }

    @Test
    fun updatesRemainingGraceSecondsDuringGraceWindow() {
        val warningAt = t0 + INACTIVITY_WARNING_MS
        val autoStopAt = warningAt + INACTIVITY_AUTO_STOP_GRACE_MS
        val state = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.AWAITING_CONFIRMATION,
            workoutName = "Upper B",
            lastActivityAtMillis = t0,
            warningShownAtMillis = warningAt,
            autoStopAtMillis = autoStopAt,
            remainingGraceSeconds = 600
        )

        val evaluated = evaluateInactivityState(state, warningAt + 150_500L)
        assertEquals(WorkoutInactivityPhase.AWAITING_CONFIRMATION, evaluated.phase)
        assertEquals(450, evaluated.remainingGraceSeconds)
    }

    @Test
    fun transitionsToStopRequestedWhenGraceWindowExpires() {
        val warningAt = t0 + INACTIVITY_WARNING_MS
        val autoStopAt = warningAt + INACTIVITY_AUTO_STOP_GRACE_MS
        val state = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.AWAITING_CONFIRMATION,
            workoutName = "Upper A",
            lastActivityAtMillis = t0,
            warningShownAtMillis = warningAt,
            autoStopAtMillis = autoStopAt,
            remainingGraceSeconds = 5
        )

        val evaluated = evaluateInactivityState(state, autoStopAt)
        assertEquals(WorkoutInactivityPhase.STOP_REQUESTED, evaluated.phase)
        assertEquals(0, evaluated.remainingGraceSeconds)
    }

    @Test
    fun jumpsDirectlyFromMonitoringToStopRequestedAfter25Minutes() {
        val state = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.MONITORING,
            workoutName = "Full Body",
            lastActivityAtMillis = t0
        )

        val evaluated = evaluateInactivityState(
            state,
            t0 + INACTIVITY_WARNING_MS + INACTIVITY_AUTO_STOP_GRACE_MS
        )
        assertEquals(WorkoutInactivityPhase.STOP_REQUESTED, evaluated.phase)
        assertEquals(0, evaluated.remainingGraceSeconds)
    }

    @Test
    fun idleAndStopRequestedRemainUnchanged() {
        val idle = WorkoutInactivityState(phase = WorkoutInactivityPhase.IDLE)
        assertEquals(idle, evaluateInactivityState(idle, t0 + 99_999_999L))

        val stopped = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.STOP_REQUESTED,
            lastActivityAtMillis = t0
        )
        assertEquals(stopped, evaluateInactivityState(stopped, t0 + 99_999_999L))
    }
}
