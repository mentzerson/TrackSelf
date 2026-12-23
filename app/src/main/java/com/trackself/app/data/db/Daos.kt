package com.trackself.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY muscleGroup ASC, name ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY muscleGroup ASC, name ASC")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND LOWER(TRIM(muscleGroup)) = LOWER(TRIM(:muscleGroup)) LIMIT 1")
    suspend fun findByNameAndGroup(name: String, muscleGroup: String): ExerciseEntity?

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Query("UPDATE exercises SET lastNote = :note WHERE id = :exerciseId")
    suspend fun updateLastNote(exerciseId: Long, note: String)

    @Query("UPDATE exercises SET lastNote = ''")
    suspend fun clearAllNotes()

    @Delete
    suspend fun delete(exercise: ExerciseEntity)

    @Query("DELETE FROM exercises WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM exercises")
    suspend fun deleteAll()
}

@Dao
interface WorkoutTemplateDao {
    @Transaction
    @Query("SELECT * FROM workout_templates ORDER BY sortOrder ASC, id ASC")
    fun observeTemplatesWithExercises(): Flow<List<WorkoutTemplateWithExercises>>

    @Transaction
    @Query("SELECT * FROM workout_templates WHERE id = :templateId")
    suspend fun getTemplateWithExercises(templateId: Long): WorkoutTemplateWithExercises?

    @Query("SELECT * FROM workout_templates ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllTemplates(): List<WorkoutTemplateEntity>

    @Query("SELECT * FROM template_exercises ORDER BY templateId ASC, sortOrder ASC")
    suspend fun getAllTemplateExercises(): List<TemplateExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: WorkoutTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<WorkoutTemplateEntity>)

    @Update
    suspend fun updateTemplate(template: WorkoutTemplateEntity)

    @Query("UPDATE workout_templates SET lastPerformedAt = :timestamp WHERE id = :templateId")
    suspend fun updateLastPerformed(templateId: Long, timestamp: Long)

    @Query("UPDATE workout_templates SET isArchived = :archived WHERE id = :templateId")
    suspend fun setTemplateArchived(templateId: Long, archived: Boolean)

    @Delete
    suspend fun deleteTemplate(template: WorkoutTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateExercises(items: List<TemplateExerciseEntity>)

    @Query("DELETE FROM template_exercises WHERE templateId = :templateId")
    suspend fun clearTemplateExercises(templateId: Long)

    @Query("UPDATE template_exercises SET exerciseId = :targetExerciseId WHERE exerciseId = :duplicateExerciseId")
    suspend fun reassignExerciseInTemplates(duplicateExerciseId: Long, targetExerciseId: Long)

    @Query("UPDATE template_exercises SET sortOrder = :sortOrder WHERE id = :linkId AND templateId = :templateId")
    suspend fun updateTemplateExerciseOrder(templateId: Long, linkId: Long, sortOrder: Int)

    @Query("UPDATE template_exercises SET restSeconds = :restSeconds WHERE id = :linkId")
    suspend fun updateTemplateExerciseRestSeconds(linkId: Long, restSeconds: Int)

    @Query("DELETE FROM workout_templates")
    suspend fun deleteAllTemplates()
}

@Dao
interface WorkoutSessionDao {
    @Transaction
    @Query("SELECT * FROM workout_sessions ORDER BY finishedAt DESC")
    fun observeSessionsWithSets(): Flow<List<WorkoutSessionWithSets>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    suspend fun getSessionWithSets(sessionId: Long): WorkoutSessionWithSets?

    @Query("SELECT * FROM workout_sessions ORDER BY finishedAt DESC")
    suspend fun getAllSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_set_logs ORDER BY loggedAt ASC")
    suspend fun getAllSetLogs(): List<WorkoutSetLogEntity>

    @Query("SELECT * FROM workout_set_logs WHERE exerciseId = :exerciseId ORDER BY loggedAt ASC")
    fun observeLogsForExercise(exerciseId: Long): Flow<List<WorkoutSetLogEntity>>

    /**
     * Every session in which each exercise was really performed (at least one set with reps),
     * newest first. Headers only: selectReferenceSessions caps how many are then loaded.
     */
    @Query(
        """
        SELECT DISTINCT l.exerciseId, s.id AS sessionId, s.templateId, s.templateName,
            s.finishedAt, s.totalVolumeKg
        FROM workout_set_logs l
        INNER JOIN workout_sessions s ON s.id = l.sessionId
        WHERE l.exerciseId IN (:exerciseIds) AND l.isCompleted = 1 AND l.reps > 0
        ORDER BY s.finishedAt DESC, s.id DESC
        """
    )
    suspend fun getSessionRefsForExercises(exerciseIds: List<Long>): List<ExerciseSessionRefRow>

