package com.trackself.app.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val subMuscle: String = "",
    val isBase: Boolean = false,
    val isCardio: Boolean = false,
    val lastNote: String = ""
)

@Entity(tableName = "workout_templates")
data class WorkoutTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val lastPerformedAt: Long? = null,
    val isArchived: Boolean = false
)

@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("templateId"), Index("exerciseId")]
)
data class TemplateExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long,
    val exerciseId: Long,
    val sortOrder: Int,
    val targetSets: Int = 3,
    val targetRepRange: String = "8-12",
    val restSeconds: Int = 150
)

data class TemplateExerciseWithDetail(
    @Embedded val link: TemplateExerciseEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "id"
    )
    val exercise: ExerciseEntity
)

data class WorkoutTemplateWithExercises(
    @Embedded val template: WorkoutTemplateEntity,
    @Relation(
        entity = TemplateExerciseEntity::class,
        parentColumn = "id",
        entityColumn = "templateId"
    )
    val items: List<TemplateExerciseWithDetail>
)

@Entity(
    tableName = "workout_sessions",
    indices = [
        Index(value = ["templateId", "finishedAt"]),
        Index("finishedAt")
    ]
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long? = null,
    val templateName: String,
    val startedAt: Long,
    val finishedAt: Long,
    val durationSeconds: Long,
    val totalVolumeKg: Double,
    val totalSets: Int,
    val exerciseCount: Int,
    val notes: String = ""
)

@Entity(
    tableName = "workout_set_logs",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId"), Index("exerciseId"), Index(value = ["exerciseId", "loggedAt"])]
)
data class WorkoutSetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val isCompleted: Boolean = true,
    val loggedAt: Long
)

data class WorkoutSessionWithSets(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val sets: List<WorkoutSetLogEntity>
)

/**
 * Unified weigh-in & full body check-in ("Pesée" or "Bilan complet").
 * When isFullBilan = false: quick morning weight entry.
 * When isFullBilan = true: includes measurements, photos (front/side/back), and feelings/reflections.
 */
@Entity(tableName = "body_check_ins", indices = [Index("dateEpochDay")])
data class BodyCheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val createdAt: Long,
    val isFullBilan: Boolean = false,
    val weightKg: Double? = null,
    // Measurements in cm
    val neckCm: Double? = null,
    val shouldersCm: Double? = null,
    val chestCm: Double? = null,
    val waistCm: Double? = null,
    val hipsCm: Double? = null,
    val armLeftCm: Double? = null,
    val armRightCm: Double? = null,
    val thighLeftCm: Double? = null,
    val thighRightCm: Double? = null,
    val calvesCm: Double? = null,
    // Internal file names stored in filesDir/checkin_photos/
    val photoFrontPath: String? = null,
    val photoSidePath: String? = null,
    val photoBackPath: String? = null,
    // Feelings & subjective check-in (1..5 scores + mood + notes)
    val energyScore: Int? = null,
    val sleepQualityScore: Int? = null,
    val stressScore: Int? = null,
    val recoveryScore: Int? = null,
    val moodTag: String = "",
    val feelingsNote: String = ""
)

/**
 * Daily Steps & Sleep cache synced from Samsung Health (via Health Connect)
 * or entered manually as a fallback.
 */
@Entity(tableName = "daily_health_logs")
data class DailyHealthLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val steps: Int = 0,
    val sleepMinutes: Int = 0,
    val deepSleepMinutes: Int = 0,
    val remSleepMinutes: Int = 0,
    val lightSleepMinutes: Int = 0,
    val sleepNote: String = "",
    val syncedFromHealthConnect: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
