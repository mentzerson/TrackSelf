package com.trackself.app.ui.suivi

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.SegmentedBar
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.PhotoStorage

@Composable
fun CompareCheckInsScreen(
    checkIns: List<BodyCheckInEntity>,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current

    val fullBilans = remember(checkIns) {
        checkIns.filter { it.isFullBilan }.sortedBy { it.dateEpochDay }
    }

    var beforeIdx by remember(fullBilans) { mutableIntStateOf(0) }
    var afterIdx by remember(fullBilans) { mutableIntStateOf((fullBilans.lastIndex).coerceAtLeast(0)) }
    var photoAngle by remember { mutableIntStateOf(0) } // 0 Face, 1 Profil, 2 Dos

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "COMPARER",
                subtitle = "Photos et ressentis",
                onBack = onBack
            )
        }

        if (fullBilans.size < 2) {
            item {
                TrackSelfCard(contentPadding = PaddingValues(24.dp)) {
                    Text(
                        text = "Enregistre au moins 2 bilans complets pour comparer tes photos, mensurations et ressentis côte à côte.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            val before = fullBilans[beforeIdx.coerceIn(0, fullBilans.lastIndex)]
            val after = fullBilans[afterIdx.coerceIn(0, fullBilans.lastIndex)]

            item {
                Column {
                    SectionLabel("BILAN AVANT")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(fullBilans, key = { _, b -> b.id }) { idx, b ->
                            PillFilterChip(
                                label = FormatUtils.formatShortDate(b.dateEpochDay),
                                selected = idx == beforeIdx,
                                onClick = { beforeIdx = idx }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SectionLabel("BILAN APRÈS")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(fullBilans, key = { _, b -> b.id }) { idx, b ->
                            PillFilterChip(
                                label = FormatUtils.formatShortDate(b.dateEpochDay),
                                selected = idx == afterIdx,
                                onClick = { afterIdx = idx }
                            )
                        }
                    }
                }
            }

            item {
                SegmentedBar(
                    items = listOf("Face", "Profil", "Dos"),
                    selectedIndex = photoAngle,
                    onSelect = { photoAngle = it }
                )
            }

            // Side-by-side photos
            item {
                val beforePath = when (photoAngle) {
                    0 -> before.photoFrontPath
                    1 -> before.photoSidePath
                    else -> before.photoBackPath
                }
                val afterPath = when (photoAngle) {
                    0 -> after.photoFrontPath
                    1 -> after.photoSidePath
                    else -> after.photoBackPath
                }
                val density = LocalDensity.current
                val compareWidthPx = remember(density) { with(density) { 260.dp.roundToPx() } }
                val compareHeightPx = remember(density) { with(density) { 360.dp.roundToPx() } }
                val beforeFile = remember(beforePath) { PhotoStorage.resolvePhotoFile(context, beforePath) }
                val afterFile = remember(afterPath) { PhotoStorage.resolvePhotoFile(context, afterPath) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        FormatUtils.formatNumericDate(before.dateEpochDay) to beforeFile,
                        FormatUtils.formatNumericDate(after.dateEpochDay) to afterFile
                    ).forEach { (dateLabel, file) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.72f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.card),
                                contentAlignment = Alignment.Center
                            ) {
                                Crossfade(
                                    targetState = file to dateLabel,
                                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                    label = "comparePhoto"
                                ) { (targetFile, targetDateLabel) ->
                                    val request = remember(targetFile, compareWidthPx, compareHeightPx) {
                                        targetFile?.let {
                                            ImageRequest.Builder(context)
                                                .data(it)
                                                .size(compareWidthPx, compareHeightPx)
                                                .build()
                                        }
                                    }
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (request != null) {
                                            AsyncImage(
                                                model = request,
                                                contentDescription = targetDateLabel,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text("Pas de photo", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Crossfade(
                                targetState = dateLabel,
                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                label = "comparePhotoDate"
                            ) { label ->
                                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }

            // Side-by-side metrics table
            item {
                val rows = listOf(
                    Triple("Poids (kg)", before.weightKg, after.weightKg),
                    Triple("Cou (cm)", before.neckCm, after.neckCm),
                    Triple("Épaules (cm)", before.shouldersCm, after.shouldersCm),
                    Triple("Poitrine (cm)", before.chestCm, after.chestCm),
                    Triple("Taille (cm)", before.waistCm, after.waistCm),
                    Triple("Hanches (cm)", before.hipsCm, after.hipsCm),
                    Triple("Bras G (cm)", before.armLeftCm, after.armLeftCm),
                    Triple("Bras D (cm)", before.armRightCm, after.armRightCm),
                    Triple("Cuisse G (cm)", before.thighLeftCm, after.thighLeftCm),
                    Triple("Cuisse D (cm)", before.thighRightCm, after.thighRightCm),
                    Triple("Mollets (cm)", before.calvesCm, after.calvesCm)
                ).filter { it.second != null || it.third != null }

                if (rows.isNotEmpty()) {
                    TrackSelfCard(contentPadding = PaddingValues(16.dp)) {
                        Text("MENSURATIONS", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(10.dp))
                        Crossfade(
                            targetState = before to after,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "compareMetrics"
                        ) { (bItem, aItem) ->
                            val targetRows = listOf(
                                Triple("Poids (kg)", bItem.weightKg, aItem.weightKg),
                                Triple("Cou (cm)", bItem.neckCm, aItem.neckCm),
                                Triple("Épaules (cm)", bItem.shouldersCm, aItem.shouldersCm),
                                Triple("Poitrine (cm)", bItem.chestCm, aItem.chestCm),
                                Triple("Taille (cm)", bItem.waistCm, aItem.waistCm),
                                Triple("Hanches (cm)", bItem.hipsCm, aItem.hipsCm),
                                Triple("Bras G (cm)", bItem.armLeftCm, aItem.armLeftCm),
                                Triple("Bras D (cm)", bItem.armRightCm, aItem.armRightCm),
                                Triple("Cuisse G (cm)", bItem.thighLeftCm, aItem.thighLeftCm),
                                Triple("Cuisse D (cm)", bItem.thighRightCm, aItem.thighRightCm),
                                Triple("Mollets (cm)", bItem.calvesCm, aItem.calvesCm)
                            ).filter { it.second != null || it.third != null }
                            Column {
                                targetRows.forEachIndexed { idx, (label, v1, v2) ->
                                    if (idx > 0) HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                                    val delta = if (v1 != null && v2 != null) v2 - v1 else null
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1.2f))
                                        Text(
                                            v1?.let { FormatUtils.formatWeight(it) } ?: "-",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary,
                                            modifier = Modifier.weight(0.7f)
                                        )
                                        Text(
                                            v2?.let { FormatUtils.formatWeight(it) } ?: "-",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            modifier = Modifier.weight(0.7f)
                                        )
                                        Text(
                                            delta?.let { FormatUtils.formatDelta(it) } ?: "-",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                delta == null -> colors.textMuted
                                                delta > 0 -> colors.emerald
                                                delta < 0 -> colors.sky
                                                else -> colors.textSecondary
                                            },
                                            modifier = Modifier.weight(0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Feelings comparison
            item {
                TrackSelfCard(contentPadding = PaddingValues(16.dp)) {
                    Text("RESSENTIS", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Crossfade(
                        targetState = before to after,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "compareFeelings"
                    ) { (bItem, aItem) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FeelingColumn(FormatUtils.formatShortDate(bItem.dateEpochDay), bItem, Modifier.weight(1f))
                            FeelingColumn(FormatUtils.formatShortDate(aItem.dateEpochDay), aItem, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeelingColumn(
    dateLabel: String,
    item: BodyCheckInEntity,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(dateLabel, style = MaterialTheme.typography.labelMedium, color = colors.accent)
        if (item.moodTag.isNotBlank()) {
            Text(item.moodTag, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        }
        item.energyScore?.let { Text("Énergie : $it/5", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary) }
        item.sleepQualityScore?.let { Text("Sommeil : $it/5", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary) }
        item.recoveryScore?.let { Text("Forme : $it/5", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary) }
        item.stressScore?.let { Text("Stress : $it/5", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary) }
        if (item.feelingsNote.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(item.feelingsNote, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
        }
    }
}
