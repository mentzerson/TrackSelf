package com.trackself.app.ui.seance

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.trackself.app.ui.components.TrackSelfIcons
import com.trackself.app.ui.theme.TrackSelfThemeTokens

data class ReorderableExerciseItem(
    val key: Any,
    val name: String,
    val isCardio: Boolean,
    val badge: String = ""
)

@Composable
fun ExerciseReorderOverlay(
    visible: Boolean,
    strengthItems: List<ReorderableExerciseItem>,
    cardioItems: List<ReorderableExerciseItem> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (orderedStrengthKeys: List<Any>, orderedCardioKeys: List<Any>) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    BackHandler(enabled = visible) { onDismiss() }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
            scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ),
        exit = fadeOut(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
            scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
            ),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
    ) {
        val strengthList = remember(visible, strengthItems) {
            mutableStateListOf<ReorderableExerciseItem>().apply { addAll(strengthItems) }
        }
        val cardioList = remember(visible, cardioItems) {
            mutableStateListOf<ReorderableExerciseItem>().apply { addAll(cardioItems) }
        }

        var draggedKey by remember { mutableStateOf<Any?>(null) }
        var draggedSection by remember { mutableStateOf<String?>(null) }
        val dragOffsetY = remember { mutableFloatStateOf(0f) }

        fun clearDragState() {
            draggedKey = null
            draggedSection = null
            dragOffsetY.floatValue = 0f
        }

        LaunchedEffect(visible) {
            if (!visible) clearDragState()
        }

        val showSectionHeaders = strengthList.isNotEmpty() && cardioList.isNotEmpty()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .pointerInput(Unit) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Minimal header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.cardElevated)
                            .clickable {
                                clearDragState()
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Annuler",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Réorganiser",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Glisse une ligne pour déplacer",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.accent)
                            .clickable {
                                clearDragState()
                                onConfirm(
                                    strengthList.map { it.key },
                                    cardioList.map { it.key }
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Valider",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onAccent
                        )
                    }
                }

                // Ultra-compact adaptive list (fits everything on screen whenever possible)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    val totalRows = strengthList.size + cardioList.size
                    val headerReservedDp = if (showSectionHeaders) 58.dp else 0.dp
                    val sectionGapDp = if (showSectionHeaders) 12.dp else 0.dp
                    val availableForRowsDp = (maxHeight - headerReservedDp - sectionGapDp - 12.dp).coerceAtLeast(100.dp)

                    val defaultRowDp = 46.dp
                    val defaultSpacingDp = 6.dp
                    val neededDefaultDp = if (totalRows > 0) {
                        defaultRowDp * totalRows + defaultSpacingDp * (totalRows - 1).coerceAtLeast(0)
                    } else 0.dp

                    val spacingDp: Dp = if (neededDefaultDp <= availableForRowsDp) defaultSpacingDp else 4.dp
                    val rowHeightDp: Dp = if (neededDefaultDp <= availableForRowsDp || totalRows == 0) {
                        defaultRowDp
                    } else {
                        val spacingTotal = spacingDp * (totalRows - 1).coerceAtLeast(0)
                        ((availableForRowsDp - spacingTotal) / totalRows).coerceIn(34.dp, defaultRowDp)
                    }
                    val totalNeededActualDp = if (totalRows > 0) {
                        rowHeightDp * totalRows + spacingDp * (totalRows - 1).coerceAtLeast(0) + headerReservedDp + sectionGapDp + 12.dp
                    } else 0.dp
                    val needsScroll = totalNeededActualDp > maxHeight

                    val rowHeightPx = with(density) { rowHeightDp.toPx() }
                    val spacingPx = with(density) { spacingDp.toPx() }
                    val stepPx = (rowHeightPx + spacingPx).coerceAtLeast(1f)
                    val scrollState = rememberScrollState()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState, enabled = draggedKey == null && needsScroll)
                            .padding(bottom = 12.dp)
                    ) {
                        if (strengthList.isNotEmpty()) {
                            if (showSectionHeaders) {
                                Text(
                                    text = "MUSCULATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textMuted,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                                )
                            }
                            ReorderSectionList(
                                sectionId = "strength",
                                items = strengthList,
                                rowHeight = rowHeightDp,
                                spacing = spacingDp,
                                stepPx = stepPx,
                                draggedKey = draggedKey,
                                draggedSection = draggedSection,
                                dragOffsetYProvider = { dragOffsetY.floatValue },
                                onDragStart = { startKey ->
                                    if (draggedKey != null) return@ReorderSectionList
                                    draggedSection = "strength"
                                    draggedKey = startKey
                                    dragOffsetY.floatValue = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragDelta = { deltaY ->
                                    val currentKey = draggedKey ?: return@ReorderSectionList
                                    if (draggedSection != "strength") return@ReorderSectionList
                                    var idx = strengthList.indexOfFirst { it.key == currentKey }
                                    if (idx !in strengthList.indices) return@ReorderSectionList
                                    var nextOffset = dragOffsetY.floatValue + deltaY
                                    while (nextOffset > stepPx * 0.5f && idx < strengthList.lastIndex) {
                                        val moved = strengthList.removeAt(idx)
                                        strengthList.add(idx + 1, moved)
                                        idx++
                                        nextOffset -= stepPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    while (nextOffset < -stepPx * 0.5f && idx > 0) {
                                        val moved = strengthList.removeAt(idx)
                                        strengthList.add(idx - 1, moved)
                                        idx--
                                        nextOffset += stepPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val minOffset = if (idx == 0) -stepPx * 0.35f else -stepPx * 1.15f
                                    val maxOffset = if (idx == strengthList.lastIndex) stepPx * 0.35f else stepPx * 1.15f
                                    dragOffsetY.floatValue = nextOffset.coerceIn(minOffset, maxOffset)
                                },
                                onDragEnd = { clearDragState() }
                            )
                        }

                        if (showSectionHeaders) {
                            Spacer(Modifier.height(12.dp))
                        }

                        if (cardioList.isNotEmpty()) {
                            if (showSectionHeaders) {
                                Text(
                                    text = "CARDIO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textMuted,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                                )
                            }
                            ReorderSectionList(
                                sectionId = "cardio",
                                items = cardioList,
                                rowHeight = rowHeightDp,
                                spacing = spacingDp,
                                stepPx = stepPx,
                                draggedKey = draggedKey,
                                draggedSection = draggedSection,
                                dragOffsetYProvider = { dragOffsetY.floatValue },
                                onDragStart = { startKey ->
                                    if (draggedKey != null) return@ReorderSectionList
                                    draggedSection = "cardio"
                                    draggedKey = startKey
                                    dragOffsetY.floatValue = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragDelta = { deltaY ->
                                    val currentKey = draggedKey ?: return@ReorderSectionList
                                    if (draggedSection != "cardio") return@ReorderSectionList
                                    var idx = cardioList.indexOfFirst { it.key == currentKey }
                                    if (idx !in cardioList.indices) return@ReorderSectionList
                                    var nextOffset = dragOffsetY.floatValue + deltaY
                                    while (nextOffset > stepPx * 0.5f && idx < cardioList.lastIndex) {
                                        val moved = cardioList.removeAt(idx)
                                        cardioList.add(idx + 1, moved)
                                        idx++
                                        nextOffset -= stepPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    while (nextOffset < -stepPx * 0.5f && idx > 0) {
                                        val moved = cardioList.removeAt(idx)
                                        cardioList.add(idx - 1, moved)
                                        idx--
                                        nextOffset += stepPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val minOffset = if (idx == 0) -stepPx * 0.35f else -stepPx * 1.15f
                                    val maxOffset = if (idx == cardioList.lastIndex) stepPx * 0.35f else stepPx * 1.15f
                                    dragOffsetY.floatValue = nextOffset.coerceIn(minOffset, maxOffset)
                                },
                                onDragEnd = { clearDragState() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderSectionList(
    sectionId: String,
    items: List<ReorderableExerciseItem>,
    rowHeight: Dp,
    spacing: Dp,
    stepPx: Float,
    draggedKey: Any?,
    draggedSection: String?,
    dragOffsetYProvider: () -> Float,
    onDragStart: (Any) -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val currentItems by rememberUpdatedState(items)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(sectionId, stepPx) {
                try {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            if (currentItems.size <= 1) return@detectDragGestures
                            val hitIdx = (startOffset.y / stepPx).toInt().coerceIn(0, currentItems.lastIndex)
                            currentOnDragStart(currentItems[hitIdx].key)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentOnDragDelta(dragAmount.y)
                        },
                        onDragEnd = { currentOnDragEnd() },
                        onDragCancel = { currentOnDragEnd() }
                    )
                } finally {
                    currentOnDragEnd()
                }
            },
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        items.forEachIndexed { idx, item ->
            key(item.key) {
                val isDragging = draggedSection == sectionId && draggedKey == item.key
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .zIndex(if (isDragging) 2f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                translationY = dragOffsetYProvider()
                                scaleX = 1.02f
                                scaleY = 1.02f
                                shadowElevation = 14f
                            }
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDragging) colors.cardElevated else colors.card,
                    border = BorderStroke(
                        width = if (isDragging) 1.5.dp else 1.dp,
                        color = if (isDragging) colors.accent else colors.border
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.DragHandle,
                            contentDescription = null,
                            tint = if (isDragging) colors.accent else colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isCardio) colors.emerald else colors.accent,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.badge.isNotBlank() || item.isCardio) {
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (item.isCardio) {
                                    Icon(
                                        imageVector = TrackSelfIcons.DirectionsWalk,
                                        contentDescription = null,
                                        tint = colors.emerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (item.badge.isNotBlank()) {
                                    Text(
                                        text = item.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isCardio) colors.emerald else colors.textMuted,
                                        maxLines = 1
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
