package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class ConsistencyCalendarMode(val label: String) {
    MONTH("Mois"),
    YEAR("Année"),
    MULTI_YEAR("Plusieurs années")
}

private val shortFrenchMonths = listOf(
    "janv.", "févr.", "mars", "avr.", "mai", "juin",
    "juil.", "août", "sept.", "oct.", "nov.", "déc."
)

private val frenchWeekdays = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")

private val monthYearHeadingFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
private val fullFrenchCalendarDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)

@Composable
fun ConsistencyCalendarScreen(
    consistency: ConsistencySummary,
    today: LocalDate,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    var modeName by rememberSaveable { mutableStateOf(ConsistencyCalendarMode.MONTH.name) }
    val mode = ConsistencyCalendarMode.entries.firstOrNull { it.name == modeName }
        ?: ConsistencyCalendarMode.MONTH
    var showModeMenu by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var lastSelectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var targetMonth by remember { mutableStateOf<YearMonth?>(null) }
    var targetYear by remember { mutableStateOf<Int?>(null) }
    if (selectedDate != null) {
        lastSelectedDate = selectedDate
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (showModeMenu) 180f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "modeChevron"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with centered mode dropdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Retour",
                        tint = colors.textPrimary
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showModeMenu = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Changer de vue",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = chevronRotation }
                            )
                        }

                        DropdownMenu(
                            expanded = showModeMenu,
                            onDismissRequest = { showModeMenu = false },
                            containerColor = colors.cardElevated
                        ) {
                            ConsistencyCalendarMode.entries.forEach { option ->
                                val isActive = option == mode
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (isActive) colors.accent else colors.textPrimary,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isActive) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showModeMenu = false
                                        modeName = option.name
                                        if (option != ConsistencyCalendarMode.MONTH) {
                                            selectedDate = null
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(48.dp))
            }

            // KPI strip: Série / Repos / Moyenne
            ConsistencyKpiStrip(consistency = consistency)

            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    val zoomingOut = targetState.ordinal > initialState.ordinal
                    if (zoomingOut) {
                        (fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                            scaleIn(
                                initialScale = 1.08f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                            )) togetherWith
                            (fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                                scaleOut(
                                    targetScale = 0.92f,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                ))
                    } else {
                        (fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                            scaleIn(
                                initialScale = 0.92f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                            )) togetherWith
                            (fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                                scaleOut(
                                    targetScale = 1.08f,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                ))
                    }
                },
                label = "consistencyCalendarMode"
            ) { targetMode ->
                when (targetMode) {
                    ConsistencyCalendarMode.MONTH -> {
                        MonthCalendarView(
                            consistency = consistency,
                            today = today,
                            selectedDate = selectedDate,
                            targetMonth = targetMonth,
                            onTargetMonthConsumed = { targetMonth = null },
                            onSelectDate = { tapped ->
                                selectedDate = if (selectedDate == tapped) null else tapped
                            }
                        )
                    }
                    ConsistencyCalendarMode.YEAR -> {
                        YearCalendarView(
                            consistency = consistency,
                            targetYear = targetYear,
                            onTargetYearConsumed = { targetYear = null },
                            onSelectMonth = { ym ->
                                targetMonth = ym
                                modeName = ConsistencyCalendarMode.MONTH.name
                            }
                        )
                    }
                    ConsistencyCalendarMode.MULTI_YEAR -> {
                        MultiYearCalendarView(
                            consistency = consistency,
                            onSelectYear = { year ->
                                targetYear = year
                                modeName = ConsistencyCalendarMode.YEAR.name
                            }
                        )
                    }
                }
            }
        }

        // Floating detail card when a day is tapped in Mois mode
        AnimatedVisibility(
            visible = mode == ConsistencyCalendarMode.MONTH && selectedDate != null,
            enter = scaleIn(
                initialScale = 0.78f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)),
            exit = scaleOut(
                targetScale = 0.85f,
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            val date = selectedDate ?: lastSelectedDate ?: return@AnimatedVisibility
            DayDetailFloatingCard(
                date = date,
                detail = consistency.byDate[date],
                onDismiss = { selectedDate = null }
            )
        }
    }
}

@Composable
private fun ConsistencyKpiStrip(consistency: ConsistencySummary) {
    val colors = TrackSelfThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
    ) {
        HorizontalDivider(color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConsistencyKpiCell(
                icon = TrackSelfIcons.LocalFireDepartment,
                iconTint = colors.amber,
                label = "Série",
                value = "${consistency.currentWeekStreak} sem.",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(36.dp)
                    .background(colors.border)
            )
            ConsistencyKpiCell(
                icon = TrackSelfIcons.DarkMode,
                iconTint = colors.accent,
                label = "Repos",
                value = consistency.restDaysSinceLastWorkout?.let { "$it j" } ?: "—",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(36.dp)
                    .background(colors.border)
            )
            ConsistencyKpiCell(
                icon = TrackSelfIcons.TrendingUp,
                iconTint = colors.emerald,
                label = "Moyenne",
                value = "${FormatUtils.formatWeight(consistency.avgSessionsPerWeek)} /sem",
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = colors.border)
    }
}

