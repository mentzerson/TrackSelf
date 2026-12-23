package com.trackself.app.data.backup

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.TemplateExerciseEntity
import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.db.WorkoutTemplateEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream

class BackupManagerTest {

    private val exercise = ExerciseEntity(id = 1L, name = "Squat", muscleGroup = "Jambes")
    private val template = WorkoutTemplateEntity(id = 10L, name = "Legs")
    private val session = WorkoutSessionEntity(
        id = 100L,
        templateId = 10L,
        templateName = "Legs",
        startedAt = 1000L,
        finishedAt = 2000L,
        durationSeconds = 1L,
        totalVolumeKg = 500.0,
        totalSets = 1,
        exerciseCount = 1
    )

    @Test
    fun validateBackupIntegrityAcceptsConsistentReferences() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = listOf(template),
            templateExercises = listOf(
                TemplateExerciseEntity(
                    id = 1L,
                    templateId = 10L,
                    exerciseId = 1L,
                    sortOrder = 0,
                    targetSets = 3,
                    targetRepRange = "8-12",
                    restSeconds = 120
                )
            ),
            sessions = listOf(session),
            setLogs = listOf(
                WorkoutSetLogEntity(
                    id = 1L,
                    sessionId = 100L,
                    exerciseId = 1L,
                    exerciseName = "Squat",
                    muscleGroup = "Jambes",
                    setNumber = 1,
                    weightKg = 100.0,
                    reps = 5,
                    isCompleted = true,
                    loggedAt = 1500L
                )
            )
        )
    }

    @Test
    fun validateBackupIntegrityAcceptsASessionWithoutTemplate() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = emptyList(),
            templateExercises = emptyList(),
            sessions = listOf(session.copy(templateId = null, templateName = "Séance libre")),
            setLogs = emptyList()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun validateBackupIntegrityRejectsOrphanTemplateExerciseTemplateId() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = listOf(template),
            templateExercises = listOf(
                TemplateExerciseEntity(
                    id = 1L,
                    templateId = 999L,
                    exerciseId = 1L,
                    sortOrder = 0,
                    targetSets = 3,
                    targetRepRange = "8-12",
                    restSeconds = 120
                )
            ),
            sessions = emptyList(),
            setLogs = emptyList()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun validateBackupIntegrityRejectsOrphanSessionTemplateId() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = listOf(template),
            templateExercises = emptyList(),
            sessions = listOf(session.copy(templateId = 999L)),
            setLogs = emptyList()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun validateBackupIntegrityRejectsOrphanSetLogSessionId() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = listOf(template),
            templateExercises = emptyList(),
            sessions = listOf(session),
            setLogs = listOf(
                WorkoutSetLogEntity(
                    id = 1L,
                    sessionId = 999L,
                    exerciseId = 1L,
                    exerciseName = "Squat",
                    muscleGroup = "Jambes",
                    setNumber = 1,
                    weightKg = 100.0,
                    reps = 5,
                    isCompleted = true,
                    loggedAt = 1500L
                )
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun validateBackupIntegrityRejectsOrphanTemplateExerciseExerciseId() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = listOf(template),
            templateExercises = listOf(
                TemplateExerciseEntity(
                    id = 1L,
                    templateId = 10L,
                    exerciseId = 999L,
                    sortOrder = 0,
                    targetSets = 3,
                    targetRepRange = "8-12",
                    restSeconds = 120
                )
            ),
            sessions = emptyList(),
            setLogs = emptyList()
        )
    }

    @Test
    fun validateBackupIntegrityAcceptsSetLogsOfADeletedExercise() {
        validateBackupIntegrity(
            exercises = listOf(exercise),
            templates = listOf(template),
            templateExercises = emptyList(),
            sessions = listOf(session),
            setLogs = listOf(
                WorkoutSetLogEntity(
                    id = 1L,
                    sessionId = 100L,
                    exerciseId = 999L,
                    exerciseName = "Exercice supprimé",
                    muscleGroup = "Jambes",
                    setNumber = 1,
                    weightKg = 50.0,
                    reps = 10,
                    isCompleted = true,
                    loggedAt = 1500L
                )
            )
        )
    }

    private fun requireBackup(root: Map<String, Any?>) =
        requireTrackSelfBackup(version = root["version"], isArray = { root[it] is List<*> })

    private fun assertRejected(root: Map<String, Any?>) {
        val error = assertThrows(IllegalArgumentException::class.java) { requireBackup(root) }
        assertEquals(INVALID_BACKUP_MESSAGE, error.message)
    }

    private val validRoot: Map<String, Any?> =
        REQUIRED_BACKUP_ARRAYS.associateWith { emptyList<Any>() } + ("version" to 1)

    @Test
    fun requireTrackSelfBackupAcceptsACompleteBackupEvenEmpty() {
        requireBackup(validRoot)
        requireBackup(validRoot + ("exportedAt" to 1_700_000_000_000L))
    }

    @Test
    fun requireTrackSelfBackupRejectsForeignJson() {
        assertRejected(emptyMap())
        assertRejected(mapOf("foo" to "bar"))
        assertRejected(mapOf("version" to 1))
    }

    @Test
    fun requireTrackSelfBackupRejectsMissingOrUnsupportedVersion() {
        assertRejected(validRoot - "version")
        listOf(null, "1", 1.0, 0, 2, true).forEach { assertRejected(validRoot + ("version" to it)) }
    }

    @Test
    fun requireTrackSelfBackupRejectsEachMissingOrMistypedArray() {
        assertEquals(7, REQUIRED_BACKUP_ARRAYS.size)
        REQUIRED_BACKUP_ARRAYS.forEach { key ->
            assertRejected(validRoot - key)
            assertRejected(validRoot + (key to "[]"))
            assertRejected(validRoot + (key to null))
        }
    }

    @Test
    fun orphanExerciseIdIsReservedOnlyAboveExistingExercises() {
        fun log(exerciseId: Long) = WorkoutSetLogEntity(
            sessionId = 100L, exerciseId = exerciseId, exerciseName = "X", muscleGroup = "Dos",
            setNumber = 1, weightKg = 10.0, reps = 5, loggedAt = 1L
        )
        val exercises = listOf(exercise, exercise.copy(id = 50L, name = "Tirage"))
        assertNull(orphanExerciseIdToReserve(exercises, emptyList()))
        assertNull(orphanExerciseIdToReserve(exercises, listOf(log(1L), log(50L), log(30L))))
        assertEquals(60L, orphanExerciseIdToReserve(exercises, listOf(log(1L), log(60L), log(55L))))
        assertEquals(3L, orphanExerciseIdToReserve(emptyList(), listOf(log(3L))))
    }

    @Test
    fun sanitizeFiniteDoubleHandlesNullAndNonFiniteValues() {
        assertNull(sanitizeFiniteDouble(null))
        assertNull(sanitizeFiniteDouble(Double.NaN))
        assertNull(sanitizeFiniteDouble(Double.POSITIVE_INFINITY))
        assertNull(sanitizeFiniteDouble(Double.NEGATIVE_INFINITY))
        assertEquals(72.5, sanitizeFiniteDouble(72.5))
    }

    @Test
    fun readBoundedBackupTextReadsWithinLimit() {
        val sample = "{\"version\":1}"
        val result = readBoundedBackupText(ByteArrayInputStream(sample.toByteArray(Charsets.UTF_8)), maxBytes = 64)
        assertEquals(sample, result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun readBoundedBackupTextRejectsOversizedStream() {
        val data = ByteArray(128) { 'a'.code.toByte() }
        readBoundedBackupText(ByteArrayInputStream(data), maxBytes = 64)
    }
}
