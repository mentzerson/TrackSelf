package com.trackself.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import com.trackself.app.data.health.HealthConnectAvailability
import com.trackself.app.data.prefs.UserPrefsState
import com.trackself.app.ui.navigation.TrackSelfRoot
import com.trackself.app.ui.theme.TrackSelfTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var healthConnectConnected by mutableStateOf(false)
    private var healthHistoryGranted by mutableStateOf(false)
    private var supportsHealthHistory by mutableStateOf(false)
    private var lastAutoSyncElapsedMs: Long = 0L
    private var hasCompletedInitialFullSync: Boolean = false

    private val healthPermissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        val container = (application as TrackSelfApp).container
        lifecycleScope.launch {
            val snapshot = container.healthConnect.getPermissionsSnapshot()
            healthConnectConnected = snapshot.hasAnyRead
            healthHistoryGranted = snapshot.hasHistoryPermission
            supportsHealthHistory = container.healthConnect.supportsHistoryPermission()
            if (snapshot.hasAnyRead) {
                syncHealthNow(showToast = true)
            } else {
                Toast.makeText(
                    this@MainActivity,
                    "Autorise Pas, Sommeil et Poids dans Health Connect pour relier Samsung Health.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val container = (application as TrackSelfApp).container

        setContent {
            val prefsState by container.preferences.state.collectAsState(initial = null)
            val prefsReady = prefsState != null
            val prefs = prefsState ?: UserPrefsState()

            LaunchedEffect(prefs.isDarkMode) {
                if (prefs.isDarkMode) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    )
                }
            }

            TrackSelfTheme(
                darkTheme = prefs.isDarkMode,
                colorPalette = prefs.colorPalette,
                animateChanges = prefsReady
            ) {
                TrackSelfRoot(
                    container = container,
                    prefs = prefs,
                    prefsReady = prefsReady,
                    healthConnectConnected = healthConnectConnected,
                    healthHistoryGranted = healthHistoryGranted,
                    supportsHealthHistory = supportsHealthHistory,
                    onRequestHealthPermissions = { requestHealthConnectAccess() },
                    onSyncHealthNow = { syncHealthNow(showToast = true) },
                    onOpenHealthConnectSettings = { openHealthConnectSettings() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHealthConnectStatus()
    }

    private fun refreshHealthConnectStatus() {
        val container = (application as TrackSelfApp).container
        lifecycleScope.launch {
            val snapshot = container.healthConnect.getPermissionsSnapshot()
            healthConnectConnected = snapshot.hasAnyRead
            healthHistoryGranted = snapshot.hasHistoryPermission
            supportsHealthHistory = container.healthConnect.supportsHistoryPermission()
            if (snapshot.hasAnyRead) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val shouldSync = !hasCompletedInitialFullSync ||
                    (nowElapsed - lastAutoSyncElapsedMs) >= AUTO_SYNC_COOLDOWN_MS
                if (shouldSync) {
                    val isInitialFull = !hasCompletedInitialFullSync
                    lastAutoSyncElapsedMs = nowElapsed
                    container.repository.syncFromHealthConnect(
                        days = if (isInitialFull) 14 else 3,
                        syncFullStepsHistory = isInitialFull
                    )
                    if (isInitialFull) {
                        hasCompletedInitialFullSync = true
                    }
                }
            }
        }
    }

    private fun requestHealthConnectAccess() {
        val container = (application as TrackSelfApp).container
        when (container.healthConnect.checkAvailability()) {
            HealthConnectAvailability.AVAILABLE -> {
                lifecycleScope.launch {
                    healthPermissionLauncher.launch(container.healthConnect.getPermissionsToRequest())
                }
            }
            HealthConnectAvailability.UPDATE_REQUIRED -> {
                Toast.makeText(
                    this,
                    "Mets à jour Health Connect depuis le Play Store pour relier Samsung Health.",
                    Toast.LENGTH_LONG
                ).show()
                openHealthConnectSettings()
            }
            HealthConnectAvailability.UNAVAILABLE -> {
                Toast.makeText(
                    this,
                    "Health Connect n'est pas disponible sur cet appareil (mode manuel actif).",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun syncHealthNow(showToast: Boolean) {
        val container = (application as TrackSelfApp).container
        lifecycleScope.launch {
            lastAutoSyncElapsedMs = SystemClock.elapsedRealtime()
            val synced = container.repository.syncFromHealthConnect(days = 14, syncFullStepsHistory = true)
            hasCompletedInitialFullSync = true
            if (showToast) {
                val msg = if (synced) {
                    "Données Samsung Health synchronisées !"
                } else {
                    "Synchronisation terminée (vérifie que Samsung Health partage vers Health Connect)."
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openHealthConnectSettings() {
        val container = (application as TrackSelfApp).container
        runCatching {
            startActivity(container.healthConnect.openHealthConnectSettingsIntent())
        }
    }

    companion object {
        private const val AUTO_SYNC_COOLDOWN_MS = 15 * 60 * 1000L
    }
}
