package com.trackself.app.debug

import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.repository.TemplateExerciseDraft
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.math.roundToInt
import kotlin.math.sin

/** Exercises of the BASE catalog (`ExerciseSeedData`) used by the test data. */
internal enum class DebugExercise(val catalogName: String, val muscleGroup: String) {
    BENCH_PRESS("Développé couché barre", "Pectoraux"),
    ROW("Tirage horizontal prise neutre serrée", "Dos"),
    PULL_UP("Traction poids de corps", "Dos"),
    LATERAL_RAISE("Élévation latérale haltères", "Épaules"),
    CRUNCH("Crunch Machine", "Abdominaux"),
    SQUAT("Squat barre libre", "Quadriceps"),
    LEG_CURL("Leg curl allongé", "Ischios / Fessiers")
}

internal data class DebugTemplateExercise(
    val exercise: DebugExercise,
    val targetSets: Int,
    val targetRepRange: String,
    val restSeconds: Int
)

internal data class DebugTemplate(val name: String, val exercises: List<DebugTemplateExercise>) {
    fun toDrafts(exerciseIds: Map<DebugExercise, Long>): List<TemplateExerciseDraft> =
        exercises.map {
            TemplateExerciseDraft(
                exerciseId = exerciseIds.getValue(it.exercise),
                exerciseName = it.exercise.catalogName,
                muscleGroup = it.exercise.muscleGroup,
                targetSets = it.targetSets,
                targetRepRange = it.targetRepRange,
                restSeconds = it.restSeconds
            )
        }
}

internal data class DebugSet(
    val exercise: DebugExercise,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int
)

/** A finished workout. As in the app, a set that was not validated is simply absent. */
internal data class DebugSession(
    val templateName: String,
    val startedAt: Long,
    val finishedAt: Long,
    val sets: List<DebugSet>
) {
    fun toSetLogs(exerciseIds: Map<DebugExercise, Long>): List<WorkoutSetLogEntity> = sets.map {
        WorkoutSetLogEntity(
            sessionId = 0L,
            exerciseId = exerciseIds.getValue(it.exercise),
            exerciseName = it.exercise.catalogName,
            muscleGroup = it.exercise.muscleGroup,
            setNumber = it.setNumber,
            weightKg = it.weightKg,
            reps = it.reps,
            loggedAt = finishedAt
        )
    }
}

internal data class DebugDataset(
    val checkIns: List<BodyCheckInEntity>,
    val templates: List<DebugTemplate>,
    val sessions: List<DebugSession>,
    val healthLogs: List<DailyHealthLogEntity>
)

internal const val UPPER = "Upper"
internal const val LOWER = "Lower"

/** Days before today with two weigh-ins: the evening one must win. */
internal const val DOUBLE_WEIGH_IN_DAYS_AGO = 3

/** Deterministic test data whose dates are all relative to [now], none of them in the future. */
internal fun buildDebugDataset(now: ZonedDateTime): DebugDataset = DebugDataset(
    checkIns = buildCheckIns(now),
    templates = debugTemplates,
    sessions = buildSessions(now),
    healthLogs = buildHealthLogs(now)
)

// --- Weight & measurements ---

private const val HISTORY_DAYS = 120
private const val START_WEIGHT_KG = 78.0
private const val CURRENT_WEIGHT_KG = 74.5
private const val EVENING_WEIGHT_GAIN_KG = 0.6

/** Dense over the last week, regular up to 90 days with a gap from 44 to 52, then sparse. */
private val weighInDaysAgo = listOf(
    0, 1, 3, 4, 6,
    7, 9, 10, 12, 14, 15, 17, 19, 20, 22, 24, 26, 28, 30,
    32, 34, 36, 38, 41, 43, 53, 55, 58, 60, 63, 65, 68, 70, 73, 75, 78, 80, 83, 85, 88, 90,
    93, 97, 101, 104, 108, 112, 116, 120
)

private val fullBilanDaysAgo = setOf(30, 60, 90, 120)

private fun buildCheckIns(now: ZonedDateTime): List<BodyCheckInEntity> = buildList {
    weighInDaysAgo.forEach { daysAgo ->
        val morning = BodyCheckInEntity(
            dateEpochDay = now.toLocalDate().minusDays(daysAgo.toLong()).toEpochDay(),
            createdAt = now.millisAt(daysAgo, LocalTime.of(7, 15)),
            weightKg = weightAt(daysAgo)
        )
        add(if (daysAgo in fullBilanDaysAgo) morning.asFullBilan(daysAgo) else morning)
        if (daysAgo == DOUBLE_WEIGH_IN_DAYS_AGO) {
            add(
                morning.copy(
                    createdAt = now.millisAt(daysAgo, LocalTime.of(20, 30)),
                    weightKg = (weightAt(daysAgo) + EVENING_WEIGHT_GAIN_KG).roundTo(0.1)
                )
            )
        }
    }
}

