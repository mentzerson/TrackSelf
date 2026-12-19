package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import com.trackself.app.data.health.SamsungHealthStepsImporter
import com.trackself.app.data.prefs.UserPreferences
import com.trackself.app.data.prefs.UserPrefsState
import com.trackself.app.data.repository.StepsSyncReport
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.CircularMetricRing
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

/**
 * Compact panel displaying estimated walking NEAT (kcal/day), % of TDEE, and distance.
 */
@Composable
internal fun StepsNeatPanel(
    neat: StepsNeatEstimate,
    label: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false
) {
    val colors = TrackSelfThemeTokens.colors
    val distanceText = String.format(Locale.FRANCE, "%.1f km", neat.estimatedDistanceKm)
    val panelBg = if (muted) colors.cardElevated else colors.emeraldSoft
    val panelBorder = if (muted) colors.border else colors.emerald.copy(alpha = 0.25f)
    val iconTint = if (muted) colors.textMuted else colors.emerald
    val iconBg = if (muted) colors.textMuted.copy(alpha = 0.12f) else colors.emerald.copy(alpha = 0.18f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(panelBg)
            .border(1.dp, panelBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = TrackSelfIcons.LocalFireDepartment,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (muted) colors.textMuted else colors.textSecondary
                )
                Text(
                    text = "+${FormatUtils.formatInt(neat.kcalPerDay)} kcal/j",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (muted) colors.textMuted else colors.textPrimary
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeatBadge(text = "~${neat.tdeeSharePercent}% TDEE")
            NeatBadge(text = distanceText)
        }
    }
}

