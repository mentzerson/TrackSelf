package com.trackself.app.ui.suivi

import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.repository.EPHEMERAL_WORKOUT_NAME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class EphemeralHistoryTest {

    private val today = LocalDate.of(2026, 12, 23)
    private val noon = today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun session(id: Long, templateId: Long?, name: String) = WorkoutSessionWithSets(
        session = WorkoutSessionEntity(
            id = id, templateId = templateId, templateName = name, startedAt = noon - 3_600_000L,
            finishedAt = noon, durationSeconds = 3600L, totalVolumeKg = 500.0, totalSets = 1, exerciseCount = 1
        ),
        sets = listOf(
            WorkoutSetLogEntity(
                id = id, sessionId = id, exerciseId = 1L, exerciseName = "Développé couché",
                muscleGroup = "Pectoraux", setNumber = 1, weightKg = 50.0, reps = 10, loggedAt = noon
            )
        )
    )

    private val upper = session(1L, 7L, "Upper")
    private val free = session(2L, null, EPHEMERAL_WORKOUT_NAME)
    private val legacyUpper = session(3L, null, "upper")
    private val archived = session(4L, 9L, "Old")
    private val sessions = listOf(upper, free, legacyUpper, archived)

    private fun filter(filter: HistoryFilter) = filterSessions(sessions, filter, archivedTemplateIds = setOf(9L))

    @Test
    fun ephemeralSessionsAreInAllAndAloneInTheirFilter() {
        assertEquals(sessions, filter(HistoryFilter.All))
        assertEquals(listOf(free), filter(HistoryFilter.Ephemeral))
    }

    @Test
    fun ephemeralSessionsAreExcludedFromTemplateAndArchivedFilters() {
        assertEquals(listOf(upper, legacyUpper), filter(HistoryFilter.ActiveTemplate(7L, "Upper")))
        assertEquals(listOf(archived), filter(HistoryFilter.Archived()))
        assertTrue(filter(HistoryFilter.ActiveTemplate(8L, EPHEMERAL_WORKOUT_NAME)).isEmpty())
    }

    @Test
    fun ephemeralSessionsCountInProgressLikeAnyOther() {
        assertEquals(
            computeLast7DaysSummary(listOf(upper), today),
            computeLast7DaysSummary(listOf(free), today)
        )
        assertEquals(2, computeLast7DaysSummary(listOf(upper, free), today).muscleSetsAll7Days["Pectoraux"])
        assertEquals(
            2,
            computeSetsByMuscleGroup(
                listOf(upper, free), AnalyticsTimeRange.ONE_MONTH, AnalyticsGranularity.WEEK, today
            ).totalSets
        )
        assertEquals(1, computeConsistencySummary(listOf(free), today).trainingDaysLast12Months)
    }
}
