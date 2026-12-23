package com.trackself.app.debug

import androidx.room.withTransaction
import com.trackself.app.data.db.TrackSelfDatabase
import com.trackself.app.data.repository.TrackSelfRepository
import java.time.ZonedDateTime

/** Test data loader of the debug build. Keep the public symbols in sync with the `src/release` stub. */
object DebugSeedTools {
    const val isAvailable: Boolean = true

    /**
     * Replaces all user data with [buildDebugDataset], atomically: a failure leaves the database
     * untouched.
     *
     * Weigh-ins go straight to the DAO. Never use `saveQuickWeighIn` / `saveCheckIn` here: they also
     * write to Health Connect, which is shared with the Release app installed on the same phone.
     */
    suspend fun seedTestData(db: TrackSelfDatabase, repository: TrackSelfRepository) {
        repository.ensureSeeded()
        val dataset = buildDebugDataset(ZonedDateTime.now())
        // Same lock ordering as the backup import: seedMutex, then the transaction.
        TrackSelfDatabase.withSeedLock {
            db.withTransaction {
                // Resolved before any deletion, in case a catalog exercise was renamed or removed.
                val exerciseIds = DebugExercise.entries.associateWith { exercise ->
                    val found = db.exerciseDao()
                        .findByNameAndGroup(exercise.catalogName, exercise.muscleGroup)
                    checkNotNull(found) { "exercice « ${exercise.catalogName} » introuvable" }.id
                }
                deleteUserData(db)

                val templateIds = dataset.templates.associate { template ->
                    template.name to repository.saveTemplate(
                        existingId = null,
                        name = template.name,
                        exercises = template.toDrafts(exerciseIds)
                    )
                }
                dataset.sessions.forEach { session ->
                    repository.saveCompletedWorkout(
                        templateId = templateIds.getValue(session.templateName),
                        templateName = session.templateName,
                        startedAt = session.startedAt,
                        finishedAt = session.finishedAt,
                        sets = session.toSetLogs(exerciseIds),
                        exerciseNotes = emptyMap()
                    )
                }
                db.bodyCheckInDao().insertAll(dataset.checkIns)
                db.dailyHealthDao().upsertAll(dataset.healthLogs)
            }
        }
    }

    /** Empties sessions, templates, check-ins and health logs. Exercises and preferences are kept. */
    suspend fun clearUserData(db: TrackSelfDatabase) {
        db.withTransaction { deleteUserData(db) }
    }

    private suspend fun deleteUserData(db: TrackSelfDatabase) {
        db.workoutSessionDao().deleteAllSessions()
        db.workoutTemplateDao().deleteAllTemplates()
        db.bodyCheckInDao().deleteAll()
        db.dailyHealthDao().deleteAll()
    }
}
