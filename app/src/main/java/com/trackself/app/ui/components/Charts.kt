package com.trackself.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Circular metric ring inspired by the "PAS DU JOUR" widget in the reference screenshots.
 */
@Composable
fun CircularMetricRing(
    progress: Float,
    color: Color,
    size: Dp = 104.dp,
    strokeWidth: Dp = 10.dp,
    centerContent: @Composable () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val trackColor = colors.cardElevated
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(clamped) {
        animatedProgress.animateTo(
            targetValue = clamped,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val current = animatedProgress.value

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (current > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * current,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

data class DayBarItem(
    val dayLetter: String,
    val progress: Float,
    val isToday: Boolean = false,
    val tooltipLabel: String = ""
)

/**
 * 7-day vertical rounded pill fill bars matching Screenshot 124716,
 * with optional interactive floating tooltip sliding smoothly between bars.
 */
@Composable
fun SevenDayMiniBars(
    items: List<DayBarItem>,
    fillColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    var selectedIndex by remember(items) { mutableStateOf<Int?>(null) }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var tooltipWidthPx by remember { mutableIntStateOf(0) }
    val tooltipX = remember { Animatable(0f) }
    var hadSelection by remember { mutableStateOf(false) }

    val activeIdx = selectedIndex?.takeIf { it in items.indices && items[it].tooltipLabel.isNotBlank() }
    LaunchedEffect(activeIdx, rowWidthPx, tooltipWidthPx) {
        if (activeIdx == null || rowWidthPx <= 0) {
            hadSelection = false
            return@LaunchedEffect
        }
        val pitch = rowWidthPx.toFloat() / items.size.coerceAtLeast(1)
        val centerX = (activeIdx + 0.5f) * pitch
        val maxX = (rowWidthPx - tooltipWidthPx).coerceAtLeast(0).toFloat()
        val targetX = (centerX - tooltipWidthPx / 2f).coerceIn(0f, maxX)
        if (!hadSelection) {
            tooltipX.snapTo(targetX)
            hadSelection = true
        } else {
            tooltipX.animateTo(
                targetValue = targetX,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy
                )
            )
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { rowWidthPx = it.width },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            items.forEachIndexed { idx, item ->
                val clamped = item.progress.coerceIn(0f, 1f)
                val animatedFill by animateFloatAsState(
                    targetValue = clamped,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                    label = "sevenDayBarFill"
                )
                val isSelected = activeIdx == idx
                val hasTooltip = item.tooltipLabel.isNotBlank()
                val interaction = remember { MutableInteractionSource() }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (hasTooltip) {
                                Modifier.clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) {
                                    selectedIndex = if (selectedIndex == idx) null else idx
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) colors.surfaceHighlight else colors.cardElevated),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (animatedFill > 0.02f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animatedFill)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        when {
                                            isSelected -> fillColor
                                            clamped >= 1f -> fillColor
                                            else -> fillColor.copy(alpha = 0.72f)
                                        }
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.dayLetter,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (item.isToday || isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = when {
                            isSelected -> fillColor
                            item.isToday -> colors.textPrimary
                            else -> colors.textSecondary
                        }
                    )
                }
            }
        }

        if (activeIdx != null) {
            val dismissInteraction = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .offset { IntOffset(tooltipX.value.roundToInt(), (-36).dp.roundToPx()) }
                    .onSizeChanged { tooltipWidthPx = it.width }
                    .shadow(8.dp, RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null
                    ) { selectedIndex = null },
                shape = RoundedCornerShape(10.dp),
                color = colors.cardElevated,
                border = BorderStroke(1.dp, fillColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = items[activeIdx].tooltipLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

data class ChartPoint(
    val label: String,
    val value: Double,
    val note: String = "",
    val axisLabel: String = label
)

data class HeatmapDayTooltip(
    val title: String,
    val subtitle: String,
    val badges: List<String> = emptyList()
)

data class StackedBarSegment(
    val label: String,
    val value: Double,
    val color: Color
)

data class StackedBarBucket(
    val label: String,
    val tooltipTitle: String,
    val segments: List<StackedBarSegment>
)

/**
 * 12-month (typically 52-column x 7-row) consistency heatmap with 5-level accent scale.
 */
@Composable
fun ConsistencyHeatmapChart(
    startDate: LocalDate,
    endDate: LocalDate,
    valuesByDate: Map<LocalDate, Int>,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    selectedDate: LocalDate? = null,
    onSelectDate: ((LocalDate) -> Unit)? = null,
    accentColor: Color = TrackSelfThemeTokens.colors.accent,
    tooltipProvider: ((LocalDate) -> HeatmapDayTooltip)? = null
) {
    val colors = TrackSelfThemeTokens.colors
    val density = LocalDensity.current
    val totalWeeks = ((ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1) / 7).coerceAtLeast(1)
    val baseEmptyColor = if (colors.isDark) {
        colors.cardElevated
    } else {
        colors.surfaceHighlight.copy(alpha = 0.65f)
    }
    val futureEmptyColor = colors.cardElevated.copy(alpha = 0.45f)

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cellPitch = 18.dp
            val gap = 4.dp
            val gridWidth = cellPitch * totalWeeks
            val gridHeight = cellPitch * 7f
            val needsScroll = gridWidth > maxWidth
            val viewportWidthPx = with(density) { maxWidth.toPx() }
            val cellPitchPx = with(density) { cellPitch.toPx() }

            val scrollState = rememberScrollState()
            var pendingScrollToEnd by remember(totalWeeks, needsScroll) { mutableStateOf(needsScroll) }
            LaunchedEffect(pendingScrollToEnd, scrollState.maxValue) {
                if (pendingScrollToEnd && needsScroll && scrollState.maxValue in 1 until Int.MAX_VALUE) {
                    scrollState.scrollTo(scrollState.maxValue)
                    pendingScrollToEnd = false
                }
            }

            var tooltipWidthPx by remember { mutableIntStateOf(0) }
            val tooltipX = remember { Animatable(0f) }
            var hadHeatmapSelection by remember { mutableStateOf(false) }

            val activeTooltip = remember(selectedDate, tooltipProvider) {
                if (selectedDate != null && tooltipProvider != null) {
                    tooltipProvider(selectedDate)
                } else {
                    null
                }
            }

            LaunchedEffect(selectedDate, activeTooltip, scrollState.value, viewportWidthPx, tooltipWidthPx) {
                if (selectedDate == null || activeTooltip == null) {
                    hadHeatmapSelection = false
                    return@LaunchedEffect
                }
                val daysFromStart = ChronoUnit.DAYS.between(startDate, selectedDate).toInt().coerceAtLeast(0)
                val col = (daysFromStart / 7).coerceIn(0, totalWeeks - 1)
                val colCenterViewportPx = (col + 0.5f) * cellPitchPx - scrollState.value
                val maxX = (viewportWidthPx - tooltipWidthPx).coerceAtLeast(0f)
                val targetX = (colCenterViewportPx - tooltipWidthPx / 2f).coerceIn(0f, maxX)
                if (!hadHeatmapSelection) {
                    tooltipX.snapTo(targetX)
                    hadHeatmapSelection = true
                } else {
                    tooltipX.animateTo(
                        targetValue = targetX,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = Spring.DampingRatioNoBouncy
                        )
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (needsScroll) Modifier.horizontalScroll(scrollState) else Modifier)
                ) {
                    val totalCells = totalWeeks * 7
                    // Bucket encoding: -1 = past endDate (skip), 0 = future, 1 = empty, 2..5 = intensity tiers
                    val cellBuckets = remember(startDate, endDate, today, valuesByDate, totalWeeks) {
                        IntArray(totalCells) { idx ->
                            val col = idx / 7
                            val row = idx % 7
                            val date = startDate.plusWeeks(col.toLong()).plusDays(row.toLong())
                            when {
                                date.isAfter(endDate) -> -1
                                date.isAfter(today) -> 0
                                else -> {
                                    val value = valuesByDate[date] ?: 0
                                    when {
                                        value <= 0 -> 1
                                        value <= 7 -> 2
                                        value <= 14 -> 3
                                        value <= 21 -> 4
                                        else -> 5
                                    }
                                }
                            }
                        }
                    }
                    val selectedCellIdx = remember(startDate, endDate, selectedDate, totalWeeks) {
                        val sel = selectedDate ?: return@remember -1
                        val daysBetween = java.time.temporal.ChronoUnit.DAYS.between(startDate, sel).toInt()
                        if (daysBetween in 0 until totalCells && !sel.isAfter(endDate)) daysBetween else -1
                    }
                    val tierColor2 = accentColor.copy(alpha = 0.35f)
                    val tierColor3 = accentColor.copy(alpha = 0.58f)
                    val tierColor4 = accentColor.copy(alpha = 0.80f)
                    val outlineColor = colors.textPrimary

                    Canvas(
                        modifier = Modifier
                            .width(gridWidth)
                            .height(gridHeight)
                            .pointerInput(startDate, endDate, today, totalWeeks, onSelectDate) {
                                detectTapGestures { offset ->
                                    val pitchX = size.width.toFloat() / totalWeeks
                                    val pitchY = size.height.toFloat() / 7f
                                    val col = (offset.x / pitchX).toInt().coerceIn(0, totalWeeks - 1)
                                    val row = (offset.y / pitchY).toInt().coerceIn(0, 6)
                                    val tapped = startDate.plusWeeks(col.toLong()).plusDays(row.toLong())
                                    if (!tapped.isBefore(startDate) &&
                                        !tapped.isAfter(endDate) &&
                                        !tapped.isAfter(today)
                                    ) {
                                        onSelectDate?.invoke(tapped)
                                    }
                                }
                            }
                    ) {
                        val pitchX = size.width / totalWeeks
                        val pitchY = size.height / 7f
                        val gapPx = gap.toPx()
                        val cellW = (pitchX - gapPx).coerceAtLeast(1f)
                        val cellH = (pitchY - gapPx).coerceAtLeast(1f)
                        val cellSize = Size(cellW, cellH)
                        val cornerPx = 3.5.dp.toPx()
                        val corner = CornerRadius(cornerPx, cornerPx)
                        val outlineStroke = Stroke(width = 2.dp.toPx())
                        val halfGap = gapPx / 2f

                        for (col in 0 until totalWeeks) {
                            val x = col * pitchX + halfGap
                            val baseIdx = col * 7
                            for (row in 0 until 7) {
                                val idx = baseIdx + row
                                val bucket = cellBuckets[idx]
                                if (bucket < 0) continue

                                val cellColor = when (bucket) {
                                    0 -> futureEmptyColor
                                    1 -> baseEmptyColor
                                    2 -> tierColor2
                                    3 -> tierColor3
                                    4 -> tierColor4
                                    else -> accentColor
                                }
                                val topLeft = Offset(x = x, y = row * pitchY + halfGap)
                                drawRoundRect(
                                    color = cellColor,
                                    topLeft = topLeft,
                                    size = cellSize,
                                    cornerRadius = corner
                                )
                                if (idx == selectedCellIdx) {
                                    drawRoundRect(
                                        color = outlineColor,
                                        topLeft = topLeft,
                                        size = cellSize,
                                        cornerRadius = corner,
                                        style = outlineStroke
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedDate != null && activeTooltip != null) {
                    val dismissInteraction = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(tooltipX.value.roundToInt(), 0) }
                            .onSizeChanged { tooltipWidthPx = it.width }
                            .widthIn(min = 140.dp, max = 230.dp)
                            .shadow(8.dp, RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = dismissInteraction,
                                indication = null
                            ) { onSelectDate?.invoke(selectedDate) },
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = activeTooltip.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeTooltip.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeTooltip.badges.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeTooltip.badges.forEach { badge ->
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Appuie sur un jour",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 8.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Moins",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                val legendColors = listOf(
                    baseEmptyColor,
                    accentColor.copy(alpha = 0.35f),
                    accentColor.copy(alpha = 0.58f),
                    accentColor.copy(alpha = 0.80f),
                    accentColor
                )
                legendColors.forEach { swatchColor ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.5.dp))
                            .background(swatchColor)
                    )
                }
                Text(
                    text = "Plus",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
    }
}

/**
 * Stacked bar chart with nice Y-axis gridlines, adaptive horizontal scrolling for >18 buckets,
 * non-scrolling viewport overlay tooltip, and bottom FlowRow legend.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StackedBarChart(
    buckets: List<StackedBarBucket>,
    legend: List<Pair<String, Color>>,
    modifier: Modifier = Modifier,
    unitLabel: String = "séries",
    emptyText: String = "Aucune donnée sur cette période"
) {
    val colors = TrackSelfThemeTokens.colors

    if (buckets.isEmpty() || buckets.all { it.segments.isEmpty() }) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }
        return
    }

    val maxTotal = remember(buckets) {
        buckets.maxOfOrNull { b -> b.segments.sumOf { it.value } } ?: 0.0
    }
    val step = remember(maxTotal) { computeNiceIntegerStep(maxTotal) }
    val niceMax = step * 4
    val yTicks = remember(step) { (4 downTo 0).map { it * step } }

    var selectedIndex by remember(buckets) { mutableStateOf<Int?>(null) }
    val isScrollable = buckets.size > 18
    val scrollState = rememberScrollState()
    var pendingScrollToEnd by remember(buckets, isScrollable) { mutableStateOf(isScrollable) }

    LaunchedEffect(pendingScrollToEnd, scrollState.maxValue) {
        if (pendingScrollToEnd && isScrollable && scrollState.maxValue > 0) {
            scrollState.scrollTo(scrollState.maxValue)
            pendingScrollToEnd = false
        }
    }

    val yAxisWidth = 36.dp
    val yAxisGap = 6.dp
    val plotHeight = 190.dp
    val plotTopPad = 10.dp
    val plotBottomPad = 8.dp
    val xAxisHeight = 20.dp
    val textMeasurer = rememberTextMeasurer()
    val xLabelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.textMuted)
    val density = LocalDensity.current

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val viewportWidthDp = (maxWidth - yAxisWidth - yAxisGap).coerceAtLeast(100.dp)
            val minBarPitch = 24.dp
            val plotContentWidthDp = if (isScrollable) {
                maxOf(viewportWidthDp, minBarPitch * buckets.size)
            } else {
                viewportWidthDp
            }
            val viewportWidthPx = with(density) { viewportWidthDp.toPx() }
            val plotContentWidthPx = with(density) { plotContentWidthDp.toPx() }
            val barPitchPx = plotContentWidthPx / buckets.size.coerceAtLeast(1)

            Row(modifier = Modifier.fillMaxWidth()) {
                // Pinned left Y-axis
                Column(
                    modifier = Modifier
                        .width(yAxisWidth)
                        .height(plotHeight)
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    yTicks.forEach { tick ->
                        Text(
                            text = tick.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.width(yAxisGap))

                // Right viewport (non-scrolling overlay wrapper)
                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isScrollable) Modifier.horizontalScroll(scrollState) else Modifier)
                    ) {
                        val barTopPath = remember { Path() }
                        val xAxisStride = remember(isScrollable, buckets.size) {
                            if (isScrollable) {
                                3
                            } else if (buckets.size > 8) {
                                ceil(buckets.size / 7.0).toInt().coerceAtLeast(1)
                            } else {
                                1
                            }
                        }
                        val cachedXLabels = remember(buckets, xAxisStride, xLabelStyle, textMeasurer) {
                            buckets.mapIndexed { idx, bucket ->
                                if (idx % xAxisStride == 0) {
                                    textMeasurer.measure(
                                        text = bucket.label,
                                        style = xLabelStyle,
                                        maxLines = 1
                                    )
                                } else {
                                    null
                                }
                            }
                        }
                        val highlightBarColor = colors.surfaceHighlight.copy(alpha = 0.55f)
                        Canvas(
                            modifier = Modifier
                                .width(plotContentWidthDp)
                                .height(plotHeight)
                                .pointerInput(buckets, barPitchPx) {
                                    detectTapGestures { offset ->
                                        val idx = (offset.x / barPitchPx).toInt().coerceIn(0, buckets.lastIndex)
                                        selectedIndex = if (selectedIndex == idx) null else idx
                                    }
                                }
                                .then(
                                    if (!isScrollable) {
                                        Modifier.pointerInput(buckets, barPitchPx) {
                                            detectHorizontalDragGestures { change, _ ->
                                                change.consume()
                                                val idx = (change.position.x / barPitchPx)
                                                    .toInt()
                                                    .coerceIn(0, buckets.lastIndex)
                                                selectedIndex = idx
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            val topPx = plotTopPad.toPx()
                            val bottomPx = size.height - plotBottomPad.toPx()
                            val drawableHeight = (bottomPx - topPx).coerceAtLeast(1f)
                            val gridColor = colors.border.copy(alpha = 0.6f)
                            val gridStroke = 1.dp.toPx()

                            for (i in 0..4) {
                                val y = topPx + drawableHeight * i / 4f
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = gridStroke
                                )
                            }

                            val pitch = size.width / buckets.size
                            val barWidth = (pitch * 0.66f).coerceIn(6.dp.toPx(), 42.dp.toPx())
                            val gapPx = 1.dp.toPx()
                            val cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                            buckets.forEachIndexed { idx, bucket ->
                                val centerX = (idx + 0.5f) * pitch
                                val leftX = centerX - barWidth / 2f

                                if (selectedIndex == idx) {
                                    drawRect(
                                        color = highlightBarColor,
                                        topLeft = Offset(centerX - pitch * 0.45f, topPx),
                                        size = Size(pitch * 0.9f, drawableHeight)
                                    )
                                }

                                val segs = bucket.segments
                                var lastActiveIdx = -1
                                var firstActiveIdx = -1
                                for (s in segs.indices) {
                                    if (segs[s].value > 0.0) {
                                        if (firstActiveIdx == -1) firstActiveIdx = s
                                        lastActiveIdx = s
                                    }
                                }
                                var currentBottomY = bottomPx
                                for (segIdx in segs.indices) {
                                    val seg = segs[segIdx]
                                    if (seg.value <= 0.0) continue
                                    val segHeight = ((seg.value / niceMax.toDouble()) * drawableHeight).toFloat()
                                    if (segHeight <= 0f) continue

                                    val isTop = segIdx == lastActiveIdx
                                    val bottomGap = if (segIdx > firstActiveIdx && segHeight > gapPx * 2f) gapPx else 0f
                                    val segTopY = (currentBottomY - segHeight).coerceAtLeast(topPx)
                                    val rectBottomY = (currentBottomY - bottomGap).coerceAtLeast(segTopY)
                                    val rectHeight = (rectBottomY - segTopY).coerceAtLeast(0f)

                                    if (rectHeight > 0f) {
                                        if (isTop) {
                                            val topCorner = if (rectHeight >= cornerRadius.y) {
                                                cornerRadius
                                            } else {
                                                CornerRadius(rectHeight / 2f, rectHeight / 2f)
                                            }
                                            barTopPath.reset()
                                            barTopPath.addRoundRect(
                                                RoundRect(
                                                    left = leftX,
                                                    top = segTopY,
                                                    right = leftX + barWidth,
                                                    bottom = rectBottomY,
                                                    topLeftCornerRadius = topCorner,
                                                    topRightCornerRadius = topCorner,
                                                    bottomLeftCornerRadius = CornerRadius.Zero,
                                                    bottomRightCornerRadius = CornerRadius.Zero
                                                )
                                            )
                                            drawPath(path = barTopPath, color = seg.color)
                                        } else {
                                            drawRect(
                                                color = seg.color,
                                                topLeft = Offset(leftX, segTopY),
                                                size = Size(barWidth, rectHeight)
                                            )
                                        }
                                    }
                                    currentBottomY -= segHeight
                                }
                            }
                        }

                        // X-axis labels synchronized with bar centers
                        Canvas(
                            modifier = Modifier
                                .width(plotContentWidthDp)
                                .height(xAxisHeight)
                        ) {
                            val pitch = size.width / buckets.size
                            val minSpacingPx = 6.dp.toPx()
                            var lastLabelRight = Float.NEGATIVE_INFINITY

                            for (idx in cachedXLabels.indices) {
                                val measured = cachedXLabels[idx] ?: continue
                                val labelW = measured.size.width.toFloat()
                                val centerX = (idx + 0.5f) * pitch
                                val clampedX = (centerX - labelW / 2f)
                                    .coerceIn(0f, (size.width - labelW).coerceAtLeast(0f))
                                if (clampedX >= lastLabelRight + minSpacingPx) {
                                    drawText(
                                        textLayoutResult = measured,
                                        topLeft = Offset(clampedX, 2.dp.toPx())
                                    )
                                    lastLabelRight = clampedX + labelW
                                }
                            }
                        }
                    }

                    // Non-scrolling viewport tooltip overlay with smooth spring gliding
                    val activeIdx = selectedIndex?.takeIf { it in buckets.indices }
                    var tooltipWidthPx by remember { mutableIntStateOf(0) }
                    val barTooltipX = remember { Animatable(0f) }
                    var hadBarSelection by remember { mutableStateOf(false) }

                    LaunchedEffect(activeIdx, scrollState.value, viewportWidthPx, tooltipWidthPx, barPitchPx) {
                        if (activeIdx == null) {
                            hadBarSelection = false
                            return@LaunchedEffect
                        }
                        val barCenterViewportPx = (activeIdx + 0.5f) * barPitchPx - scrollState.value
                        val maxOffsetX = (viewportWidthPx - tooltipWidthPx).coerceAtLeast(0f)
                        val targetX = (barCenterViewportPx - tooltipWidthPx / 2f).coerceIn(0f, maxOffsetX)
                        if (!hadBarSelection) {
                            barTooltipX.snapTo(targetX)
                            hadBarSelection = true
                        } else {
                            barTooltipX.animateTo(
                                targetValue = targetX,
                                animationSpec = spring(
                                    stiffness = Spring.StiffnessMediumLow,
                                    dampingRatio = Spring.DampingRatioNoBouncy
                                )
                            )
                        }
                    }

                    if (activeIdx != null) {
                        val activeBucket = buckets[activeIdx]
                        val dismissInteraction = remember { MutableInteractionSource() }

                        Surface(
                            modifier = Modifier
                                .offset { IntOffset(barTooltipX.value.roundToInt(), 0) }
                                .onSizeChanged { tooltipWidthPx = it.width }
                                .widthIn(min = 120.dp, max = 216.dp)
                                .shadow(8.dp, RoundedCornerShape(10.dp))
                                .clickable(
                                    interactionSource = dismissInteraction,
                                    indication = null
                                ) { selectedIndex = null },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.cardElevated,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = activeBucket.tooltipTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                if (activeBucket.segments.isEmpty()) {
                                    Text(
                                        text = formatTooltipValue(0.0, unitLabel),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .heightIn(max = 175.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        activeBucket.segments.forEach { seg ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(seg.color)
                                                )
                                                Text(
                                                    text = seg.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Text(
                                                    text = formatTooltipValue(seg.value, unitLabel),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary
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
        }

        if (legend.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                legend.forEach { (label, color) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(color)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun formatTooltipValue(value: Double, unitLabel: String): String {
    val formatted = FormatUtils.formatWeight(value)
    return if (unitLabel == "séries") {
        val unit = if (value <= 1.0) "série" else "séries"
        "$formatted $unit"
    } else {
        "$formatted $unitLabel".trim()
    }
}

private fun computeNiceIntegerStep(maxVal: Double): Int {
    if (maxVal <= 0.0) return 1
    val rawStep = maxVal / 4.0
    if (rawStep <= 1.0) return 1
    val exp = floor(log10(rawStep))
    val base = 10.0.pow(exp)
    val multipliers = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 5.0, 10.0)
    for (m in multipliers) {
        val candidate = m * base
        if (candidate >= rawStep && abs(candidate - candidate.roundToInt()) < 1e-6) {
            return candidate.roundToInt().coerceAtLeast(1)
        }
    }
    return ceil(rawStep).toInt().coerceAtLeast(1)
}

private data class LineChartSeriesSnapshot(
    val points: List<ChartPoint>,
    val bounds: LineChartBounds,
    val lineColor: Color,
    val showPoints: Boolean,
    val isAreaFocus: Boolean
) {
    val dotScale: Float get() = lineDotScale(points.size, zoomScale = 1f)

    fun viewport(): LineChartViewport = lineChartViewport(bounds, points.size, dotScale)
}

/** Dots are slightly smaller on dense series. */
private fun lineDotScale(count: Int, zoomScale: Float): Float =
    if (count > 10 && zoomScale < 1.5f) 0.8f else 1f

private class LineSeriesGeometryCache {
    var snapshot: LineChartSeriesSnapshot? = null
    var width: Float = -1f
    var height: Float = -1f
    var zoomScale: Float = -1f
    var panOffsetPx: Float = Float.NaN
    var lineColor: Color = Color.Unspecified
    var strokeWidthPx: Float = -1f
    var offsets: List<Offset> = emptyList()
    val strokePath: Path = Path()
    val fillPath: Path = Path()
    var fillBrush: Brush? = null
    var strokeStyle: Stroke? = null

    // Reused on every frame of a window morph
    private val morphStrokePath: Path = Path()
    private val morphFillPath: Path = Path()
    private val morphMatrix: Matrix = Matrix()

    /** Transforms the cached geometry, so a morph never rebuilds the curve nor distorts its stroke. */
    fun morphPaths(transform: LineSeriesTransform, height: Float): Pair<Path, Path> {
        morphMatrix.reset()
        morphMatrix.values[Matrix.ScaleX] = transform.scaleX
        morphMatrix.values[Matrix.ScaleY] = transform.scaleY
        morphMatrix.values[Matrix.TranslateX] = transform.translateX
        morphMatrix.values[Matrix.TranslateY] = transform.translateY
        morphStrokePath.reset()
        morphStrokePath.addPath(strokePath)
        morphStrokePath.transform(morphMatrix)
        morphFillPath.reset()
        morphFillPath.addPath(morphStrokePath)
        morphFillPath.lineTo(transform.map(offsets.last()).x, height)
        morphFillPath.lineTo(transform.map(offsets.first()).x, height)
        morphFillPath.close()
        return morphStrokePath to morphFillPath
    }

    fun ensure(
        snapshot: LineChartSeriesSnapshot,
        overrideLineColor: Color,
        width: Float,
        height: Float,
        zoomScale: Float,
        panOffsetPx: Float,
        strokeWidthPx: Float
    ): List<Offset> {
        val same = this.snapshot === snapshot &&
            this.width == width &&
            this.height == height &&
            this.zoomScale == zoomScale &&
            this.panOffsetPx == panOffsetPx &&
            this.lineColor == overrideLineColor &&
            this.strokeWidthPx == strokeWidthPx
        if (same) return offsets

        val n = snapshot.points.size
        val computed = List(n) { idx ->
            val p = snapshot.points[idx]
            val x = pointScreenX(idx, n, width, zoomScale, panOffsetPx)
            val normalizedY = ((p.value - snapshot.bounds.min) / snapshot.bounds.span).toFloat().coerceIn(0f, 1f)
            val y = height - (normalizedY * height)
            Offset(x, y)
        }
        this.offsets = computed
        if (computed.size >= 2) {
            buildMonotoneCubicPath(computed, height, strokePath)
            fillPath.reset()
            fillPath.addPath(strokePath)
            fillPath.lineTo(computed.last().x, height)
            fillPath.lineTo(computed.first().x, height)
            fillPath.close()
        } else {
            strokePath.reset()
            fillPath.reset()
        }
        if (this.lineColor != overrideLineColor || this.fillBrush == null) {
            val baseFillAlpha = if (snapshot.isAreaFocus) 0.30f else 0.24f
            this.fillBrush = Brush.verticalGradient(
                colors = listOf(overrideLineColor.copy(alpha = baseFillAlpha), Color.Transparent)
            )
        }
        if (this.strokeWidthPx != strokeWidthPx || this.strokeStyle == null) {
            this.strokeStyle = Stroke(
                width = strokeWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        }
        this.snapshot = snapshot
        this.width = width
        this.height = height
        this.zoomScale = zoomScale
        this.panOffsetPx = panOffsetPx
        this.lineColor = overrideLineColor
        this.strokeWidthPx = strokeWidthPx
        return computed
    }
}

private fun DrawScope.drawLineSeries(
    snapshot: LineChartSeriesSnapshot,
    overrideLineColor: Color,
    cardColor: Color,
    zoomScale: Float,
    panOffsetPx: Float,
    revealRight: Float,
    layerAlpha: Float,
    cache: LineSeriesGeometryCache,
    transform: LineSeriesTransform? = null,
    dotScale: Float = lineDotScale(snapshot.points.size, zoomScale)
): List<Offset> {
    val width = size.width
    val height = size.height
    val strokeWidth = if (snapshot.isAreaFocus) 2.5.dp.toPx() else 3.dp.toPx()
    val offsets = cache.ensure(
        snapshot = snapshot,
        overrideLineColor = overrideLineColor,
        width = width,
        height = height,
        zoomScale = zoomScale,
        panOffsetPx = panOffsetPx,
        strokeWidthPx = strokeWidth
    )

    if (layerAlpha <= 0.005f) return offsets

    if (offsets.size >= 2) {
        val fillBrush = cache.fillBrush!!
        val strokeStyle = cache.strokeStyle!!
        val (strokePath, fillPath) = if (transform != null) {
            cache.morphPaths(transform, height)
        } else {
            cache.strokePath to cache.fillPath
        }
        if (revealRight < width - 0.5f) {
            clipRect(left = 0f, top = 0f, right = revealRight, bottom = height) {
                drawPath(path = fillPath, brush = fillBrush, alpha = layerAlpha)
                drawPath(path = strokePath, color = overrideLineColor, alpha = layerAlpha, style = strokeStyle)
            }
        } else {
            drawPath(path = fillPath, brush = fillBrush, alpha = layerAlpha)
            drawPath(path = strokePath, color = overrideLineColor, alpha = layerAlpha, style = strokeStyle)
        }
    }

    if (snapshot.showPoints || offsets.size == 1) {
        val outerRadius = 5.dp.toPx() * dotScale
        val innerRadius = 3.5.dp.toPx() * dotScale
        offsets.forEach { base ->
            val pt = transform?.map(base) ?: base
            if (pt.x < -outerRadius || pt.x > width + outerRadius) return@forEach
            val reached = pt.x <= revealRight + 2f
            val dotAlpha = (if (reached) 1f else 0.35f) * layerAlpha
            drawCircle(
                color = cardColor.copy(alpha = dotAlpha),
                radius = outerRadius,
                center = pt
            )
            drawCircle(
                color = overrideLineColor.copy(alpha = dotAlpha),
                radius = innerRadius,
                center = pt
            )
        }
    }

    return offsets
}

/**
 * Clean, lightweight Compose Canvas line chart matching the Évolution screen in Screenshot 101658,
 * with optional area-only mode and interactive touch tooltip for "Heures d'entraînement".
 *
 * Hoist [selectionState] to close the tooltip from outside the chart. With [morphWindowChanges],
 * switching between two windows of the same history zooms smoothly instead of crossfading.
 */
@Composable
fun SmoothLineChart(
    points: List<ChartPoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    unitSuffix: String = "",
    showPoints: Boolean = true,
    enableTouchTooltip: Boolean = true,
    selectionState: ChartSelectionState = remember { ChartSelectionState() },
    morphWindowChanges: Boolean = false
) {
    val colors = TrackSelfThemeTokens.colors
    val density = LocalDensity.current

    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(236.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Aucune donnée pour le moment",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }
        return
    }

    val gridSteps = 4
    val isAreaFocus = !showPoints || enableTouchTooltip
    val chartBounds = remember(points) { computeLineChartBounds(points.map { it.value }) }
    val minVal = chartBounds.min
    val span = chartBounds.span
    val yLabels = remember(chartBounds) {
        (0..gridSteps).map { idx -> chartBounds.max - (chartBounds.span * idx / gridSteps) }
    }

    val incomingSnapshot = remember(points, chartBounds, lineColor, showPoints, isAreaFocus) {
        LineChartSeriesSnapshot(
            points = points,
            bounds = chartBounds,
            lineColor = lineColor,
            showPoints = showPoints,
            isAreaFocus = isAreaFocus
        )
    }
    val activeGeometryCache = remember { LineSeriesGeometryCache() }
    val outgoingGeometryCache = remember { LineSeriesGeometryCache() }
    var activeSnapshot by remember { mutableStateOf(incomingSnapshot) }
    var outgoingSnapshot by remember { mutableStateOf<LineChartSeriesSnapshot?>(null) }
    var hasPlayedInitialReveal by remember { mutableStateOf(false) }
    val revealProgress = remember { Animatable(0f) }
    val crossfadeProgress = remember { Animatable(1f) }
    var morph by remember { mutableStateOf<LineChartMorph?>(null) }
    LaunchedEffect(points, unitSuffix) {
        if (!hasPlayedInitialReveal) {
            hasPlayedInitialReveal = true
            activeSnapshot = incomingSnapshot
            outgoingSnapshot = null
            crossfadeProgress.snapTo(1f)
            revealProgress.snapTo(0f)
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
        } else if (morphWindowChanges && canMorphBetween(activeSnapshot.points, points)) {
            // Draw the longest window during the whole zoom: it contains every point of the other one
            val displayed = activeSnapshot
            val running = LineChartMorph(
                from = morph?.current() ?: displayed.viewport(),
                to = incomingSnapshot.viewport()
            )
            morph = running
            if (points.size >= displayed.points.size) activeSnapshot = incomingSnapshot
            outgoingSnapshot = null
            crossfadeProgress.snapTo(1f)
            revealProgress.snapTo(1f)
            running.progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
            activeSnapshot = incomingSnapshot
            morph = null
        } else {
            morph = null
            outgoingSnapshot = activeSnapshot
            activeSnapshot = incomingSnapshot
            crossfadeProgress.snapTo(0f)
            revealProgress.snapTo(0f)
            val fadeJob = launch {
                crossfadeProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                )
                outgoingSnapshot = null
            }
            val revealJob = launch {
                revealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                )
            }
            fadeJob.join()
            revealJob.join()
        }
    }

    var zoomScale by remember(points) { mutableFloatStateOf(1f) }
    var panOffsetPx by remember(points) { mutableFloatStateOf(0f) }
    val maxZoom = remember(points.size) {
        if (points.size <= 1) 1f else (points.size / 2.5f).coerceIn(2.5f, 8f)
    }

    var canvasWidthPx by remember { mutableIntStateOf(0) }
    var canvasHeightPx by remember { mutableIntStateOf(0) }
    var pillWidthPx by remember { mutableIntStateOf(0) }
    var pillHeightPx by remember { mutableIntStateOf(0) }
    val tooltipX = remember { Animatable(0f) }
    val tooltipY = remember { Animatable(0f) }
    val indicatorProgress = remember { Animatable(0f) }
    var hadSelection by remember { mutableStateOf(false) }

    val gapPx = with(density) { 14.dp.toPx() }
    val activeIdx = if (enableTouchTooltip) selectionState.indexIn(points) else null

    LaunchedEffect(points, selectionState) {
        if (selectionState.indexIn(points) == null) selectionState.clear()
    }
    DisposableEffect(selectionState) {
        onDispose {
            selectionState.clear()
            selectionState.plotCoordinates = null
        }
    }

    LaunchedEffect(activeIdx, canvasWidthPx, canvasHeightPx, pillWidthPx, pillHeightPx, points.size) {
        if (activeIdx == null || canvasWidthPx <= 0 || canvasHeightPx <= 0) {
            hadSelection = false
            return@LaunchedEffect
        }
        val ptX = pointScreenX(activeIdx, points.size, canvasWidthPx.toFloat(), zoomScale, panOffsetPx)
        val normY = ((points[activeIdx].value - minVal) / span).toFloat().coerceIn(0f, 1f)
        val ptY = canvasHeightPx - (normY * canvasHeightPx)
        val target = computeFloatingTooltipPosition(
            pointX = ptX,
            pointY = ptY,
            tooltipWidth = pillWidthPx.toFloat(),
            tooltipHeight = pillHeightPx.toFloat(),
            containerWidth = canvasWidthPx.toFloat(),
            containerHeight = canvasHeightPx.toFloat(),
            gapPx = gapPx
        )
        if (!hadSelection) {
            tooltipX.snapTo(target.x)
            tooltipY.snapTo(target.y)
            indicatorProgress.snapTo(activeIdx.toFloat())
            hadSelection = true
        } else {
            val springSpec = spring<Float>(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioNoBouncy
            )
            launch { tooltipX.animateTo(targetValue = target.x, animationSpec = springSpec) }
            launch { tooltipY.animateTo(targetValue = target.y, animationSpec = springSpec) }
            launch { indicatorProgress.animateTo(targetValue = activeIdx.toFloat(), animationSpec = springSpec) }
        }
    }

    LaunchedEffect(zoomScale, panOffsetPx) {
        val idx = activeIdx ?: return@LaunchedEffect
        if (canvasWidthPx <= 0 || canvasHeightPx <= 0) return@LaunchedEffect
        val ptX = pointScreenX(idx, points.size, canvasWidthPx.toFloat(), zoomScale, panOffsetPx)
        val normY = ((points[idx].value - minVal) / span).toFloat().coerceIn(0f, 1f)
        val ptY = canvasHeightPx - (normY * canvasHeightPx)
        val target = computeFloatingTooltipPosition(
            pointX = ptX,
            pointY = ptY,
            tooltipWidth = pillWidthPx.toFloat(),
            tooltipHeight = pillHeightPx.toFloat(),
            containerWidth = canvasWidthPx.toFloat(),
            containerHeight = canvasHeightPx.toFloat(),
            gapPx = gapPx
        )
        tooltipX.snapTo(target.x)
        tooltipY.snapTo(target.y)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
        ) {
            // Y-axis labels
            Crossfade(
                targetState = yLabels,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                label = "smoothLineChartYAxis"
            ) { labels ->
                Column(
                    modifier = Modifier
                        .width(44.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    labels.forEach { v ->
                        Text(
                            text = FormatUtils.formatWeight(v),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { selectionState.plotCoordinates = it }
            ) {
                var lastTapTimeMillis by remember { mutableStateOf(0L) }
                var lastTapPos by remember { mutableStateOf(Offset.Zero) }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .onSizeChanged {
                            canvasWidthPx = it.width
                            canvasHeightPx = it.height
                        }
                        .pointerInput(points, enableTouchTooltip, maxZoom, selectionState) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downPos = down.position
                                var totalDx = 0f
                                var totalDy = 0f
                                var isPinching = false
                                var orientationLocked: Boolean? = null // true = horizontal, false = vertical
                                var prevPos = downPos
                                val touchSlop = viewConfiguration.touchSlop

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        if (!isPinching && orientationLocked == null) {
                                            val now = System.currentTimeMillis()
                                            val isDoubleTap = zoomScale > 1.02f &&
                                                (now - lastTapTimeMillis) <= 300L &&
                                                hypot(downPos.x - lastTapPos.x, downPos.y - lastTapPos.y) <= touchSlop * 2.5f
                                            if (isDoubleTap) {
                                                zoomScale = 1f
                                                panOffsetPx = 0f
                                                lastTapTimeMillis = 0L
                                            } else {
                                                lastTapTimeMillis = now
                                                lastTapPos = downPos
                                                if (enableTouchTooltip) {
                                                    val idx = nearestPointIndexZoomed(
                                                        touchX = downPos.x,
                                                        viewportWidth = size.width.toFloat(),
                                                        count = points.size,
                                                        zoomScale = zoomScale,
                                                        panOffsetPx = panOffsetPx
                                                    )
                                                    selectionState.toggle(points, idx)
                                                }
                                            }
                                        }
                                        break
                                    }

                                    if (pressed.size >= 2) {
                                        isPinching = true
                                        orientationLocked = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = false)
                                        val (nextScale, nextPan) = applyPinchZoom(
                                            currentScale = zoomScale,
                                            currentPan = panOffsetPx,
                                            zoomChange = zoomChange,
                                            panChangeX = panChange.x,
                                            centroidX = centroid.x,
                                            viewportWidth = size.width.toFloat(),
                                            maxZoom = maxZoom
                                        )
                                        zoomScale = nextScale
                                        panOffsetPx = nextPan
                                        event.changes.forEach { it.consume() }
                                    } else if (!isPinching) {
                                        val change = pressed.first()
                                        val dx = change.position.x - prevPos.x
                                        val dy = change.position.y - prevPos.y
                                        prevPos = change.position
                                        totalDx += dx
                                        totalDy += dy

                                        if (orientationLocked == null && hypot(totalDx, totalDy) > touchSlop) {
                                            orientationLocked = abs(totalDx) > abs(totalDy)
                                        }

                                        if (orientationLocked == true) {
                                            change.consume()
                                            if (zoomScale > 1.02f) {
                                                val minPan = -((zoomScale - 1f) * size.width.toFloat()).coerceAtLeast(0f)
                                                panOffsetPx = (panOffsetPx + dx).coerceIn(minPan, 0f)
                                            } else if (enableTouchTooltip) {
                                                val idx = nearestPointIndexZoomed(
                                                    touchX = change.position.x,
                                                    viewportWidth = size.width.toFloat(),
                                                    count = points.size,
                                                    zoomScale = zoomScale,
                                                    panOffsetPx = panOffsetPx
                                                )
                                                if (selectionState.indexIn(points) != idx) {
                                                    selectionState.select(points, idx)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val width = size.width
                    val height = size.height
                    val progress = revealProgress.value
                    val fade = crossfadeProgress.value

                    // Horizontal subtle grid lines
                    for (i in 0..gridSteps) {
                        val y = height * i / gridSteps
                        drawLine(
                            color = colors.border,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val revealRight = (width * progress).coerceIn(0f, width)

                    clipRect(left = 0f, top = 0f, right = width, bottom = height) {
                        val prev = outgoingSnapshot
                        if (prev != null && fade < 0.999f) {
                            drawLineSeries(
                                snapshot = prev,
                                overrideLineColor = prev.lineColor,
                                cardColor = colors.card,
                                zoomScale = 1f,
                                panOffsetPx = 0f,
                                revealRight = width,
                                layerAlpha = (1f - fade).coerceIn(0f, 1f),
                                cache = outgoingGeometryCache
                            )
                        }

                        val series = activeSnapshot
                        val viewport = morph?.current()
                        val transform = viewport?.let {
                            computeSeriesTransform(
                                seriesBounds = series.bounds,
                                seriesCount = series.points.size,
                                viewport = it,
                                width = width,
                                height = height,
                                zoomScale = zoomScale,
                                panOffsetPx = panOffsetPx
                            )
                        }
                        val offsets = drawLineSeries(
                            snapshot = series,
                            overrideLineColor = lineColor,
                            cardColor = colors.card,
                            zoomScale = zoomScale,
                            panOffsetPx = panOffsetPx,
                            revealRight = revealRight,
                            layerAlpha = fade.coerceIn(0f, 1f),
                            cache = activeGeometryCache,
                            transform = transform,
                            dotScale = viewport?.dotScale ?: lineDotScale(series.points.size, zoomScale)
                        )

                        if (activeIdx != null && offsets.isNotEmpty()) {
                            // While morphing, the drawn series may start before the first selectable point
                            val hiddenCount = if (transform != null) (offsets.size - points.size).coerceAtLeast(0) else 0
                            val clampedProg = (indicatorProgress.value + hiddenCount)
                                .coerceIn(0f, (offsets.size - 1).toFloat())
                            val low = floor(clampedProg).toInt().coerceIn(0, offsets.lastIndex)
                            val high = ceil(clampedProg).toInt().coerceIn(0, offsets.lastIndex)
                            val frac = clampedProg - low
                            val basePt = Offset(
                                x = offsets[low].x + (offsets[high].x - offsets[low].x) * frac,
                                y = offsets[low].y + (offsets[high].y - offsets[low].y) * frac
                            )
                            val pt = transform?.map(basePt) ?: basePt
                            val indicatorAlpha = fade.coerceIn(0f, 1f)
                            drawCircle(
                                color = lineColor.copy(alpha = 0.26f * indicatorAlpha),
                                radius = 10.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = colors.card.copy(alpha = indicatorAlpha),
                                radius = 5.5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = lineColor.copy(alpha = indicatorAlpha),
                                radius = 3.75.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                if (zoomScale > 1.05f) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .clickable {
                                zoomScale = 1f
                                panOffsetPx = 0f
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = colors.cardElevated.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "${FormatUtils.formatWeight(zoomScale.toDouble())}× ↺",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                var lastActivePoint by remember(points) { mutableStateOf<ChartPoint?>(null) }
                val currentPoint = activeIdx?.let { points[it] }
                if (currentPoint != null) {
                    lastActivePoint = currentPoint
                }
                val displayPoint = currentPoint ?: lastActivePoint

                androidx.compose.animation.AnimatedVisibility(
                    visible = activeIdx != null && displayPoint != null,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .offset { IntOffset(tooltipX.value.roundToInt(), tooltipY.value.roundToInt()) },
                    enter = scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)),
                    exit = scaleOut(
                        targetScale = 0.8f,
                        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                    ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing))
                ) {
                    val activePoint = displayPoint ?: return@AnimatedVisibility
                    val formattedVal = FormatUtils.formatWeight(activePoint.value)
                    val valueLabel = if (unitSuffix.isNotBlank()) {
                        "$formattedVal $unitSuffix"
                    } else {
                        formattedVal
                    }
                    val dismissInteraction = remember { MutableInteractionSource() }

                    Surface(
                        modifier = Modifier
                            .onSizeChanged {
                                pillWidthPx = it.width
                                pillHeightPx = it.height
                            }
                            .widthIn(max = 220.dp)
                            .shadow(8.dp, RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = dismissInteraction,
                                indication = null
                            ) { selectionState.clear() },
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = activePoint.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = valueLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            if (activePoint.note.isNotBlank()) {
                                Text(
                                    text = activePoint.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-axis labels (dynamically reflect zoomed viewport)
        if (showPoints) {
            if (morphWindowChanges) {
                Crossfade(
                    targetState = points,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "smoothLineChartXAxis"
                ) { labelPoints ->
                    LineChartDateLabels(labelPoints, canvasWidthPx.toFloat(), zoomScale, panOffsetPx)
                }
            } else {
                LineChartDateLabels(points, canvasWidthPx.toFloat(), zoomScale, panOffsetPx)
            }
        } else {
            val textMeasurer = rememberTextMeasurer()
            val xLabelStyle = MaterialTheme.typography.labelSmall.copy(
                color = colors.textMuted,
                fontSize = 10.sp
            )
            val visibleCount = (points.size / zoomScale).roundToInt().coerceAtLeast(1)
            val stride = if (visibleCount > 6) ceil(visibleCount / 5.0).toInt().coerceAtLeast(1) else 1

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 56.dp, end = 4.dp)
                    .height(18.dp)
            ) {
                val minSpacingPx = 6.dp.toPx()
                var lastLabelRight = Float.NEGATIVE_INFINITY

                points.forEachIndexed { idx, point ->
                    if (idx % stride != 0) return@forEachIndexed
                    val trueX = pointScreenX(idx, points.size, size.width, zoomScale, panOffsetPx)
                    if (trueX < 0f || trueX > size.width) return@forEachIndexed
                    val measured = textMeasurer.measure(
                        text = point.axisLabel,
                        style = xLabelStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                    val labelW = measured.size.width.toFloat()
                    val clampedX = (trueX - labelW / 2f)
                        .coerceIn(0f, (size.width - labelW).coerceAtLeast(0f))
                    if (clampedX >= lastLabelRight + minSpacingPx) {
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(clampedX, 0f)
                        )
                        lastLabelRight = clampedX + labelW
                    }
                }
            }
        }
    }
}

/** First, middle and last visible dates; a lone point gets its date centered below it. */
@Composable
private fun LineChartDateLabels(
    points: List<ChartPoint>,
    viewportWidth: Float,
    zoomScale: Float,
    panOffsetPx: Float
) {
    val visibleRange = visibleIndexRange(
        count = points.size,
        viewportWidth = viewportWidth,
        zoomScale = zoomScale,
        panOffsetPx = panOffsetPx
    )
    val firstVis = visibleRange.first
    val lastVis = visibleRange.last
    val labelIndices = when {
        lastVis - firstVis >= 2 -> listOf(firstVis, (firstVis + lastVis) / 2, lastVis)
        lastVis > firstVis -> listOf(firstVis, lastVis)
        else -> listOf(firstVis)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 52.dp),
        horizontalArrangement = if (points.size == 1) Arrangement.Center else Arrangement.SpaceBetween
    ) {
        labelIndices.forEach { idx ->
            Text(
                text = points[idx].axisLabel,
                style = MaterialTheme.typography.labelSmall,
                color = TrackSelfThemeTokens.colors.textMuted,
                maxLines = 1
            )
        }
    }
}

private fun nearestPointIndex(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    return ((x / width) * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

internal fun applyPinchZoom(
    currentScale: Float,
    currentPan: Float,
    zoomChange: Float,
    panChangeX: Float,
    centroidX: Float,
    viewportWidth: Float,
    maxZoom: Float
): Pair<Float, Float> {
    val safeMaxZoom = maxZoom.coerceAtLeast(1f)
    val safeCurrentScale = currentScale.coerceIn(1f, safeMaxZoom)
    val newScale = (safeCurrentScale * zoomChange).coerceIn(1f, safeMaxZoom)
    if (newScale <= 1.001f || viewportWidth <= 0f) {
        return 1f to 0f
    }
    val contentX = (centroidX - currentPan) / safeCurrentScale
    val rawPan = centroidX - contentX * newScale + panChangeX
    val minPan = -((newScale - 1f) * viewportWidth).coerceAtLeast(0f)
    return newScale to rawPan.coerceIn(minPan, 0f)
}

internal fun pointScreenX(
    index: Int,
    count: Int,
    viewportWidth: Float,
    zoomScale: Float,
    panOffsetPx: Float
): Float {
    val baseX = if (count <= 1) viewportWidth / 2f else viewportWidth * index / (count - 1)
    return baseX * zoomScale + panOffsetPx
}

internal fun nearestPointIndexZoomed(
    touchX: Float,
    viewportWidth: Float,
    count: Int,
    zoomScale: Float,
    panOffsetPx: Float
): Int {
    val safeScale = zoomScale.coerceAtLeast(1f)
    val contentX = (touchX - panOffsetPx) / safeScale
    return nearestPointIndex(contentX, viewportWidth, count)
}

internal fun computeFloatingTooltipPosition(
    pointX: Float,
    pointY: Float,
    tooltipWidth: Float,
    tooltipHeight: Float,
    containerWidth: Float,
    containerHeight: Float,
    gapPx: Float
): Offset {
    val maxX = (containerWidth - tooltipWidth).coerceAtLeast(0f)
    val targetX = (pointX - tooltipWidth / 2f).coerceIn(0f, maxX)
    val maxY = (containerHeight - tooltipHeight).coerceAtLeast(0f)
    val aboveY = pointY - tooltipHeight - gapPx
    val targetY = if (aboveY >= 0f) {
        aboveY.coerceIn(0f, maxY)
    } else {
        (pointY + gapPx).coerceIn(0f, maxY)
    }
    return Offset(targetX, targetY)
}

private fun visibleIndexRange(
    count: Int,
    viewportWidth: Float,
    zoomScale: Float,
    panOffsetPx: Float
): IntRange {
    if (count <= 1 || viewportWidth <= 0f || zoomScale <= 1.01f) {
        return 0 until count
    }
    val startIdx = nearestPointIndexZoomed(0f, viewportWidth, count, zoomScale, panOffsetPx)
    val endIdx = nearestPointIndexZoomed(viewportWidth, viewportWidth, count, zoomScale, panOffsetPx)
    val lo = minOf(startIdx, endIdx).coerceIn(0, count - 1)
    val hi = maxOf(startIdx, endIdx).coerceIn(lo, count - 1)
    return lo..hi
}

private fun buildMonotoneCubicPath(offsets: List<Offset>, maxHeight: Float, path: Path = Path()): Path {
    path.reset()
    if (offsets.isEmpty()) return path
    path.moveTo(offsets.first().x, offsets.first().y)
    if (offsets.size == 1) return path

    if (offsets.size == 2) {
        val p0 = offsets[0]
        val p1 = offsets[1]
        val midX = (p0.x + p1.x) / 2f
        path.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
        return path
    }

    val n = offsets.size
    val dx = FloatArray(n - 1)
    val d = FloatArray(n - 1)
    for (i in 0 until n - 1) {
        dx[i] = offsets[i + 1].x - offsets[i].x
        d[i] = if (dx[i] > 1e-4f) (offsets[i + 1].y - offsets[i].y) / dx[i] else 0f
    }

    val m = FloatArray(n)
    m[0] = d[0]
    m[n - 1] = d[n - 2]
    for (i in 1 until n - 1) {
        m[i] = if (d[i - 1] * d[i] <= 0f) 0f else (d[i - 1] + d[i]) / 2f
    }

    for (i in 0 until n - 1) {
        if (abs(d[i]) < 1e-6f) {
            m[i] = 0f
            m[i + 1] = 0f
        } else {
            val alpha = m[i] / d[i]
            val beta = m[i + 1] / d[i]
            val dist = hypot(alpha, beta)
            if (dist > 3f) {
                val tau = 3f / dist
                m[i] = tau * alpha * d[i]
                m[i + 1] = tau * beta * d[i]
            }
        }
    }

    for (i in 0 until n - 1) {
        val p0 = offsets[i]
        val p1 = offsets[i + 1]
        val segDx = dx[i]
        if (segDx <= 1e-4f) {
            path.lineTo(p1.x, p1.y)
        } else {
            val cx1 = p0.x + segDx / 3f
            val cy1 = (p0.y + m[i] * segDx / 3f).coerceIn(0f, maxHeight)
            val cx2 = p1.x - segDx / 3f
            val cy2 = (p1.y - m[i + 1] * segDx / 3f).coerceIn(0f, maxHeight)
            path.cubicTo(cx1, cy1, cx2, cy2, p1.x, p1.y)
        }
    }
    return path
}

data class MultiLineSeries(
    val id: String,
    val label: String,
    val color: Color,
    val values: List<Double>
)

/**
 * Multi-series linear chart (inspired by "Set count per muscle") with dashed gridlines,
 * bottom-up reveal animation, and a smoothly gliding interactive tooltip.
 */
@Composable
fun MultiSeriesLineChart(
    xLabels: List<String>,
    tooltipTitles: List<String>,
    series: List<MultiLineSeries>,
    modifier: Modifier = Modifier,
    unitSuffix: String = "séries"
) {
    val colors = TrackSelfThemeTokens.colors
    val density = LocalDensity.current

    if (xLabels.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(236.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Aucune donnée pour le moment",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }
        return
    }

    if (series.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(236.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Coche au moins un sous-muscle ci-dessous",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }
        return
    }

    val multiBounds = remember(series) {
        val rMax = series.flatMap { it.values }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val st = computeNiceIntegerStep(rMax)
        val gSteps = ceil(rMax / st).toInt().coerceIn(4, 5)
        val mVal = (st * gSteps).toDouble().coerceAtLeast(1.0)
        val labels = (0..gSteps).map { idx -> (gSteps - idx) * st }
        Triple(gSteps, mVal, labels)
    }
    val gridSteps = multiBounds.first
    val maxVal = multiBounds.second
    val yLabels = multiBounds.third
    val multiDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }
    val multiSeriesCache = remember {
        object {
            var seriesRef: List<MultiLineSeries>? = null
            var xLabelsRef: List<String>? = null
            var width: Float = -1f
            var height: Float = -1f
            var zoomScale: Float = -1f
            var panOffsetPx: Float = Float.NaN
            var strokePx: Float = -1f
            var strokeStyle: Stroke? = null
            var entries: List<Pair<MultiLineSeries, Pair<List<Offset>, Path>>> = emptyList()
        }
    }

    val revealProgress = remember { Animatable(0f) }
    val seriesKey = remember(series) { series.map { it.id } }
    LaunchedEffect(xLabels, seriesKey) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    var zoomScale by remember(xLabels, seriesKey) { mutableFloatStateOf(1f) }
    var panOffsetPx by remember(xLabels, seriesKey) { mutableFloatStateOf(0f) }
    val maxZoom = remember(xLabels.size) {
        if (xLabels.size <= 1) 1f else (xLabels.size / 2.5f).coerceIn(2.5f, 8f)
    }

    var selectedIndex by remember(xLabels, seriesKey) { mutableStateOf<Int?>(null) }
    var canvasWidthPx by remember { mutableIntStateOf(0) }
    var canvasHeightPx by remember { mutableIntStateOf(0) }
    var pillWidthPx by remember { mutableIntStateOf(0) }
    var pillHeightPx by remember { mutableIntStateOf(0) }
    val tooltipX = remember { Animatable(0f) }
    val tooltipY = remember { Animatable(0f) }
    val indicatorProgress = remember { Animatable(0f) }
    var hadSelection by remember { mutableStateOf(false) }

    val gapPx = with(density) { 14.dp.toPx() }
    val activeIdx = selectedIndex?.takeIf { it in xLabels.indices }

    fun anchorPointY(idx: Int, heightPx: Int): Float {
        val topVal = series.maxOfOrNull { it.values.getOrElse(idx) { 0.0 } } ?: 0.0
        val normY = (topVal / maxVal).toFloat().coerceIn(0f, 1f)
        return heightPx - (normY * heightPx)
    }

    LaunchedEffect(activeIdx, canvasWidthPx, canvasHeightPx, pillWidthPx, pillHeightPx, xLabels.size, seriesKey) {
        if (activeIdx == null || canvasWidthPx <= 0 || canvasHeightPx <= 0) {
            hadSelection = false
            return@LaunchedEffect
        }
        val ptX = pointScreenX(activeIdx, xLabels.size, canvasWidthPx.toFloat(), zoomScale, panOffsetPx)
        val ptY = anchorPointY(activeIdx, canvasHeightPx)
        val target = computeFloatingTooltipPosition(
            pointX = ptX,
            pointY = ptY,
            tooltipWidth = pillWidthPx.toFloat(),
            tooltipHeight = pillHeightPx.toFloat(),
            containerWidth = canvasWidthPx.toFloat(),
            containerHeight = canvasHeightPx.toFloat(),
            gapPx = gapPx
        )
        if (!hadSelection) {
            tooltipX.snapTo(target.x)
            tooltipY.snapTo(target.y)
            indicatorProgress.snapTo(activeIdx.toFloat())
            hadSelection = true
        } else {
            val springSpec = spring<Float>(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioNoBouncy
            )
            launch { tooltipX.animateTo(targetValue = target.x, animationSpec = springSpec) }
            launch { tooltipY.animateTo(targetValue = target.y, animationSpec = springSpec) }
            launch { indicatorProgress.animateTo(targetValue = activeIdx.toFloat(), animationSpec = springSpec) }
        }
    }

    LaunchedEffect(zoomScale, panOffsetPx) {
        val idx = activeIdx ?: return@LaunchedEffect
        if (canvasWidthPx <= 0 || canvasHeightPx <= 0) return@LaunchedEffect
        val ptX = pointScreenX(idx, xLabels.size, canvasWidthPx.toFloat(), zoomScale, panOffsetPx)
        val ptY = anchorPointY(idx, canvasHeightPx)
        val target = computeFloatingTooltipPosition(
            pointX = ptX,
            pointY = ptY,
            tooltipWidth = pillWidthPx.toFloat(),
            tooltipHeight = pillHeightPx.toFloat(),
            containerWidth = canvasWidthPx.toFloat(),
            containerHeight = canvasHeightPx.toFloat(),
            gapPx = gapPx
        )
        tooltipX.snapTo(target.x)
        tooltipY.snapTo(target.y)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yLabels.forEach { v ->
                    Text(
                        text = "$v",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                var lastTapTimeMillis by remember { mutableStateOf(0L) }
                var lastTapPos by remember { mutableStateOf(Offset.Zero) }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .onSizeChanged {
                            canvasWidthPx = it.width
                            canvasHeightPx = it.height
                        }
                        .pointerInput(xLabels, maxZoom) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downPos = down.position
                                var totalDx = 0f
                                var totalDy = 0f
                                var isPinching = false
                                var orientationLocked: Boolean? = null
                                var prevPos = downPos
                                val touchSlop = viewConfiguration.touchSlop

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        if (!isPinching && orientationLocked == null) {
                                            val now = System.currentTimeMillis()
                                            val isDoubleTap = zoomScale > 1.02f &&
                                                (now - lastTapTimeMillis) <= 300L &&
                                                hypot(downPos.x - lastTapPos.x, downPos.y - lastTapPos.y) <= touchSlop * 2.5f
                                            if (isDoubleTap) {
                                                zoomScale = 1f
                                                panOffsetPx = 0f
                                                lastTapTimeMillis = 0L
                                            } else {
                                                lastTapTimeMillis = now
                                                lastTapPos = downPos
                                                val idx = nearestPointIndexZoomed(
                                                    touchX = downPos.x,
                                                    viewportWidth = size.width.toFloat(),
                                                    count = xLabels.size,
                                                    zoomScale = zoomScale,
                                                    panOffsetPx = panOffsetPx
                                                )
                                                selectedIndex = if (selectedIndex == idx) null else idx
                                            }
                                        }
                                        break
                                    }

                                    if (pressed.size >= 2) {
                                        isPinching = true
                                        orientationLocked = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = false)
                                        val (nextScale, nextPan) = applyPinchZoom(
                                            currentScale = zoomScale,
                                            currentPan = panOffsetPx,
                                            zoomChange = zoomChange,
                                            panChangeX = panChange.x,
                                            centroidX = centroid.x,
                                            viewportWidth = size.width.toFloat(),
                                            maxZoom = maxZoom
                                        )
                                        zoomScale = nextScale
                                        panOffsetPx = nextPan
                                        event.changes.forEach { it.consume() }
                                    } else if (!isPinching) {
                                        val change = pressed.first()
                                        val dx = change.position.x - prevPos.x
                                        val dy = change.position.y - prevPos.y
                                        prevPos = change.position
                                        totalDx += dx
                                        totalDy += dy

                                        if (orientationLocked == null && hypot(totalDx, totalDy) > touchSlop) {
                                            orientationLocked = abs(totalDx) > abs(totalDy)
                                        }

                                        if (orientationLocked == true) {
                                            change.consume()
                                            if (zoomScale > 1.02f) {
                                                val minPan = -((zoomScale - 1f) * size.width.toFloat()).coerceAtLeast(0f)
                                                panOffsetPx = (panOffsetPx + dx).coerceIn(minPan, 0f)
                                            } else {
                                                selectedIndex = nearestPointIndexZoomed(
                                                    touchX = change.position.x,
                                                    viewportWidth = size.width.toFloat(),
                                                    count = xLabels.size,
                                                    zoomScale = zoomScale,
                                                    panOffsetPx = panOffsetPx
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val width = size.width
                    val height = size.height
                    val progress = revealProgress.value

                    for (i in 0..gridSteps) {
                        val y = height * i / gridSteps
                        drawLine(
                            color = colors.border,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (i < gridSteps) multiDashEffect else null
                        )
                    }

                    val n = xLabels.size
                    val strokePx = 2.5.dp.toPx()
                    val outerRadius = if (n > 10 && zoomScale < 1.5f) 3.5.dp.toPx() else 4.5.dp.toPx()
                    val innerRadius = if (n > 10 && zoomScale < 1.5f) 2.5.dp.toPx() else 3.25.dp.toPx()

                    if (multiSeriesCache.strokeStyle == null || multiSeriesCache.strokePx != strokePx) {
                        multiSeriesCache.strokePx = strokePx
                        multiSeriesCache.strokeStyle = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    }
                    val cacheHit = multiSeriesCache.seriesRef === series &&
                        multiSeriesCache.xLabelsRef === xLabels &&
                        multiSeriesCache.width == width &&
                        multiSeriesCache.height == height &&
                        multiSeriesCache.zoomScale == zoomScale &&
                        multiSeriesCache.panOffsetPx == panOffsetPx
                    if (!cacheHit) {
                        val existingEntries = multiSeriesCache.entries
                        multiSeriesCache.entries = series.mapIndexed { sIdx, s ->
                            val offsets = List(n) { idx ->
                                val x = pointScreenX(idx, n, width, zoomScale, panOffsetPx)
                                val rawVal = s.values.getOrElse(idx) { 0.0 }
                                val normalizedY = (rawVal / maxVal).toFloat().coerceIn(0f, 1f)
                                val y = height - (normalizedY * height)
                                Offset(x, y)
                            }
                            val linePath = existingEntries.getOrNull(sIdx)?.second?.second ?: Path()
                            linePath.reset()
                            if (offsets.size >= 2) {
                                linePath.moveTo(offsets.first().x, offsets.first().y)
                                for (i in 1 until offsets.size) {
                                    linePath.lineTo(offsets[i].x, offsets[i].y)
                                }
                            }
                            s to (offsets to linePath)
                        }
                        multiSeriesCache.seriesRef = series
                        multiSeriesCache.xLabelsRef = xLabels
                        multiSeriesCache.width = width
                        multiSeriesCache.height = height
                        multiSeriesCache.zoomScale = zoomScale
                        multiSeriesCache.panOffsetPx = panOffsetPx
                    }
                    val cachedEntries = multiSeriesCache.entries
                    val lineStroke = multiSeriesCache.strokeStyle!!

                    val revealRight = (width * progress).coerceIn(0f, width)

                    clipRect(left = 0f, top = 0f, right = width, bottom = height) {
                        cachedEntries.forEach { (s, pair) ->
                            val offsets = pair.first
                            val linePath = pair.second
                            if (offsets.size >= 2) {
                                clipRect(left = 0f, top = 0f, right = revealRight, bottom = height) {
                                    drawPath(
                                        path = linePath,
                                        color = s.color,
                                        style = lineStroke
                                    )
                                }
                            }

                            offsets.forEach { pt ->
                                if (pt.x < -outerRadius || pt.x > width + outerRadius) return@forEach
                                val dotAlpha = if (pt.x <= revealRight + 2f) 1f else 0.35f
                                drawCircle(
                                    color = colors.card.copy(alpha = dotAlpha),
                                    radius = outerRadius,
                                    center = pt
                                )
                                drawCircle(
                                    color = s.color.copy(alpha = dotAlpha),
                                    radius = innerRadius,
                                    center = pt
                                )
                            }
                        }

                        if (activeIdx != null && n > 0) {
                            val clampedProg = indicatorProgress.value.coerceIn(0f, (n - 1).toFloat())
                            val low = floor(clampedProg).toInt().coerceIn(0, n - 1)
                            val high = ceil(clampedProg).toInt().coerceIn(0, n - 1)
                            val frac = clampedProg - low
                            cachedEntries.forEach { (s, pair) ->
                                val offsets = pair.first
                                val pt = Offset(
                                    x = offsets[low].x + (offsets[high].x - offsets[low].x) * frac,
                                    y = offsets[low].y + (offsets[high].y - offsets[low].y) * frac
                                )
                                drawCircle(
                                    color = s.color.copy(alpha = 0.26f),
                                    radius = 9.dp.toPx(),
                                    center = pt
                                )
                                drawCircle(
                                    color = colors.card,
                                    radius = 5.dp.toPx(),
                                    center = pt
                                )
                                drawCircle(
                                    color = s.color,
                                    radius = 3.5.dp.toPx(),
                                    center = pt
                                )
                            }
                        }
                    }
                }

                if (zoomScale > 1.05f) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .clickable {
                                zoomScale = 1f
                                panOffsetPx = 0f
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = colors.cardElevated.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "${FormatUtils.formatWeight(zoomScale.toDouble())}× ↺",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (activeIdx != null) {
                    val headerTitle = tooltipTitles.getOrElse(activeIdx) { xLabels[activeIdx] }
                    val rows = series
                        .map { s -> s to s.values.getOrElse(activeIdx) { 0.0 } }
                        .sortedByDescending { it.second }
                    val dismissInteraction = remember { MutableInteractionSource() }

                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(tooltipX.value.roundToInt(), tooltipY.value.roundToInt()) }
                            .onSizeChanged {
                                pillWidthPx = it.width
                                pillHeightPx = it.height
                            }
                            .widthIn(min = 140.dp, max = 230.dp)
                            .shadow(8.dp, RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = dismissInteraction,
                                indication = null
                            ) { selectedIndex = null },
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .heightIn(max = 140.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            rows.forEach { (s, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(s.color)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = s.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${v.roundToInt()} $unitSuffix",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        val visibleRange = visibleIndexRange(
            count = xLabels.size,
            viewportWidth = canvasWidthPx.toFloat(),
            zoomScale = zoomScale,
            panOffsetPx = panOffsetPx
        )
        val firstVis = visibleRange.first
        val lastVis = visibleRange.last
        val spanVis = lastVis - firstVis
        val labelIndices = remember(firstVis, lastVis, xLabels.size) {
            when {
                xLabels.isEmpty() -> emptyList()
                spanVis <= 3 -> (firstVis..lastVis).toList()
                else -> listOf(
                    firstVis,
                    firstVis + spanVis / 3,
                    firstVis + (2 * spanVis) / 3,
                    lastVis
                ).distinct()
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labelIndices.forEach { idx ->
                Text(
                    text = xLabels[idx],
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1
                )
            }
        }
    }
}

data class RadarChartAxis(
    val label: String,
    val currentValue: Int,
    val previousValue: Int = 0
)

@Composable
fun HexagonRadarChart(
    axes: List<RadarChartAxis>,
    showPrevious: Boolean,
    modifier: Modifier = Modifier,
    currentColor: Color = TrackSelfThemeTokens.colors.accent,
    previousColor: Color = TrackSelfThemeTokens.colors.textMuted,
    chartHeight: Dp = 250.dp
) {
    val colors = TrackSelfThemeTokens.colors
    val textMeasurer = rememberTextMeasurer()
    var selectedAxisIndex by remember(axes, showPrevious) { mutableStateOf<Int?>(null) }

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(axes, showPrevious) {
        reveal.snapTo(0f)
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        )
    }

    val safeAxes = axes.take(6)
    val maxValue = remember(safeAxes, showPrevious) {
        safeAxes.maxOfOrNull {
            maxOf(it.currentValue, if (showPrevious) it.previousValue else 0)
        } ?: 0
    }
    val totalCurrent = remember(safeAxes) { safeAxes.sumOf { it.currentValue } }
    val hasCurrentData = remember(safeAxes) { safeAxes.any { it.currentValue > 0 } }
    val hasPreviousData = remember(safeAxes, showPrevious) {
        showPrevious && safeAxes.any { it.previousValue > 0 }
    }

    val anglesDeg = remember { listOf(-120f, -60f, 0f, 60f, 120f, 180f) }
    val density = LocalDensity.current

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val horizontalPadPx = with(density) { 62.dp.toPx() }
            val verticalPadPx = with(density) { 28.dp.toPx() }
            val radiusPx = maxOf(
                24f,
                min((widthPx - horizontalPadPx * 2f) / 2f, (heightPx - verticalPadPx * 2f) / 2f)
            )
            val center = Offset(widthPx / 2f, heightPx / 2f)

            fun pointFor(index: Int, fraction: Float): Offset {
                val rad = Math.toRadians(anglesDeg[index].toDouble())
                return Offset(
                    x = center.x + (radiusPx * fraction * cos(rad)).toFloat(),
                    y = center.y + (radiusPx * fraction * sin(rad)).toFloat()
                )
            }

            fun valueFraction(value: Int): Float {
                if (maxValue <= 0) return 0f
                return if (value <= 0) 0.05f else 0.05f + 0.95f * (value.toFloat() / maxValue.toFloat())
            }

            val radarRingPath = remember { Path() }
            val radarPrevPath = remember { Path() }
            val radarCurrPath = remember { Path() }
            val cachedRadarLabels = remember(safeAxes, selectedAxisIndex, currentColor, colors.textSecondary, textMeasurer) {
                if (safeAxes.size < 6) {
                    emptyList()
                } else {
                    List(6) { i ->
                        val isSelected = selectedAxisIndex == i
                        textMeasurer.measure(
                            text = safeAxes[i].label,
                            style = TextStyle(
                                color = if (isSelected) currentColor else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(safeAxes) {
                        detectTapGestures { offset ->
                            if (safeAxes.size < 6) return@detectTapGestures
                            var bestIdx = 0
                            var bestDist = Float.MAX_VALUE
                            for (i in 0 until 6) {
                                val vertex = pointFor(i, 1.0f)
                                val dist = hypot(offset.x - vertex.x, offset.y - vertex.y)
                                if (dist < bestDist) {
                                    bestDist = dist
                                    bestIdx = i
                                }
                            }
                            selectedAxisIndex = if (selectedAxisIndex == bestIdx) null else bestIdx
                        }
                    }
            ) {
                if (safeAxes.size < 6) return@Canvas

                val gridColor = colors.textMuted.copy(alpha = 0.22f)
                val gridStrokePx = 1.dp.toPx()
                val gridStroke = Stroke(width = gridStrokePx, join = StrokeJoin.Round)
                val prevStroke = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
                val currStroke = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round)

                // 5 concentric hexagonal rings
                for (level in 1..5) {
                    val frac = level / 5f
                    radarRingPath.reset()
                    for (i in 0 until 6) {
                        val pt = pointFor(i, frac)
                        if (i == 0) radarRingPath.moveTo(pt.x, pt.y) else radarRingPath.lineTo(pt.x, pt.y)
                    }
                    radarRingPath.close()
                    drawPath(
                        path = radarRingPath,
                        color = gridColor,
                        style = gridStroke
                    )
                }

                // 6 radial spokes
                for (i in 0 until 6) {
                    val outer = pointFor(i, 1f)
                    drawLine(
                        color = gridColor,
                        start = center,
                        end = outer,
                        strokeWidth = gridStrokePx
                    )
                }

                val progress = reveal.value

                // Previous period polygon
                if (hasPreviousData) {
                    radarPrevPath.reset()
                    for (i in 0 until 6) {
                        val pt = pointFor(i, valueFraction(safeAxes[i].previousValue) * progress)
                        if (i == 0) radarPrevPath.moveTo(pt.x, pt.y) else radarPrevPath.lineTo(pt.x, pt.y)
                    }
                    radarPrevPath.close()
                    drawPath(
                        path = radarPrevPath,
                        color = previousColor.copy(alpha = 0.14f)
                    )
                    drawPath(
                        path = radarPrevPath,
                        color = previousColor.copy(alpha = 0.55f),
                        style = prevStroke
                    )
                }

                // Current period polygon
                if (hasCurrentData) {
                    radarCurrPath.reset()
                    for (i in 0 until 6) {
                        val pt = pointFor(i, valueFraction(safeAxes[i].currentValue) * progress)
                        if (i == 0) radarCurrPath.moveTo(pt.x, pt.y) else radarCurrPath.lineTo(pt.x, pt.y)
                    }
                    radarCurrPath.close()
                    drawPath(
                        path = radarCurrPath,
                        color = currentColor.copy(alpha = 0.26f)
                    )
                    drawPath(
                        path = radarCurrPath,
                        color = currentColor,
                        style = currStroke
                    )
                }

                // Highlight selected axis vertex
                selectedAxisIndex?.let { selIdx ->
                    if (selIdx in 0 until 6) {
                        val frac = if (hasCurrentData) valueFraction(safeAxes[selIdx].currentValue) * progress else 0.05f
                        val pt = pointFor(selIdx, frac)
                        drawCircle(
                            color = currentColor.copy(alpha = 0.24f),
                            radius = 9.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = currentColor,
                            radius = 4.5.dp.toPx(),
                            center = pt
                        )
                    }
                }

                // Vertex labels
                val labelGapPx = 10.dp.toPx()
                val edgeMarginPx = 4.dp.toPx()
                for (i in 0 until 6) {
                    val measured = cachedRadarLabels[i]
                    val vertex = pointFor(i, 1f)
                    val lw = measured.size.width.toFloat()
                    val lh = measured.size.height.toFloat()

                    val rawX = when (i) {
                        0, 4 -> vertex.x - lw * 0.65f // Dos (top-left), Bras (bottom-left)
                        1, 3 -> vertex.x - lw * 0.35f // Pectoraux (top-right), Épaules (bottom-right)
                        2 -> vertex.x + labelGapPx    // Abdos (right)
                        else -> vertex.x - lw - labelGapPx // Jambes (left)
                    }
                    val rawY = when (i) {
                        0, 1 -> vertex.y - lh - labelGapPx * 0.7f // Top row
                        3, 4 -> vertex.y + labelGapPx * 0.7f      // Bottom row
                        else -> vertex.y - lh / 2f                // Middle row (Abdos, Jambes)
                    }

                    val clampedX = rawX.coerceIn(edgeMarginPx, (size.width - lw - edgeMarginPx).coerceAtLeast(edgeMarginPx))
                    val clampedY = rawY.coerceIn(edgeMarginPx, (size.height - lh - edgeMarginPx).coerceAtLeast(edgeMarginPx))

                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(clampedX, clampedY)
                    )
                }
            }

            // Floating tooltip for tapped axis
            val activeIdx = selectedAxisIndex?.takeIf { it in safeAxes.indices }
            if (activeIdx != null) {
                val axis = safeAxes[activeIdx]
                val pct = if (totalCurrent > 0) ((axis.currentValue * 100.0) / totalCurrent).roundToInt() else 0
                val delta = axis.currentValue - axis.previousValue

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardElevated,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = axis.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Actuel : ${axis.currentValue} série${if (axis.currentValue > 1) "s" else ""} ($pct %)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = currentColor
                        )
                        if (showPrevious) {
                            val deltaStr = when {
                                delta > 0 -> "+$delta"
                                delta < 0 -> "$delta"
                                else -> "0"
                            }
                            val deltaColor = when {
                                delta > 0 -> colors.emerald
                                delta < 0 -> colors.coral
                                else -> colors.textSecondary
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Précédent : ${axis.previousValue} · ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = deltaStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = deltaColor
                                )
                            }
                        }
                    }
                }
            }
        }

        if (maxValue == 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Aucune série enregistrée sur cette période",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(currentColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Actuel",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            if (showPrevious) {
                Spacer(Modifier.width(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(previousColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Précédent",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}