@Composable
private fun NeatBadge(text: String) {
    val colors = TrackSelfThemeTokens.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.cardElevated)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun SamsungHealthImportLauncherDialog(
    onDismiss: () -> Unit,
    repository: TrackSelfRepository,
    onImported: (Int) -> Unit = {}
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val appContext = context.applicationContext
    val appScope = remember(appContext) {
        (appContext as com.trackself.app.TrackSelfApp).container.appScope
    }
    val isImporting by SamsungHealthStepsImporter.isImporting.collectAsState()

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            SamsungHealthStepsImporter.launchFolderImport(
                appScope = appScope,
                appContext = appContext,
                repository = repository,
                treeUri = treeUri
            ) { result ->
                result.fold(
                    onSuccess = { count ->
                        Toast.makeText(
                            appContext,
                            "$count jour(s) de pas importé(s) depuis Samsung Health !",
                            Toast.LENGTH_LONG
                        ).show()
                        onImported(count)
                        onDismiss()
                    },
                    onFailure = { err ->
                        Toast.makeText(
                            appContext,
                            err.localizedMessage ?: "Erreur lors de l'import Samsung Health.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { fileUri ->
        if (fileUri != null) {
            SamsungHealthStepsImporter.launchFileImport(
                appScope = appScope,
                appContext = appContext,
                repository = repository,
                fileUri = fileUri
            ) { result ->
                result.fold(
                    onSuccess = { count ->
                        Toast.makeText(
                            appContext,
                            "$count jour(s) de pas importé(s) depuis Samsung Health !",
                            Toast.LENGTH_LONG
                        ).show()
                        onImported(count)
                        onDismiss()
                    },
                    onFailure = { err ->
                        Toast.makeText(
                            appContext,
                            err.localizedMessage ?: "Erreur lors de l'import Samsung Health.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        containerColor = colors.card,
        title = {
            Text(
                text = "Importer l'historique Samsung Health",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Sélectionne le dossier exporté par Samsung Health (ou son fichier ZIP/CSV). TrackSelf identifie automatiquement les bons fichiers de pas (pedometer_day_summary et step_daily_trend).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                if (isImporting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                        Text(
                            text = "Analyse des fichiers Samsung Health...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                } else {
                    Button(
                        onClick = { folderLauncher.launch(null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sélectionner un dossier Samsung Health", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            fileLauncher.launch(
                                arrayOf("application/zip", "text/csv", "text/comma-separated-values", "*/*")
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sélectionner un fichier (.zip ou .csv)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isImporting
            ) {
                Text("Annuler", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun StepsAnalyticsScreen(
    referenceDate: LocalDate,
    prefs: UserPrefsState,
    preferences: UserPreferences,
    dailyHealthLogs: List<DailyHealthLogEntity>,
    checkIns: List<BodyCheckInEntity>,
    healthConnectConnected: Boolean,
    healthHistoryGranted: Boolean,
    supportsHealthHistory: Boolean,
    repository: TrackSelfRepository,
    onRequestHealthPermissions: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSyncing by remember { mutableStateOf(false) }
    var lastSyncReport by remember { mutableStateOf<StepsSyncReport?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(healthConnectConnected, healthHistoryGranted) {
        if (healthConnectConnected) {
            isSyncing = true
            try {
                lastSyncReport = repository.syncStepsHistoryWithReport(365)
            } finally {
                isSyncing = false
            }
        }
    }

    val summary = remember(dailyHealthLogs, checkIns, referenceDate, prefs.stepGoal) {
        computeStepsAnalytics(
            dailyHealthLogs = dailyHealthLogs,
            checkIns = checkIns,
            referenceDate = referenceDate,
            stepGoal = prefs.stepGoal
        )
    }

    val dayProgress = if (prefs.stepGoal > 0) {
        (summary.todaySteps.toFloat() / prefs.stepGoal.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "PAS & NEAT",
                subtitle = when {
                    healthConnectConnected && summary.usesSamsungHealthData -> "Basé sur Samsung Health (Health Connect)"
                    healthConnectConnected -> "Samsung Health connecté · Synchronisation prête"
                    else -> "Connecte Samsung Health pour tes moyennes"
                },
                helpTitle = "Moyennes & Estimation NEAT",
                helpMessage = "Les moyennes hebdomadaire (7j), mensuelle (30j) et annuelle (365j) sont calculées sur les jours synchronisés depuis Samsung Health. La NEAT estime les calories brûlées par la marche et leur part dans ta dépense énergétique totale (TDEE).",
                onBack = onBack,
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardElevated)
                            .clickable(enabled = !isSyncing) {
                                if (healthConnectConnected) {
                                    scope.launch {
                                        isSyncing = true
                                        try {
                                            lastSyncReport = repository.syncStepsHistoryWithReport(365)
                                        } finally {
                                            isSyncing = false
                                        }
                                    }
                                } else {
                                    onRequestHealthPermissions()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.emerald
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Synchroniser Samsung Health",
                                tint = colors.emerald
                            )
                        }
                    }
                }
            )
        }

        if (!healthConnectConnected) {
            item {
                TrackSelfCard(
                    backgroundColor = colors.accentSoft,
                    borderColor = colors.accent.copy(alpha = 0.4f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.Sync,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Samsung Health non connecté",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Autorise Health Connect pour charger automatiquement ton historique de pas sur 1 an.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRequestHealthPermissions,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text("Connecter Samsung Health", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (supportsHealthHistory && !healthHistoryGranted) {
            item {
                TrackSelfCard(
                    backgroundColor = colors.accentSoft,
                    borderColor = colors.accent.copy(alpha = 0.4f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.Sync,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Autoriser l'historique sur 1 an",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Health Connect limite par défaut la lecture à 30 jours. Autorise l'accès à l'historique complet pour calculer la moyenne annuelle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRequestHealthPermissions,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text("Autoriser l'historique complet", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (!isSyncing && !prefs.stepsImportPromptDismissed && (!summary.month.hasEnoughHistory || !summary.year.hasEnoughHistory)) {
            item {
                TrackSelfCard(
                    backgroundColor = colors.cardElevated,
                    borderColor = colors.border,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Veux-tu importer l'historique ?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Health Connect ne remonte que les jours récents. Pour importer ton historique : ouvre Samsung Health → Paramètres → Télécharger les données personnelles, puis sélectionne le dossier ou ZIP généré (TrackSelf reconnaît automatiquement les bons fichiers CSV de pas).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    preferences.setStepsImportPromptDismissed(true)
                                    Toast.makeText(
                                        context,
                                        "Tu pourras toujours importer ton historique depuis Profil → Santé & Objectifs.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Non, ne pas importer",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }
                        Button(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Text(
                                text = "Oui, importer",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // PAS DU JOUR + NEAT DU JOUR
        item {
            TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularMetricRing(
                        progress = dayProgress,
                        color = colors.emerald,
                        size = 86.dp,
                        strokeWidth = 9.dp
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.DirectionsWalk,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PAS DU JOUR · ${FormatUtils.formatShortDate(referenceDate.toEpochDay()).uppercase(Locale.FRANCE)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = FormatUtils.formatInt(summary.todaySteps),
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Black,
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "/ ${FormatUtils.formatInt(prefs.stepGoal)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${summary.todayGoalPercent} % de ton objectif",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                StepsNeatPanel(
                    neat = summary.todayNeat,
                    label = "NEAT du jour (TDEE)"
                )
            }
        }

        // MOYENNES SAMSUNG HEALTH
        item {
            SectionLabel(
                text = "MOYENNES SAMSUNG HEALTH",
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            StepPeriodAverageCard(
                period = summary.week,
                stepGoal = prefs.stepGoal
            )
        }

        item {
            StepPeriodAverageCard(
                period = summary.month,
                stepGoal = prefs.stepGoal
            )
        }

        item {
            StepPeriodAverageCard(
                period = summary.year,
                stepGoal = prefs.stepGoal
            )
        }

        // Footer weight reference & sync coverage note
        item {
            val weightText = FormatUtils.formatWeight(summary.usedWeightKg)
            val earliestSuffix = lastSyncReport?.earliestDate?.let {
                " (depuis le ${FormatUtils.formatShortDate(it.toEpochDay())})"
            }.orEmpty()
            val syncCoverage = "${summary.year.recordedDays} jours synchronisés sur les 365 derniers jours$earliestSuffix."
            val footerNote = if (summary.isWeightEstimated) {
                "$syncCoverage Estimation NEAT calculée sur un poids par défaut de $weightText kg (enregistre une pesée dans Bilan pour l'affiner)."
            } else {
                "$syncCoverage Estimation NEAT calculée à partir de ton dernier poids enregistré ($weightText kg)."
            }
            Text(
                text = footerNote,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (showImportDialog) {
        SamsungHealthImportLauncherDialog(
            onDismiss = { showImportDialog = false },
            repository = repository
        )
    }
}

@Composable
private fun StepPeriodAverageCard(
    period: StepPeriodAverage,
    stepGoal: Int
) {
    val colors = TrackSelfThemeTokens.colors
    val isMuted = !period.hasEnoughHistory
    val progress = if (stepGoal > 0) {
        (period.averageSteps.toFloat() / stepGoal.toFloat()).coerceIn(0f, 1f)
    } else 0f

    TrackSelfCard(
        modifier = if (isMuted) Modifier.alpha(0.52f) else Modifier,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = period.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isMuted) colors.textMuted else colors.textPrimary
                )
                Text(
                    text = period.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isMuted) colors.textMuted else colors.textSecondary
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when {
                            isMuted -> colors.cardElevated
                            period.goalPercent >= 100 -> colors.emeraldSoft
                            else -> colors.cardElevated
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isMuted) "< ${period.windowDays} j d'hist." else "${period.goalPercent} % obj.",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isMuted -> colors.textMuted
                        period.goalPercent >= 100 -> colors.emerald
                        else -> colors.textSecondary
                    }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = FormatUtils.formatInt(period.averageSteps),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = if (isMuted) colors.textMuted else colors.textPrimary
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "pas / jour",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMuted) colors.textMuted else colors.textSecondary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = if (isMuted) colors.textMuted else colors.emerald,
            trackColor = colors.cardElevated,
            strokeCap = StrokeCap.Round
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Total : ${FormatUtils.formatInt(period.totalSteps.toInt())} pas",
                style = MaterialTheme.typography.bodySmall,
                color = if (isMuted) colors.textMuted else colors.textSecondary
            )
            Text(
                text = "Record : ${FormatUtils.formatInt(period.bestDaySteps)} · ${period.recordedDays}/${period.windowDays} j",
                style = MaterialTheme.typography.bodySmall,
                color = if (isMuted) colors.textMuted else colors.textSecondary
            )
        }

        Spacer(Modifier.height(14.dp))

        StepsNeatPanel(
            neat = period.neat,
            label = "NEAT moyenne / jour (TDEE)",
            muted = isMuted
        )
    }
}
