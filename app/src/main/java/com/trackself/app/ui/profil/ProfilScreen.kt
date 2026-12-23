package com.trackself.app.ui.profil

import com.trackself.app.ui.components.TrackSelfIcons
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackself.app.BuildConfig
import com.trackself.app.data.backup.BackupManager
import com.trackself.app.data.db.TrackSelfDatabase
import com.trackself.app.data.update.GitHubUpdateManager
import com.trackself.app.data.update.UpdateCheckState
import com.trackself.app.ui.components.ChangelogBottomSheet
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.prefs.UserPreferences
import com.trackself.app.data.prefs.UserPrefsState
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.debug.DebugSeedTools
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfNumericField
import com.trackself.app.ui.components.TrackSelfNumericKeypadOverlay
import com.trackself.app.ui.components.applyNumericKeypadBackspace
import com.trackself.app.ui.components.applyNumericKeypadInput
import com.trackself.app.ui.components.applyNumericKeypadStep
import com.trackself.app.ui.components.pressScale
import com.trackself.app.ui.suivi.SamsungHealthImportLauncherDialog
import com.trackself.app.ui.theme.AppColorPalette
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import com.trackself.app.workout.RestTimerController
import com.trackself.app.workout.RestTimerSoundPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * PROFIL screen matching Screenshots 101712 & 101717:
 * - Header PROFIL + editable user name
 * - 2 stat cards (SÉANCES & SEMAINE)
 * - APPARENCE (Thème: Clair / Sombre)
 * - SANTÉ & OBJECTIFS (Samsung Health / Health Connect + Step/Sleep/Weight goals)
 * - BIBLIOTHÈQUES (Exercices)
 * - SAUVEGARDE (Export / Import JSON)
 */