@Composable
private fun ConsistencyKpiCell(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = modifier.padding(start = 12.dp, end = 8.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthCalendarView(
    consistency: ConsistencySummary,
    today: LocalDate,
    selectedDate: LocalDate?,
    targetMonth: YearMonth?,
    onTargetMonthConsumed: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val months = consistency.displayMonths
    val monthsReversed = remember(months) { months.asReversed() }
    val initialIndex = remember(monthsReversed, targetMonth) {
        targetMonth?.let { monthsReversed.indexOf(it).takeIf { i -> i >= 0 } } ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    LaunchedEffect(targetMonth) {
        if (targetMonth != null && monthsReversed.isNotEmpty()) {
            val index = monthsReversed.indexOf(targetMonth).takeIf { it >= 0 } ?: 0
            listState.scrollToItem(index)
            onTargetMonthConsumed()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky weekday header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            frenchWeekdays.forEach { dayName ->
                Text(
                    text = dayName,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        HorizontalDivider(color = colors.border)

        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            items(monthsReversed, key = { it.toString() }) { ym ->
                MonthCalendarBlock(
                    ym = ym,
                    today = today,
                    selectedDate = selectedDate,
                    byDate = consistency.byDate,
                    onSelectDate = onSelectDate
                )
            }
        }
    }
}

@Composable
private fun MonthCalendarBlock(
    ym: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate?,
    byDate: Map<LocalDate, ConsistencyDayDetail>,
    onSelectDate: (LocalDate) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val heading = remember(ym) {
        ym.atDay(1).format(monthYearHeadingFormatter)
            .replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }
    val weeks = remember(ym) {
        val leadingEmpty = ym.atDay(1).dayOfWeek.value - 1
        val cells: List<LocalDate?> = List(leadingEmpty) { null } +
            (1..ym.lengthOfMonth()).map { ym.atDay(it) }
        cells.chunked(7).map { row ->
            if (row.size == 7) row else row + List(7 - row.size) { null }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = heading,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
        )

        weeks.forEach { week ->
            HorizontalDivider(color = colors.border.copy(alpha = 0.45f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        val detail = byDate[date]
                        val isTrained = detail != null
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        val isFuture = date.isAfter(today)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isFuture) { onSelectDate(date) }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isTrained) colors.accent else Color.Transparent)
                                    .then(
                                        when {
                                            isSelected -> Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                            isToday && !isTrained -> Modifier.border(
                                                1.5.dp,
                                                colors.accent.copy(alpha = 0.65f),
                                                CircleShape
                                            )
                                            else -> Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${date.dayOfMonth}",
                                    fontSize = 15.sp,
                                    fontWeight = if (isTrained || isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isTrained -> colors.onAccent
                                        isFuture -> colors.textMuted
                                        else -> colors.textPrimary
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (isTrained) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = detail?.sessionNames?.firstOrNull().orEmpty(),
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )
                            } else {
                                Spacer(Modifier.height(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDetailFloatingCard(
    date: LocalDate,
    detail: ConsistencyDayDetail?,
    onDismiss: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val formattedDate = remember(date) {
        date.format(fullFrenchCalendarDateFormatter)
            .replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }

    TrackSelfCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = detail?.sessionNames?.joinToString(" · ")?.ifBlank { "Séance d'entraînement" }
                        ?: "Jour de repos",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fermer",
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (detail != null) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarStatPill(
                    label = "${detail.totalSets} série${if (detail.totalSets > 1) "s" else ""}",
                    accent = colors.accent
                )
                CalendarStatPill(
                    label = "${detail.durationMinutes} min",
                    accent = colors.emerald
                )
            }
        }
    }
}

@Composable
private fun CalendarStatPill(
    label: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

@Composable
private fun YearCalendarView(
    consistency: ConsistencySummary,
    targetYear: Int?,
    onTargetYearConsumed: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val years = consistency.displayYears
    val yearsReversed = remember(years) { years.asReversed() }
    val initialIndex = remember(yearsReversed, targetYear) {
        targetYear?.let { yearsReversed.indexOf(it).takeIf { i -> i >= 0 } } ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    LaunchedEffect(targetYear) {
        if (targetYear != null && yearsReversed.isNotEmpty()) {
            val index = yearsReversed.indexOf(targetYear).takeIf { it >= 0 } ?: 0
            listState.scrollToItem(index)
            onTargetYearConsumed()
        }
    }

    LazyColumn(
        state = listState,
        reverseLayout = true,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        items(yearsReversed, key = { it }) { year ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "$year",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(14.dp))

                val monthRows = (1..12).chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    monthRows.forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowMonths.forEach { month ->
                                val ym = YearMonth.of(year, month)
                                MiniMonthGrid(
                                    ym = ym,
                                    label = shortFrenchMonths[month - 1],
                                    byDate = consistency.byDate,
                                    onClick = { onSelectMonth(ym) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMonthGrid(
    ym: YearMonth,
    label: String,
    byDate: Map<LocalDate, ConsistencyDayDetail>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    val emptyCellColor = if (colors.isDark) colors.cardElevated else colors.border.copy(alpha = 0.55f)
    val leadingEmpty = remember(ym) { ym.atDay(1).dayOfWeek.value - 1 }
    val daysInMonth = remember(ym) { ym.lengthOfMonth() }
    val rowCount = remember(leadingEmpty, daysInMonth) { (leadingEmpty + daysInMonth + 6) / 7 }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val gap = 2.5.dp
            val cellSize = ((maxWidth - gap * 6) / 7f).coerceAtLeast(4.dp)
            val totalHeight = cellSize * rowCount + gap * (rowCount - 1)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
            ) {
                val gapPx = gap.toPx()
                val cellPx = cellSize.toPx()
                val radiusPx = 2.5.dp.toPx()

                for (day in 1..daysInMonth) {
                    val slot = leadingEmpty + (day - 1)
                    val col = slot % 7
                    val row = slot / 7
                    val date = ym.atDay(day)
                    val isTrained = date in byDate

                    drawRoundRect(
                        color = if (isTrained) colors.accent else emptyCellColor,
                        topLeft = Offset(col * (cellPx + gapPx), row * (cellPx + gapPx)),
                        size = Size(cellPx, cellPx),
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiYearCalendarView(
    consistency: ConsistencySummary,
    onSelectYear: (Int) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val emptyCellColor = if (colors.isDark) colors.cardElevated else colors.border.copy(alpha = 0.55f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        items(consistency.displayYears, key = { it }) { year ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectYear(year) }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = "$year",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    shortFrenchMonths.forEach { monthLabel ->
                        Text(
                            text = monthLabel,
                            modifier = Modifier.weight(1f),
                            fontSize = 9.5.sp,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                val jan1 = remember(year) { LocalDate.of(year, 1, 1) }
                val dec31 = remember(year) { LocalDate.of(year, 12, 31) }
                val gridStart = remember(jan1) { jan1.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
                val gridEnd = remember(dec31) { dec31.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)) }
                val totalWeeks = remember(gridStart, gridEnd) {
                    (ChronoUnit.DAYS.between(gridStart, gridEnd).toInt() / 7) + 1
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val gap = 1.5.dp
                    val cellSize = ((maxWidth - gap * (totalWeeks - 1)) / totalWeeks.toFloat()).coerceAtLeast(2.dp)
                    val totalHeight = cellSize * 7 + gap * 6

                    val totalGridCells = totalWeeks * 7
                    val trainedCells = remember(jan1, dec31, gridStart, consistency.byDate, totalGridCells) {
                        BooleanArray(totalGridCells).also { arr ->
                            var cursor = jan1
                            while (!cursor.isAfter(dec31)) {
                                val offset = ChronoUnit.DAYS.between(gridStart, cursor).toInt()
                                if (offset in 0 until totalGridCells && cursor in consistency.byDate) {
                                    arr[offset] = true
                                }
                                cursor = cursor.plusDays(1)
                            }
                        }
                    }
                    val firstOffset = remember(jan1, gridStart) {
                        ChronoUnit.DAYS.between(gridStart, jan1).toInt().coerceAtLeast(0)
                    }
                    val lastOffset = remember(dec31, gridStart, totalGridCells) {
                        ChronoUnit.DAYS.between(gridStart, dec31).toInt().coerceAtMost(totalGridCells - 1)
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalHeight)
                    ) {
                        val gapPx = gap.toPx()
                        val cellPx = cellSize.toPx()
                        val pitch = cellPx + gapPx
                        val radiusPx = 1.5.dp.toPx()
                        val cornerRadius = CornerRadius(radiusPx, radiusPx)
                        val sizeObj = Size(cellPx, cellPx)

                        for (offset in firstOffset..lastOffset) {
                            val col = offset / 7
                            val row = offset % 7
                            drawRoundRect(
                                color = if (trainedCells[offset]) colors.accent else emptyCellColor,
                                topLeft = Offset(col * pitch, row * pitch),
                                size = sizeObj,
                                cornerRadius = cornerRadius
                            )
                        }
                    }
                }
            }
        }
    }
}
