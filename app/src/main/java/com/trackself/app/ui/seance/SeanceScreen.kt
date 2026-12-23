package com.trackself.app.ui.seance

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackself.app.data.db.WorkoutTemplateWithExercises
import com.trackself.app.data.repository.EPHEMERAL_TEMPLATE_ID
import com.trackself.app.data.repository.EPHEMERAL_WORKOUT_NAME
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.pressScale
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.ui.theme.ambientAccentGlow
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.formatRepTargetSummary
import com.trackself.app.workout.ActiveWorkoutDraft

private class OffsetHolder(var value: Offset = Offset.Unspecified)

@Composable
fun SeanceScreen(
    templates: List<WorkoutTemplateWithExercises>,
    interruptedWorkout: ActiveWorkoutDraft?,
    onResumeWorkout: (Offset) -> Unit,
    onDiscardWorkout: () -> Unit,
    onStartTemplate: (Long, Offset) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onCreateTemplate: () -> Unit,
    onRestoreTemplate: (Long) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    var volumeExpanded by remember { mutableStateOf(true) }
    var archivedExpanded by remember { mutableStateOf(false) }
    val expandedTemplateIds = remember { mutableStateMapOf<Long, Boolean>() }
    var pendingStart by remember { mutableStateOf<Pair<Long, Offset>?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    // Starting another workout erases the interrupted one
    fun startWorkout(templateId: Long, origin: Offset) {
        if (interruptedWorkout != null && interruptedWorkout.completedSets > 0) {
            pendingStart = templateId to origin
        } else {
            onStartTemplate(templateId, origin)
        }
    }

    val activeTemplates = remember(templates) { templates.filter { !it.template.isArchived } }
    val archivedTemplates = remember(templates) { templates.filter { it.template.isArchived } }

    // Aggregate weekly planned sets by muscle group across active templates (like FitSelf screenshot)
    val volumeByMuscle = remember(activeTemplates) {
        val counts = mutableMapOf<String, Int>()
        activeTemplates.forEach { t ->
            t.items.forEach { item ->
                if (!item.exercise.isCardio) {
                    counts[item.exercise.muscleGroup] =
                        (counts[item.exercise.muscleGroup] ?: 0) + item.link.targetSets
                }
            }
        }
        counts.entries.sortedByDescending { it.value }
    }
    val maxMuscleSets = (volumeByMuscle.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .ambientAccentGlow(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "SÉANCE",
                subtitle = "${activeTemplates.size} séance${if (activeTemplates.size > 1) "s" else ""}",
                helpTitle = "Tes séances de musculation",
                helpMessage = "Appuie sur une séance pour voir ses exercices, lance-la avec le bouton Lecture (▶), modifie-la avec le crayon (✎) ou crée une nouvelle séance personnalisée. Avec « Séance libre », tu t'entraînes sans modèle en ajoutant tes exercices au fur et à mesure. Le volume semaine totalise automatiquement tes séries prévues par groupe musculaire."
            )
        }

        if (interruptedWorkout != null) {
            item(key = "interrupted_workout") {
                InterruptedWorkoutCard(
                    draft = interruptedWorkout,
                    onResume = onResumeWorkout,
                    onDiscard = {
                        if (interruptedWorkout.completedSets > 0) showDiscardConfirm = true else onDiscardWorkout()
                    },
                    modifier = Modifier.animateItem()
                )
            }
        }

        // MES SÉANCES card
        item {
            Column {
                SectionLabel("MES SÉANCES")
                TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                    activeTemplates.forEachIndexed { index, item ->
                        val isExpanded = expandedTemplateIds[item.template.id] == true
                        val strengthCount = item.items.count { !it.exercise.isCardio }
                        val cardioCount = item.items.count { it.exercise.isCardio }
                        val subtitleParts = buildList {
                            add("$strengthCount exercice${if (strengthCount > 1) "s" else ""}")
                            if (cardioCount > 0) add("$cardioCount cardio")
                            add(FormatUtils.formatLastPerformed(item.template.lastPerformedAt))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedTemplateIds[item.template.id] = !isExpanded }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.template.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = subtitleParts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            // Play button
                            val playCenterHolder = remember(item.template.id) { OffsetHolder() }
                            val playInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .pressScale(
                                        pressedScale = 0.90f,
                                        interactionSource = playInteraction
                                    )
                                    .onGloballyPositioned { coords ->
                                        playCenterHolder.value = coords.boundsInRoot().center
                                    }
                                    .clip(CircleShape)
                                    .background(colors.accentSoft)
                                    .clickable(
                                        interactionSource = playInteraction,
                                        indication = LocalIndication.current
                                    ) {
                                        startWorkout(item.template.id, playCenterHolder.value)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Démarrer ${item.template.name}",
                                    tint = colors.accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            // Edit button
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onEditTemplate(item.template.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Modifier ${item.template.name}",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            val sortedItems = remember(item.items) {
                                item.items.sortedBy { it.link.sortOrder }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.cardElevated.copy(alpha = 0.55f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (sortedItems.isEmpty()) {
                                    Text(
                                        text = "Aucun exercice dans cette séance",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted
                                    )
                                } else {
                                    var strengthCounter = 0
                                    sortedItems.forEach { exItem ->
                                        val isCardio = exItem.exercise.isCardio
                                        if (!isCardio) strengthCounter += 1
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isCardio) colors.emeraldSoft else colors.accentSoft),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isCardio) {
                                                    Icon(
                                                        imageVector = TrackSelfIcons.DirectionsWalk,
                                                        contentDescription = null,
                                                        tint = colors.emerald,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = "$strengthCounter",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.accent
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = exItem.exercise.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (isCardio) "Cardio" else exItem.exercise.muscleGroup,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isCardio) colors.emerald else colors.textSecondary
                                                )
                                                if (exItem.exercise.lastNote.isNotBlank()) {
                                                    Text(
                                                        text = "Note : ${exItem.exercise.lastNote}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isCardio) colors.emerald else colors.accent,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(horizontalAlignment = Alignment.End) {
                                                if (isCardio) {
                                                    Text(
                                                        text = exItem.link.targetRepRange.ifBlank { "15 min" },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.emerald
                                                    )
                                                } else {
                                                    Text(
                                                        text = "${exItem.link.targetSets} × ${formatRepTargetSummary(exItem.link.targetRepRange)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textPrimary
                                                    )
                                                    Text(
                                                        text = FormatUtils.formatRestDuration(exItem.link.restSeconds),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                    }

                    // + Nouvelle séance row inside card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onCreateTemplate)
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "Nouvelle séance",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.accent
                        )
                    }
                }
            }
        }

        item {
            val startCenterHolder = remember { OffsetHolder() }
            TrackSelfCard(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                onClick = { startWorkout(EPHEMERAL_TEMPLATE_ID, startCenterHolder.value) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = EPHEMERAL_WORKOUT_NAME,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Sans modèle, exercices au fur et à mesure",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .onGloballyPositioned { coords ->
                                startCenterHolder.value = coords.boundsInRoot().center
                            }
                            .clip(CircleShape)
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Démarrer une séance libre",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Volume semaine collapsible card (just like FitSelf screenshot 101608)
        if (volumeByMuscle.isNotEmpty()) {
            item {
                TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { volumeExpanded = !volumeExpanded },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.BarChart,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Volume semaine",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Séries par groupe · toutes séances",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = if (volumeExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                    }

                    AnimatedVisibility(visible = volumeExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            volumeByMuscle.forEach { (muscle, sets) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = muscle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        modifier = Modifier.width(126.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(9.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(colors.cardElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(sets.toFloat() / maxMuscleSets.toFloat())
                                                .height(9.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(colors.accent)
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        text = "$sets sér.",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        modifier = Modifier.width(50.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (archivedTemplates.isNotEmpty()) {
            item {
                TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { archivedExpanded = !archivedExpanded },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.cardElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.Archive,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Séances archivées",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${archivedTemplates.size} séance${if (archivedTemplates.size > 1) "s" else ""} · historique conservé",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = if (archivedExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                    }

                    AnimatedVisibility(visible = archivedExpanded) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            archivedTemplates.forEachIndexed { index, item ->
                                if (index > 0) {
                                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                                }
                                val strengthCount = item.items.count { !it.exercise.isCardio }
                                val cardioCount = item.items.count { it.exercise.isCardio }
                                val subtitleParts = buildList {
                                    add("$strengthCount exercice${if (strengthCount > 1) "s" else ""}")
                                    if (cardioCount > 0) add("$cardioCount cardio")
                                    add(FormatUtils.formatLastPerformed(item.template.lastPerformedAt))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.template.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = subtitleParts.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentSoft)
                                            .clickable { onRestoreTemplate(item.template.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = TrackSelfIcons.Unarchive,
                                            contentDescription = "Restaurer ${item.template.name}",
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { onEditTemplate(item.template.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Modifier ${item.template.name}",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscardConfirm && interruptedWorkout != null) {
        LoseInterruptedWorkoutDialog(
            draft = interruptedWorkout,
            title = "Abandonner la séance ?",
            confirmLabel = "Abandonner",
            onConfirm = {
                showDiscardConfirm = false
                onDiscardWorkout()
            },
            onDismiss = { showDiscardConfirm = false }
        )
    }

    pendingStart?.let { (templateId, origin) ->
        if (interruptedWorkout == null) return@let
        LoseInterruptedWorkoutDialog(
            draft = interruptedWorkout,
            title = "Démarrer une autre séance ?",
            confirmLabel = "Démarrer",
            onConfirm = {
                pendingStart = null
                onStartTemplate(templateId, origin)
            },
            onDismiss = { pendingStart = null }
        )
    }
}

private fun formatSetCount(count: Int): String = "$count série${if (count > 1) "s" else ""}"

/** Workout left unfinished because Android closed the app. */
@Composable
private fun InterruptedWorkoutCard(
    draft: ActiveWorkoutDraft,
    onResume: (Offset) -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    val resumeCenterHolder = remember { OffsetHolder() }
    TrackSelfCard(
        modifier = modifier,
        onClick = { onResume(resumeCenterHolder.value) },
        borderColor = colors.accent.copy(alpha = 0.5f),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = "Séance interrompue",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.accent
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${draft.workoutTitle} (${formatSetCount(draft.completedSets)})",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDiscard, modifier = Modifier.weight(1f)) {
                Text("Abandonner", color = colors.danger, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onResume(resumeCenterHolder.value) },
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        resumeCenterHolder.value = coords.boundsInRoot().center
                    },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Text("Reprendre", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LoseInterruptedWorkoutDialog(
    draft: ActiveWorkoutDraft,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sets = if (draft.completedSets > 1) {
        "Tes ${draft.completedSets} séries validées seront perdues"
    } else {
        "Ta série validée sera perdue"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = { Text(title, color = colors.textPrimary) },
        text = {
            Text("$sets : la séance « ${draft.workoutTitle} » n'est pas terminée.", color = colors.textSecondary)
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = colors.danger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = colors.accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}
