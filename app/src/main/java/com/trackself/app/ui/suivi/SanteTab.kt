package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import com.trackself.app.data.prefs.UserPrefsState
import com.trackself.app.ui.components.CircularMetricRing
import com.trackself.app.ui.components.DayBarItem
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SevenDayMiniBars
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.pressScale
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Santé tab inside Suivi:
 * - Week calendar strip with active day pill, green checkmarks & streak fire
 * - PAS DU JOUR card with emerald circular gauge + 7-day rounded bars (synced from Samsung Health)
 * - TENDANCES POIDS card with today's weight and 7d / 30d / 90d / all-time weight trend tiles
 * - Samsung Health / Health Connect sync card + manual edit support
 */
@Composable
fun SanteTab(
    prefs: UserPrefsState,
    dailyHealthLogs: List<DailyHealthLogEntity>,
    checkIns: List<BodyCheckInEntity>,
    healthConnectConnected: Boolean,
    onRequestHealthPermissions: () -> Unit,
    onSyncHealthNow: () -> Unit,
    onOpenStepsAnalytics: (Long) -> Unit,
    isActivePage: Boolean = true
) {
    val colors = TrackSelfThemeTokens.colors

    val today = rememberCurrentLocalDate()
    var selectedDate by remember { mutableStateOf(today) }
    var previousToday by remember { mutableStateOf(today) }
    LaunchedEffect(today) {
        selectedDate = selectedDateAfterDayChange(selectedDate, previousToday, today)
        previousToday = today
    }
    var weekOffset by remember { mutableIntStateOf(0) }
    var syncSpinTick by remember { mutableIntStateOf(0) }
    val syncRotation = remember { Animatable(0f) }
    LaunchedEffect(syncSpinTick) {
        if (syncSpinTick == 0) return@LaunchedEffect
        syncRotation.animateTo(
            targetValue = syncRotation.value + 360f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
    }

    val logsByDay = remember(dailyHealthLogs) {
        dailyHealthLogs.associateBy { it.dateEpochDay }
    }

    // Streak of consecutive days meeting step goal up to today/yesterday
    val stepStreak = remember(logsByDay, prefs.stepGoal, today) {
        var streak = 0
        var cursor = today
        if ((logsByDay[cursor.toEpochDay()]?.steps ?: 0) < prefs.stepGoal) {
            cursor = cursor.minusDays(1)
        }
        while ((logsByDay[cursor.toEpochDay()]?.steps ?: 0) >= prefs.stepGoal) {
            streak++
            cursor = cursor.minusDays(1)
        }
        streak
    }

    val selectedLog = logsByDay[selectedDate.toEpochDay()]
    val stepsToday = selectedLog?.steps ?: 0
    val stepProgress = if (prefs.stepGoal > 0) stepsToday.toFloat() / prefs.stepGoal.toFloat() else 0f
    val stepPercent = (stepProgress * 100f).roundToInt()
    val animatedStepPercent by animateIntAsState(
        targetValue = stepPercent,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "stepPercent"
    )

    val weightTrends = remember(checkIns, selectedDate) {
        computeWeightTrends(checkIns = checkIns, referenceDate = selectedDate)
    }

    val todayNeat = remember(stepsToday, weightTrends.latestWeightKg) {
        estimateStepNeat(steps = stepsToday, weightKg = weightTrends.latestWeightKg)
    }

    // Last 7 days ending on selectedDate for the vertical mini-bars
    val last7Days = remember(selectedDate) {
        (6L downTo 0L).map { selectedDate.minusDays(it) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Title row ("AUJOURD'HUI" or selected date + Sync button)
        item {
            ScreenTitleHeader(
                title = if (selectedDate == today) "AUJOURD'HUI" else FormatUtils.formatShortDate(selectedDate.toEpochDay()),
                subtitle = if (healthConnectConnected) "Relié à Samsung Health (Health Connect)" else "Mode manuel · Connecte Samsung Health",
                helpTitle = "Suivi des pas",
                helpMessage = "TrackSelf récupère automatiquement tes pas depuis Samsung Health via Health Connect et estime la dépense énergétique (NEAT) associée.",
                trailing = {
                    val syncInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressScale(pressedScale = 0.92f, interactionSource = syncInteraction)
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardElevated)
                            .clickable(
                                interactionSource = syncInteraction,
                                indication = null
                            ) {
                                syncSpinTick++
                                if (healthConnectConnected) onSyncHealthNow() else onRequestHealthPermissions()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Synchroniser Samsung Health",
                            tint = colors.accent,
                            modifier = Modifier.graphicsLayer { rotationZ = syncRotation.value }
                        )
                    }
                }
            )
        }

        // Week calendar strip + streak fire (matching Screenshot 124716)
        item {
            TrackSelfCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { weekOffset -= 1 },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Semaine précédente", tint = colors.textSecondary)
                    }

                    AnimatedContent(
                        targetState = weekOffset,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            val goingForward = targetState > initialState
                            (slideInHorizontally(tween(durationMillis = 220, easing = FastOutSlowInEasing)) {
                                if (goingForward) it / 2 else -it / 2
                            } + fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing))) togetherWith
                                (slideOutHorizontally(tween(durationMillis = 180, easing = FastOutSlowInEasing)) {
                                    if (goingForward) -it / 2 else it / 2
                                } + fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)))
                        },
                        label = "santeWeekStrip"
                    ) { targetOffset ->
                        val targetWeekMonday = remember(today, targetOffset) {
                            today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                .plusWeeks(targetOffset.toLong())
                        }
                        val targetWeekDays = remember(targetWeekMonday) {
                            (0L..6L).map { targetWeekMonday.plusDays(it) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            targetWeekDays.forEach { day ->
                                val isSelected = day == selectedDate
                                val dayLog = logsByDay[day.toEpochDay()]
                                val reachedGoal = (dayLog?.steps ?: 0) >= prefs.stepGoal
                                val dayInteraction = remember(day) { MutableInteractionSource() }
                                val cellBg by animateColorAsState(
                                    targetValue = if (isSelected) colors.accent else Color.Transparent,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                    label = "santeDayBg"
                                )
                                val dayInitialColor by animateColorAsState(
                                    targetValue = if (isSelected) colors.onAccent.copy(alpha = 0.85f) else colors.textSecondary,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                    label = "santeDayInitialColor"
                                )
                                val dayNumberColor by animateColorAsState(
                                    targetValue = if (isSelected) colors.onAccent else colors.textPrimary,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                    label = "santeDayNumberColor"
                                )

                                Column(
                                    modifier = Modifier
                                        .pressScale(pressedScale = 0.92f, interactionSource = dayInteraction)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(cellBg)
                                        .clickable(
                                            interactionSource = dayInteraction,
                                            indication = null
                                        ) { selectedDate = day }
                                        .padding(horizontal = 7.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = frenchDayInitial(day.dayOfWeek),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = dayInitialColor
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${day.dayOfMonth}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Black,
                                        color = dayNumberColor
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    if (reachedGoal && !isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(colors.emerald),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = colors.onSecondary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.height(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { if (weekOffset < 0) weekOffset += 1 },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            "Semaine suivante",
                            tint = if (weekOffset < 0) colors.textSecondary else colors.textMuted.copy(alpha = 0.3f)
                        )
                    }

                    // Divider + Streak
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .width(1.dp)
                            .height(34.dp)
                            .background(colors.border)
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.LocalFireDepartment,
                            contentDescription = "Série",
                            tint = if (stepStreak > 0) colors.amber else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "$stepStreak",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        // PAS DU JOUR card (exact match to Screenshot 124716)
        item {
            TrackSelfCard(
                onClick = { onOpenStepsAnalytics(selectedDate.toEpochDay()) },
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularMetricRing(
                        progress = stepProgress,
                        color = colors.emerald,
                        size = 102.dp,
                        strokeWidth = 10.dp
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.DirectionsWalk,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(Modifier.width(18.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PAS DU JOUR",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Voir les moyennes",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedStepsCounterText(
                                targetSteps = stepsToday,
                                isActivePage = isActivePage
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "/ ${FormatUtils.formatInt(prefs.stepGoal)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$animatedStepPercent % de ton objectif",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                StepsNeatPanel(
                    neat = todayNeat,
                    label = "NEAT estimée (TDEE)"
                )

                Spacer(Modifier.height(16.dp))

                SevenDayMiniBars(
                    items = last7Days.map { d ->
                        val s = logsByDay[d.toEpochDay()]?.steps ?: 0
                        DayBarItem(
                            dayLetter = frenchDayInitial(d.dayOfWeek),
                            progress = if (prefs.stepGoal > 0) s.toFloat() / prefs.stepGoal.toFloat() else 0f,
                            isToday = d == selectedDate,
                            tooltipLabel = "${FormatUtils.formatShortDate(d.toEpochDay())} · ${FormatUtils.formatInt(s)} pas"
                        )
                    },
                    fillColor = colors.emerald
                )
            }
        }

        // Samsung Health / Health Connect integration card
        item {
            TrackSelfCard(
                backgroundColor = if (healthConnectConnected) colors.card else colors.accentSoft,
                borderColor = if (healthConnectConnected) colors.border else colors.accent.copy(alpha = 0.4f),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (healthConnectConnected) colors.emeraldSoft else colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.Sync,
                            contentDescription = null,
                            tint = if (healthConnectConnected) colors.emerald else colors.onAccent
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (healthConnectConnected) "Samsung Health connecté" else "Connecter Samsung Health",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (healthConnectConnected) {
                                "Pas et poids synchronisés via Health Connect."
                            } else {
                                "Active Health Connect dans Samsung Health pour synchroniser tes pas et ton poids."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (healthConnectConnected) onSyncHealthNow() else onRequestHealthPermissions()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (healthConnectConnected) colors.cardElevated else colors.accent,
                        contentColor = if (healthConnectConnected) colors.textPrimary else colors.onAccent
                    )
                ) {
                    Text(
                        text = if (healthConnectConnected) "Synchroniser maintenant" else "Autoriser Health Connect",
                        color = if (healthConnectConnected) colors.textPrimary else colors.onAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

internal data class WeightTrendSummary(
    val selectedDayWeightKg: Double?,
    val latestWeightKg: Double?,
    val latestWeightEpochDay: Long?,
    val delta7Days: Double?,
    val delta30Days: Double?,
    val delta90Days: Double?,
    val deltaAllTime: Double?
)

internal fun computeWeightTrends(
    checkIns: List<BodyCheckInEntity>,
    referenceDate: LocalDate
): WeightTrendSummary {
    val refEpochDay = referenceDate.toEpochDay()
    val dailyEntries = dailyWeighIns(checkIns, referenceDate)

    val selectedDayWeight = dailyEntries.firstOrNull { it.dateEpochDay == refEpochDay }?.weightKg
    val latest = dailyEntries.lastOrNull()

    fun deltaForWindow(windowDays: Long): Double? {
        val baseline = weightWindowBaseline(dailyEntries, windowDays) ?: return null
        return latest!!.weightKg!! - baseline.weightKg!!
    }

    val deltaAllTime = if (dailyEntries.size >= 2 && latest != null) {
        latest.weightKg!! - dailyEntries.first().weightKg!!
    } else {
        null
    }

    return WeightTrendSummary(
        selectedDayWeightKg = selectedDayWeight,
        latestWeightKg = latest?.weightKg,
        latestWeightEpochDay = latest?.dateEpochDay,
        delta7Days = deltaForWindow(7L),
        delta30Days = deltaForWindow(30L),
        delta90Days = deltaForWindow(90L),
        deltaAllTime = deltaAllTime
    )
}

@Composable
internal fun WeightTrendsCard(
    summary: WeightTrendSummary,
    isToday: Boolean,
    selectedDate: LocalDate,
    activeWindow: WeightChartWindow,
    onWindowClick: (WeightChartWindow) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val dayLabel = if (isToday) {
        "POIDS DU JOUR"
    } else {
        "POIDS · ${FormatUtils.formatShortDate(selectedDate.toEpochDay()).uppercase(Locale.FRANCE)}"
    }

    TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tendances poids",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = summary.selectedDayWeightKg?.let { "${FormatUtils.formatWeight(it)} kg" } ?: "-- kg",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary
                )
                if (summary.selectedDayWeightKg == null && summary.latestWeightKg != null) {
                    Text(
                        text = "Dernier : ${FormatUtils.formatWeight(summary.latestWeightKg)} kg",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        HorizontalDivider(
            color = colors.border,
            modifier = Modifier.padding(vertical = 14.dp)
        )

        val tiles = listOf(
            WeightChartWindow.WEEK to summary.delta7Days,
            WeightChartWindow.MONTH to summary.delta30Days,
            WeightChartWindow.QUARTER to summary.delta90Days,
            WeightChartWindow.ALL to summary.deltaAllTime
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tiles.forEach { (window, delta) ->
                WeightTrendTile(
                    periodLabel = window.tileLabel,
                    delta = delta,
                    selected = window == activeWindow,
                    onClick = { onWindowClick(window) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WeightTrendTile(
    periodLabel: String,
    delta: Double?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(17.dp)
    val surfaceColor by animateColorAsState(
        targetValue = if (selected) colors.accentSoft else colors.accentSoft.copy(alpha = 0f),
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "weightTrendTileSurface"
    )
    val outlineColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.accent.copy(alpha = 0f),
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "weightTrendTileOutline"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "weightTrendTileLabel"
    )
    val isGain = delta != null && delta > 0.05
    val isLoss = delta != null && delta < -0.05

    val tileBg = when {
        isGain -> colors.trendGain
        isLoss -> colors.trendLoss
        else -> colors.cardElevated
    }
    val valueText = if (delta == null) {
        "--"
    } else {
        String.format(Locale.FRANCE, "%.1f", abs(delta))
    }
    val valueColor = when {
        isGain -> colors.onTrendGain
        isLoss -> colors.onTrendLoss
        delta == null -> colors.textMuted
        else -> colors.textPrimary
    }
    val statusLine = when {
        delta == null -> "—"
        isGain -> "PRIS"
        isLoss -> "PERDU"
        else -> "STABLE"
    }

    Column(
        modifier = modifier
            .pressScale(pressedScale = 0.95f, interactionSource = interactionSource)
            .clip(shape)
            .background(surfaceColor)
            .border(1.5.dp, outlineColor, shape)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(start = 3.dp, end = 3.dp, top = 3.dp, bottom = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tileBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = valueText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "$statusLine\n$periodLabel",
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

fun frenchDayInitial(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "L"
    DayOfWeek.TUESDAY -> "M"
    DayOfWeek.WEDNESDAY -> "M"
    DayOfWeek.THURSDAY -> "J"
    DayOfWeek.FRIDAY -> "V"
    DayOfWeek.SATURDAY -> "S"
    DayOfWeek.SUNDAY -> "D"
}

@Composable
private fun AnimatedStepsCounterText(
    targetSteps: Int,
    isActivePage: Boolean
) {
    val colors = TrackSelfThemeTokens.colors
    val anim = remember { Animatable(0f) }
    var hasAnimatedIn by remember { mutableStateOf(false) }

    LaunchedEffect(isActivePage, targetSteps) {
        if (!isActivePage && !hasAnimatedIn) return@LaunchedEffect
        if (!hasAnimatedIn) {
            hasAnimatedIn = true
            anim.snapTo(0f)
            anim.animateTo(
                targetValue = targetSteps.toFloat(),
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
        } else {
            anim.animateTo(
                targetValue = targetSteps.toFloat(),
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    val displayedSteps by remember { derivedStateOf { anim.value.roundToInt() } }

    Text(
        text = FormatUtils.formatInt(displayedSteps),
        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Black,
        color = colors.textPrimary
    )
}
