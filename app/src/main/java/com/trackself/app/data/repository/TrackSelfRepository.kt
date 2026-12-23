package com.trackself.app.data.repository

import androidx.room.withTransaction
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.SessionRefRow
import com.trackself.app.data.db.TemplateExerciseEntity
import com.trackself.app.data.db.TrackSelfDatabase
import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.db.WorkoutTemplateEntity
import com.trackself.app.data.db.WorkoutTemplateWithExercises
import com.trackself.app.data.health.HealthConnectManager
import com.trackself.app.data.health.SyncedWeightEntry
import com.trackself.app.util.serializePerSetReps
import com.trackself.app.workout.ProgressiveOverloadResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class ExerciseProgressItem(
    val exerciseName: String,
    val bestWeightKg: Double,
    val bestReps: Int,
    val overload: ProgressiveOverloadResult
)

data class WorkoutSummaryData(
    val session: WorkoutSessionEntity,
    val sets: List<WorkoutSetLogEntity>,
    val volumeChangePercent: Int?,
    val progressedExercises: List<ExerciseProgressItem>
)

data class StepsSyncReport(
    val syncedDays: Int,
    val earliestDate: LocalDate?,
    val rawRecordsFound: Int,
    val historyPermissionGranted: Boolean,
    val isTruncated: Boolean = false
)

data class TemplateExerciseDraft(
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val isCardio: Boolean = false,
    val targetSets: Int = 3,
    val targetRepRange: String = "8-12",
    val perSetReps: List<String> = emptyList(),
    val restSeconds: Int = 150,
    val note: String = "",
    val localKey: Long = 0L
)

/** Rest saved in a template. 0 means "Désactivé" and must be kept as is. */
internal fun templateRestSeconds(isCardio: Boolean, restSeconds: Int): Int =
    if (isCardio) 0 else restSeconds.coerceIn(0, 600)

/**
 * Latest weigh-in of each day of [entries] without any local weight yet. [daysWithWeight] covers
 * both quick weigh-ins and full check-ins.
 */
internal fun selectWeighInsToImport(
    entries: List<SyncedWeightEntry>,
    daysWithWeight: Set<Long>
): List<BodyCheckInEntity> = entries
    .groupBy { it.date.toEpochDay() }
    .filterKeys { it !in daysWithWeight }
    .map { (epochDay, dayEntries) ->
        val latest = dayEntries.maxBy { it.recordedAt }
        BodyCheckInEntity(
            dateEpochDay = epochDay,
            createdAt = latest.recordedAt,
            isFullBilan = false,
            weightKg = (latest.weightKg * 10.0).roundToInt() / 10.0
        )
    }

