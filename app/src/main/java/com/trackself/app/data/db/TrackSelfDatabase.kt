package com.trackself.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetLogEntity::class,
        BodyCheckInEntity::class,
        DailyHealthLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TrackSelfDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutTemplateDao(): WorkoutTemplateDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
    abstract fun bodyCheckInDao(): BodyCheckInDao
    abstract fun dailyHealthDao(): DailyHealthDao

    companion object {
        @Volatile
        private var INSTANCE: TrackSelfDatabase? = null

        private val seedMutex = Mutex()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN subMuscle TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_templates ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_set_logs_exerciseId_loggedAt` ON `workout_set_logs` (`exerciseId`, `loggedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_templateId_finishedAt` ON `workout_sessions` (`templateId`, `finishedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_finishedAt` ON `workout_sessions` (`finishedAt`)")
            }
        }

        fun getInstance(context: Context): TrackSelfDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): TrackSelfDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                TrackSelfDatabase::class.java,
                "trackself.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
        }

        suspend fun seedInitialData(db: TrackSelfDatabase) = seedMutex.withLock {
            db.withTransaction {
                val exerciseDao = db.exerciseDao()
                if (exerciseDao.count() == 0) {
                    exerciseDao.insertAll(ExerciseSeedData.defaultExercises())
                } else {
                    deduplicateExercisesLocked(db)
                }
            }
        }

        internal suspend fun <T> withSeedLock(block: suspend () -> T): T =
            seedMutex.withLock { block() }

        suspend fun deduplicateExercises(db: TrackSelfDatabase) = seedMutex.withLock {
            db.withTransaction {
                deduplicateExercisesLocked(db)
            }
        }

        internal suspend fun deduplicateExercisesLocked(db: TrackSelfDatabase) {
            val exerciseDao = db.exerciseDao()
            val templateDao = db.workoutTemplateDao()
            val sessionDao = db.workoutSessionDao()

            val allExercises = exerciseDao.getAll()
            val groups = allExercises.groupBy {
                it.name.trim().lowercase() to it.muscleGroup.trim().lowercase()
            }

            for ((_, group) in groups) {
                if (group.size <= 1) continue
                val sorted = group.sortedBy { it.id }
                val keep = sorted.first()
                val duplicates = sorted.drop(1)

                val mergedSubMuscle = keep.subMuscle.ifBlank {
                    duplicates.firstOrNull { it.subMuscle.isNotBlank() }?.subMuscle ?: ""
                }
                val mergedNote = keep.lastNote.ifBlank {
                    duplicates.firstOrNull { it.lastNote.isNotBlank() }?.lastNote ?: ""
                }
                val mergedIsBase = keep.isBase || duplicates.any { it.isBase }
                val mergedIsCardio = keep.isCardio || duplicates.any { it.isCardio }

                if (
                    mergedSubMuscle != keep.subMuscle ||
                    mergedNote != keep.lastNote ||
                    mergedIsBase != keep.isBase ||
                    mergedIsCardio != keep.isCardio
                ) {
                    exerciseDao.update(
                        keep.copy(
                            subMuscle = mergedSubMuscle,
                            lastNote = mergedNote,
                            isBase = mergedIsBase,
                            isCardio = mergedIsCardio
                        )
                    )
                }

                // Reassign all FK references before deleting duplicate rows to avoid CASCADE deletion
                for (dup in duplicates) {
                    templateDao.reassignExerciseInTemplates(
                        duplicateExerciseId = dup.id,
                        targetExerciseId = keep.id
                    )
                    sessionDao.reassignExerciseInLogs(
                        duplicateExerciseId = dup.id,
                        targetExerciseId = keep.id
                    )
                }
                exerciseDao.deleteByIds(duplicates.map { it.id })
            }
        }
    }
}
