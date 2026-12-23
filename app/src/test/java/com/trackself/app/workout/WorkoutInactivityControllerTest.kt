package com.trackself.app.workout

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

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

    // --- Cardio-aware thresholds (BUG-06) ---

    private val minute = 60_000L

    @Test
    fun withoutPendingCardioThresholdsStayAt15And25Minutes() {
        val thresholds = computeInactivityThresholds(emptyList())
        assertEquals(15 * minute, thresholds.warningMs)
        assertEquals(25 * minute, thresholds.autoStopMs)
        assertEquals(INACTIVITY_AUTO_STOP_GRACE_MS, thresholds.graceMs)
    }

    @Test
    fun longestPendingCardioPushesTheThresholdsBack() {
        val thresholds = computeInactivityThresholds(listOf(20, 45, 10))
        assertEquals(55 * minute, thresholds.warningMs)
        assertEquals(65 * minute, thresholds.autoStopMs)
    }

    @Test
    fun shortUnknownOrAbsurdDurationsAreClamped() {
        val default = InactivityThresholds()
        listOf(-30, 0, 5).forEach { assertEquals(default, computeInactivityThresholds(listOf(it))) }
        assertEquals(190 * minute, computeInactivityThresholds(listOf(Int.MAX_VALUE)).warningMs)
        assertEquals(200 * minute, computeInactivityThresholds(listOf(999)).autoStopMs)
    }

    @Test
    fun a45MinuteCardioIsNeitherWarnedNorStoppedWhileItLasts() {
        val thresholds = computeInactivityThresholds(listOf(45))
        val state = WorkoutInactivityState(
            phase = WorkoutInactivityPhase.MONITORING,
            lastActivityAtMillis = t0,
            warningMs = thresholds.warningMs,
            graceMs = thresholds.graceMs
        )
        assertEquals(WorkoutInactivityPhase.MONITORING, evaluateInactivityState(state, t0 + 45 * minute).phase)
        assertEquals(WorkoutInactivityPhase.AWAITING_CONFIRMATION, evaluateInactivityState(state, t0 + 55 * minute).phase)
        assertEquals(WorkoutInactivityPhase.STOP_REQUESTED, evaluateInactivityState(state, t0 + 65 * minute).phase)
    }

    // --- End of a workout stopped for inactivity (BUG-10) ---

    @Test
    fun inactivityStopEndsAtTheLastActivityOnTheSameDay() {
        val zone = ZoneId.of("Europe/Paris")
        fun at(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()
        val startedAt = at("2026-12-22T22:45:00")
        val lastActivityAt = at("2026-12-22T23:45:00")
        // Stopped at 00:10, once the 25 minutes are over
        val end = resolveInactivityEnd(startedAt, lastActivityAt)

        assertEquals(60 * minute, end - startedAt)
        assertEquals(LocalDate.of(2026, 12, 22), Instant.ofEpochMilli(end).atZone(zone).toLocalDate())
    }

    @Test
    fun workoutNeverEndsBeforeItStarts() {
        assertEquals(t0, resolveInactivityEnd(t0, t0 - 5_000L))
    }
}