@Composable
fun ProfilScreen(
    prefs: UserPrefsState,
    preferences: UserPreferences,
    repository: TrackSelfRepository,
    database: TrackSelfDatabase,
    sessions: List<WorkoutSessionWithSets>,
    exerciseCount: Int,
    healthConnectConnected: Boolean,
    backupManager: BackupManager,
    updateManager: GitHubUpdateManager,
    onOpenExerciseLibrary: () -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    isActivePage: Boolean = true
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val thisWeekSessions = remember(sessions) {
        val zone = ZoneId.systemDefault()
        val mondayStart = LocalDate.now(zone)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        sessions.count { it.session.finishedAt >= mondayStart }
    }

    var showProfileNameDialog by remember { mutableStateOf(false) }
    var showGoalsDialog by remember { mutableStateOf(false) }
    var showSamsungStepsImportDialog by remember { mutableStateOf(false) }
    var showChangelogSheet by remember { mutableStateOf(false) }
    val isBackupBusy by backupManager.isBusy.collectAsState()
    val updateState by updateManager.state.collectAsState()
    val appContext = context.applicationContext

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            backupManager.launchExport(uri) { res ->
                val msg = res.fold(
                    onSuccess = { "Sauvegarde exportée avec succès !" },
                    onFailure = { "Erreur export : ${it.localizedMessage}" }
                )
                Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupManager.launchImport(uri) { res ->
                val msg = res.fold(
                    onSuccess = { "Sauvegarde restaurée ($it éléments) !" },
                    onFailure = { "Erreur import : ${it.localizedMessage}" }
                )
                Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(modifier = Modifier.clickable { showProfileNameDialog = true }) {
                ScreenTitleHeader(
                    title = "PROFIL",
                    subtitle = prefs.userName,
                    helpTitle = "À propos de TrackSelf",
                    helpMessage = "TrackSelf est ton application personnelle 100% hors-ligne. Toutes tes données (séances, mensurations, photos et bilans) restent stockées localement sur ton téléphone. Pense à exporter une sauvegarde JSON de temps en temps (note : les photos de progression ne sont pas incluses dans l'export JSON)."
                )
            }
        }

        // SÉANCES & SEMAINE stat cards (exact match to Screenshot 101717)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TrackSelfCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Text("SÉANCES", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    AnimatedStatCounter(
                        targetValue = sessions.size,
                        isActivePage = isActivePage
                    )
                }

                TrackSelfCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Text("SEMAINE", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    AnimatedStatCounter(
                        targetValue = thisWeekSessions,
                        isActivePage = isActivePage,
                        showDashWhenZero = true
                    )
                }
            }
        }

        // APPARENCE (Thème: Clair / Sombre + Palette globale)
        item {
            Column {
                SectionLabel("APPARENCE")
                TrackSelfCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.cardElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Crossfade(
                                    targetState = prefs.isDarkMode,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                    label = "themeIcon"
                                ) { dark ->
                                    Icon(
                                        imageVector = if (dark) TrackSelfIcons.DarkMode else TrackSelfIcons.LightMode,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Thème",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        ThemeModeSegmentedToggle(
                            isDarkMode = prefs.isDarkMode,
                            onSelectDark = { dark -> scope.launch { preferences.setDarkMode(dark) } }
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = colors.border)
                    Spacer(Modifier.height(14.dp))

                    PaletteSelectorBlock(
                        selectedPalette = prefs.colorPalette,
                        isDarkMode = prefs.isDarkMode,
                        onSelectPalette = { palette ->
                            scope.launch { preferences.setColorPalette(palette) }
                        }
                    )
                }
            }
        }

        // SANTÉ & OBJECTIFS
        item {
            Column {
                SectionLabel("SANTÉ & OBJECTIFS")
                TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                    ProfilMenuRow(
                        icon = TrackSelfIcons.Sync,
                        iconTint = if (healthConnectConnected) colors.emerald else colors.accent,
                        iconBg = if (healthConnectConnected) colors.emeraldSoft else colors.accentSoft,
                        title = "Samsung Health (Health Connect)",
                        subtitle = if (healthConnectConnected) "Connecté · Appuie pour gérer" else "Non connecté · Appuie pour autoriser",
                        onClick = {
                            if (healthConnectConnected) onOpenHealthConnectSettings() else onRequestHealthPermissions()
                        }
                    )
                    HorizontalDivider(color = colors.border)
                    ProfilMenuRow(
                        icon = TrackSelfIcons.Upload,
                        iconTint = colors.emerald,
                        iconBg = colors.emeraldSoft,
                        title = "Importer l'historique Samsung Health",
                        subtitle = "Importer les pas depuis un dossier ou ZIP",
                        onClick = { showSamsungStepsImportDialog = true }
                    )
                    HorizontalDivider(color = colors.border)
                    ProfilMenuRow(
                        icon = TrackSelfIcons.Flag,
                        iconTint = colors.amber,
                        iconBg = colors.amberSoft,
                        title = "Objectifs quotidiens",
                        subtitle = "${FormatUtils.formatInt(prefs.stepGoal)} pas · ${FormatUtils.formatSleepDuration(prefs.sleepGoalMinutes)} sommeil" +
                            (prefs.targetWeightKg?.let { " · Cible ${FormatUtils.formatWeight(it)} kg" } ?: ""),
                        onClick = { showGoalsDialog = true }
                    )
                }
            }
        }

        // SÉANCE
        item {
            Column {
                SectionLabel("SÉANCE")
                TrackSelfCard(
                    onClick = {
                        val next = !prefs.restTimerSoundEnabled
                        RestTimerController.isSoundEnabled = next
                        scope.launch { preferences.setRestTimerSoundEnabled(next) }
                        if (next) {
                            RestTimerSoundPlayer.play(context)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (prefs.restTimerSoundEnabled) colors.accentSoft else colors.cardElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (prefs.restTimerSoundEnabled) TrackSelfIcons.VolumeUp else TrackSelfIcons.VolumeOff,
                                contentDescription = null,
                                tint = if (prefs.restTimerSoundEnabled) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Son de fin de repos",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Carillon discret (volume média)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft)
                                .clickable { RestTimerSoundPlayer.play(context) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.VolumeUp,
                                contentDescription = "Tester le son",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = prefs.restTimerSoundEnabled,
                            onCheckedChange = { next ->
                                RestTimerController.isSoundEnabled = next
                                scope.launch { preferences.setRestTimerSoundEnabled(next) }
                                if (next) {
                                    RestTimerSoundPlayer.play(context)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent,
                                uncheckedThumbColor = colors.textMuted,
                                uncheckedTrackColor = colors.cardElevated,
                                uncheckedBorderColor = colors.border
                            )
                        )
                    }
                }
            }
        }

        // BIBLIOTHÈQUES
        item {
            Column {
                SectionLabel("BIBLIOTHÈQUES")
                TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                    ProfilMenuRow(
                        icon = TrackSelfIcons.FitnessCenter,
                        iconTint = colors.accent,
                        iconBg = colors.accentSoft,
                        title = "Exercices",
                        subtitle = "Bibliothèque d'exercices ($exerciseCount)",
                        onClick = onOpenExerciseLibrary
                    )
                }
            }
        }

        // SAUVEGARDE & DONNÉES
        item {
            Column {
                SectionLabel("DONNÉES LOCALES")
                TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                    ProfilMenuRow(
                        icon = TrackSelfIcons.Upload,
                        iconTint = colors.sky,
                        iconBg = colors.skySoft,
                        title = "Exporter une sauvegarde (JSON)",
                        subtitle = if (isBackupBusy) "Opération en cours..." else "Séances, bilans et exercices (hors photos de progression)",
                        onClick = {
                            if (!isBackupBusy) {
                                val dateStr = LocalDate.now().toString()
                                exportLauncher.launch("trackself-backup-$dateStr.json")
                            }
                        }
                    )
                    HorizontalDivider(color = colors.border)
                    ProfilMenuRow(
                        icon = TrackSelfIcons.Download,
                        iconTint = colors.emerald,
                        iconBg = colors.emeraldSoft,
                        title = "Importer une sauvegarde (JSON)",
                        subtitle = if (isBackupBusy) "Opération en cours..." else "Restaure un fichier JSON TrackSelf",
                        onClick = {
                            if (!isBackupBusy) {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            }
                        }
                    )
                }
            }
        }

        // À PROPOS & MISES À JOUR
        item {
            Column {
                SectionLabel("À PROPOS & MISES À JOUR")
                TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                    val updateSubtitle = when (val s = updateState) {
                        is UpdateCheckState.Checking -> "Vérification en cours…"
                        is UpdateCheckState.UpToDate -> "Tu utilises la dernière version (v${s.currentVersion})"
                        is UpdateCheckState.UpdateAvailable -> "Nouvelle version v${s.release.versionName} disponible !"
                        is UpdateCheckState.Downloading -> {
                            val pct = s.progress?.let { " (${(it * 100).toInt()} %)" }.orEmpty()
                            "Téléchargement en cours…$pct"
                        }
                        is UpdateCheckState.ReadyToInstall -> "Mise à jour v${s.release.versionName} prête à installer"
                        is UpdateCheckState.Error -> s.message
                        is UpdateCheckState.Idle -> "Rechercher une nouvelle version sur GitHub"
                    }
                    val updateTint = when (updateState) {
                        is UpdateCheckState.UpdateAvailable,
                        is UpdateCheckState.ReadyToInstall -> colors.emerald
                        is UpdateCheckState.Error -> colors.danger
                        else -> colors.accent
                    }
                    val updateBg = when (updateState) {
                        is UpdateCheckState.UpdateAvailable,
                        is UpdateCheckState.ReadyToInstall -> colors.emeraldSoft
                        is UpdateCheckState.Error -> colors.dangerSoft
                        else -> colors.accentSoft
                    }

                    ProfilMenuRow(
                        icon = TrackSelfIcons.Sync,
                        iconTint = updateTint,
                        iconBg = updateBg,
                        title = "Mises à jour",
                        subtitle = updateSubtitle,
                        onClick = {
                            when (val s = updateState) {
                                is UpdateCheckState.UpdateAvailable -> updateManager.showUpdatePopup(s.release)
                                is UpdateCheckState.ReadyToInstall -> updateManager.showUpdatePopup(s.release)
                                is UpdateCheckState.Downloading -> updateManager.showUpdatePopup(s.release)
                                is UpdateCheckState.Checking -> Unit
                                else -> updateManager.checkForUpdates(manual = true)
                            }
                        }
                    )
                    HorizontalDivider(color = colors.border)
                    ProfilMenuRow(
                        icon = TrackSelfIcons.Assignment,
                        iconTint = colors.accent,
                        iconBg = colors.accentSoft,
                        title = "Nouveautés (Changelog)",
                        subtitle = "Version ${BuildConfig.VERSION_NAME} · Voir les derniers ajouts",
                        onClick = { showChangelogSheet = true }
                    )
                }
            }
        }

        // Version footer
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "TrackSelf v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showChangelogSheet = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // OUTILS DEBUG (constant condition in Release: R8 strips the card)
        if (BuildConfig.DEBUG && DebugSeedTools.isAvailable) {
            item { DebugToolsCard(database = database, repository = repository, scope = scope) }
        }
    }

    if (showChangelogSheet) {
        ChangelogBottomSheet(
            currentVersion = BuildConfig.VERSION_NAME,
            onDismiss = { showChangelogSheet = false }
        )
    }

    if (showSamsungStepsImportDialog) {
        SamsungHealthImportLauncherDialog(
            onDismiss = { showSamsungStepsImportDialog = false },
            repository = repository
        )
    }

    // Edit user display name dialog
    if (showProfileNameDialog) {
        var nameInput by remember { mutableStateOf(prefs.userName) }
        AlertDialog(
            onDismissRequest = { showProfileNameDialog = false },
            containerColor = colors.card,
            title = { Text("Nom du profil", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Prénom ou email") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            preferences.setUserName(nameInput)
                            showProfileNameDialog = false
                        }
                    }
                ) {
                    Text("Enregistrer", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileNameDialog = false }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }

    // Edit Goals Sheet with custom numeric keypad
    if (showGoalsDialog) {
        GoalsEditorSheet(
            prefs = prefs,
            onDismiss = { showGoalsDialog = false },
            onSave = { stepGoal, sleepTotalMinutes, targetWeight ->
                scope.launch {
                    stepGoal?.let { preferences.setStepGoal(it) }
                    preferences.setSleepGoalMinutes(sleepTotalMinutes)
                    preferences.setTargetWeight(targetWeight)
                    showGoalsDialog = false
                }
            }
        )
    }
}

