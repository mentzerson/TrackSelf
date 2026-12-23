package com.trackself.app.data.backup

import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.TemplateExerciseEntity
import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.db.WorkoutTemplateEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test(expected = IllegalArgumentException::class)
    fun validateBackupIntegrityRejectsOrphanSetLogExerciseId() {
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
                    exerciseName = "Unknown",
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