/** Linear loss with a repeatable fluctuation of at most 0.4 kg, rounded like a real scale. */
private fun weightAt(daysAgo: Int): Double {
    val trend = lerp(CURRENT_WEIGHT_KG, START_WEIGHT_KG, daysAgo)
    val fluctuation = 0.25 * sin(daysAgo * 1.7) + 0.15 * sin(daysAgo * 0.6)
    return (trend + fluctuation).roundTo(0.1)
}

private fun BodyCheckInEntity.asFullBilan(daysAgo: Int): BodyCheckInEntity {
    fun measure(current: Double, start: Double) = lerp(current, start, daysAgo).roundTo(0.5)
    return copy(
        isFullBilan = true,
        neckCm = measure(38.0, 38.5),
        shouldersCm = measure(120.0, 118.0),
        chestCm = measure(103.0, 101.0),
        waistCm = measure(81.0, 86.0),
        hipsCm = measure(96.0, 98.5),
        armLeftCm = measure(36.5, 35.0),
        armRightCm = measure(37.0, 35.5),
        thighLeftCm = measure(58.0, 57.0),
        thighRightCm = measure(58.5, 57.0),
        calvesCm = measure(38.0, 37.5),
        energyScore = if (daysAgo > 60) 3 else 4,
        sleepQualityScore = 4,
        stressScore = if (daysAgo > 60) 3 else 2,
        recoveryScore = 4,
        moodTag = "Bien",
        feelingsNote = "Bilan de test"
    )
}

private fun lerp(current: Double, start: Double, daysAgo: Int): Double =
    current + (start - current) * daysAgo / HISTORY_DAYS

private fun Double.roundTo(step: Double): Double {
    val stepsPerUnit = (1.0 / step).roundToInt()
    return (this * stepsPerUnit).roundToInt() / stepsPerUnit.toDouble()
}

// --- Workouts ---

private val debugTemplates = listOf(
    DebugTemplate(
        name = UPPER,
        exercises = listOf(
            DebugTemplateExercise(DebugExercise.BENCH_PRESS, 3, "6-10", 180),
            DebugTemplateExercise(DebugExercise.ROW, 3, "8-12", 150),
            DebugTemplateExercise(DebugExercise.PULL_UP, 3, "6-10", 150),
            DebugTemplateExercise(DebugExercise.LATERAL_RAISE, 3, "12-15", 90),
            DebugTemplateExercise(DebugExercise.CRUNCH, 3, "12-15", 90)
        )
    ),
    DebugTemplate(
        name = LOWER,
        exercises = listOf(
            DebugTemplateExercise(DebugExercise.SQUAT, 3, "5-8", 180),
            DebugTemplateExercise(DebugExercise.LEG_CURL, 3, "10-12", 120),
            DebugTemplateExercise(DebugExercise.LATERAL_RAISE, 1, "15-20", 90)
        )
    )
)

/**
 * Oldest first. The last Upper validates only the first Crunch set, so the next one must recall
 * sets 2 and 3 from the Upper before it. The latest session is a Lower with a single, lighter
 * lateral raise set, which must not leak into the next Upper.
 */