private enum class GoalKeypadField {
    STEPS,
    SLEEP_HOURS,
    SLEEP_MINS,
    TARGET_WEIGHT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalsEditorSheet(
    prefs: UserPrefsState,
    onDismiss: () -> Unit,
    onSave: (stepGoal: Int?, sleepTotalMinutes: Int, targetWeight: Double?) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var stepInput by remember { mutableStateOf(prefs.stepGoal.toString()) }
    var sleepHoursInput by remember { mutableStateOf((prefs.sleepGoalMinutes / 60).toString()) }
    var sleepMinsInput by remember { mutableStateOf((prefs.sleepGoalMinutes % 60).toString()) }
    var weightGoalInput by remember {
        mutableStateOf(prefs.targetWeightKg?.let { FormatUtils.formatWeightInput(it) } ?: "")
    }
    var activeField by remember { mutableStateOf<GoalKeypadField?>(null) }

    val allowDecimal = activeField == GoalKeypadField.TARGET_WEIGHT
    val stepDelta = when (activeField) {
        GoalKeypadField.STEPS -> 500.0
        GoalKeypadField.SLEEP_HOURS -> 1.0
        GoalKeypadField.SLEEP_MINS -> 5.0
        GoalKeypadField.TARGET_WEIGHT -> 0.5
        null -> 1.0
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "MES OBJECTIFS",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary
                )
                TrackSelfNumericField(
                    label = "Objectif pas / jour",
                    value = stepInput,
                    isSelected = activeField == GoalKeypadField.STEPS,
                    onClick = { activeField = GoalKeypadField.STEPS },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfNumericField(
                        label = "Sommeil (h)",
                        value = sleepHoursInput,
                        isSelected = activeField == GoalKeypadField.SLEEP_HOURS,
                        onClick = { activeField = GoalKeypadField.SLEEP_HOURS },
                        modifier = Modifier.weight(1f)
                    )
                    TrackSelfNumericField(
                        label = "Minutes",
                        value = sleepMinsInput,
                        isSelected = activeField == GoalKeypadField.SLEEP_MINS,
                        onClick = { activeField = GoalKeypadField.SLEEP_MINS },
                        modifier = Modifier.weight(1f)
                    )
                }
                TrackSelfNumericField(
                    label = "Poids cible (kg, optionnel)",
                    value = weightGoalInput,
                    isSelected = activeField == GoalKeypadField.TARGET_WEIGHT,
                    onClick = { activeField = GoalKeypadField.TARGET_WEIGHT },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        val sleepTotal = (sleepHoursInput.toIntOrNull() ?: 8) * 60 +
                            (sleepMinsInput.toIntOrNull() ?: 0)
                        val targetWeight = weightGoalInput.replace(",", ".").toDoubleOrNull()
                        onSave(stepInput.toIntOrNull(), sleepTotal, targetWeight)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("ENREGISTRER", color = colors.onAccent, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(10.dp))
            }

            TrackSelfNumericKeypadOverlay(
                visible = activeField != null,
                allowDecimal = allowDecimal,
                stepDelta = stepDelta,
                onDigit = { key ->
                    when (activeField) {
                        GoalKeypadField.STEPS ->
                            stepInput = applyNumericKeypadInput(stepInput, key, allowDecimal = false, maxLength = 6)
                        GoalKeypadField.SLEEP_HOURS ->
                            sleepHoursInput = applyNumericKeypadInput(sleepHoursInput, key, allowDecimal = false, maxLength = 2)
                        GoalKeypadField.SLEEP_MINS ->
                            sleepMinsInput = applyNumericKeypadInput(sleepMinsInput, key, allowDecimal = false, maxLength = 2)
                        GoalKeypadField.TARGET_WEIGHT ->
                            weightGoalInput = applyNumericKeypadInput(weightGoalInput, key, allowDecimal = true, maxLength = 6)
                        null -> Unit
                    }
                },
                onBackspace = {
                    when (activeField) {
                        GoalKeypadField.STEPS -> stepInput = applyNumericKeypadBackspace(stepInput)
                        GoalKeypadField.SLEEP_HOURS -> sleepHoursInput = applyNumericKeypadBackspace(sleepHoursInput)
                        GoalKeypadField.SLEEP_MINS -> sleepMinsInput = applyNumericKeypadBackspace(sleepMinsInput)
                        GoalKeypadField.TARGET_WEIGHT -> weightGoalInput = applyNumericKeypadBackspace(weightGoalInput)
                        null -> Unit
                    }
                },
                onStep = { delta ->
                    when (activeField) {
                        GoalKeypadField.STEPS ->
                            stepInput = applyNumericKeypadStep(stepInput, delta = delta, allowDecimal = false, minValue = 0.0)
                        GoalKeypadField.SLEEP_HOURS ->
                            sleepHoursInput = applyNumericKeypadStep(sleepHoursInput, delta = delta, allowDecimal = false, minValue = 0.0, maxValue = 24.0)
                        GoalKeypadField.SLEEP_MINS ->
                            sleepMinsInput = applyNumericKeypadStep(sleepMinsInput, delta = delta, allowDecimal = false, minValue = 0.0, maxValue = 59.0)
                        GoalKeypadField.TARGET_WEIGHT ->
                            weightGoalInput = applyNumericKeypadStep(weightGoalInput, delta = delta, allowDecimal = true, minValue = 0.0, maxValue = 300.0)
                        null -> Unit
                    }
                },
                onConfirm = { activeField = null },
                onDismiss = { activeField = null }
            )
        }
    }
}