    /** Sessions of a template, plus sessions without templateId but with exactly the same name. */
    @Query(
        """
        SELECT id AS sessionId, templateId, templateName, finishedAt, totalVolumeKg
        FROM workout_sessions
        WHERE templateId = :templateId OR (templateId IS NULL AND templateName = :templateName)
        ORDER BY finishedAt DESC, id DESC
        """
    )
    suspend fun getSessionRefsForTemplate(
        templateId: Long,
        templateName: String
    ): List<SessionRefRow>

    @Query(
        """
        SELECT * FROM workout_set_logs
        WHERE sessionId IN (:sessionIds) AND exerciseId IN (:exerciseIds)
        ORDER BY exerciseId ASC, setNumber ASC, id ASC
        """
    )
    suspend fun getSetLogsForSessions(
        sessionIds: List<Long>,
        exerciseIds: List<Long>
    ): List<WorkoutSetLogEntity>

    @Query(
        """
        SELECT MAX(weightKg) FROM workout_set_logs
        WHERE exerciseId = :exerciseId AND sessionId != :excludeSessionId
        """
    )
    suspend fun getPreviousMaxWeight(exerciseId: Long, excludeSessionId: Long): Double?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<WorkoutSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLogs(logs: List<WorkoutSetLogEntity>)

    @Delete
    suspend fun deleteSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE templateId = :templateId")
    suspend fun deleteSessionsForTemplate(templateId: Long)

    @Query("UPDATE workout_set_logs SET exerciseId = :targetExerciseId WHERE exerciseId = :duplicateExerciseId")
    suspend fun reassignExerciseInLogs(duplicateExerciseId: Long, targetExerciseId: Long)

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface BodyCheckInDao {
    @Query("SELECT * FROM body_check_ins ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeAll(): Flow<List<BodyCheckInEntity>>

    @Query("SELECT * FROM body_check_ins ORDER BY dateEpochDay DESC, createdAt DESC")
    suspend fun getAll(): List<BodyCheckInEntity>

    @Query("SELECT * FROM body_check_ins WHERE id = :id")
    suspend fun getById(id: Long): BodyCheckInEntity?

    @Query("SELECT * FROM body_check_ins WHERE dateEpochDay = :epochDay AND isFullBilan = 0 AND weightKg IS NOT NULL ORDER BY createdAt DESC LIMIT 1")
    suspend fun getDailyWeighInForDay(epochDay: Long): BodyCheckInEntity?

    /** Days with a weight, whether it comes from a quick weigh-in or a full check-in. */
    @Query("SELECT DISTINCT dateEpochDay FROM body_check_ins WHERE dateEpochDay BETWEEN :startDay AND :endDay AND weightKg IS NOT NULL")
    suspend fun getDaysWithWeightInRange(startDay: Long, endDay: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(checkIn: BodyCheckInEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(checkIns: List<BodyCheckInEntity>)

    @Update
    suspend fun update(checkIn: BodyCheckInEntity)

    @Delete
    suspend fun delete(checkIn: BodyCheckInEntity)

    @Query("DELETE FROM body_check_ins")
    suspend fun deleteAll()
}

@Dao
interface DailyHealthDao {
    @Query("SELECT * FROM daily_health_logs ORDER BY dateEpochDay DESC")
    fun observeAll(): Flow<List<DailyHealthLogEntity>>

    @Query("SELECT * FROM daily_health_logs WHERE dateEpochDay BETWEEN :startDay AND :endDay ORDER BY dateEpochDay ASC")
    fun observeRange(startDay: Long, endDay: Long): Flow<List<DailyHealthLogEntity>>

    @Query("SELECT * FROM daily_health_logs WHERE dateEpochDay = :epochDay")
    suspend fun getForDay(epochDay: Long): DailyHealthLogEntity?

    @Query("SELECT * FROM daily_health_logs WHERE dateEpochDay BETWEEN :startDay AND :endDay")
    suspend fun getRange(startDay: Long, endDay: Long): List<DailyHealthLogEntity>

    @Query("SELECT * FROM daily_health_logs ORDER BY dateEpochDay DESC")
    suspend fun getAll(): List<DailyHealthLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DailyHealthLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<DailyHealthLogEntity>)

    @Query("DELETE FROM daily_health_logs")
    suspend fun deleteAll()
}

/** Lightweight session header used to pick a progressive overload reference. */
data class SessionRefRow(
    val sessionId: Long,
    val templateId: Long?,
    val templateName: String,
    val finishedAt: Long,
    val totalVolumeKg: Double
)

data class ExerciseSessionRefRow(
    val exerciseId: Long,
    @Embedded val session: SessionRefRow
)
