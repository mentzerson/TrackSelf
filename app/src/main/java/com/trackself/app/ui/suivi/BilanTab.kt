package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.ChartPoint
import com.trackself.app.ui.components.ChartSelectionState
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SegmentedBar
import com.trackself.app.ui.components.SmoothLineChart
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfNumericField
import com.trackself.app.ui.components.TrackSelfNumericKeypadOverlay
import com.trackself.app.ui.components.applyNumericKeypadBackspace
import com.trackself.app.ui.components.applyNumericKeypadInput
import com.trackself.app.ui.components.applyNumericKeypadStep
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.PhotoStorage
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private data class EvolutionMetric(
    val label: String,
    val unit: String,
    val isWeight: Boolean = false,
    val extractor: (BodyCheckInEntity) -> Double?
)

private val evolutionMetrics = listOf(
    EvolutionMetric("Poids", "kg", isWeight = true) { it.weightKg },
    EvolutionMetric("Cou", "cm") { it.neckCm },
    EvolutionMetric("Tour épaules", "cm") { it.shouldersCm },
    EvolutionMetric("Tour de poitrine", "cm") { it.chestCm },
    EvolutionMetric("Tour de taille", "cm") { it.waistCm },
    EvolutionMetric("Hanches", "cm") { it.hipsCm },
    EvolutionMetric("Bras G", "cm") { it.armLeftCm },
    EvolutionMetric("Bras D", "cm") { it.armRightCm },
    EvolutionMetric("Cuisse G", "cm") { it.thighLeftCm },
    EvolutionMetric("Cuisse D", "cm") { it.thighRightCm },
    EvolutionMetric("Mollets", "cm") { it.calvesCm }
)

private fun BodyCheckInEntity.hasMeasurements(): Boolean =
    neckCm != null ||
        shouldersCm != null ||
        chestCm != null ||
        waistCm != null ||
        hipsCm != null ||
        armLeftCm != null ||
        armRightCm != null ||
        thighLeftCm != null ||
        thighRightCm != null ||
        calvesCm != null

private fun BodyCheckInEntity.measurementCount(): Int = listOfNotNull(
    neckCm,
    shouldersCm,
    chestCm,
    waistCm,
    hipsCm,
    armLeftCm,
    armRightCm,
    thighLeftCm,
    thighRightCm,
    calvesCm
).size

/** Points of the "Évolution" chart, oldest first. [window] only applies to the weight. */
private fun buildEvolutionPoints(
    checkIns: List<BodyCheckInEntity>,
    metric: EvolutionMetric,
    window: WeightChartWindow,
    today: LocalDate
): List<ChartPoint> {
    if (!metric.isWeight) {
        return checkIns
            .sortedBy { it.dateEpochDay }
            .mapNotNull { item ->
                val v = metric.extractor(item) ?: return@mapNotNull null
                ChartPoint(
                    label = FormatUtils.formatShortDate(item.dateEpochDay),
                    value = v,
                    note = item.feelingsNote
                )
            }
    }
    val entries = weighInsInWindow(dailyWeighIns(checkIns, today), window)
    if (entries.isEmpty()) return emptyList()
    val spanDays = entries.last().dateEpochDay - entries.first().dateEpochDay
    return entries.map { item ->
        ChartPoint(
            label = FormatUtils.formatShortDate(item.dateEpochDay),
            value = item.weightKg!!,
            note = item.feelingsNote,
            axisLabel = formatWeightAxisDate(item.dateEpochDay, spanDays)
        )
    }
}

/**
 * BILAN PERSONNEL tab:
 * - Journal: Side-by-side PESÉE & BILAN COMPLET cards + MENSURATIONS card,
 *   Poids / Bilans / Mensurations filter + Comparer button, chronological expandable timeline.
 * - Évolution: Metric pills + smooth animated chart card with floating tooltip (including notes).
 */
