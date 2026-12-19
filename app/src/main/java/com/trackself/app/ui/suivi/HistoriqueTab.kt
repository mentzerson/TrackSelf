package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trackself.app.data.db.WorkoutSessionEntity
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutTemplateWithExercises
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import kotlinx.coroutines.launch

private sealed interface HistoryFilter {
    data object All : HistoryFilter
    data class ActiveTemplate(val templateId: Long, val templateName: String) : HistoryFilter
    data class Archived(val templateId: Long? = null) : HistoryFilter
}

@Composable
fun HistoriqueTab(
    templates: List<WorkoutTemplateWithExercises>,
    sessions: List<WorkoutSessionWithSets>,
    repository: TrackSelfRepository,
    onOpenSummary: (Long) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val scope = rememberCoroutineScope()
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var deleteCandidate by remember { mutableStateOf<WorkoutSessionEntity?>(null) }
    var selectedFilter by remember { mutableStateOf<HistoryFilter>(HistoryFilter.All) }

    val activeTemplates = remember(templates) {
        templates.filter { !it.template.isArchived }.map { it.template }
    }
    val archivedTemplates = remember(templates) {
        templates.filter { it.template.isArchived }.map { it.template }
    }
    val archivedTemplateIds = remember(archivedTemplates) {
        archivedTemplates.map { it.id }.toSet()
    }

    LaunchedEffect(activeTemplates, archivedTemplates) {
        when (val filter = selectedFilter) {
            is HistoryFilter.ActiveTemplate -> {
                if (activeTemplates.none { it.id == filter.templateId }) {
                    selectedFilter = HistoryFilter.All
                }
            }
            is HistoryFilter.Archived -> {
                if (filter.templateId != null && archivedTemplates.none { it.id == filter.templateId }) {
                    selectedFilter = HistoryFilter.Archived(null)
                }
            }
            HistoryFilter.All -> Unit
        }
    }

    val filteredSessions = remember(sessions, selectedFilter, archivedTemplateIds) {
        when (val filter = selectedFilter) {
            HistoryFilter.All -> sessions
            is HistoryFilter.ActiveTemplate -> sessions.filter {
                it.session.templateId == filter.templateId ||
                    (it.session.templateId == null && it.session.templateName.equals(filter.templateName, ignoreCase = true))
            }
            is HistoryFilter.Archived -> {
                if (filter.templateId == null) {
                    sessions.filter { it.session.templateId != null && it.session.templateId in archivedTemplateIds }
                } else {
                    sessions.filter { it.session.templateId == filter.templateId }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "HISTORIQUE",
                subtitle = "${filteredSessions.size} séance${if (filteredSessions.size > 1) "s" else ""} terminée${if (filteredSessions.size > 1) "s" else ""}"
            )
        }

        item {
            Column {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "filter_all") {
                        PillFilterChip(
                            label = "Tout",
                            selected = selectedFilter == HistoryFilter.All,
                            onClick = { selectedFilter = HistoryFilter.All }
                        )
                    }
                    items(activeTemplates, key = { "active_${it.id}" }) { template ->
                        PillFilterChip(
                            label = template.name,
                            selected = (selectedFilter as? HistoryFilter.ActiveTemplate)?.templateId == template.id,
                            onClick = { selectedFilter = HistoryFilter.ActiveTemplate(template.id, template.name) }
                        )
                    }
                    item(key = "filter_archived") {
                        PillFilterChip(
                            label = if (archivedTemplates.isEmpty()) "Archivées" else "Archivées (${archivedTemplates.size})",
                            selected = selectedFilter is HistoryFilter.Archived,
                            onClick = { selectedFilter = HistoryFilter.Archived(null) }
                        )
                    }
                }

                AnimatedVisibility(visible = selectedFilter is HistoryFilter.Archived && archivedTemplates.size > 1) {
                    LazyRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "archived_all") {
                            PillFilterChip(
                                label = "Toutes",
                                selected = (selectedFilter as? HistoryFilter.Archived)?.templateId == null,
                                onClick = { selectedFilter = HistoryFilter.Archived(null) }
                            )
                        }
                        items(archivedTemplates, key = { "archived_${it.id}" }) { template ->
                            PillFilterChip(
                                label = template.name,
                                selected = (selectedFilter as? HistoryFilter.Archived)?.templateId == template.id,
                                onClick = { selectedFilter = HistoryFilter.Archived(template.id) }
                            )
                        }
                    }
                }
            }
        }

        if (filteredSessions.isEmpty()) {
            item {
                val emptyMessage = when {
                    sessions.isEmpty() -> "Aucune séance enregistrée pour l'instant. Lance une séance depuis l'onglet Séance !"
                    selectedFilter is HistoryFilter.Archived && archivedTemplates.isEmpty() -> "Aucune séance archivée pour l'instant."
                    selectedFilter is HistoryFilter.Archived -> "Aucune séance enregistrée pour ce modèle archivé."
                    else -> "Aucune séance enregistrée pour cette séance."
                }
                TrackSelfCard(contentPadding = PaddingValues(24.dp)) {
                    Text(
                        text = emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            items(filteredSessions, key = { it.session.id }) { item ->
                val s = item.session
                val isArchivedSession = s.templateId != null && s.templateId in archivedTemplateIds
                val isExpanded = expandedId == s.id
                val tonnage = remember(s.totalVolumeKg) { FormatUtils.tonnageComparison(s.totalVolumeKg) }

                val chevronRotation by animateFloatAsState(
                    targetValue = if (isExpanded) 180f else 0f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "historyChevronRotation_${s.id}"
                )

                TrackSelfCard(
                    contentPadding = PaddingValues(16.dp),
                    onClick = { expandedId = if (isExpanded) null else s.id }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(TrackSelfIcons.FitnessCenter, null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = s.templateName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                if (isArchivedSession) {
                                    Text(
                                        text = " · Archivée",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }
                            Text(
                                text = "${FormatUtils.formatFullDateFromMillis(s.finishedAt)} · ${FormatUtils.formatDurationShort(s.durationSeconds)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "${tonnage.formattedTonnage} · ${s.totalSets} séries · ${s.exerciseCount} exos",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.emerald
                            )
                        }

                        IconButton(onClick = { onOpenSummary(s.id) }) {
                            Icon(TrackSelfIcons.EmojiEvents, "Voir le récap", tint = colors.emerald, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { deleteCandidate = s }) {
                            Icon(Icons.Rounded.Delete, "Supprimer", tint = colors.textMuted, modifier = Modifier.size(19.dp))
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Réduire la séance" else "Dérouler la séance",
                            tint = colors.textSecondary,
                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = colors.border)
                            val groupedFormatted = remember(item.sets) {
                                item.sets
                                    .groupBy { it.exerciseName }
                                    .map { (exName, exSets) ->
                                        exName to exSets.sortedBy { it.setNumber }.joinToString("  ·  ") {
                                            "${FormatUtils.formatWeight(it.weightKg)} kg × ${it.reps}"
                                        }
                                    }
                            }
                            groupedFormatted.forEach { (exName, formattedSets) ->
                                Column {
                                    Text(
                                        text = exName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = formattedSets,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = colors.card,
            title = { Text("Supprimer cette séance ?", color = colors.textPrimary) },
            text = {
                Text(
                    "Supprimer « ${target.templateName} » de ton historique ?",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.deleteSession(target)
                            deleteCandidate = null
                        }
                    }
                ) {
                    Text("Supprimer", color = colors.coral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }
}
