package com.trackself.app.ui.seance

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.data.repository.ExerciseProgressItem
import com.trackself.app.data.repository.SaveAsTemplateResult
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.data.repository.WorkoutSummaryData
import com.trackself.app.data.repository.defaultTemplateNameFor
import com.trackself.app.data.repository.isEphemeralSession
import com.trackself.app.ui.components.TrackSelfIcons
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.ui.theme.accentShimmer
import com.trackself.app.ui.theme.ambientAccentGlow
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.summarizeSessionWithoutLoad
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Post-workout celebration recap card modeled directly after Screenshot 1
 * ("PLUS FORT QUE LA DERNIÈRE FOIS." — green tonnage hero card with fun weight comparison,
 * 3 stat tiles for Durée/Séries/Exercices, and EN PROGRÈS PR list).
 */
@Composable
fun WorkoutSummaryScreen(
    sessionId: Long,
    repository: TrackSelfRepository,
    onClose: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    var summary by remember(sessionId) { mutableStateOf<WorkoutSummaryData?>(null) }
    var isLoading by remember(sessionId) { mutableStateOf(true) }

    LaunchedEffect(sessionId) {
        isLoading = true
        try {
            summary = repository.getWorkoutSummary(sessionId)
        } finally {
            isLoading = false
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = colors.accent)
        }
        return
    }

    val data = summary
    if (data == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Séance introuvable",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Cette séance a peut-être été supprimée ou n'est plus disponible.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text("Retour", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val session = data.session
    var isExiting by remember(session.id) { mutableStateOf(false) }
    fun triggerExit() {
        if (!isExiting) isExiting = true
    }
    BackHandler(enabled = !isExiting) {
        triggerExit()
    }
    LaunchedEffect(isExiting) {
        if (isExiting) {
            delay(360L)
            onClose()
        }
    }
    val comparison = remember(session.totalVolumeKg) {
        FormatUtils.tonnageComparison(session.totalVolumeKg)
    }
    // Set when nothing was lifted: cardio minutes or bodyweight reps replace the tonnage
    val noLoad = remember(data) {
        if (session.totalVolumeKg > 0.0) null else summarizeSessionWithoutLoad(data.sets)
    }
    val heroLabel = noLoad?.label ?: comparison.funLabel.orEmpty()
    val countUp = remember(session.id) { Animatable(0f) }
    LaunchedEffect(session.id) {
        countUp.snapTo(0f)
        countUp.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }
    val progress = countUp.value
    val animatedTonnage = if (noLoad != null) {
        val amount = if (progress >= 0.999f) noLoad.amount else (noLoad.amount * progress).roundToInt()
        "$amount ${noLoad.unit}"
    } else if (progress >= 0.999f) {
        comparison.formattedTonnage
    } else if (session.totalVolumeKg >= 1000.0) {
        String.format(Locale.FRANCE, "%.1f t", (session.totalVolumeKg * progress) / 1000.0)
    } else {
        "${(session.totalVolumeKg * progress).roundToInt()} kg"
    }
    val animatedDuration = FormatUtils.formatDurationShort(
        if (progress >= 0.999f) session.durationSeconds else (session.durationSeconds * progress).roundToLong()
    )
    val animatedSets = "${if (progress >= 0.999f) session.totalSets else (session.totalSets * progress).roundToInt()}"
    val animatedExercises = "${if (progress >= 0.999f) session.exerciseCount else (session.exerciseCount * progress).roundToInt()}"
    val isStronger = (data.volumeChangePercent ?: 0) > 0 || data.progressedExercises.isNotEmpty()
    val headlineLine1 = if (isStronger) "PLUS FORT QUE" else "SÉANCE"
    val headlineLine2 = if (isStronger) "LA DERNIÈRE FOIS." else "VALIDÉE."

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .ambientAccentGlow(boost = if (data.progressedExercises.isNotEmpty()) 0.04f else 0f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Spacer(Modifier.height(12.dp))

            StaggeredReveal(key = session.id, delayMillis = 0, isExiting = isExiting, exitDelayMillis = 160) {
                Column {
                    Text(
                        text = headlineLine1,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Black,
                        color = colors.textPrimary
                    )
                    Text(
                        text = headlineLine2,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Black,
                        color = colors.secondary
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "${session.templateName} · ${FormatUtils.formatFullDateFromMillis(session.finishedAt)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Big palette-driven tonnage hero card
            StaggeredReveal(key = session.id, delayMillis = 60, isExiting = isExiting, exitDelayMillis = 120) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(colors.accent, colors.secondary)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = noLoad?.title ?: "J'AI SOULEVÉ",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onAccent.copy(alpha = 0.85f)
                            )
                            data.volumeChangePercent?.let { pct ->
                                val prefix = if (pct >= 0) "+" else ""
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.onAccent)
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "$prefix$pct % vs dernière fois",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.accent
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = animatedTonnage,
                                    style = MaterialTheme.typography.displayLarge,
                                    fontSize = 48.sp,
                                    lineHeight = 52.sp,
                                    fontWeight = FontWeight.Black,
                                    color = colors.onAccent
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = heroLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onAccent.copy(alpha = 0.92f)
                                )
                            }

                            val comparisonIcon = comparison.iconRes
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (comparisonIcon != null) Color.Black.copy(alpha = 0.22f) else colors.onAccent
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (comparisonIcon != null) {
                                    Image(
                                        painter = painterResource(id = comparisonIcon),
                                        contentDescription = heroLabel,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(40.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (noLoad?.isCardio == true) {
                                            TrackSelfIcons.DirectionsWalk
                                        } else {
                                            TrackSelfIcons.FitnessCenter
                                        },
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3 stat tiles: Durée | Séries | Exercices
            StaggeredReveal(key = session.id, delayMillis = 120, isExiting = isExiting, exitDelayMillis = 80) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatTile(
                        value = animatedDuration,
                        label = "Durée",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatTile(
                        value = animatedSets,
                        label = "Séries",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatTile(
                        value = animatedExercises,
                        label = "Exercices",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            StaggeredReveal(key = session.id, delayMillis = 180, isExiting = isExiting, exitDelayMillis = 40) {
                Column {
                    // EN PROGRÈS card
                    if (data.progressedExercises.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.card)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "EN PROGRÈS",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = colors.onSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.secondary)
                                    // Attend la fin de l'apparition de la carte (180 + 320 ms).
                                    .accentShimmer(color = colors.onSecondary, startDelayMillis = 500L)
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            data.progressedExercises.forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = colors.border,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.exerciseName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = item.bestPerformanceLabel(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.textPrimary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = item.overload.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.secondary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }

                    // Brand signature
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "TRACKSELF",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Suivi personnel",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // Action buttons
        StaggeredReveal(key = session.id, delayMillis = 240, isExiting = isExiting, exitDelayMillis = 0) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isEphemeralSession(session.templateId, session.templateName) && data.sets.isNotEmpty()) {
                SaveAsTemplateButton(
                    sessionId = session.id,
                    finishedAt = session.finishedAt,
                    repository = repository
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val text = buildString {
                            appendLine("💪 TrackSelf — ${session.templateName}")
                            appendLine(
                                if (noLoad != null) {
                                    "${noLoad.label} : ${noLoad.amount} ${noLoad.unit}"
                                } else {
                                    "Volume total : ${comparison.formattedTonnage} (${comparison.funLabel})"
                                }
                            )
                            appendLine("⏱ ${FormatUtils.formatDurationShort(session.durationSeconds)} · ${session.totalSets} séries · ${session.exerciseCount} exercices")
                            if (data.progressedExercises.isNotEmpty()) {
                                appendLine("\n🔥 En progrès :")
                                data.progressedExercises.forEach {
                                    appendLine("• ${it.exerciseName} : ${it.bestPerformanceLabel()} (${it.overload.label})")
                                }
                            }
                        }
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Partager ma séance"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Partager", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { triggerExit() },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text("Terminer", color = colors.onAccent, fontWeight = FontWeight.ExtraBold)
                }
            }
            }
        }
    }
}

/** Keeps an ephemeral workout as a template. Works once, then only confirms that it is saved. */
@Composable
private fun SaveAsTemplateButton(
    sessionId: Long,
    finishedAt: Long,
    repository: TrackSelfRepository
) {
    val colors = TrackSelfThemeTokens.colors
    val scope = rememberCoroutineScope()
    var isSaved by rememberSaveable(sessionId) { mutableStateOf(false) }
    var showDialog by remember(sessionId) { mutableStateOf(false) }
    var isSaving by remember(sessionId) { mutableStateOf(false) }
    var error by remember(sessionId) { mutableStateOf<String?>(null) }
    var name by rememberSaveable(sessionId) { mutableStateOf(defaultTemplateNameFor(finishedAt)) }

    TextButton(
        onClick = {
            error = null
            showDialog = true
        },
        enabled = !isSaved,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = colors.accent,
            disabledContentColor = colors.secondary
        )
    ) {
        Icon(
            imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isSaved) "Modèle enregistré" else "Enregistrer comme modèle",
            fontWeight = FontWeight.Bold
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDialog = false },
            containerColor = colors.card,
            title = { Text("Enregistrer comme modèle", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Nom du modèle") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        errorBorderColor = colors.danger,
                        errorLabelColor = colors.danger,
                        errorSupportingTextColor = colors.danger,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        errorTextColor = colors.textPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving && name.isNotBlank(),
                    onClick = {
                        if (isSaving) return@TextButton
                        isSaving = true
                        scope.launch {
                            try {
                                when (repository.saveSessionAsTemplate(sessionId, name)) {
                                    SaveAsTemplateResult.SAVED -> {
                                        isSaved = true
                                        showDialog = false
                                    }
                                    SaveAsTemplateResult.BLANK_NAME -> error = "Donne un nom à ton modèle."
                                    SaveAsTemplateResult.DUPLICATE_NAME -> error = "Tu as déjà un modèle avec ce nom."
                                    SaveAsTemplateResult.NO_EXERCISE -> error = "Les exercices de cette séance n'existent plus."
                                }
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                ) {
                    Text("Enregistrer", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !isSaving, onClick = { showDialog = false }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }
}

/** Top weight of the session, or best set in reps for a bodyweight exercise. */
private fun ExerciseProgressItem.bestPerformanceLabel(): String =
    if (bestWeightKg > 0.0) {
        "${FormatUtils.formatWeight(bestWeightKg)} kg"
    } else {
        "$bestReps rep${if (bestReps > 1) "s" else ""}"
    }

@Composable
private fun StaggeredReveal(
    key: Any,
    delayMillis: Int,
    isExiting: Boolean,
    exitDelayMillis: Int,
    content: @Composable () -> Unit
) {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key, isExiting) {
        if (!isExiting) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        } else {
            if (exitDelayMillis > 0) delay(exitDelayMillis.toLong())
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            )
        }
    }
    val p = progress.value
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = p
            translationY = (1f - p) * 18.dp.toPx()
        }
    ) {
        content()
    }
}

@Composable
private fun SummaryStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}