private fun buildSessions(now: ZonedDateTime): List<DebugSession> = listOf(
    session(
        now, UPPER, daysAgo = 19,
        DebugExercise.BENCH_PRESS to listOf(70.0 to 8, 70.0 to 8, 70.0 to 7),
        DebugExercise.ROW to listOf(60.0 to 10, 60.0 to 10, 60.0 to 9),
        DebugExercise.PULL_UP to listOf(0.0 to 8, 0.0 to 7, 0.0 to 6),
        DebugExercise.LATERAL_RAISE to listOf(10.0 to 15, 10.0 to 14, 10.0 to 12),
        DebugExercise.CRUNCH to listOf(40.0 to 15, 40.0 to 15, 40.0 to 12)
    ),
    session(
        now, LOWER, daysAgo = 16,
        DebugExercise.SQUAT to listOf(100.0 to 5, 100.0 to 5, 100.0 to 4),
        DebugExercise.LEG_CURL to listOf(40.0 to 12, 40.0 to 12, 40.0 to 10),
        DebugExercise.LATERAL_RAISE to listOf(8.0 to 15)
    ),
    // Heavier bench press, more reps elsewhere (including bodyweight pull-ups).
    session(
        now, UPPER, daysAgo = 12,
        DebugExercise.BENCH_PRESS to listOf(72.5 to 8, 72.5 to 7, 72.5 to 7),
        DebugExercise.ROW to listOf(60.0 to 11, 60.0 to 10, 60.0 to 10),
        DebugExercise.PULL_UP to listOf(0.0 to 9, 0.0 to 8, 0.0 to 6),
        DebugExercise.LATERAL_RAISE to listOf(10.0 to 15, 10.0 to 15, 10.0 to 14),
        DebugExercise.CRUNCH to listOf(40.0 to 15, 40.0 to 15, 40.0 to 15)
    ),
    session(
        now, UPPER, daysAgo = 8,
        DebugExercise.BENCH_PRESS to listOf(72.5 to 9, 72.5 to 8, 72.5 to 8),
        DebugExercise.ROW to listOf(60.0 to 12, 60.0 to 11, 60.0 to 10),
        DebugExercise.PULL_UP to listOf(0.0 to 9, 0.0 to 8, 0.0 to 8),
        DebugExercise.LATERAL_RAISE to listOf(12.0 to 12, 12.0 to 12, 12.0 to 10),
        DebugExercise.CRUNCH to listOf(45.0 to 12, 45.0 to 12, 45.0 to 12)
    ),
    // Row unchanged on purpose (no badge expected), Crunch stopped after one set.
    session(
        now, UPPER, daysAgo = 4,
        DebugExercise.BENCH_PRESS to listOf(75.0 to 8, 75.0 to 8, 75.0 to 7),
        DebugExercise.ROW to listOf(60.0 to 12, 60.0 to 11, 60.0 to 10),
        DebugExercise.PULL_UP to listOf(0.0 to 10, 0.0 to 9, 0.0 to 8),
        DebugExercise.LATERAL_RAISE to listOf(12.0 to 13, 12.0 to 12, 12.0 to 11),
        DebugExercise.CRUNCH to listOf(45.0 to 14)
    ),
    // Lighter squat with more reps: only the estimated 1RM and the volume go up.
    session(
        now, LOWER, daysAgo = 2,
        DebugExercise.SQUAT to listOf(95.0 to 8, 95.0 to 8, 95.0 to 7),
        DebugExercise.LEG_CURL to listOf(42.5 to 12, 42.5 to 11, 42.5 to 10),
        DebugExercise.LATERAL_RAISE to listOf(8.0 to 17)
    )
)

private fun session(
    now: ZonedDateTime,
    templateName: String,
    daysAgo: Int,
    vararg performances: Pair<DebugExercise, List<Pair<Double, Int>>>
): DebugSession {
    val sets = performances.flatMap { (exercise, weightsAndReps) ->
        weightsAndReps.mapIndexed { index, (weightKg, reps) ->
            DebugSet(exercise, setNumber = index + 1, weightKg = weightKg, reps = reps)
        }
    }
    val startedAt = now.millisAt(daysAgo, LocalTime.of(18, 0))
    return DebugSession(
        templateName = templateName,
        startedAt = startedAt,
        finishedAt = startedAt + (10 + sets.size * 4) * 60_000L,
        sets = sets
    )
}

// --- Steps & sleep ---

/** From today backwards. Today is still in progress, hence its low step count. */
private val dailySteps = listOf(
    4_210, 9_870, 11_240, 7_650, 10_480, 12_930, 6_120,
    8_940, 10_050, 9_310, 13_480, 7_220, 5_860, 10_760
)

private val nightlySleepMinutes = listOf(
    452, 431, 478, 405, 466, 512, 498,
    440, 418, 471, 389, 455, 524, 487
)

private fun buildHealthLogs(now: ZonedDateTime): List<DailyHealthLogEntity> =
    dailySteps.zip(nightlySleepMinutes).mapIndexed { daysAgo, (steps, sleepMinutes) ->
        val deep = (sleepMinutes * 0.18).roundToInt()
        val rem = (sleepMinutes * 0.22).roundToInt()
        DailyHealthLogEntity(
            dateEpochDay = now.toLocalDate().minusDays(daysAgo.toLong()).toEpochDay(),
            steps = steps,
            sleepMinutes = sleepMinutes,
            deepSleepMinutes = deep,
            remSleepMinutes = rem,
            lightSleepMinutes = sleepMinutes - deep - rem,
            updatedAt = now.toInstant().toEpochMilli()
        )
    }

/** [time] of the day [daysAgo], capped at now so that nothing is dated in the future. */
private fun ZonedDateTime.millisAt(daysAgo: Int, time: LocalTime): Long =
    toLocalDate().minusDays(daysAgo.toLong()).atTime(time).atZone(zone)
        .toInstant().toEpochMilli()
        .coerceAtMost(toInstant().toEpochMilli())