class TrackSelfRepository(
    private val db: TrackSelfDatabase,
    val healthConnect: HealthConnectManager
) {
    private val exerciseDao = db.exerciseDao()
    private val templateDao = db.workoutTemplateDao()
    private val sessionDao = db.workoutSessionDao()
    private val checkInDao = db.bodyCheckInDao()
    private val dailyHealthDao = db.dailyHealthDao()
    private val healthSyncMutex = Mutex()

    // --- Exercises ---
    fun observeExercises(): Flow<List<ExerciseEntity>> = exerciseDao.observeAll().distinctUntilChanged()

    suspend fun ensureSeeded() {
        TrackSelfDatabase.seedInitialData(db)
    }

    suspend fun addExercise(
        name: String,
        muscleGroup: String,
        subMuscle: String = "",
        isCardio: Boolean = false
    ): Long {
        val trimmed = name.trim()
        val cardio = isCardio || muscleGroup == "Cardio"
        val resolvedGroup = if (cardio) "Cardio" else muscleGroup
        val existing = exerciseDao.findByNameAndGroup(trimmed, resolvedGroup)
        if (existing != null) return existing.id
        return exerciseDao.insert(
            ExerciseEntity(
                name = trimmed,
                muscleGroup = resolvedGroup,
                subMuscle = if (cardio) {
                    val cfg = ExerciseSeedData.parseCardioConfig(subMuscle)
                    ExerciseSeedData.formatCardioConfig(cfg.zoneId, cfg.durationMinutes)
                } else {
                    ExerciseSeedData.formatSubMuscles(ExerciseSeedData.parseSubMuscles(subMuscle))
                },
                isBase = false,
                isCardio = cardio
            )
        )
    }

    suspend fun getExercise(id: Long): ExerciseEntity? = exerciseDao.getById(id)

    suspend fun updateExercise(exercise: ExerciseEntity) = exerciseDao.update(exercise)

    suspend fun deleteExercise(exercise: ExerciseEntity) = exerciseDao.delete(exercise)

    /** Templates, archived ones included, that lose this exercise if it is deleted. */
    suspend fun getTemplateNamesUsingExercise(exerciseId: Long): List<String> {
        val templateIds = templateDao.getAllTemplateExercises()
            .filter { it.exerciseId == exerciseId }
            .mapTo(hashSetOf()) { it.templateId }
        return templateDao.getAllTemplates().filter { it.id in templateIds }.map { it.name }
    }

    suspend fun saveExerciseNote(exerciseId: Long, note: String) {
        exerciseDao.updateLastNote(exerciseId, note.trim())
    }

    // --- Workout Templates ---
    fun observeTemplates(): Flow<List<WorkoutTemplateWithExercises>> =
        templateDao.observeTemplatesWithExercises().distinctUntilChanged()

    suspend fun getTemplate(templateId: Long): WorkoutTemplateWithExercises? =
        templateDao.getTemplateWithExercises(templateId)

    suspend fun saveTemplate(
        existingId: Long?,
        name: String,
        exercises: List<TemplateExerciseDraft>
    ): Long = db.withTransaction {
        val templateId = if (existingId == null || existingId <= 0L) {
            val count = templateDao.getAllTemplates().size
            templateDao.insertTemplate(
                WorkoutTemplateEntity(
                    name = name.trim().ifEmpty { "Ma séance" },
                    sortOrder = count
                )
            )
        } else {
            val existing = templateDao.getTemplateWithExercises(existingId)?.template
            val updated = (existing ?: WorkoutTemplateEntity(id = existingId, name = name))
                .copy(name = name.trim().ifEmpty { "Ma séance" })
            templateDao.updateTemplate(updated)
            templateDao.clearTemplateExercises(existingId)
            existingId
        }

        val links = exercises.mapIndexed { idx, draft ->
            val clampedSets = if (draft.isCardio) 1 else draft.targetSets.coerceIn(1, 15)
            val resolvedRepRange = if (!draft.isCardio && draft.perSetReps.isNotEmpty()) {
                serializePerSetReps(draft.perSetReps, clampedSets)
            } else {
                draft.targetRepRange.ifBlank { if (draft.isCardio) "15 min" else "8-12" }
            }
            TemplateExerciseEntity(
                templateId = templateId,
                exerciseId = draft.exerciseId,
                sortOrder = idx,
                targetSets = clampedSets,
                targetRepRange = resolvedRepRange,
                restSeconds = templateRestSeconds(draft.isCardio, draft.restSeconds)
            )
        }
        templateDao.insertTemplateExercises(links)
        exercises.filter { it.isCardio }.forEach { draft ->
            exerciseDao.updateLastNote(draft.exerciseId, draft.note.trim())
        }
        templateId
    }

    /** Turns a finished workout into a new template. The session itself is left untouched. */
    suspend fun saveSessionAsTemplate(sessionId: Long, name: String): SaveAsTemplateResult =
        db.withTransaction {
            checkNewTemplateName(name, templateDao.getAllTemplates().map { it.name })
                ?.let { return@withTransaction it }
            val drafts = buildTemplateDraftsFromSession(
                sets = sessionDao.getSessionWithSets(sessionId)?.sets.orEmpty(),
                exercisesById = exerciseDao.getAll().associateBy { it.id }
            )
            if (drafts.isEmpty()) return@withTransaction SaveAsTemplateResult.NO_EXERCISE
            saveTemplate(existingId = null, name = name, exercises = drafts)
            SaveAsTemplateResult.SAVED
        }

    suspend fun setTemplateArchived(templateId: Long, archived: Boolean) {
        templateDao.setTemplateArchived(templateId, archived)
    }

    suspend fun deleteTemplate(template: WorkoutTemplateEntity) {
        db.withTransaction {
            sessionDao.deleteSessionsForTemplate(template.id)
            templateDao.deleteTemplate(template)
        }
    }

    suspend fun updateTemplateExerciseOrder(templateId: Long, orderedLinkIds: List<Long>) {
        db.withTransaction {
            orderedLinkIds.forEachIndexed { idx, linkId ->
                templateDao.updateTemplateExerciseOrder(
                    templateId = templateId,
                    linkId = linkId,
                    sortOrder = idx
                )
            }
        }
    }

    suspend fun updateTemplateStructure(
        templateId: Long,
        exercises: List<TemplateExerciseDraft>
    ) {
        if (templateId <= 0L) return
        db.withTransaction {
            templateDao.clearTemplateExercises(templateId)
            val links = exercises.mapIndexed { idx, draft ->
                val clampedSets = if (draft.isCardio) 1 else draft.targetSets.coerceIn(1, 15)
                val resolvedRepRange = if (!draft.isCardio && draft.perSetReps.isNotEmpty()) {
                    serializePerSetReps(draft.perSetReps, clampedSets)
                } else {
                    draft.targetRepRange.ifBlank { if (draft.isCardio) "15 min" else "8-12" }
                }
                TemplateExerciseEntity(
                    templateId = templateId,
                    exerciseId = draft.exerciseId,
                    sortOrder = idx,
                    targetSets = clampedSets,
                    targetRepRange = resolvedRepRange,
                    restSeconds = templateRestSeconds(draft.isCardio, draft.restSeconds)
                )
            }
            if (links.isNotEmpty()) {
                templateDao.insertTemplateExercises(links)
            }
        }
    }

    suspend fun updateTemplateExerciseRestSeconds(linkId: Long, restSeconds: Int) {
        if (linkId > 0L) {
            templateDao.updateTemplateExerciseRestSeconds(linkId, restSeconds.coerceIn(0, 600))
        }
    }

    // --- Workout Sessions ---
    fun observeSessions(): Flow<List<WorkoutSessionWithSets>> =
        sessionDao.observeSessionsWithSets().distinctUntilChanged()

    fun observeExerciseLogs(exerciseId: Long): Flow<List<WorkoutSetLogEntity>> =
        sessionDao.observeLogsForExercise(exerciseId).distinctUntilChanged()

    /**
     * Last performance of each set of each exercise within the given template, used for the per-set
     * reminder and progressive overload. Read it by setNumber, never by position: a set that was
     * never performed is missing. Exercises never done in this template are absent from the map.
     * A null (or non-positive) [templateId] means "no template" and starts from the latest session.
     */
    suspend fun getReferenceSetsForExercises(
        exerciseIds: List<Long>,
        templateId: Long?,
        templateName: String
    ): Map<Long, List<WorkoutSetLogEntity>> =
        loadReferenceSets(exerciseIds, templateId?.takeIf { it > 0L }, templateName, evaluated = null)

    private suspend fun loadReferenceSets(
        exerciseIds: List<Long>,
        templateId: Long?,
        templateName: String,
        evaluated: SessionRefRow?,
        performedSetNumbers: Map<Long, Set<Int>>? = null
    ): Map<Long, List<WorkoutSetLogEntity>> {
        val distinctIds = exerciseIds.distinct()
        if (distinctIds.isEmpty()) return emptyMap()
        val referenceSessionIds = sessionDao.getSessionRefsForExercises(distinctIds)
            .groupBy({ it.exerciseId }, { it.session })
            .mapValues { (_, candidates) ->
                selectReferenceSessions(candidates, templateId, templateName, evaluated)
                    .map { it.sessionId }
            }
            .filterValues { it.isNotEmpty() }
        if (referenceSessionIds.isEmpty()) return emptyMap()
        val logs = sessionDao.getSetLogsForSessions(
            sessionIds = referenceSessionIds.values.flatten().distinct(),
            exerciseIds = referenceSessionIds.keys.toList()
        )
        return pickReferenceSets(logs, referenceSessionIds, performedSetNumbers)
    }

    suspend fun saveCompletedWorkout(
        templateId: Long?,
        templateName: String,
        startedAt: Long,
        finishedAt: Long,
        sets: List<WorkoutSetLogEntity>,
        exerciseNotes: Map<Long, String>
    ): Long = db.withTransaction {
        val linkedTemplateId = templateId?.takeIf { it > 0L }
        val completedSets = sets.filter { it.isCompleted }
        val totalVolume = completedSets.sumOf { it.weightKg * it.reps }
        val durationSec = ((finishedAt - startedAt) / 1000L).coerceAtLeast(1L)
        val distinctExercises = completedSets.map { it.exerciseId }.distinct().size

        val sessionId = sessionDao.insertSession(
            WorkoutSessionEntity(
                templateId = linkedTemplateId,
                templateName = templateName,
                startedAt = startedAt,
                finishedAt = finishedAt,
                durationSeconds = durationSec,
                totalVolumeKg = totalVolume,
                totalSets = completedSets.size,
                exerciseCount = distinctExercises
            )
        )

        val logsToInsert = completedSets.map { it.copy(sessionId = sessionId) }
        sessionDao.insertSetLogs(logsToInsert)

        if (linkedTemplateId != null) {
            templateDao.updateLastPerformed(linkedTemplateId, finishedAt)
        }

        exerciseNotes.forEach { (exerciseId, note) ->
            exerciseDao.updateLastNote(exerciseId, note.trim())
        }

        sessionId
    }

    suspend fun getWorkoutSummary(sessionId: Long): WorkoutSummaryData? {
        val data = sessionDao.getSessionWithSets(sessionId) ?: return null
        val session = data.session

        val evaluated = SessionRefRow(
            sessionId = session.id,
            templateId = session.templateId,
            templateName = session.templateName,
            finishedAt = session.finishedAt,
            totalVolumeKg = session.totalVolumeKg
        )

        // Compare total volume against the previous (strictly older) session of the same template
        val volumePercent = if (session.templateId != null && session.totalVolumeKg > 0.0) {
            val prev = selectReferenceSession(
                candidates = sessionDao.getSessionRefsForTemplate(session.templateId, session.templateName),
                templateId = session.templateId,
                templateName = session.templateName,
                evaluated = evaluated
            )
            if (prev != null && prev.totalVolumeKg > 0.0) {
                (((session.totalVolumeKg - prev.totalVolumeKg) / prev.totalVolumeKg) * 100.0).roundToInt()
            } else null
        } else null

        // Detect progressed exercises against that same template's previous performance.
        // All-time records stay global and are computed separately in the Progrès tab.
        val referenceSets = loadReferenceSets(
            exerciseIds = data.sets.map { it.exerciseId },
            templateId = session.templateId,
            templateName = session.templateName,
            evaluated = evaluated,
            performedSetNumbers = performedSetNumbers(data.sets)
        )

        return WorkoutSummaryData(
            session = session,
            sets = data.sets,
            volumeChangePercent = volumePercent,
            progressedExercises = computeProgressedExercises(data.sets, referenceSets)
        )
    }

    suspend fun deleteSession(session: WorkoutSessionEntity) = sessionDao.deleteSession(session)

    // --- Body Check-ins & Weigh-ins ---
    fun observeCheckIns(): Flow<List<BodyCheckInEntity>> = checkInDao.observeAll().distinctUntilChanged()

    suspend fun getCheckIn(id: Long): BodyCheckInEntity? = checkInDao.getById(id)

    private fun resolveWeightInstant(date: LocalDate, createdAtMillis: Long): Instant {
        val zone = ZoneId.systemDefault()
        val createdInstant = Instant.ofEpochMilli(createdAtMillis)
        return if (createdInstant.atZone(zone).toLocalDate() == date) {
            createdInstant
        } else {
            date.atTime(12, 0).atZone(zone).toInstant()
        }
    }

    suspend fun saveQuickWeighIn(
        weightKg: Double,
        note: String = "",
        date: LocalDate = LocalDate.now(),
        syncToHealthConnect: Boolean = true
    ) {
        val epochDay = date.toEpochDay()
        val trimmedNote = note.trim()
        val now = System.currentTimeMillis()
        val existing = checkInDao.getDailyWeighInForDay(epochDay)
        if (existing != null) {
            checkInDao.update(
                existing.copy(
                    weightKg = weightKg,
                    feelingsNote = trimmedNote,
                    createdAt = now
                )
            )
        } else {
            checkInDao.insert(
                BodyCheckInEntity(
                    dateEpochDay = epochDay,
                    createdAt = now,
                    isFullBilan = false,
                    weightKg = weightKg,
                    feelingsNote = trimmedNote
                )
            )
        }
        if (syncToHealthConnect) {
            healthConnect.writeWeight(weightKg, resolveWeightInstant(date, now))
        }
    }

    suspend fun saveCheckIn(checkIn: BodyCheckInEntity): Long {
        val id = if (checkIn.id == 0L) {
            checkInDao.insert(checkIn)
        } else {
            checkInDao.update(checkIn)
            checkIn.id
        }
        checkIn.weightKg?.let { weightKg ->
            val date = LocalDate.ofEpochDay(checkIn.dateEpochDay)
            healthConnect.writeWeight(weightKg, resolveWeightInstant(date, checkIn.createdAt))
        }
        return id
    }

    suspend fun deleteCheckIn(checkIn: BodyCheckInEntity) = checkInDao.delete(checkIn)

    // --- Daily Health (Steps & Sleep via Samsung Health / Health Connect) ---
    fun observeDailyHealth(): Flow<List<DailyHealthLogEntity>> = dailyHealthDao.observeAll().distinctUntilChanged()

    suspend fun saveManualDailyHealth(
        date: LocalDate,
        steps: Int?,
        sleepMinutes: Int?,
        sleepNote: String? = null
    ) {
        val epochDay = date.toEpochDay()
        val existing = dailyHealthDao.getForDay(epochDay)
        val updated = (existing ?: DailyHealthLogEntity(dateEpochDay = epochDay)).copy(
            steps = steps ?: existing?.steps ?: 0,
            sleepMinutes = sleepMinutes ?: existing?.sleepMinutes ?: 0,
            sleepNote = sleepNote ?: existing?.sleepNote ?: "",
            updatedAt = System.currentTimeMillis()
        )
        dailyHealthDao.upsert(updated)
    }

    /**
     * Pulls up to [days] days of daily step counts from Samsung Health via Health Connect
     * and returns a detailed sync report.
     */
    private suspend fun syncStepsHistoryWithReportLocked(
        days: Int = 365,
        historyGrantedOverride: Boolean? = null
    ): StepsSyncReport {
        val history = healthConnect.readDailyStepsHistoryDetailed(days, historyGrantedOverride)
        if (history.stepsByDay.isEmpty()) {
            return StepsSyncReport(
                syncedDays = 0,
                earliestDate = null,
                rawRecordsFound = history.rawRecordsFound,
                historyPermissionGranted = history.historyPermissionGranted,
                isTruncated = history.isTruncated
            )
        }

        val positiveEntries = history.stepsByDay.entries.filter { it.value > 0 }
        if (positiveEntries.isNotEmpty()) {
            val minDay = positiveEntries.minOf { it.key.toEpochDay() }
            val maxDay = positiveEntries.maxOf { it.key.toEpochDay() }
            val now = System.currentTimeMillis()
            db.withTransaction {
                val existingByDay = dailyHealthDao.getRange(minDay, maxDay).associateBy { it.dateEpochDay }
                val toUpsert = ArrayList<DailyHealthLogEntity>(positiveEntries.size)
                for ((date, steps) in positiveEntries) {
                    val epochDay = date.toEpochDay()
                    val existing = existingByDay[epochDay]
                    if (existing != null && existing.steps == steps && existing.syncedFromHealthConnect) {
                        continue
                    }
                    toUpsert.add(
                        (existing ?: DailyHealthLogEntity(dateEpochDay = epochDay)).copy(
                            steps = steps,
                            syncedFromHealthConnect = true,
                            updatedAt = now
                        )
                    )
                }
                if (toUpsert.isNotEmpty()) {
                    dailyHealthDao.upsertAll(toUpsert)
                }
            }
        }
        return StepsSyncReport(
            syncedDays = history.stepsByDay.size,
            earliestDate = history.earliestDate,
            rawRecordsFound = history.rawRecordsFound,
            historyPermissionGranted = history.historyPermissionGranted,
            isTruncated = history.isTruncated
        )
    }

    suspend fun syncStepsHistoryWithReport(days: Int = 365): StepsSyncReport {
        if (!healthSyncMutex.tryLock()) {
            return StepsSyncReport(0, null, 0, false)
        }
        return try {
            val snapshot = healthConnect.getPermissionsSnapshot()
            if (!snapshot.canReadSteps) {
                return StepsSyncReport(0, null, 0, false)
            }
            syncStepsHistoryWithReportLocked(days, historyGrantedOverride = snapshot.hasHistoryPermission)
        } finally {
            healthSyncMutex.unlock()
        }
    }

    /**
     * Pulls up to [days] days of daily step counts from Samsung Health via Health Connect.
     * Uses aggregateGroupByPeriod in chunks so a full year syncs quickly.
     */
    suspend fun syncStepsHistoryFromHealthConnect(days: Int = 365): Boolean {
        return syncStepsHistoryWithReport(days).syncedDays > 0
    }

    /**
     * Imports historical daily step counts parsed from a Samsung Health export (CSV/ZIP/folder).
     * Preserves existing positive Health Connect entries while filling missing/empty days.
     */
    suspend fun importSamsungHealthSteps(stepsByDay: Map<LocalDate, Int>): Int {
        val positiveEntries = stepsByDay.entries.filter { it.value > 0 }
        if (positiveEntries.isEmpty()) return 0
        val minDay = positiveEntries.minOf { it.key.toEpochDay() }
        val maxDay = positiveEntries.maxOf { it.key.toEpochDay() }
        val now = System.currentTimeMillis()
        var importedCount = 0
        db.withTransaction {
            val existingByDay = dailyHealthDao.getRange(minDay, maxDay).associateBy { it.dateEpochDay }
            val toUpsert = ArrayList<DailyHealthLogEntity>()
            for ((date, steps) in positiveEntries) {
                val epochDay = date.toEpochDay()
                val existing = existingByDay[epochDay]
                if (existing == null || existing.steps <= 0 || !existing.syncedFromHealthConnect) {
                    toUpsert.add(
                        (existing ?: DailyHealthLogEntity(dateEpochDay = epochDay)).copy(
                            steps = steps,
                            syncedFromHealthConnect = true,
                            updatedAt = now
                        )
                    )
                    importedCount++
                }
            }
            if (toUpsert.isNotEmpty()) {
                dailyHealthDao.upsertAll(toUpsert)
            }
        }
        return importedCount
    }

    /**
     * Pulls Steps (optionally full 365d history), Sleep (+ stages), and recent Weights from Samsung Health via Health Connect.
     * Returns true if at least one record was synced.
     */
    suspend fun syncFromHealthConnect(
        days: Int = 14,
        syncFullStepsHistory: Boolean = true
    ): Boolean {
        if (!healthSyncMutex.tryLock()) return false
        return try {
            val snapshot = healthConnect.getPermissionsSnapshot()
            if (!snapshot.hasAnyRead) return false

            val didFullStepsSync = snapshot.canReadSteps && syncFullStepsHistory
            var syncedAny = if (didFullStepsSync) {
                syncStepsHistoryWithReportLocked(
                    days = days.coerceAtLeast(365),
                    historyGrantedOverride = snapshot.hasHistoryPermission
                ).syncedDays > 0
            } else {
                false
            }

            val needRecentSteps = snapshot.canReadSteps && !didFullStepsSync
            if (needRecentSteps || snapshot.canReadSleep) {
                val dailyData = healthConnect.readRecentDailyHealth(
                    days = days,
                    includeSteps = needRecentSteps,
                    includeSleep = snapshot.canReadSleep
                ).filter { it.steps > 0 || it.sleepMinutes > 0 }

                if (dailyData.isNotEmpty()) {
                    val minDay = dailyData.minOf { it.date.toEpochDay() }
                    val maxDay = dailyData.maxOf { it.date.toEpochDay() }
                    val now = System.currentTimeMillis()
                    db.withTransaction {
                        val existingByDay = dailyHealthDao.getRange(minDay, maxDay).associateBy { it.dateEpochDay }
                        val toUpsert = ArrayList<DailyHealthLogEntity>(dailyData.size)
                        for (day in dailyData) {
                            val epochDay = day.date.toEpochDay()
                            val existing = existingByDay[epochDay]
                            val newSteps = if (day.steps > 0) day.steps else (existing?.steps ?: 0)
                            val newSleep = if (day.sleepMinutes > 0) day.sleepMinutes else (existing?.sleepMinutes ?: 0)
                            val newDeep = if (day.deepSleepMinutes > 0) day.deepSleepMinutes else (existing?.deepSleepMinutes ?: 0)
                            val newRem = if (day.remSleepMinutes > 0) day.remSleepMinutes else (existing?.remSleepMinutes ?: 0)
                            val newLight = if (day.lightSleepMinutes > 0) day.lightSleepMinutes else (existing?.lightSleepMinutes ?: 0)
                            val changed = existing == null ||
                                existing.steps != newSteps ||
                                existing.sleepMinutes != newSleep ||
                                existing.deepSleepMinutes != newDeep ||
                                existing.remSleepMinutes != newRem ||
                                existing.lightSleepMinutes != newLight ||
                                !existing.syncedFromHealthConnect
                            if (changed) {
                                toUpsert.add(
                                    DailyHealthLogEntity(
                                        dateEpochDay = epochDay,
                                        steps = newSteps,
                                        sleepMinutes = newSleep,
                                        deepSleepMinutes = newDeep,
                                        remSleepMinutes = newRem,
                                        lightSleepMinutes = newLight,
                                        sleepNote = existing?.sleepNote ?: "",
                                        syncedFromHealthConnect = true,
                                        updatedAt = now
                                    )
                                )
                            }
                        }
                        if (toUpsert.isNotEmpty()) {
                            dailyHealthDao.upsertAll(toUpsert)
                            syncedAny = true
                        }
                    }
                }
            }

            // Also import Samsung Health weight records if permitted and no local entry exists on that day
            if (snapshot.canReadWeight) {
                val weights = healthConnect.readRecentWeights(days)
                if (weights.isNotEmpty()) {
                    val minDay = weights.minOf { it.date.toEpochDay() }
                    val maxDay = weights.maxOf { it.date.toEpochDay() }
                    db.withTransaction {
                        val toInsert = selectWeighInsToImport(
                            entries = weights,
                            daysWithWeight = checkInDao.getDaysWithWeightInRange(minDay, maxDay).toSet()
                        )
                        if (toInsert.isNotEmpty()) {
                            checkInDao.insertAll(toInsert)
                            syncedAny = true
                        }
                    }
                }
            }

            syncedAny
        } finally {
            healthSyncMutex.unlock()
        }
    }
}
