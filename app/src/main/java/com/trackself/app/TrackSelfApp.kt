package com.trackself.app

import android.app.Application
import com.trackself.app.data.backup.BackupManager
import com.trackself.app.data.db.TrackSelfDatabase
import com.trackself.app.data.health.HealthConnectManager
import com.trackself.app.data.prefs.UserPreferences
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.data.update.GitHubUpdateManager
import com.trackself.app.workout.ActiveWorkoutDraftStore
import com.trackself.app.workout.RestTimerController
import com.trackself.app.workout.RestTimerSoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(
    application: Application,
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    val database: TrackSelfDatabase = TrackSelfDatabase.getInstance(application)
    val preferences: UserPreferences = UserPreferences(application)
    val healthConnect: HealthConnectManager = HealthConnectManager(application)
    val repository: TrackSelfRepository = TrackSelfRepository(database, healthConnect)
    val backupManager: BackupManager = BackupManager(application, database, appScope)
    val updateManager: GitHubUpdateManager = GitHubUpdateManager(application, preferences, appScope)
    val workoutDraftStore: ActiveWorkoutDraftStore = ActiveWorkoutDraftStore(
        file = File(application.filesDir, ActiveWorkoutDraftStore.FILE_NAME),
        scope = appScope
    )

    private val _isInitialDataReady = MutableStateFlow(false)
    val isInitialDataReady: StateFlow<Boolean> = _isInitialDataReady.asStateFlow()

    internal fun markInitialDataReady() {
        _isInitialDataReady.value = true
    }
}

class TrackSelfApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, appScope)
        RestTimerSoundPlayer.preload(this)
        appScope.launch {
            container.preferences.state.collect { prefs ->
                RestTimerController.isSoundEnabled = prefs.restTimerSoundEnabled
            }
        }
        appScope.launch {
            try {
                container.repository.ensureSeeded()
            } finally {
                container.markInitialDataReady()
            }
        }
    }
}
