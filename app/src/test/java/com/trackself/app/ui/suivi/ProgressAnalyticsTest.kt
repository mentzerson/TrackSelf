package com.trackself.app.ui.suivi

import androidx.compose.ui.graphics.Color
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.ui.theme.AppColorPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class ProgressAnalyticsTest {

    private var nextId = 1L

    private fun sessionOn(
        date: LocalDate,
        durationSeconds: Long = 3600L,
        sets: List<Pair<String, String>> = listOf("Développé couché" to "Pectoraux")
    ): WorkoutSessionWithSets = sessionAt(
        date = date,
        hour = 12,
        minute = 0,
        second = 0,
        durationSeconds = durationSeconds,
        sets = sets
    )

    private fun sessionAt(
        date: LocalDate,
        hour: Int,
        minute: Int,
        second: Int,
        durationSeconds: Long = 3600L,
        sets: List<Pair<String, String>> = listOf("Développé couché" to "Pectoraux")
    ): WorkoutSessionWithSets {
        val sessionId = nextId++
        val timestamp = date.atTime(hour, minute, second).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val session = WorkoutSessionEntity(
            id = sessionId,
            templateName = "Séance $sessionId",
            startedAt = timestamp - durationSeconds * 1000L,
            finishedAt = timestamp,
            durationSeconds = durationSeconds,
            totalVolumeKg = sets.size * 500.0,
            totalSets = sets.size,
            exerciseCount = sets.distinct().size
        )
        val setEntities = sets.mapIndexed { idx, (exerciseName, muscleGroup) ->
            WorkoutSetLogEntity(
                id = nextId++,
                sessionId = sessionId,
                exerciseId = idx + 1L,
                exerciseName = exerciseName,
                muscleGroup = muscleGroup,
                setNumber = idx + 1,
                weightKg = 50.0,
                reps = 10,
                isCompleted = true,
                loggedAt = timestamp
            )
        }
        return WorkoutSessionWithSets(session = session, sets = setEntities)
    }

    @Test
    fun threeMonthsReturnsExactThreeBucketsAndExcludesPriorMonthAndFuture() {
        val today = LocalDate.of(2026, 12, 17)
        val sessions = listOf(
            sessionOn(
                date = LocalDate.of(2026, 9, 20),
                durationSeconds = 1800L,
                sets = listOf("Rowing barre" to "Dos", "Rowing barre" to "Dos")
            ),
            sessionOn(
                date = LocalDate.of(2026, 10, 5),
                durationSeconds = 3600L,
                sets = listOf(
                    "Développé couché" to "Pectoraux",
                    "Développé couché" to "Pectoraux",
                    "Développé incliné" to "Pectoraux"
                )
            ),
            sessionOn(
                date = LocalDate.of(2026, 11, 12),
                durationSeconds = 1800L,
                sets = listOf("Squat" to "Quadriceps")
            ),
            sessionOn(
                date = LocalDate.of(2026, 12, 17),
                durationSeconds = 5400L,
                sets = listOf("Curl barre" to "Biceps", "Élévation latérale" to "Épaules")
            ),
            sessionOn(
                date = LocalDate.of(2026, 12, 25),
                durationSeconds = 3600L,
                sets = listOf("Développé couché" to "Pectoraux", "Développé couché" to "Pectoraux")
            )
        )

        val expectedLabels = listOf("oct 26", "nov 26", "déc 26")

        val muscleResult = computeSetsByMuscleGroup(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(expectedLabels, muscleResult.buckets.map { it.label })
        assertEquals(6, muscleResult.totalSets)

        val subMuscleResult = computeSetsBySubMuscle(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            regionFilter = null,
            today = today
        )
        assertEquals(expectedLabels, subMuscleResult.buckets.map { it.label })
        assertEquals(6, subMuscleResult.totalSets)

        val hoursResult = computeHoursTrained(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(expectedLabels, hoursResult.points.map { it.label })
        assertEquals(3.0, hoursResult.totalHours, 1e-6)
        assertEquals(1.0, hoursResult.avgHoursPerBucket, 1e-6)
    }

    @Test
    fun fixedMonthRangesReturnExactBucketCounts() {
        val today = LocalDate.of(2026, 12, 17)
        val sessions = listOf(sessionOn(today))

        val expectations = listOf(
            AnalyticsTimeRange.ONE_MONTH to 1,
            AnalyticsTimeRange.THREE_MONTHS to 3,
            AnalyticsTimeRange.SIX_MONTHS to 6,
            AnalyticsTimeRange.ONE_YEAR to 12
        )

        expectations.forEach { (range, expectedCount) ->
            val muscle = computeSetsByMuscleGroup(
                sessions = sessions,
                range = range,
                granularity = AnalyticsGranularity.MONTH,
                today = today
            )
            assertEquals("Muscle group bucket count for $range", expectedCount, muscle.buckets.size)

            val subMuscle = computeSetsBySubMuscle(
                sessions = sessions,
                range = range,
                granularity = AnalyticsGranularity.MONTH,
                regionFilter = null,
                today = today
            )
            assertEquals("Sub-muscle bucket count for $range", expectedCount, subMuscle.buckets.size)

            val hours = computeHoursTrained(
                sessions = sessions,
                range = range,
                granularity = AnalyticsGranularity.MONTH,
                today = today
            )
            assertEquals("Hours point count for $range", expectedCount, hours.points.size)
        }
    }

    @Test
    fun threeMonthsAcrossYearBoundaryReturnsExactThreeBuckets() {
        val today = LocalDate.of(2026, 2, 15)
        val sessions = listOf(
            sessionOn(LocalDate.of(2025, 11, 30), durationSeconds = 3600L),
            sessionOn(LocalDate.of(2025, 12, 10), durationSeconds = 1800L),
            sessionOn(LocalDate.of(2026, 1, 20), durationSeconds = 1800L),
            sessionOn(LocalDate.of(2026, 2, 15), durationSeconds = 3600L)
        )
        val expectedLabels = listOf("déc 25", "janv 26", "févr 26")

        val muscle = computeSetsByMuscleGroup(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(expectedLabels, muscle.buckets.map { it.label })
        assertEquals(3, muscle.totalSets)

        val subMuscle = computeSetsBySubMuscle(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            regionFilter = null,
            today = today
        )
        assertEquals(expectedLabels, subMuscle.buckets.map { it.label })
        assertEquals(3, subMuscle.totalSets)

        val hours = computeHoursTrained(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(expectedLabels, hours.points.map { it.label })
        assertEquals(2.0, hours.totalHours, 1e-6)
    }

    @Test
    fun emptyAndAllAndFutureOnlyEdgeCasesDoNotThrowAndExcludeFutureSessions() {
        val today = LocalDate.of(2026, 12, 17)
        val fallbackLabels = listOf("oct 26", "nov 26", "déc 26")

        // Empty sessions under ALL + MONTH fall back cleanly to 3-month window
        val emptyMuscle = computeSetsByMuscleGroup(
            sessions = emptyList(),
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(fallbackLabels, emptyMuscle.buckets.map { it.label })
        assertEquals(0, emptyMuscle.totalSets)

        val emptyHours = computeHoursTrained(
            sessions = emptyList(),
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(fallbackLabels, emptyHours.points.map { it.label })
        assertEquals(0.0, emptyHours.totalHours, 1e-6)

        // Future-only sessions under ALL + MONTH fall back without throwing and exclude future data
        val futureOnly = listOf(sessionOn(LocalDate.of(2027, 1, 10), durationSeconds = 7200L))
        val futureMuscle = computeSetsByMuscleGroup(
            sessions = futureOnly,
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(fallbackLabels, futureMuscle.buckets.map { it.label })
        assertEquals(0, futureMuscle.totalSets)

        val futureHours = computeHoursTrained(
            sessions = futureOnly,
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(fallbackLabels, futureHours.points.map { it.label })
        assertEquals(0.0, futureHours.totalHours, 1e-6)

        // ALL with past sessions spans earliest month through today
        val multiMonthSessions = listOf(
            sessionOn(LocalDate.of(2026, 8, 10), durationSeconds = 3600L),
            sessionOn(LocalDate.of(2026, 12, 1), durationSeconds = 1800L)
        )
        val allResult = computeSetsByMuscleGroup(
            sessions = multiMonthSessions,
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(5, allResult.buckets.size)
        assertEquals("août 26", allResult.buckets.first().label)
        assertEquals("déc 26", allResult.buckets.last().label)
        assertEquals(2, allResult.totalSets)
    }

    @Test
    fun analyticsFilterStateDisablesMonthOnOneMonthAndAutoSwitchesToWeek() {
        val initial = AnalyticsFilterState(
            timeRange = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH
        )
        assertTrue(initial.isMonthEnabled)
        assertTrue(initial.isGranularityEnabled(AnalyticsGranularity.MONTH))
        assertTrue(initial.isGranularityEnabled(AnalyticsGranularity.WEEK))

        // Selecting 1M from MOIS auto-switches to SEM and disables MOIS
        val onOneMonth = initial.selectTimeRange(AnalyticsTimeRange.ONE_MONTH)
        assertEquals(AnalyticsTimeRange.ONE_MONTH, onOneMonth.timeRange)
        assertEquals(AnalyticsGranularity.WEEK, onOneMonth.granularity)
        assertFalse(onOneMonth.isMonthEnabled)
        assertFalse(onOneMonth.isGranularityEnabled(AnalyticsGranularity.MONTH))
        assertTrue(onOneMonth.isGranularityEnabled(AnalyticsGranularity.WEEK))

        // Trying to select MOIS while on 1M is ignored
        val ignoredMonthClick = onOneMonth.selectGranularity(AnalyticsGranularity.MONTH)
        assertEquals(AnalyticsFilterState(AnalyticsTimeRange.ONE_MONTH, AnalyticsGranularity.WEEK), ignoredMonthClick)

        // Switching back to 3M re-enables MOIS
        val backToThreeMonths = ignoredMonthClick.selectTimeRange(AnalyticsTimeRange.THREE_MONTHS)
        assertTrue(backToThreeMonths.isMonthEnabled)
        assertTrue(backToThreeMonths.isGranularityEnabled(AnalyticsGranularity.MONTH))
        assertEquals(
            AnalyticsGranularity.MONTH,
            backToThreeMonths.selectGranularity(AnalyticsGranularity.MONTH).granularity
        )
    }

    @Test
    fun defaultAnalyticsPaletteUsesVioletAndExcludesWarmGold() {
        assertEquals(AppColorPalette.VIOLET.chartSeries, defaultAnalyticsPalette)
        assertEquals(Color(0xFF7B5CFF), defaultAnalyticsPalette.first())
        assertFalse(defaultAnalyticsPalette.contains(Color(0xFFF5A623)))
    }

    @Test
    fun emptyAndShortPalettesWrapSafelyViaModuloWithoutThrowing() {
        val shortPalette = listOf(Color.Red, Color.Blue)

        // regionColor safety for empty and short palettes
        muscleRegions.plus("Autre").forEach { region ->
            assertTrue(regionColor(region, emptyList()) in defaultAnalyticsPalette)
            assertTrue(regionColor(region, shortPalette) in shortPalette)
        }
        assertEquals(Color.Red, regionColor("Pectoraux", shortPalette))
        assertEquals(Color.Blue, regionColor("Dos", shortPalette))
        assertEquals(Color.Red, regionColor("Épaules", shortPalette))
        assertEquals(Color.Blue, regionColor("Bras", shortPalette))

        val today = LocalDate.of(2026, 12, 17)
        val manyGroupsSession = sessionOn(
            date = today,
            sets = listOf(
                "Développé couché" to "Pectoraux",
                "Rowing barre" to "Dos",
                "Élévation latérale" to "Épaules",
                "Curl barre" to "Biceps",
                "Extension triceps" to "Triceps",
                "Squat" to "Quadriceps",
                "Crunch" to "Abdominaux"
            )
        )

        val muscleEmpty = computeSetsByMuscleGroup(
            sessions = listOf(manyGroupsSession),
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today,
            palette = emptyList()
        )
        assertEquals(7, muscleEmpty.totalSets)
        assertTrue(muscleEmpty.legend.all { it.second in defaultAnalyticsPalette })

        val muscleShort = computeSetsByMuscleGroup(
            sessions = listOf(manyGroupsSession),
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today,
            palette = shortPalette
        )
        assertEquals(7, muscleShort.totalSets)
        assertTrue(muscleShort.legend.all { it.second in shortPalette })

        val subMuscleEmpty = computeSetsBySubMuscle(
            sessions = listOf(manyGroupsSession),
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            regionFilter = null,
            today = today,
            palette = emptyList()
        )
        assertEquals(7, subMuscleEmpty.totalSets)
        assertTrue(subMuscleEmpty.legend.all { it.second in defaultAnalyticsPalette })

        val subMuscleShort = computeSetsBySubMuscle(
            sessions = listOf(manyGroupsSession),
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            regionFilter = null,
            today = today,
            palette = shortPalette
        )
        assertEquals(7, subMuscleShort.totalSets)
        assertTrue(subMuscleShort.legend.all { it.second in shortPalette })
    }

    @Test
    fun leapYearDatesWorkAcrossAllFixedMonthAndWeekRanges() {
        val leapToday = LocalDate.of(2024, 2, 29)
        val sessions = listOf(
            sessionOn(LocalDate.of(2023, 12, 1)),
            sessionOn(leapToday)
        )

        val monthCounts = listOf(
            AnalyticsTimeRange.ONE_MONTH to 1,
            AnalyticsTimeRange.THREE_MONTHS to 3,
            AnalyticsTimeRange.SIX_MONTHS to 6,
            AnalyticsTimeRange.ONE_YEAR to 12
        )
        monthCounts.forEach { (range, expected) ->
            val muscle = computeSetsByMuscleGroup(
                sessions = sessions,
                range = range,
                granularity = AnalyticsGranularity.MONTH,
                today = leapToday
            )
            assertEquals("Leap-year MONTH bucket count for $range", expected, muscle.buckets.size)
        }

        val threeMonths = computeSetsByMuscleGroup(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = leapToday
        )
        assertEquals(listOf("déc 23", "janv 24", "févr 24"), threeMonths.buckets.map { it.label })
        assertEquals(2, threeMonths.totalSets)

        val oneMonthWeek = computeSetsByMuscleGroup(
            sessions = sessions,
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            today = leapToday
        )
        assertEquals(5, oneMonthWeek.buckets.size)
        assertEquals(1, oneMonthWeek.totalSets)

        val oneYearWeek = computeHoursTrained(
            sessions = sessions,
            range = AnalyticsTimeRange.ONE_YEAR,
            granularity = AnalyticsGranularity.WEEK,
            today = leapToday
        )
        assertEquals(53, oneYearWeek.points.size)
        assertEquals(2.0, oneYearWeek.totalHours, 1e-6)
    }

    @Test
    fun exactBoundaryTimestampsAtStartMidnightAndTodayEndOfDay() {
        val today = LocalDate.of(2026, 12, 17)
        val sessions = listOf(
            sessionAt(LocalDate.of(2026, 9, 30), 23, 59, 59, durationSeconds = 3600L),
            sessionAt(LocalDate.of(2026, 10, 1), 0, 0, 0, durationSeconds = 1800L),
            sessionAt(today, 23, 59, 59, durationSeconds = 5400L),
            sessionAt(LocalDate.of(2026, 12, 18), 0, 0, 0, durationSeconds = 3600L)
        )

        val muscle = computeSetsByMuscleGroup(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(2, muscle.totalSets)

        val subMuscle = computeSetsBySubMuscle(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            regionFilter = null,
            today = today
        )
        assertEquals(2, subMuscle.totalSets)

        val hours = computeHoursTrained(
            sessions = sessions,
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(2.0, hours.totalHours, 1e-6)
        assertEquals(60, hours.avgSessionMinutes)
    }

    @Test
    fun oneMonthAndMultiYearAllRangesWithWeekAndMonthGranularities() {
        val today = LocalDate.of(2026, 12, 17)

        // 1M + WEEK excludes day before effectiveStartDate (2026-11-17) even within same Monday week
        val weekSessions = listOf(
            sessionOn(LocalDate.of(2026, 11, 16), durationSeconds = 3600L),
            sessionOn(LocalDate.of(2026, 11, 17), durationSeconds = 3600L),
            sessionOn(today, durationSeconds = 3600L)
        )
        val oneMonthWeek = computeSetsByMuscleGroup(
            sessions = weekSessions,
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            today = today
        )
        assertEquals(5, oneMonthWeek.buckets.size)
        assertEquals(2, oneMonthWeek.totalSets)

        val oneMonthHours = computeHoursTrained(
            sessions = weekSessions,
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            today = today
        )
        assertEquals(5, oneMonthHours.points.size)
        assertEquals(2.0, oneMonthHours.totalHours, 1e-6)

        // ALL + WEEK fallback on empty or future-only sessions gives 12 weekly buckets
        val futureOnly = listOf(sessionOn(LocalDate.of(2027, 2, 1)))
        val allWeekEmpty = computeSetsByMuscleGroup(
            sessions = emptyList(),
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.WEEK,
            today = today
        )
        assertEquals(12, allWeekEmpty.buckets.size)
        assertEquals(0, allWeekEmpty.totalSets)

        val allWeekFuture = computeHoursTrained(
            sessions = futureOnly,
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.WEEK,
            today = today
        )
        assertEquals(12, allWeekFuture.points.size)
        assertEquals(0.0, allWeekFuture.totalHours, 1e-6)

        // ALL + MONTH spanning multiple years (May 2024 .. Dec 2026 = 32 months)
        val multiYear = listOf(
            sessionOn(LocalDate.of(2024, 5, 15)),
            sessionOn(today)
        )
        val allMultiYear = computeSetsByMuscleGroup(
            sessions = multiYear,
            range = AnalyticsTimeRange.ALL,
            granularity = AnalyticsGranularity.MONTH,
            today = today
        )
        assertEquals(32, allMultiYear.buckets.size)
        assertEquals("mai 24", allMultiYear.buckets.first().label)
        assertEquals("déc 26", allMultiYear.buckets.last().label)
        assertEquals(2, allMultiYear.totalSets)
    }

    @Test
    fun consistencySummaryAligns52WeekGridComputesStreakAndIgnoresFuture() {
        val leapToday = LocalDate.of(2024, 2, 29)
        val sessions = listOf(
            sessionOn(LocalDate.of(2023, 2, 27)), // outside 12-month window (today.minusMonths(12) == 2023-02-28)
            sessionOn(LocalDate.of(2024, 2, 12)), // 2 weeks ago
            sessionOn(LocalDate.of(2024, 2, 21)), // last week (current week has none -> streak starts at last week)
            sessionOn(LocalDate.of(2024, 3, 5))   // future -> ignored
        )

        val summary = computeConsistencySummary(sessions = sessions, today = leapToday)
        assertEquals(DayOfWeek.MONDAY, summary.startDate.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, summary.endDate.dayOfWeek)
        assertEquals(52L * 7L, ChronoUnit.DAYS.between(summary.startDate, summary.endDate) + 1L)
        assertEquals(2, summary.trainingDaysLast12Months)
        assertEquals(2, summary.currentWeekStreak)
    }

    @Test
    fun singleElementAndLongPalettesWrapSafely() {
        val singlePalette = listOf(Color.Cyan)
        val longPalette = List(10) { idx -> Color(0xFF102030L + idx * 0x001100L) }

        muscleRegions.plus("Autre").forEach { region ->
            assertEquals(Color.Cyan, regionColor(region, singlePalette))
            assertTrue(regionColor(region, longPalette) in longPalette)
        }

        val today = LocalDate.of(2026, 12, 17)
        val session = sessionOn(
            date = today,
            sets = listOf(
                "Développé couché" to "Pectoraux",
                "Rowing barre" to "Dos",
                "Élévation latérale" to "Épaules",
                "Curl barre" to "Biceps",
                "Extension triceps" to "Triceps",
                "Squat" to "Quadriceps",
                "Crunch" to "Abdominaux"
            )
        )

        val singleMuscle = computeSetsByMuscleGroup(
            sessions = listOf(session),
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            today = today,
            palette = singlePalette
        )
        assertEquals(7, singleMuscle.totalSets)
        assertTrue(singleMuscle.legend.all { it.second == Color.Cyan })

        val longSubMuscle = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.THREE_MONTHS,
            granularity = AnalyticsGranularity.MONTH,
            regionFilter = null,
            today = today,
            palette = longPalette
        )
        assertEquals(7, longSubMuscle.totalSets)
        assertTrue(longSubMuscle.legend.all { it.second in longPalette })
    }

    @Test
    fun computeSetsBySubMuscleUsesCustomExerciseSubMuscleAndRegionFilter() {
        val today = LocalDate.of(2026, 12, 17)
        val ts = today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 100L,
                templateName = "Séance Custom",
                startedAt = ts - 3600_000L,
                finishedAt = ts,
                durationSeconds = 3600L,
                totalVolumeKg = 1500.0,
                totalSets = 3,
                exerciseCount = 3
            ),
            sets = listOf(
                WorkoutSetLogEntity(
                    id = 101L,
                    sessionId = 100L,
                    exerciseId = 10L,
                    exerciseName = "Développé couché barre",
                    muscleGroup = "Pectoraux",
                    setNumber = 1,
                    weightKg = 80.0,
                    reps = 8,
                    isCompleted = true,
                    loggedAt = ts
                ),
                WorkoutSetLogEntity(
                    id = 102L,
                    sessionId = 100L,
                    exerciseId = 11L,
                    exerciseName = "Développé couché barre",
                    muscleGroup = "Pectoraux",
                    setNumber = 2,
                    weightKg = 80.0,
                    reps = 8,
                    isCompleted = true,
                    loggedAt = ts
                ),
                WorkoutSetLogEntity(
                    id = 103L,
                    sessionId = 100L,
                    exerciseId = 12L,
                    exerciseName = "Curl pupitre",
                    muscleGroup = "Biceps",
                    setNumber = 1,
                    weightKg = 30.0,
                    reps = 10,
                    isCompleted = true,
                    loggedAt = ts
                )
            )
        )
        val exercises = listOf(
            ExerciseEntity(
                id = 10L,
                name = "Développé couché barre",
                muscleGroup = "Pectoraux",
                subMuscle = "Faisceau supérieur"
            ),
            ExerciseEntity(
                id = 11L,
                name = "Développé couché barre",
                muscleGroup = "Pectoraux",
                subMuscle = ""
            ),
            ExerciseEntity(
                id = 12L,
                name = "Curl pupitre",
                muscleGroup = "Biceps",
                subMuscle = "Courte portion"
            )
        )

        val allRegions = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = null,
            today = today,
            exercises = exercises
        )
        assertEquals(3, allRegions.totalSets)
        assertEquals(
            setOf("Faisceau supérieur", "Faisceau moyen", "Courte portion"),
            allRegions.legend.map { it.first }.toSet()
        )

        val chestOnly = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = "Pectoraux",
            today = today,
            exercises = exercises
        )
        assertEquals(2, chestOnly.totalSets)
        assertEquals(
            setOf("Faisceau supérieur", "Faisceau moyen"),
            chestOnly.legend.map { it.first }.toSet()
        )

        val armsOnly = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = "Bras",
            today = today,
            exercises = exercises
        )
        assertEquals(1, armsOnly.totalSets)
        assertEquals(listOf("Courte portion"), armsOnly.legend.map { it.first })
    }

    @Test
    fun computeSetsBySubMuscleFallsBackToMapToSubMuscleWhenBlankOrEmptyExercises() {
        val today = LocalDate.of(2026, 12, 17)
        val session = sessionOn(
            date = today,
            sets = listOf(
                "Développé incliné haltères" to "Pectoraux",
                "Élévation latérale haltères" to "Épaules",
                "Curl barre" to "Biceps"
            )
        )

        val withoutExercises = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = null,
            today = today,
            exercises = emptyList()
        )
        val withBlankSubMuscles = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = null,
            today = today,
            exercises = listOf(
                ExerciseEntity(id = 1L, name = "Développé incliné haltères", muscleGroup = "Pectoraux", subMuscle = ""),
                ExerciseEntity(id = 2L, name = "Élévation latérale haltères", muscleGroup = "Épaules", subMuscle = "   "),
                ExerciseEntity(id = 3L, name = "Curl barre", muscleGroup = "Biceps", subMuscle = "")
            )
        )

        assertEquals(3, withoutExercises.totalSets)
        assertEquals(
            setOf("Faisceau supérieur", "Faisceau latéral", "Biceps"),
            withoutExercises.legend.map { it.first }.toSet()
        )
        assertEquals(withoutExercises.legend.map { it.first }, withBlankSubMuscles.legend.map { it.first })
        assertEquals(withoutExercises.totalSets, withBlankSubMuscles.totalSets)
    }

    @Test
    fun exerciseSeedDataSubMusclesAndDefaultsAreValidForAllGroups() {
        assertEquals(emptyList<String>(), ExerciseSeedData.subMusclesForGroup("Cardio"))
        assertEquals("", ExerciseSeedData.defaultSubMuscleFor("Vélo elliptique", "Cardio"))

        ExerciseSeedData.muscleGroups
            .filter { it != "Cardio" }
            .forEach { group ->
                val options = ExerciseSeedData.subMusclesForGroup(group)
                assertTrue("Expected non-empty sub-muscles for $group", options.isNotEmpty())
                val fallbackDefault = ExerciseSeedData.defaultSubMuscleFor("Exercice générique", group)
                assertTrue("Expected non-blank default sub-muscle for $group", fallbackDefault.isNotBlank())
                assertTrue(
                    "Default sub-muscle '$fallbackDefault' must belong to $group options $options",
                    fallbackDefault in options
                )
            }

        val defaults = ExerciseSeedData.defaultExercises()
        assertTrue(defaults.isNotEmpty())
        defaults.forEach { ex ->
            if (ex.muscleGroup == "Cardio") {
                assertEquals("", ex.subMuscle)
            } else {
                val options = ExerciseSeedData.subMusclesForGroup(ex.muscleGroup)
                assertTrue(
                    "Seed exercise '${ex.name}' has invalid subMuscle '${ex.subMuscle}' for ${ex.muscleGroup}",
                    ex.subMuscle in options
                )
            }
        }
    }

    @Test
    fun computeSubMuscleLineSeriesAlignsBucketsSortsDescendingAndAvoidsKeyCollisions() {
        val today = LocalDate.of(2026, 12, 17)
        val exercises = listOf(
            ExerciseEntity(id = 1L, name = "Chest Press Incliné", muscleGroup = "Pectoraux", subMuscle = "Faisceau supérieur"),
            ExerciseEntity(id = 2L, name = "Extension triceps corde", muscleGroup = "Triceps", subMuscle = "Vaste externe"),
            ExerciseEntity(id = 3L, name = "Hack squat", muscleGroup = "Quadriceps", subMuscle = "Vaste externe")
        )
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 1L,
                templateId = 1L,
                templateName = "Mix",
                startedAt = today.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                finishedAt = today.atTime(11, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                durationSeconds = 3600L,
                totalVolumeKg = 1000.0,
                totalSets = 6,
                exerciseCount = 3
            ),
            sets = listOf(
                WorkoutSetLogEntity(1L, 1L, 1L, "Chest Press Incliné", "Pectoraux", 1, 60.0, 10, true, 0L),
                WorkoutSetLogEntity(2L, 1L, 1L, "Chest Press Incliné", "Pectoraux", 2, 60.0, 10, true, 0L),
                WorkoutSetLogEntity(3L, 1L, 1L, "Chest Press Incliné", "Pectoraux", 3, 60.0, 10, true, 0L),
                WorkoutSetLogEntity(4L, 1L, 2L, "Extension triceps corde", "Triceps", 1, 30.0, 12, true, 0L),
                WorkoutSetLogEntity(5L, 1L, 2L, "Extension triceps corde", "Triceps", 2, 30.0, 12, true, 0L),
                WorkoutSetLogEntity(6L, 1L, 3L, "Hack squat", "Quadriceps", 1, 100.0, 8, true, 0L)
            )
        )

        val all = computeSubMuscleLineSeries(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = null,
            today = today,
            exercises = exercises
        )

        assertEquals(6, all.totalSets)
        assertTrue(all.periodLabel.startsWith("Séries :"))
        assertEquals(3, all.series.size)
        assertEquals(listOf(3, 2, 1), all.series.map { it.totalSets })
        assertEquals(2, all.series.count { it.subMuscle == "Vaste externe" })
        all.series.forEach { s ->
            assertEquals(all.bucketLabels.size, s.values.size)
            assertEquals(s.totalSets, s.values.sum().toInt())
        }

        val pecOnly = computeSubMuscleLineSeries(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = "Pectoraux",
            today = today,
            exercises = exercises
        )
        assertEquals(3, pecOnly.totalSets)
        assertEquals(1, pecOnly.series.size)
        assertEquals("Faisceau supérieur", pecOnly.series.first().subMuscle)
    }

    @Test
    fun computeMuscleDistributionRadarSeparatesCurrentAndPreviousPeriodsAndExcludesCardio() {
        val today = LocalDate.of(2026, 12, 17)
        // ONE_MONTH: current = [2026-11-17, 2026-12-17], previous = [2026-10-17, 2026-11-16]
        val currentSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 1L,
                templateId = 1L,
                templateName = "Current",
                startedAt = LocalDate.of(2026, 11, 17).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                finishedAt = LocalDate.of(2026, 11, 17).atTime(11, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                durationSeconds = 3600L,
                totalVolumeKg = 500.0,
                totalSets = 4,
                exerciseCount = 4
            ),
            sets = listOf(
                WorkoutSetLogEntity(1L, 1L, 1L, "Développé couché", "Pectoraux", 1, 80.0, 8, true, 0L),
                WorkoutSetLogEntity(2L, 1L, 2L, "Curl barre", "Biceps", 1, 30.0, 10, true, 0L),
                WorkoutSetLogEntity(3L, 1L, 3L, "Squat", "Quadriceps", 1, 100.0, 8, false, 0L), // incomplete -> excluded
                WorkoutSetLogEntity(4L, 1L, 4L, "Tapis", "Cardio", 1, 0.0, 20, true, 0L) // cardio -> excluded
            )
        )
        val previousSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 2L,
                templateId = 1L,
                templateName = "Previous",
                startedAt = LocalDate.of(2026, 11, 16).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                finishedAt = LocalDate.of(2026, 11, 16).atTime(11, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                durationSeconds = 3600L,
                totalVolumeKg = 400.0,
                totalSets = 2,
                exerciseCount = 2
            ),
            sets = listOf(
                WorkoutSetLogEntity(5L, 2L, 5L, "Rowing", "Dos", 1, 70.0, 10, true, 0L),
                WorkoutSetLogEntity(6L, 2L, 6L, "Crunch", "Abdominaux", 1, 0.0, 15, true, 0L)
            )
        )
        val tooOldSession = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 3L,
                templateId = 1L,
                templateName = "TooOld",
                startedAt = LocalDate.of(2026, 10, 16).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                finishedAt = LocalDate.of(2026, 10, 16).atTime(11, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                durationSeconds = 3600L,
                totalVolumeKg = 300.0,
                totalSets = 1,
                exerciseCount = 1
            ),
            sets = listOf(
                WorkoutSetLogEntity(7L, 3L, 7L, "Élévations", "Épaules", 1, 12.0, 12, true, 0L)
            )
        )

        val oneMonth = computeMuscleDistributionRadar(
            sessions = listOf(currentSession, previousSession, tooOldSession),
            range = AnalyticsTimeRange.ONE_MONTH,
            today = today
        )

        assertEquals(listOf("Dos", "Pectoraux", "Abdos", "Épaules", "Bras", "Jambes"), oneMonth.axes.map { it.region })
        assertTrue(oneMonth.hasPreviousPeriod)
        assertEquals(2, oneMonth.totalCurrentSets)
        assertEquals(2, oneMonth.totalPreviousSets)

        val byRegion = oneMonth.axes.associateBy { it.region }
        assertEquals(1 to 0, byRegion.getValue("Pectoraux").let { it.currentSets to it.previousSets })
        assertEquals(1 to 0, byRegion.getValue("Bras").let { it.currentSets to it.previousSets })
        assertEquals(0 to 1, byRegion.getValue("Dos").let { it.currentSets to it.previousSets })
        assertEquals(0 to 1, byRegion.getValue("Abdos").let { it.currentSets to it.previousSets })
        assertEquals(0 to 0, byRegion.getValue("Épaules").let { it.currentSets to it.previousSets })
        assertEquals(0 to 0, byRegion.getValue("Jambes").let { it.currentSets to it.previousSets })

        val allTime = computeMuscleDistributionRadar(
            sessions = listOf(currentSession, previousSession, tooOldSession),
            range = AnalyticsTimeRange.ALL,
            today = today
        )
        assertFalse(allTime.hasPreviousPeriod)
        assertEquals(5, allTime.totalCurrentSets)
        assertEquals(0, allTime.totalPreviousSets)
    }

    @Test
    fun computeConsistencySummaryComputesRestDaysDisplayMonthsAndYears() {
        val today = LocalDate.of(2026, 12, 18)

        val empty = computeConsistencySummary(sessions = emptyList(), today = today)
        assertNull(empty.restDaysSinceLastWorkout)
        assertEquals(YearMonth.of(2026, 12), empty.displayMonths.last())
        assertEquals(12, empty.displayMonths.size)
        assertEquals(listOf(2025, 2026), empty.displayYears)
        assertEquals(0.0, empty.avgSessionsPerWeek, 0.001)
        assertEquals(0, empty.currentWeekStreak)

        val trainedToday = computeConsistencySummary(
            sessions = listOf(
                sessionOn(date = today),
                sessionOn(date = today.minusWeeks(1))
            ),
            today = today
        )
        assertEquals(0, trainedToday.restDaysSinceLastWorkout)
        assertEquals(2, trainedToday.currentWeekStreak)
        assertTrue(trainedToday.avgSessionsPerWeek > 0.0)

        val twoDaysRest = computeConsistencySummary(
            sessions = listOf(
                sessionOn(date = today.minusDays(2)),
                sessionOn(date = LocalDate.of(2024, 11, 10))
            ),
            today = today
        )
        assertEquals(2, twoDaysRest.restDaysSinceLastWorkout)
        assertEquals(YearMonth.of(2024, 11), twoDaysRest.displayMonths.first())
        assertEquals(YearMonth.of(2026, 12), twoDaysRest.displayMonths.last())
        assertEquals(listOf(2024, 2025, 2026), twoDaysRest.displayYears)
    }

    @Test
    fun parseFormatAndEffectiveSubMusclesHandleMultipleValues() {
        assertEquals(
            listOf("Milieu du dos (Épaisseur)", "Trapèzes"),
            ExerciseSeedData.parseSubMuscles("Milieu du dos (Épaisseur), Trapèzes, Trapèzes ; ")
        )
        assertEquals(
            "Milieu du dos (Épaisseur), Trapèzes",
            ExerciseSeedData.formatSubMuscles(listOf(" Milieu du dos (Épaisseur) ", "Trapèzes", "Trapèzes", ""))
        )
        assertEquals(
            "Milieu du dos (Épaisseur) · Trapèzes",
            ExerciseSeedData.formatSubMusclesDisplay(listOf("Milieu du dos (Épaisseur)", "Trapèzes"))
        )
        assertEquals(
            listOf("Milieu du dos (Épaisseur)", "Trapèzes"),
            ExerciseSeedData.effectiveSubMusclesFor("Rowing barre", "Dos", "Milieu du dos (Épaisseur), Trapèzes")
        )
        assertEquals(
            listOf("Grand dorsal (Largeur)"),
            ExerciseSeedData.effectiveSubMusclesFor("Tractions lestées", "Dos", "")
        )
        assertEquals(
            emptyList<String>(),
            ExerciseSeedData.effectiveSubMusclesFor("Vélo", "Cardio", "Trapèzes")
        )
    }

    @Test
    fun computeSetsAndLinesCreditEverySelectedSubMuscle() {
        val today = LocalDate.of(2026, 12, 19)
        val exercises = listOf(
            ExerciseEntity(
                id = 10L,
                name = "Rowing poitrine",
                muscleGroup = "Dos",
                subMuscle = "Milieu du dos (Épaisseur), Trapèzes"
            )
        )
        val session = WorkoutSessionWithSets(
            session = WorkoutSessionEntity(
                id = 1L,
                templateId = 1L,
                templateName = "Upper",
                startedAt = today.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                finishedAt = today.atTime(11, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                durationSeconds = 3600L,
                totalVolumeKg = 1000.0,
                totalSets = 3,
                exerciseCount = 1
            ),
            sets = listOf(
                WorkoutSetLogEntity(1L, 1L, 10L, "Rowing poitrine", "Dos", 1, 60.0, 10, true, 0L),
                WorkoutSetLogEntity(2L, 1L, 10L, "Rowing poitrine", "Dos", 2, 60.0, 10, true, 0L),
                WorkoutSetLogEntity(3L, 1L, 10L, "Rowing poitrine", "Dos", 3, 60.0, 10, true, 0L)
            )
        )

        val stacked = computeSetsBySubMuscle(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = "Dos",
            today = today,
            exercises = exercises
        )
        assertEquals(6, stacked.totalSets)
        assertEquals(
            setOf("Milieu du dos (Épaisseur)", "Trapèzes"),
            stacked.legend.map { it.first }.toSet()
        )

        val lines = computeSubMuscleLineSeries(
            sessions = listOf(session),
            range = AnalyticsTimeRange.ONE_MONTH,
            granularity = AnalyticsGranularity.WEEK,
            regionFilter = "Dos",
            today = today,
            exercises = exercises
        )
        assertEquals(6, lines.totalSets)
        assertEquals(2, lines.series.size)
        assertEquals(listOf(3, 3), lines.series.map { it.totalSets })
        assertEquals(
            setOf("Milieu du dos (Épaisseur)", "Trapèzes"),
            lines.series.map { it.subMuscle }.toSet()
        )
    }

    @Test
    fun cardioIsExcludedFromMuscleGroupsAndCardioConfigRoundTrips() {
        assertFalse("Cardio" in ExerciseSeedData.muscleGroups)
        assertEquals(5, ExerciseSeedData.cardioZones.size)
        assertEquals("Zone 2 · 20 min", ExerciseSeedData.formatCardioConfig("Zone 2", 20))
        assertEquals("Zone 4", ExerciseSeedData.formatCardioConfig("Zone 4", null))
        assertEquals("30 min", ExerciseSeedData.formatCardioConfig(null, 30))
        assertEquals("", ExerciseSeedData.formatCardioConfig(null, 0))

        val parsedBoth = ExerciseSeedData.parseCardioConfig("Zone 2 · 20 min")
        assertEquals("Zone 2", parsedBoth.zoneId)
        assertEquals(20, parsedBoth.durationMinutes)

        val parsedZoneOnly = ExerciseSeedData.parseCardioConfig("zone 5")
        assertEquals("Zone 5", parsedZoneOnly.zoneId)
        assertNull(parsedZoneOnly.durationMinutes)

        val parsedDurationOnly = ExerciseSeedData.parseCardioConfig("45 min")
        assertNull(parsedDurationOnly.zoneId)
        assertEquals(45, parsedDurationOnly.durationMinutes)

        val parsedEmpty = ExerciseSeedData.parseCardioConfig("")
        assertNull(parsedEmpty.zoneId)
        assertNull(parsedEmpty.durationMinutes)
    }
}
