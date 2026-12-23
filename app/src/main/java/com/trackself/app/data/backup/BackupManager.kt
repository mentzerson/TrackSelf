package com.trackself.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.TemplateExerciseEntity
import com.trackself.app.data.db.TrackSelfDatabase
import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.db.WorkoutTemplateEntity
import com.trackself.app.util.PhotoStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream

private const val MAX_BACKUP_BYTES = 32 * 1024 * 1024

internal fun readBoundedBackupText(input: InputStream, maxBytes: Int = MAX_BACKUP_BYTES): String {
    val buffer = ByteArray(8192)
    val output = ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) {
            throw IllegalArgumentException(
                "Le fichier de sauvegarde dépasse la taille maximale autorisée (${maxBytes / (1024 * 1024)} Mo)."
            )
        }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
}

internal fun sanitizeFiniteDouble(value: Double?): Double? =
    value?.takeIf { it.isFinite() }

internal const val INVALID_BACKUP_MESSAGE = "Fichier de sauvegarde TrackSelf invalide ou incompatible."

private val SUPPORTED_BACKUP_VERSIONS = setOf(1)

/** Written by every version since v1.0.0, even when empty. */
internal val REQUIRED_BACKUP_ARRAYS = listOf(
    "exercises",
    "templates",
    "templateExercises",
    "sessions",
    "setLogs",
    "checkIns",
    "healthLogs"
)

/**
 * Rejects any JSON that is not a TrackSelf backup: a missing array must never be read as an empty
 * one, since importing replaces all the local data. [version] is the raw JSON value.
 */
internal fun requireTrackSelfBackup(version: Any?, isArray: (key: String) -> Boolean) {
    val isSupported = version is Int && version in SUPPORTED_BACKUP_VERSIONS
    require(isSupported && REQUIRED_BACKUP_ARRAYS.all(isArray)) { INVALID_BACKUP_MESSAGE }
}

/**
 * Highest id of a deleted exercise still referenced by past sets, when it is above every existing
 * exercise. SQLite would otherwise give it to the next exercise created on a fresh install, which
 * would inherit that history.
 */
internal fun orphanExerciseIdToReserve(
    exercises: List<ExerciseEntity>,
    setLogs: List<WorkoutSetLogEntity>
): Long? {
    val highestExerciseId = exercises.maxOfOrNull { it.id } ?: 0L
    return setLogs.maxOfOrNull { it.exerciseId }?.takeIf { it > highestExerciseId }
}

/** Sets may reference a deleted exercise: they carry their own name and muscle group. */
internal fun validateBackupIntegrity(
    exercises: List<ExerciseEntity>,
    templates: List<WorkoutTemplateEntity>,
    templateExercises: List<TemplateExerciseEntity>,
    sessions: List<WorkoutSessionEntity>,
    setLogs: List<WorkoutSetLogEntity>
) {
    val exerciseIds = exercises.map { it.id }.toSet()
    val templateIds = templates.map { it.id }.toSet()
    val sessionIds = sessions.map { it.id }.toSet()

    templateExercises.forEach { te ->
        if (te.templateId !in templateIds) {
            throw IllegalArgumentException(
                "Sauvegarde invalide : modèle introuvable (templateId=${te.templateId})."
            )
        }
        if (te.exerciseId !in exerciseIds) {
            throw IllegalArgumentException(
                "Sauvegarde invalide : exercice introuvable (exerciseId=${te.exerciseId})."
            )
        }
    }

    sessions.forEach { s ->
        if (s.templateId != null && s.templateId !in templateIds) {
            throw IllegalArgumentException(
                "Sauvegarde invalide : séance liée à un modèle introuvable (templateId=${s.templateId})."
            )
        }
    }

    setLogs.forEach { l ->
        if (l.sessionId !in sessionIds) {
            throw IllegalArgumentException(
                "Sauvegarde invalide : série liée à une séance introuvable (sessionId=${l.sessionId})."
            )
        }
    }
}

/**
 * Simple, dependency-free JSON export & import of the entire TrackSelf database.
 * Useful before reinstalling or migrating to a new Android phone!
 */