@Composable
private fun AnimatedWeightCounterText(
    targetWeightKg: Double?,
    isActivePage: Boolean
) {
    val colors = TrackSelfThemeTokens.colors
    val animatedWeight = remember { Animatable(0f) }
    var hasAnimatedIn by remember { mutableStateOf(false) }

    LaunchedEffect(targetWeightKg, isActivePage) {
        if (targetWeightKg == null) {
            hasAnimatedIn = false
            animatedWeight.snapTo(0f)
            return@LaunchedEffect
        }
        if (!isActivePage) return@LaunchedEffect

        if (!hasAnimatedIn) {
            hasAnimatedIn = true
            animatedWeight.snapTo(0f)
            animatedWeight.animateTo(
                targetValue = targetWeightKg.toFloat(),
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        } else {
            animatedWeight.animateTo(
                targetValue = targetWeightKg.toFloat(),
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
        }
    }

    val displayedTenths by remember {
        derivedStateOf { (animatedWeight.value * 10f).roundToInt() }
    }
    val text = if (targetWeightKg == null) {
        "--"
    } else {
        val targetTenths = (targetWeightKg * 10.0).roundToInt()
        if (displayedTenths == targetTenths) {
            FormatUtils.formatWeight(targetWeightKg)
        } else {
            String.format(Locale.FRANCE, "%.1f", displayedTenths / 10.0)
        }
    }

    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge.copy(
            fontFeatureSettings = "tnum"
        ),
        fontWeight = FontWeight.Black,
        color = colors.textPrimary
    )
}

@Composable
fun BilanTab(
    checkIns: List<BodyCheckInEntity>,
    repository: TrackSelfRepository,
    onOpenNewBilan: () -> Unit,
    onEditBilan: (Long) -> Unit,
    onCompareBilans: () -> Unit,
    evolutionChartSelection: ChartSelectionState,
    isActivePage: Boolean = true
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Journal, 1 = Évolution
    var filterIndex by remember { mutableIntStateOf(0) } // 0 = Poids, 1 = Bilans, 2 = Mensurations
    var selectedMetricIdx by remember { mutableIntStateOf(0) }
    val weightWindowState = remember { mutableStateOf(WeightChartWindow.ALL) }
    var expandedId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) evolutionChartSelection.clear()
    }

    var showWeighInDialog by remember { mutableStateOf(false) }
    var editingWeighIn by remember { mutableStateOf<BodyCheckInEntity?>(null) }
    var showMeasurementsSheet by remember { mutableStateOf(false) }
    var editingMeasurements by remember { mutableStateOf<BodyCheckInEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<BodyCheckInEntity?>(null) }

    val fullBilanCount = remember(checkIns) { checkIns.count { it.isFullBilan } }
    val weighInCount = remember(checkIns) { checkIns.count { it.weightKg != null } }
    val measurementsCount = remember(checkIns) { checkIns.count { it.hasMeasurements() } }
    val latestMeasurementEntry = remember(checkIns) { checkIns.firstOrNull { it.hasMeasurements() } }

    val today = remember { LocalDate.now() }
    val monday = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val weekDays = remember(monday) { (0L..6L).map { monday.plusDays(it) } }

    val weightByDay = remember(checkIns) {
        checkIns.filter { it.weightKg != null }
            .groupBy { it.dateEpochDay }
            .mapValues { (_, list) -> list.first().weightKg!! }
    }
    val todayWeighIn = remember(checkIns, today) {
        val epochDay = today.toEpochDay()
        checkIns.firstOrNull { it.dateEpochDay == epochDay && !it.isFullBilan && it.weightKg != null }
    }
    val latestWeight = remember(checkIns) {
        checkIns.firstOrNull { it.weightKg != null }?.weightKg
    }
    val weighedToday = weightByDay.containsKey(today.toEpochDay())
    val thisWeekWeights = remember(weekDays, weightByDay) {
        weekDays.mapNotNull { weightByDay[it.toEpochDay()] }
    }
    val thisWeekAvg = if (thisWeekWeights.isNotEmpty()) thisWeekWeights.average() else null

    val displayedList = remember(checkIns, filterIndex) {
        when (filterIndex) {
            0 -> checkIns.filter { it.weightKg != null }
            1 -> checkIns.filter { it.isFullBilan }
            else -> checkIns.filter { it.hasMeasurements() }
        }
    }

    val selectedMetric = evolutionMetrics[selectedMetricIdx]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "BILAN PERSONNEL",
                subtitle = "$weighInCount pesée${if (weighInCount > 1) "s" else ""} · $fullBilanCount bilan${if (fullBilanCount > 1) "s" else ""} · $measurementsCount mesure${if (measurementsCount > 1) "s" else ""}",
                helpTitle = "Ton bilan personnel",
                helpMessage = "Enregistre ta pesée rapide chaque matin (avec une note optionnelle), réalise ton bilan complet (photos Face/Profil/Dos et ressentis) et ajoute tes mensurations quand tu le souhaites. Utilise « Comparer » pour voir ton évolution côte à côte."
            )
        }

        item {
            SegmentedBar(
                items = listOf("Journal", "Évolution"),
                selectedIndex = modeIndex,
                onSelect = { modeIndex = it }
            )
        }

        if (modeIndex == 0) {
            // Equal-sized horizontal PESÉE (top) & BILAN COMPLET (bottom) cards
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top card: PESÉE
                    TrackSelfCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            editingWeighIn = null
                            showWeighInDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(TrackSelfIcons.Balance, null, tint = colors.accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "PESÉE",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Chaque matin, à jeun",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            AnimatedWeightCounterText(
                                                targetWeightKg = latestWeight,
                                                isActivePage = isActivePage
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "kg",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textSecondary,
                                                modifier = Modifier.padding(bottom = 5.dp)
                                            )
                                        }
                                        if (weighedToday) {
                                            Spacer(Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accent),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Check, null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                    thisWeekAvg?.let { avg ->
                                        Text(
                                            text = "moy. ${FormatUtils.formatWeight(avg)} kg",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 7-day L M M J V S D dots
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    weekDays.forEach { d ->
                                        val hasWeight = weightByDay.containsKey(d.toEpochDay())
                                        val isToday = d == today
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(if (isToday) 16.dp else 13.dp)
                                                    .clip(CircleShape)
                                                    .then(
                                                        if (isToday) Modifier.border(2.dp, colors.accent.copy(alpha = 0.55f), CircleShape)
                                                        else Modifier
                                                    )
                                                    .padding(if (isToday) 2.dp else 0.dp)
                                                    .clip(CircleShape)
                                                    .background(if (hasWeight) colors.accent else colors.cardElevated)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = frenchDayInitial(d.dayOfWeek),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isToday) colors.textPrimary else colors.textMuted
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "${thisWeekWeights.size}/7 cette semaine",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Bottom card: BILAN COMPLET
                    TrackSelfCard(
                        onClick = onOpenNewBilan,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = TrackSelfIcons.Assignment,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BILAN COMPLET",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Photos + ressentis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = onOpenNewBilan,
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Faire mon bilan",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Full-width MENSURATIONS card (occasional)
            item {
                TrackSelfCard(
                    onClick = {
                        editingMeasurements = null
                        showMeasurementsSheet = true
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.Straighten,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MENSURATIONS",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = colors.textPrimary
                            )
                            Text(
                                text = latestMeasurementEntry?.let {
                                    "Dernier relevé : ${FormatUtils.formatRelativeDay(it.dateEpochDay)}"
                                } ?: "Cou, poitrine, taille, bras, cuisses...",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = {
                                editingMeasurements = null
                                showMeasurementsSheet = true
                            },
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Ajouter des mensurations",
                                tint = colors.onAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Filter row: [Poids | Bilans | Mensurations] + count / [Comparer]
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SegmentedBar(
                        items = listOf("Poids", "Bilans", "Mensurations"),
                        selectedIndex = filterIndex,
                        onSelect = { filterIndex = it }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val countLabel = when (filterIndex) {
                            0 -> "${displayedList.size} pesée${if (displayedList.size > 1) "s" else ""}"
                            1 -> "${displayedList.size} bilan${if (displayedList.size > 1) "s" else ""}"
                            else -> "${displayedList.size} relevé${if (displayedList.size > 1) "s" else ""}"
                        }
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        if (filterIndex != 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentSoft)
                                    .clickable(onClick = onCompareBilans)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Comparer",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Timeline list
            if (displayedList.isEmpty()) {
                item {
                    val emptyMsg = when (filterIndex) {
                        0 -> "Appuie sur la carte Pesée pour enregistrer ton premier poids."
                        1 -> "Appuie sur « + » dans Bilan complet pour enregistrer ton premier bilan."
                        else -> "Appuie sur « + » dans Mensurations pour enregistrer ton premier relevé."
                    }
                    TrackSelfCard(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = emptyMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                items(displayedList, key = { it.id }) { entry ->
                    val isStandaloneMeasurements = !entry.isFullBilan && entry.hasMeasurements() && entry.weightKg == null
                    val prevWeight = remember(entry, checkIns) {
                        checkIns
                            .filter { it.weightKg != null && (it.dateEpochDay < entry.dateEpochDay || (it.dateEpochDay == entry.dateEpochDay && it.createdAt < entry.createdAt)) }
                            .firstOrNull()?.weightKg
                    }
                    val delta = if (entry.weightKg != null && prevWeight != null) entry.weightKg - prevWeight else null
                    val isExpanded = expandedId == entry.id

                    TrackSelfCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedId = if (isExpanded) null else entry.id },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            entry.isFullBilan -> colors.accentSoft
                                            isStandaloneMeasurements -> colors.emeraldSoft
                                            else -> colors.cardElevated
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        entry.isFullBilan -> TrackSelfIcons.Assignment
                                        isStandaloneMeasurements -> TrackSelfIcons.Straighten
                                        else -> TrackSelfIcons.Balance
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        entry.isFullBilan -> colors.accent
                                        isStandaloneMeasurements -> colors.emerald
                                        else -> colors.textSecondary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = FormatUtils.formatRelativeDay(entry.dateEpochDay),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    if (entry.isFullBilan) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "BILAN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accent,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.accentSoft)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    } else if (isStandaloneMeasurements || (filterIndex == 2 && entry.hasMeasurements())) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "MENSURATIONS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.emerald,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.emeraldSoft)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isStandaloneMeasurements) {
                                        val mCount = entry.measurementCount()
                                        Text(
                                            text = "$mCount mesure${if (mCount > 1) "s" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary
                                        )
                                    } else {
                                        entry.weightKg?.let { w ->
                                            Text(
                                                text = "${FormatUtils.formatWeight(w)} kg",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.textSecondary
                                            )
                                        }
                                        if (delta != null && kotlin.math.abs(delta) >= 0.05) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = FormatUtils.formatDelta(delta),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (delta > 0) colors.coral else colors.emerald
                                            )
                                        }
                                    }
                                    if (entry.moodTag.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "· ${entry.moodTag}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textMuted
                                        )
                                    }
                                }
                            }

                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                            IconButton(
                                onClick = {
                                    when {
                                        isStandaloneMeasurements -> {
                                            editingMeasurements = entry
                                            showMeasurementsSheet = true
                                        }
                                        entry.isFullBilan -> onEditBilan(entry.id)
                                        else -> {
                                            editingWeighIn = entry
                                            showWeighInDialog = true
                                        }
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, "Modifier", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { deleteCandidate = entry },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, "Supprimer", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(color = colors.border)

                                // Measurements chips
                                val measurements = listOfNotNull(
                                    entry.waistCm?.let { "Taille ${FormatUtils.formatWeight(it)} cm" },
                                    entry.chestCm?.let { "Poitrine ${FormatUtils.formatWeight(it)} cm" },
                                    entry.shouldersCm?.let { "Épaules ${FormatUtils.formatWeight(it)} cm" },
                                    entry.neckCm?.let { "Cou ${FormatUtils.formatWeight(it)} cm" },
                                    entry.hipsCm?.let { "Hanches ${FormatUtils.formatWeight(it)} cm" },
                                    entry.armRightCm?.let { "Bras D ${FormatUtils.formatWeight(it)} cm" },
                                    entry.armLeftCm?.let { "Bras G ${FormatUtils.formatWeight(it)} cm" },
                                    entry.thighRightCm?.let { "Cuisse D ${FormatUtils.formatWeight(it)} cm" },
                                    entry.thighLeftCm?.let { "Cuisse G ${FormatUtils.formatWeight(it)} cm" },
                                    entry.calvesCm?.let { "Mollets ${FormatUtils.formatWeight(it)} cm" }
                                )
                                if (measurements.isNotEmpty()) {
                                    Text(
                                        text = measurements.joinToString("  ·  "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }

                                // Feelings ratings
                                val scores = listOfNotNull(
                                    entry.energyScore?.let { "Énergie $it/5" },
                                    entry.sleepQualityScore?.let { "Sommeil $it/5" },
                                    entry.recoveryScore?.let { "Forme $it/5" },
                                    entry.stressScore?.let { "Stress $it/5" }
                                )
                                if (scores.isNotEmpty()) {
                                    Text(
                                        text = scores.joinToString("  ·  "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent
                                    )
                                }

                                if (entry.feelingsNote.isNotBlank()) {
                                    Text(
                                        text = entry.feelingsNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                }

                                // Photos preview row
                                val density = LocalDensity.current
                                val thumbPx = remember(density) { with(density) { 86.dp.roundToPx() } }
                                val photos = remember(
                                    entry.photoFrontPath,
                                    entry.photoSidePath,
                                    entry.photoBackPath
                                ) {
                                    listOfNotNull(
                                        PhotoStorage.resolvePhotoFile(context, entry.photoFrontPath)?.let { "Face" to it },
                                        PhotoStorage.resolvePhotoFile(context, entry.photoSidePath)?.let { "Profil" to it },
                                        PhotoStorage.resolvePhotoFile(context, entry.photoBackPath)?.let { "Dos" to it }
                                    )
                                }
                                if (photos.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        photos.forEach { (label, file) ->
                                            val request = remember(file, thumbPx) {
                                                ImageRequest.Builder(context)
                                                    .data(file)
                                                    .size(thumbPx, thumbPx)
                                                    .build()
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                AsyncImage(
                                                    model = request,
                                                    contentDescription = label,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(86.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ÉVOLUTION view (Screenshot 101658)
            val metric = selectedMetric

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(evolutionMetrics, key = { _, m -> m.label }) { idx, metricItem ->
                        PillFilterChip(
                            label = metricItem.label,
                            selected = selectedMetricIdx == idx,
                            onClick = { selectedMetricIdx = idx }
                        )
                    }
                }
            }

            item {
                // Read here so that changing the window only recomposes the two weight cards
                val window = weightWindowState.value
                val chartPoints = remember(checkIns, metric, window, today) {
                    buildEvolutionPoints(checkIns, metric, window, today)
                }
                val lastVal = chartPoints.lastOrNull()?.value
                val windowLabel = window.headerLabel?.takeIf { metric.isWeight }
                TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.skySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(TrackSelfIcons.ShowChart, null, tint = colors.sky)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(metric.label, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(
                                    "${chartPoints.size} mesure${if (chartPoints.size > 1) "s" else ""}" +
                                        windowLabel?.let { " · $it" }.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("DERNIÈRE VALEUR", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = lastVal?.let { FormatUtils.formatWeight(it) } ?: "--",
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Black,
                                        color = colors.accent
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = metric.unit,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    val fullHistory = buildEvolutionPoints(checkIns, metric, WeightChartWindow.ALL, today)
                                    val shareText = buildString {
                                        appendLine("📈 TrackSelf — Évolution ${metric.label}")
                                        fullHistory.takeLast(10).forEach {
                                            appendLine("• ${it.label} : ${FormatUtils.formatWeight(it.value)} ${metric.unit}")
                                        }
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Exporter l'évolution"))
                                }
                            ) {
                                Icon(Icons.Rounded.Share, "Exporter", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    SmoothLineChart(
                        points = chartPoints,
                        lineColor = colors.accent,
                        unitSuffix = metric.unit,
                        selectionState = evolutionChartSelection,
                        morphWindowChanges = metric.isWeight
                    )
                }
            }

            if (metric.isWeight) {
                item {
                    val weightTrends = remember(checkIns, today) {
                        computeWeightTrends(checkIns = checkIns, referenceDate = today)
                    }
                    WeightTrendsCard(
                        summary = weightTrends,
                        isToday = true,
                        selectedDate = today,
                        activeWindow = weightWindowState.value,
                        onWindowClick = { tapped ->
                            evolutionChartSelection.clear()
                            weightWindowState.value = weightWindowState.value.afterTap(tapped)
                        }
                    )
                }
            }
        }
    }

    // Quick Pesée sheet with custom numeric keypad
    if (showWeighInDialog) {
        val weightPlaceholder = remember(editingWeighIn, latestWeight) {
            (editingWeighIn?.weightKg ?: latestWeight)?.let { FormatUtils.formatWeightInput(it) } ?: ""
        }
        val initialNote = remember(editingWeighIn, todayWeighIn) {
            editingWeighIn?.feelingsNote ?: todayWeighIn?.feelingsNote ?: ""
        }
        WeighInEditorSheet(
            isEditing = editingWeighIn != null,
            weightPlaceholder = weightPlaceholder,
            initialNote = initialNote,
            onDismiss = { showWeighInDialog = false },
            onSave = { parsed, note ->
                scope.launch {
                    val existing = editingWeighIn
                    if (existing != null) {
                        repository.saveCheckIn(
                            existing.copy(
                                weightKg = parsed,
                                feelingsNote = note
                            )
                        )
                    } else {
                        repository.saveQuickWeighIn(
                            weightKg = parsed,
                            note = note
                        )
                    }
                    showWeighInDialog = false
                }
            }
        )
    }

    // Standalone Mensurations ModalBottomSheet
    if (showMeasurementsSheet) {
        MeasurementsEditorSheet(
            existing = editingMeasurements,
            onDismiss = {
                showMeasurementsSheet = false
                editingMeasurements = null
            },
            onSave = { entity ->
                scope.launch {
                    repository.saveCheckIn(entity)
                    showMeasurementsSheet = false
                    editingMeasurements = null
                }
            }
        )
    }

    // Delete confirmation
    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = colors.card,
            title = { Text("Supprimer cette entrée ?", color = colors.textPrimary) },
            text = {
                Text(
                    "Cette action supprimera cette entrée de ton journal.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            PhotoStorage.deletePhoto(context, target.photoFrontPath)
                            PhotoStorage.deletePhoto(context, target.photoSidePath)
                            PhotoStorage.deletePhoto(context, target.photoBackPath)
                            repository.deleteCheckIn(target)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeighInEditorSheet(
    isEditing: Boolean,
    weightPlaceholder: String,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var weightInput by remember(isEditing, weightPlaceholder) { mutableStateOf("") }
    var noteInput by remember(initialNote) { mutableStateOf(initialNote) }
    var isWeightSelected by remember(isEditing) { mutableStateOf(true) }

    val effectiveText = weightInput.ifBlank { weightPlaceholder }
    val parsedWeight = effectiveText.replace(",", ".").toDoubleOrNull()
    val isValidWeight = parsedWeight != null && parsedWeight > 20.0 && parsedWeight < 300.0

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
                    text = if (isEditing) "MODIFIER LA PESÉE" else "PESÉE DU JOUR",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary
                )
                TrackSelfNumericField(
                    label = "Poids (kg)",
                    value = weightInput,
                    placeholder = weightPlaceholder,
                    isSelected = isWeightSelected,
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        isWeightSelected = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note (optionnel)") },
                    placeholder = {
                        Text(
                            text = "Ex. à jeun, après repas, rétention...",
                            color = colors.textMuted
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) isWeightSelected = false },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.cardElevated,
                        unfocusedContainerColor = colors.cardElevated,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        val valid = parsedWeight
                        if (valid != null && isValidWeight) {
                            onSave(valid, noteInput.trim())
                        }
                    },
                    enabled = isValidWeight,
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
                Spacer(Modifier.height(8.dp))
            }

            TrackSelfNumericKeypadOverlay(
                visible = isWeightSelected,
                allowDecimal = true,
                stepDelta = 0.1,
                onDigit = { key ->
                    weightInput = applyNumericKeypadInput(weightInput, key, allowDecimal = true)
                },
                onBackspace = {
                    weightInput = applyNumericKeypadBackspace(weightInput)
                },
                onStep = { delta ->
                    weightInput = applyNumericKeypadStep(
                        current = weightInput,
                        fallbackHint = weightPlaceholder,
                        delta = delta,
                        allowDecimal = true,
                        minValue = 20.0,
                        maxValue = 300.0
                    )
                },
                onConfirm = { isWeightSelected = false },
                onDismiss = { isWeightSelected = false }
            )
        }
    }
}

private enum class MeasurementField {
    NECK, SHOULDERS, CHEST, WAIST, HIPS, CALVES, ARM_LEFT, ARM_RIGHT, THIGH_LEFT, THIGH_RIGHT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeasurementsEditorSheet(
    existing: BodyCheckInEntity?,
    onDismiss: () -> Unit,
    onSave: (BodyCheckInEntity) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var neck by remember(existing) { mutableStateOf(existing?.neckCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var shoulders by remember(existing) { mutableStateOf(existing?.shouldersCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var chest by remember(existing) { mutableStateOf(existing?.chestCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var waist by remember(existing) { mutableStateOf(existing?.waistCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var hips by remember(existing) { mutableStateOf(existing?.hipsCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var calves by remember(existing) { mutableStateOf(existing?.calvesCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var armLeft by remember(existing) { mutableStateOf(existing?.armLeftCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var armRight by remember(existing) { mutableStateOf(existing?.armRightCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var thighLeft by remember(existing) { mutableStateOf(existing?.thighLeftCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var thighRight by remember(existing) { mutableStateOf(existing?.thighRightCm?.let { FormatUtils.formatWeightInput(it) } ?: "") }
    var note by remember(existing) { mutableStateOf(existing?.feelingsNote ?: "") }
    var activeField by remember { mutableStateOf<MeasurementField?>(null) }

    fun getValue(field: MeasurementField): String = when (field) {
        MeasurementField.NECK -> neck
        MeasurementField.SHOULDERS -> shoulders
        MeasurementField.CHEST -> chest
        MeasurementField.WAIST -> waist
        MeasurementField.HIPS -> hips
        MeasurementField.CALVES -> calves
        MeasurementField.ARM_LEFT -> armLeft
        MeasurementField.ARM_RIGHT -> armRight
        MeasurementField.THIGH_LEFT -> thighLeft
        MeasurementField.THIGH_RIGHT -> thighRight
    }

    fun setValue(field: MeasurementField, value: String) {
        when (field) {
            MeasurementField.NECK -> neck = value
            MeasurementField.SHOULDERS -> shoulders = value
            MeasurementField.CHEST -> chest = value
            MeasurementField.WAIST -> waist = value
            MeasurementField.HIPS -> hips = value
            MeasurementField.CALVES -> calves = value
            MeasurementField.ARM_LEFT -> armLeft = value
            MeasurementField.ARM_RIGHT -> armRight = value
            MeasurementField.THIGH_LEFT -> thighLeft = value
            MeasurementField.THIGH_RIGHT -> thighRight = value
        }
    }

    fun selectField(field: MeasurementField) {
        focusManager.clearFocus()
        keyboardController?.hide()
        activeField = field
    }

    fun parseDec(s: String): Double? = s.trim().replace(",", ".").toDoubleOrNull()

    val hasAnyMeasurement = listOf(
        neck, shoulders, chest, waist, hips, calves, armLeft, armRight, thighLeft, thighRight
    ).any { parseDec(it) != null }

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
                    text = if (existing == null) "NOUVELLES MENSURATIONS" else "MODIFIER MENSURATIONS",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary
                )
                Text(
                    text = "Saisis uniquement les mesures que tu souhaites enregistrer (en cm).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfNumericField("Cou (cm)", neck, activeField == MeasurementField.NECK, { selectField(MeasurementField.NECK) }, Modifier.weight(1f))
                    TrackSelfNumericField("Épaules (cm)", shoulders, activeField == MeasurementField.SHOULDERS, { selectField(MeasurementField.SHOULDERS) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfNumericField("Poitrine (cm)", chest, activeField == MeasurementField.CHEST, { selectField(MeasurementField.CHEST) }, Modifier.weight(1f))
                    TrackSelfNumericField("Taille (cm)", waist, activeField == MeasurementField.WAIST, { selectField(MeasurementField.WAIST) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfNumericField("Hanches (cm)", hips, activeField == MeasurementField.HIPS, { selectField(MeasurementField.HIPS) }, Modifier.weight(1f))
                    TrackSelfNumericField("Mollets (cm)", calves, activeField == MeasurementField.CALVES, { selectField(MeasurementField.CALVES) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfNumericField("Bras G (cm)", armLeft, activeField == MeasurementField.ARM_LEFT, { selectField(MeasurementField.ARM_LEFT) }, Modifier.weight(1f))
                    TrackSelfNumericField("Bras D (cm)", armRight, activeField == MeasurementField.ARM_RIGHT, { selectField(MeasurementField.ARM_RIGHT) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfNumericField("Cuisse G (cm)", thighLeft, activeField == MeasurementField.THIGH_LEFT, { selectField(MeasurementField.THIGH_LEFT) }, Modifier.weight(1f))
                    TrackSelfNumericField("Cuisse D (cm)", thighRight, activeField == MeasurementField.THIGH_RIGHT, { selectField(MeasurementField.THIGH_RIGHT) }, Modifier.weight(1f))
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optionnel)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) activeField = null },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.cardElevated,
                        unfocusedContainerColor = colors.cardElevated,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        val entity = (existing ?: BodyCheckInEntity(
                            dateEpochDay = LocalDate.now().toEpochDay(),
                            createdAt = System.currentTimeMillis(),
                            isFullBilan = false,
                            weightKg = null
                        )).copy(
                            neckCm = parseDec(neck),
                            shouldersCm = parseDec(shoulders),
                            chestCm = parseDec(chest),
                            waistCm = parseDec(waist),
                            hipsCm = parseDec(hips),
                            armLeftCm = parseDec(armLeft),
                            armRightCm = parseDec(armRight),
                            thighLeftCm = parseDec(thighLeft),
                            thighRightCm = parseDec(thighRight),
                            calvesCm = parseDec(calves),
                            feelingsNote = note.trim()
                        )
                        onSave(entity)
                    },
                    enabled = hasAnyMeasurement,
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

                Spacer(Modifier.height(12.dp))
            }

            TrackSelfNumericKeypadOverlay(
                visible = activeField != null,
                allowDecimal = true,
                stepDelta = 0.5,
                onDigit = { key ->
                    val field = activeField ?: return@TrackSelfNumericKeypadOverlay
                    setValue(field, applyNumericKeypadInput(getValue(field), key, allowDecimal = true))
                },
                onBackspace = {
                    val field = activeField ?: return@TrackSelfNumericKeypadOverlay
                    setValue(field, applyNumericKeypadBackspace(getValue(field)))
                },
                onStep = { delta ->
                    val field = activeField ?: return@TrackSelfNumericKeypadOverlay
                    setValue(
                        field,
                        applyNumericKeypadStep(
                            current = getValue(field),
                            delta = delta,
                            allowDecimal = true,
                            minValue = 0.0
                        )
                    )
                },
                onConfirm = { activeField = null },
                onDismiss = { activeField = null }
            )
        }
    }
}