@Composable
private fun AnimatedStatCounter(
    targetValue: Int,
    isActivePage: Boolean,
    showDashWhenZero: Boolean = false
) {
    val colors = TrackSelfThemeTokens.colors
    if (showDashWhenZero && targetValue == 0) {
        Text(
            text = "—",
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Black,
            color = colors.textPrimary
        )
        return
    }

    val anim = remember { Animatable(0f) }
    var hasAnimatedIn by remember { mutableStateOf(false) }

    LaunchedEffect(isActivePage, targetValue) {
        if (!isActivePage && !hasAnimatedIn) return@LaunchedEffect
        if (!hasAnimatedIn) {
            hasAnimatedIn = true
            anim.snapTo(0f)
            anim.animateTo(
                targetValue = targetValue.toFloat(),
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        } else {
            anim.animateTo(
                targetValue = targetValue.toFloat(),
                animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
            )
        }
    }

    val displayedInt by remember { derivedStateOf { anim.value.roundToInt() } }

    Text(
        text = "$displayedInt",
        style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Black,
        color = colors.textPrimary
    )
}

@Composable
private fun ThemeModeSegmentedToggle(
    isDarkMode: Boolean,
    onSelectDark: (Boolean) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val density = LocalDensity.current
    val indicatorFraction by animateFloatAsState(
        targetValue = if (isDarkMode) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "themeTogglePillOffset"
    )
    val lightTint by animateColorAsState(
        targetValue = if (!isDarkMode) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "themeLightTint"
    )
    val darkTint by animateColorAsState(
        targetValue = if (isDarkMode) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "themeDarkTint"
    )
    val lightInteraction = remember { MutableInteractionSource() }
    val darkInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = Modifier
            .width(176.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardElevated)
            .padding(4.dp)
    ) {
        val slotWidth = maxWidth / 2f
        val slotWidthPx = with(density) { slotWidth.toPx() }

        Box(
            modifier = Modifier
                .width(slotWidth)
                .fillMaxHeight()
                .graphicsLayer { translationX = indicatorFraction * slotWidthPx }
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceHighlight)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = lightInteraction,
                        indication = null
                    ) { onSelectDark(false) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = TrackSelfIcons.LightMode,
                    contentDescription = null,
                    tint = lightTint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Clair",
                    style = MaterialTheme.typography.labelLarge,
                    color = lightTint,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = darkInteraction,
                        indication = null
                    ) { onSelectDark(true) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = TrackSelfIcons.DarkMode,
                    contentDescription = null,
                    tint = darkTint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Sombre",
                    style = MaterialTheme.typography.labelLarge,
                    color = darkTint,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteSelectorBlock(
    selectedPalette: AppColorPalette,
    isDarkMode: Boolean,
    onSelectPalette: (AppColorPalette) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = TrackSelfIcons.Palette,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Palette",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = selectedPalette.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppColorPalette.entries.forEach { palette ->
                val selected = palette == selectedPalette
                val swatch = if (isDarkMode) palette.accentDark else palette.accentLight
                val chipInteraction = remember(palette) { MutableInteractionSource() }
                val chipBg by animateColorAsState(
                    targetValue = if (selected) colors.surfaceHighlight else colors.cardElevated,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "paletteChipBg"
                )
                val chipBorder by animateColorAsState(
                    targetValue = if (selected) colors.accent else colors.border,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "paletteChipBorder"
                )
                val chipTextColor by animateColorAsState(
                    targetValue = if (selected) colors.textPrimary else colors.textSecondary,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "paletteChipText"
                )
                Row(
                    modifier = Modifier
                        .pressScale(pressedScale = 0.96f, interactionSource = chipInteraction)
                        .clip(RoundedCornerShape(12.dp))
                        .background(chipBg)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = chipBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable(
                            interactionSource = chipInteraction,
                            indication = null
                        ) { onSelectPalette(palette) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(swatch)
                    )
                    Text(
                        text = palette.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = chipTextColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = scaleIn(
                            initialScale = 0.5f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeIn(tween(durationMillis = 140)) + expandHorizontally(tween(durationMillis = 160)),
                        exit = scaleOut(
                            targetScale = 0.6f,
                            animationSpec = tween(durationMillis = 120)
                        ) + fadeOut(tween(durationMillis = 120)) + shrinkHorizontally(tween(durationMillis = 140))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

    }
}

@Composable
private fun ProfilMenuRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textMuted)
    }
}

/**
 * Debug build only. [scope] belongs to the screen, so that scrolling the card away does not cancel
 * the running operation.
 */
@Composable
private fun DebugToolsCard(
    database: TrackSelfDatabase,
    repository: TrackSelfRepository,
    scope: CoroutineScope
) {
    val colors = TrackSelfThemeTokens.colors
    val appContext = LocalContext.current.applicationContext
    var isBusy by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    fun runOperation(successMessage: String, operation: suspend () -> Unit) {
        isBusy = true
        scope.launch {
            val message = try {
                operation()
                successMessage
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Erreur : ${e.localizedMessage}"
            } finally {
                isBusy = false
            }
            Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
        }
    }

    Column {
        SectionLabel("OUTILS DEBUG")
        TrackSelfCard {
            Text(
                text = "Réservé à TrackSelf Debug. Le chargement remplace tes séances, modèles, pesées, bilans et données santé de cette version.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    runOperation("Données de test chargées !") {
                        DebugSeedTools.seedTestData(database, repository)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    disabledContainerColor = colors.cardElevated,
                    disabledContentColor = colors.textMuted
                )
            ) {
                Text(
                    text = if (isBusy) "Opération en cours…" else "Charger données de test",
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = { showClearDialog = true },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.border),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.danger,
                    disabledContentColor = colors.textMuted
                )
            ) {
                Text("Vider les données", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.card,
            title = { Text("Vider les données ?", color = colors.textPrimary) },
            text = {
                Text(
                    "Tes séances, modèles, pesées, bilans et données santé de TrackSelf Debug seront supprimés. Tes exercices et réglages sont conservés.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        runOperation("Données vidées !") { DebugSeedTools.clearUserData(database) }
                    }
                ) {
                    Text("Vider", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }
}
