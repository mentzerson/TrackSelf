package com.trackself.app.debug

import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.SessionRefRow
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.repository.computeProgressedExercises
import com.trackself.app.data.repository.performedSetNumbers
import com.trackself.app.data.repository.pickReferenceSets
import com.trackself.app.data.repository.selectReferenceSessions
import com.trackself.app.ui.suivi.WeightChartWindow
import com.trackself.app.ui.suivi.dailyWeighIns
import com.trackself.app.ui.suivi.weighInsInWindow
import com.trackself.app.workout.OverloadFactor
import com.trackself.app.workout.ProgressiveOverloadResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DebugDatasetTest {

    private val now = ZonedDateTime.of(2026, 12, 23, 14, 0, 0, 0, ZoneId.of("Europe/Paris"))
    private val today = now.toLocalDate()
    private val dataset = buildDebugDataset(now)

    private fun daysAgo(checkIn: BodyCheckInEntity) = (today.toEpochDay() - checkIn.dateEpochDay).toInt()

    // --- Weight ---

    @Test
    fun weighIns_coverEveryChartWindow() {
        val ages = dataset.checkIns.map(::daysAgo)
        assertTrue("total ${ages.size}", ages.size in 45..55)
        assertEquals(6, ages.count { it in 0..6 })
        assertTrue(ages.count { it in 7..30 } >= 10)
        assertTrue(ages.count { it in 31..90 } >= 15)
        assertTrue(ages.count { it in 91..120 } >= 5)
        assertEquals(120, ages.max())

        val daily = dailyWeighIns(newestFirst(dataset.checkIns), today)
        val plotted = WeightChartWindow.entries.map { weighInsInWindow(daily, it) }
        assertEquals("one distinct window per tile", 4, plotted.map { it.size }.distinct().size)
        val changes = plotted.map { it.last().weightKg!! - it.first().weightKg!! }
        assertEquals("one distinct value per tile", 4, changes.map { Math.round(it * 10) }.distinct().size)
    }

    @Test
    fun weighIns_haveAGapBetween30And90Days() {
        val ages = dataset.checkIns.map(::daysAgo).distinct().sorted().filter { it in 30..90 }
        assertTrue(ages.zipWithNext { a, b -> b - a }.max() >= 7)
    }

    @Test
    fun doubleWeighInDay_keepsTheEveningOne() {
        val sameDay = dataset.checkIns.groupBy(::daysAgo).filterValues { it.size > 1 }
        assertEquals(setOf(DOUBLE_WEIGH_IN_DAYS_AGO), sameDay.keys)
        val (morning, evening) = sameDay.values.single().sortedBy { it.createdAt }
        assertTrue(evening.createdAt > morning.createdAt)
        assertTrue(evening.weightKg != morning.weightKg)

        val kept = dailyWeighIns(newestFirst(dataset.checkIns), today)
            .single { daysAgo(it) == DOUBLE_WEIGH_IN_DAYS_AGO }
        assertEquals(evening, kept)
    }

    @Test
    fun weights_areFiniteAndFollowTheTrend() {
        val weights = dataset.checkIns.map { it.weightKg!! }
        assertTrue(weights.all { it.isFinite() && it in 73.5..79.0 })
        val daily = dailyWeighIns(newestFirst(dataset.checkIns), today)
        assertEquals(74.5, daily.last().weightKg!!, 0.41)
        assertEquals(78.0, daily.first().weightKg!!, 0.41)
        assertTrue(dataset.checkIns.count { it.isFullBilan && it.waistCm != null } >= 2)
    }

    // --- Workouts ---

    @Test
    fun exercises_allExistInTheBaseCatalog() {
        val catalog = ExerciseSeedData.defaultExercises().map { it.name to it.muscleGroup }.toSet()
        DebugExercise.entries.forEach {
            assertTrue(it.catalogName, (it.catalogName to it.muscleGroup) in catalog)
        }
    }

    @Test
    fun sessions_areFinishedRecentAndValid() {
        assertTrue(dataset.sessions.size in 4..6)
        val oldestAllowed = now.minusDays(21).toInstant().toEpochMilli()
        dataset.sessions.forEach { session ->
            assertTrue(session.startedAt >= oldestAllowed)
            assertTrue(session.finishedAt > session.startedAt)
            assertTrue(session.sets.all { it.reps > 0 && it.weightKg.isFinite() && it.weightKg >= 0.0 })
            val planned = dataset.templates.single { it.name == session.templateName }.exercises
            assertEquals(planned.map { it.exercise }, session.sets.map { it.exercise }.distinct())
        }
        val names = dataset.sessions.map { it.templateName }
        assertTrue("a Lower between two Upper", names.windowed(3).any { it == listOf(UPPER, LOWER, UPPER) })
    }

    @Test
    fun nextUpper_ignoresTheLowerLateralRaise() {
        assertEquals(LOWER, dataset.sessions.last().templateName)
        val upper = referenceFor(UPPER, DebugExercise.LATERAL_RAISE)
        val lower = referenceFor(LOWER, DebugExercise.LATERAL_RAISE)
        assertEquals(listOf(1, 2, 3), upper.map { it.setNumber })
        assertEquals(listOf(1), lower.map { it.setNumber })
        assertTrue(upper.none { it.weightKg == lower.single().weightKg })
    }

    @Test
    fun nextUpper_recallsCrunchSetsSkippedInThePartialSession() {
        val (previous, partial) = dataset.sessions.indices
            .filter { dataset.sessions[it].templateName == UPPER }
            .takeLast(2)
        val reference = referenceFor(UPPER, DebugExercise.CRUNCH)
        assertEquals(listOf(1, 2, 3), reference.map { it.setNumber })
        assertEquals(
            listOf(partial, previous, previous).map { it.toLong() },
            reference.map { it.sessionId }
        )
    }

    @Test
    fun summaries_showLoadRepsAndOneRepMaxOverloads() {
        val lastUpper = dataset.sessions.indexOfLast { it.templateName == UPPER }
        val upper = overloadsOf(lastUpper)
        assertEquals(OverloadFactor.LOAD, upper[DebugExercise.BENCH_PRESS]?.primaryFactor)
        assertEquals(OverloadFactor.REPS, upper[DebugExercise.PULL_UP]?.primaryFactor)
        assertFalse("unchanged row", DebugExercise.ROW in upper)

        val lower = overloadsOf(dataset.sessions.lastIndex)
        assertEquals(OverloadFactor.ESTIMATED_1RM, lower[DebugExercise.SQUAT]?.primaryFactor)
        assertEquals(OverloadFactor.REPS, lower[DebugExercise.LATERAL_RAISE]?.primaryFactor)
    }

    // --- Whole dataset ---

    @Test
    fun healthLogs_coverTwoWeeksWithConsistentSleepStages() {
        assertEquals(
            (0L..13L).map { today.minusDays(it).toEpochDay() },
            dataset.healthLogs.map { it.dateEpochDay }
        )
        dataset.healthLogs.forEach {
            assertTrue(it.steps > 0 && it.sleepMinutes > 0)
            assertEquals(it.sleepMinutes, it.deepSleepMinutes + it.remSleepMinutes + it.lightSleepMinutes)
        }
    }

    @Test
    fun dataset_isDeterministicAndNeverInTheFuture() {
        assertEquals(dataset, buildDebugDataset(now))

        // Just after midnight, this morning's weigh-in has not happened yet.
        val midnight = today.atTime(0, 5).atZone(now.zone)
        val limit = midnight.toInstant().toEpochMilli()
        val early = buildDebugDataset(midnight)
        assertTrue(early.checkIns.all { it.createdAt <= limit && it.dateEpochDay <= today.toEpochDay() })
        assertTrue(early.sessions.all { it.finishedAt <= limit })
    }

    // --- Helpers: replay the dataset through the production reference logic ---

    private val exerciseIds = DebugExercise.entries.associateWith { it.ordinal + 1L }
    private val templateIds = mapOf(UPPER to 1L, LOWER to 2L)

    /** Session id = index in the dataset. */
    private val refs = dataset.sessions.mapIndexed { index, session ->
        SessionRefRow(
            sessionId = index.toLong(),
            templateId = templateIds.getValue(session.templateName),
            templateName = session.templateName,
            finishedAt = session.finishedAt,
            totalVolumeKg = session.sets.sumOf { it.weightKg * it.reps }
        )
    }
    private val logs = dataset.sessions
        .flatMapIndexed { index, session ->
            session.toSetLogs(exerciseIds).map { it.copy(sessionId = index.toLong()) }
        }
        .mapIndexed { index, log -> log.copy(id = index + 1L) }

    private fun newestFirst(checkIns: List<BodyCheckInEntity>) = checkIns.sortedWith(
        compareByDescending<BodyCheckInEntity> { it.dateEpochDay }.thenByDescending { it.createdAt }
    )

    private fun referenceFor(
        templateName: String,
        exercise: DebugExercise,
        evaluated: SessionRefRow? = null
    ): List<WorkoutSetLogEntity> {
        val exerciseId = exerciseIds.getValue(exercise)
        val candidates = refs.filter { ref ->
            logs.any { it.sessionId == ref.sessionId && it.exerciseId == exerciseId }
        }
        val sessionIds = selectReferenceSessions(
            candidates, templateIds.getValue(templateName), templateName, evaluated
        ).map { it.sessionId }
        val performed = evaluated?.let { e -> performedSetNumbers(logs.filter { it.sessionId == e.sessionId }) }
        return pickReferenceSets(logs, mapOf(exerciseId to sessionIds), performed)[exerciseId].orEmpty()
    }

    private fun overloadsOf(sessionIndex: Int): Map<DebugExercise, ProgressiveOverloadResult> {
        val evaluated = refs[sessionIndex]
        val references = exerciseIds.entries.associate { (exercise, id) ->
            id to referenceFor(evaluated.templateName, exercise, evaluated)
        }
        return computeProgressedExercises(logs.filter { it.sessionId == evaluated.sessionId }, references)
            .associate { item ->
                DebugExercise.entries.single { it.catalogName == item.exerciseName } to item.overload
            }
    }
}