class BackupManager(
    private val context: Context,
    private val db: TrackSelfDatabase,
    private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val operationMutex = Mutex()
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun launchExport(uri: Uri, onResult: (Result<Int>) -> Unit) {
        appScope.launch {
            val result = exportToUri(uri)
            withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    fun launchImport(uri: Uri, onResult: (Result<Int>) -> Unit) {
        appScope.launch {
            val result = importFromUri(uri)
            withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        if (!operationMutex.tryLock()) {
            return@withContext Result.failure(
                IllegalStateException("Une opération de sauvegarde est déjà en cours.")
            )
        }
        try {
            _isBusy.value = true
            runCatching {
            val exercises = db.exerciseDao().getAll()
            val templates = db.workoutTemplateDao().getAllTemplates()
            val templateExercises = db.workoutTemplateDao().getAllTemplateExercises()
            val sessions = db.workoutSessionDao().getAllSessions()
            val setLogs = db.workoutSessionDao().getAllSetLogs()
            val checkIns = db.bodyCheckInDao().getAll()
            val healthLogs = db.dailyHealthDao().getAll()

            val root = JSONObject().apply {
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())

                put("exercises", JSONArray().apply {
                    exercises.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("name", e.name)
                            put("muscleGroup", e.muscleGroup)
                            put("subMuscle", e.subMuscle)
                            put("isBase", e.isBase)
                            put("isCardio", e.isCardio)
                            put("lastNote", e.lastNote)
                        })
                    }
                })

                put("templates", JSONArray().apply {
                    templates.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("name", t.name)
                            put("sortOrder", t.sortOrder)
                            if (t.lastPerformedAt != null) put("lastPerformedAt", t.lastPerformedAt)
                            put("isArchived", t.isArchived)
                        })
                    }
                })

                put("templateExercises", JSONArray().apply {
                    templateExercises.forEach { te ->
                        put(JSONObject().apply {
                            put("id", te.id)
                            put("templateId", te.templateId)
                            put("exerciseId", te.exerciseId)
                            put("sortOrder", te.sortOrder)
                            put("targetSets", te.targetSets)
                            put("targetRepRange", te.targetRepRange)
                            put("restSeconds", te.restSeconds)
                        })
                    }
                })

                put("sessions", JSONArray().apply {
                    sessions.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id)
                            if (s.templateId != null) put("templateId", s.templateId)
                            put("templateName", s.templateName)
                            put("startedAt", s.startedAt)
                            put("finishedAt", s.finishedAt)
                            put("durationSeconds", s.durationSeconds)
                            put("totalVolumeKg", s.totalVolumeKg)
                            put("totalSets", s.totalSets)
                            put("exerciseCount", s.exerciseCount)
                            put("notes", s.notes)
                        })
                    }
                })

                put("setLogs", JSONArray().apply {
                    setLogs.forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id)
                            put("sessionId", l.sessionId)
                            put("exerciseId", l.exerciseId)
                            put("exerciseName", l.exerciseName)
                            put("muscleGroup", l.muscleGroup)
                            put("setNumber", l.setNumber)
                            put("weightKg", l.weightKg)
                            put("reps", l.reps)
                            put("isCompleted", l.isCompleted)
                            put("loggedAt", l.loggedAt)
                        })
                    }
                })

                put("checkIns", JSONArray().apply {
                    checkIns.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("dateEpochDay", c.dateEpochDay)
                            put("createdAt", c.createdAt)
                            put("isFullBilan", c.isFullBilan)
                            c.weightKg?.let { put("weightKg", it) }
                            c.neckCm?.let { put("neckCm", it) }
                            c.shouldersCm?.let { put("shouldersCm", it) }
                            c.chestCm?.let { put("chestCm", it) }
                            c.waistCm?.let { put("waistCm", it) }
                            c.hipsCm?.let { put("hipsCm", it) }
                            c.armLeftCm?.let { put("armLeftCm", it) }
                            c.armRightCm?.let { put("armRightCm", it) }
                            c.thighLeftCm?.let { put("thighLeftCm", it) }
                            c.thighRightCm?.let { put("thighRightCm", it) }
                            c.calvesCm?.let { put("calvesCm", it) }
                            c.photoFrontPath?.let { put("photoFrontPath", it) }
                            c.photoSidePath?.let { put("photoSidePath", it) }
                            c.photoBackPath?.let { put("photoBackPath", it) }
                            c.energyScore?.let { put("energyScore", it) }
                            c.sleepQualityScore?.let { put("sleepQualityScore", it) }
                            c.stressScore?.let { put("stressScore", it) }
                            c.recoveryScore?.let { put("recoveryScore", it) }
                            put("moodTag", c.moodTag)
                            put("feelingsNote", c.feelingsNote)
                        })
                    }
                })

                put("healthLogs", JSONArray().apply {
                    healthLogs.forEach { h ->
                        put(JSONObject().apply {
                            put("dateEpochDay", h.dateEpochDay)
                            put("steps", h.steps)
                            put("sleepMinutes", h.sleepMinutes)
                            put("deepSleepMinutes", h.deepSleepMinutes)
                            put("remSleepMinutes", h.remSleepMinutes)
                            put("lightSleepMinutes", h.lightSleepMinutes)
                            put("sleepNote", h.sleepNote)
                            put("syncedFromHealthConnect", h.syncedFromHealthConnect)
                            put("updatedAt", h.updatedAt)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(root.toString())
                }
            } ?: error("Impossible d'ouvrir le fichier en écriture")

            sessions.size + checkIns.size + healthLogs.size
            }
        } finally {
            _isBusy.value = false
            operationMutex.unlock()
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        if (!operationMutex.tryLock()) {
            return@withContext Result.failure(
                IllegalStateException("Une opération de sauvegarde est déjà en cours.")
            )
        }
        try {
            _isBusy.value = true
            runCatching {
                val content = context.contentResolver.openInputStream(uri)?.use {
                    readBoundedBackupText(it)
                } ?: error("Impossible de lire le fichier")

                val root = JSONObject(content)
                requireTrackSelfBackup(
                    version = root.opt("version"),
                    isArray = { key -> root.opt(key) is JSONArray }
                )

                val exercises = root.optJSONArray("exercises").toList { o ->
                    ExerciseEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        muscleGroup = o.getString("muscleGroup"),
                        subMuscle = o.optString("subMuscle", ""),
                        isBase = o.optBoolean("isBase", false),
                        isCardio = o.optBoolean("isCardio", false),
                        lastNote = o.optString("lastNote", "")
                    )
                }

                val templates = root.optJSONArray("templates").toList { o ->
                    WorkoutTemplateEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        sortOrder = o.optInt("sortOrder", 0),
                        lastPerformedAt = if (o.has("lastPerformedAt") && !o.isNull("lastPerformedAt")) o.getLong("lastPerformedAt") else null,
                        isArchived = o.optBoolean("isArchived", false)
                    )
                }

                val templateExercises = root.optJSONArray("templateExercises").toList { o ->
                    TemplateExerciseEntity(
                        id = o.getLong("id"),
                        templateId = o.getLong("templateId"),
                        exerciseId = o.getLong("exerciseId"),
                        sortOrder = o.optInt("sortOrder", 0),
                        targetSets = o.optInt("targetSets", 3),
                        targetRepRange = o.optString("targetRepRange", "8-12"),
                        restSeconds = o.optInt("restSeconds", 150)
                    )
                }

                val sessions = root.optJSONArray("sessions").toList { o ->
                    WorkoutSessionEntity(
                        id = o.getLong("id"),
                        templateId = if (o.has("templateId") && !o.isNull("templateId")) o.getLong("templateId") else null,
                        templateName = o.getString("templateName"),
                        startedAt = o.getLong("startedAt"),
                        finishedAt = o.getLong("finishedAt"),
                        durationSeconds = o.getLong("durationSeconds"),
                        totalVolumeKg = o.optDouble("totalVolumeKg").takeIf { it.isFinite() } ?: 0.0,
                        totalSets = o.getInt("totalSets"),
                        exerciseCount = o.getInt("exerciseCount"),
                        notes = o.optString("notes", "")
                    )
                }

                val setLogs = root.optJSONArray("setLogs").toList { o ->
                    WorkoutSetLogEntity(
                        id = o.getLong("id"),
                        sessionId = o.getLong("sessionId"),
                        exerciseId = o.getLong("exerciseId"),
                        exerciseName = o.getString("exerciseName"),
                        muscleGroup = o.getString("muscleGroup"),
                        setNumber = o.getInt("setNumber"),
                        weightKg = o.optDouble("weightKg").takeIf { it.isFinite() } ?: 0.0,
                        reps = o.getInt("reps"),
                        isCompleted = o.optBoolean("isCompleted", true),
                        loggedAt = o.getLong("loggedAt")
                    )
                }

                val checkIns = root.optJSONArray("checkIns").toList { o ->
                    BodyCheckInEntity(
                        id = o.getLong("id"),
                        dateEpochDay = o.getLong("dateEpochDay"),
                        createdAt = o.getLong("createdAt"),
                        isFullBilan = o.optBoolean("isFullBilan", false),
                        weightKg = o.optNullableDouble("weightKg"),
                        neckCm = o.optNullableDouble("neckCm"),
                        shouldersCm = o.optNullableDouble("shouldersCm"),
                        chestCm = o.optNullableDouble("chestCm"),
                        waistCm = o.optNullableDouble("waistCm"),
                        hipsCm = o.optNullableDouble("hipsCm"),
                        armLeftCm = o.optNullableDouble("armLeftCm"),
                        armRightCm = o.optNullableDouble("armRightCm"),
                        thighLeftCm = o.optNullableDouble("thighLeftCm"),
                        thighRightCm = o.optNullableDouble("thighRightCm"),
                        calvesCm = o.optNullableDouble("calvesCm"),
                        photoFrontPath = o.optNullableString("photoFrontPath")?.takeIf { PhotoStorage.isSafePhotoFileName(it) },
                        photoSidePath = o.optNullableString("photoSidePath")?.takeIf { PhotoStorage.isSafePhotoFileName(it) },
                        photoBackPath = o.optNullableString("photoBackPath")?.takeIf { PhotoStorage.isSafePhotoFileName(it) },
                        energyScore = o.optNullableInt("energyScore"),
                        sleepQualityScore = o.optNullableInt("sleepQualityScore"),
                        stressScore = o.optNullableInt("stressScore"),
                        recoveryScore = o.optNullableInt("recoveryScore"),
                        moodTag = o.optString("moodTag", ""),
                        feelingsNote = o.optString("feelingsNote", "")
                    )
                }

                val healthLogs = root.optJSONArray("healthLogs").toList { o ->
                    DailyHealthLogEntity(
                        dateEpochDay = o.getLong("dateEpochDay"),
                        steps = o.optInt("steps", 0),
                        sleepMinutes = o.optInt("sleepMinutes", 0),
                        deepSleepMinutes = o.optInt("deepSleepMinutes", 0),
                        remSleepMinutes = o.optInt("remSleepMinutes", 0),
                        lightSleepMinutes = o.optInt("lightSleepMinutes", 0),
                        sleepNote = o.optString("sleepNote", ""),
                        syncedFromHealthConnect = o.optBoolean("syncedFromHealthConnect", false),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                }

                validateBackupIntegrity(
                    exercises = exercises,
                    templates = templates,
                    templateExercises = templateExercises,
                    sessions = sessions,
                    setLogs = setLogs
                )

                // Replace data atomically inside a single transaction.
                // Lock ordering is always seedMutex -> db.withTransaction to avoid AB-BA deadlocks.
                TrackSelfDatabase.withSeedLock {
                    db.withTransaction {
                        db.workoutSessionDao().deleteAllSessions()
                        db.workoutTemplateDao().deleteAllTemplates()
                        db.exerciseDao().deleteAll()
                        db.bodyCheckInDao().deleteAll()
                        db.dailyHealthDao().deleteAll()

                        if (exercises.isNotEmpty()) db.exerciseDao().insertAll(exercises)
                        orphanExerciseIdToReserve(exercises, setLogs)?.let { id ->
                            // AUTOINCREMENT never reuses an id that has been inserted once
                            db.exerciseDao().insert(ExerciseEntity(id = id, name = "", muscleGroup = ""))
                            db.exerciseDao().deleteByIds(listOf(id))
                        }
                        if (templates.isNotEmpty()) db.workoutTemplateDao().insertTemplates(templates)
                        if (templateExercises.isNotEmpty()) db.workoutTemplateDao().insertTemplateExercises(templateExercises)
                        if (sessions.isNotEmpty()) db.workoutSessionDao().insertSessions(sessions)
                        if (setLogs.isNotEmpty()) db.workoutSessionDao().insertSetLogs(setLogs)
                        if (checkIns.isNotEmpty()) db.bodyCheckInDao().insertAll(checkIns)
                        if (healthLogs.isNotEmpty()) db.dailyHealthDao().upsertAll(healthLogs)

                        TrackSelfDatabase.deduplicateExercisesLocked(db)
                    }
                }

                sessions.size + checkIns.size + healthLogs.size
            }.recoverCatching { error ->
                // Not JSON, or an entry without a mandatory field: nothing was written yet
                throw if (error is JSONException) IllegalArgumentException(INVALID_BACKUP_MESSAGE, error) else error
            }
        } finally {
            _isBusy.value = false
            operationMutex.unlock()
        }
    }

    private fun <T> JSONArray?.toList(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return List(length()) { idx -> mapper(getJSONObject(idx)) }
    }

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) sanitizeFiniteDouble(optDouble(key)) else null

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null
}
