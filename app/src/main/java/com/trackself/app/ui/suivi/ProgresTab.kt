package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.ui.components.ChartPoint
import com.trackself.app.ui.components.HexagonRadarChart
import com.trackself.app.ui.components.RadarChartAxis
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.SegmentedBar
import com.trackself.app.ui.components.SmoothLineChart
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.seance.isCardioExercise
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class ProgresSection {
    EXERCICES,
    REGULARITE,
    SOUS_MUSCLES,
    GROUPES_MUSCULAIRES,
    HEURES_ENTRAINEMENT
}

@Composable
fun ProgresTab(
    exercises: List<ExerciseEntity>,
    sessions: List<WorkoutSessionWithSets>,
    isActivePage: Boolean = true
) {
    var selectedSectionKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedSection = selectedSectionKey?.let { key ->
        ProgresSection.entries.firstOrNull { it.name == key }
    }
    val today = remember(sessions) { LocalDate.now() }

    BackHandler(enabled = isActivePage && selectedSection != null) {
        selectedSectionKey = null
    }

    AnimatedContent(
        targetState = selectedSection,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            if (targetState != null) {
                (fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(durationMillis = 240, easing = FastOutSlowInEasing)) { it / 8 }) togetherWith
                    (fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(durationMillis = 200, easing = FastOutSlowInEasing)) { -it / 12 })
            } else {
                (fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(durationMillis = 240, easing = FastOutSlowInEasing)) { -it / 10 }) togetherWith
                    (fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(durationMillis = 200, easing = FastOutSlowInEasing)) { it / 8 })
            }
        },
        label = "progresSectionTransition"
    ) { section ->
        when (section) {
            null -> ProgresOverviewScreen(
                sessions = sessions,
                today = today,
                onOpenSection = { s -> selectedSectionKey = s.name }
            )
            ProgresSection.EXERCICES -> ExerciseProgressSection(
                exercises = exercises,
                sessions = sessions,
                onBack = { selectedSectionKey = null }
            )
            ProgresSection.REGULARITE -> ConsistencySection(
                sessions = sessions,
                today = today,
                onBack = { selectedSectionKey = null }
            )
            ProgresSection.SOUS_MUSCLES -> SubMuscleSetsSection(
                exercises = exercises,
                sessions = sessions,
                today = today,
                onBack = { selectedSectionKey = null }
            )
            ProgresSection.GROUPES_MUSCULAIRES -> MuscleGroupSetsSection(
                sessions = sessions,
                today = today,
                onBack = { selectedSectionKey = null }
            )
            ProgresSection.HEURES_ENTRAINEMENT -> HoursTrainedSection(
                sessions = sessions,
                today = today,
                onBack = { selectedSectionKey = null }
            )
        }
    }
}

@Composable
private fun ProgresOverviewScreen(
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate,
    onOpenSection: (ProgresSection) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val summary7d = remember(sessions, today) {
        computeLast7DaysSummary(sessions, today)
    }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "PROGRÈS",
                subtitle = "${sessions.size} séance${if (sessions.size > 1) "s" else ""} enregistrée${if (sessions.size > 1) "s" else ""}",
                helpTitle = "Activité & statistiques",
                helpMessage = "Consulte ton activité des 7 derniers jours. Appuie sur un jour de la frise pour afficher le détail de cette journée, puis explore les statistiques avancées ci-dessous."
            )
        }

        // Foreground Card — 7 derniers jours
        item {
            TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "7 derniers jours",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        val subtitleText = if (selectedDay == null) {
                            if (summary7d.sessionsCount == 0) {
                                "Aucune séance sur les 7 derniers jours"
                            } else {
                                "${summary7d.sessionsCount} séance${if (summary7d.sessionsCount > 1) "s" else ""} · " +
                                    "${summary7d.trainedDays.size} jour${if (summary7d.trainedDays.size > 1) "s" else ""} actif${if (summary7d.trainedDays.size > 1) "s" else ""}"
                            }
                        } else {
                            val day = selectedDay!!
                            val dayTotalSets = summary7d.muscleSetsByDay[day]?.values?.sum() ?: 0
                            "${FormatUtils.formatShortDate(day.toEpochDay())} · $dayTotalSets série${if (dayTotalSets > 1) "s" else ""}"
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }

                    if (selectedDay != null) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = 0.15f))
                                .clickable { selectedDay = null }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "7 jours",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 7-day strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    summary7d.days.forEach { day ->
                        val isTrained = day in summary7d.trainedDays
                        val isSelected = day == selectedDay
                        val isToday = day == today

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (colors.isDark) {
                                        colors.cardElevated.copy(alpha = 0.55f)
                                    } else {
                                        colors.background.copy(alpha = 0.7f)
                                    }
                                )
                                .clickable {
                                    selectedDay = if (isSelected) null else day
                                }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = frenchDayInitial(day.dayOfWeek),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isToday) colors.accent else colors.textSecondary,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isTrained -> colors.accent
                                            isSelected -> colors.cardElevated
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${day.dayOfMonth}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isTrained || isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isTrained) colors.onAccent else colors.textPrimary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                )
                            } else {
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }

        // Advanced statistics section
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                SectionLabel("Statistiques avancées")
                TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                    AdvancedStatRow(
                        icon = TrackSelfIcons.TrendingUp,
                        iconTint = colors.accent,
                        title = "Progrès par exercice",
                        subtitle = "Charge max, 1RM estimé et volume par séance.",
                        onClick = { onOpenSection(ProgresSection.EXERCICES) }
                    )
                    HorizontalDivider(color = colors.border)
                    AdvancedStatRow(
                        icon = TrackSelfIcons.LocalFireDepartment,
                        iconTint = colors.chartPalette.getOrElse(1) { colors.accent },
                        title = "Régularité",
                        subtitle = "Calendrier par mois, année et historique.",
                        onClick = { onOpenSection(ProgresSection.REGULARITE) }
                    )
                    HorizontalDivider(color = colors.border)
                    AdvancedStatRow(
                        icon = TrackSelfIcons.Layers,
                        iconTint = colors.chartPalette.getOrElse(2) { colors.accent },
                        title = "Séries par sous-muscle",
                        subtitle = "Répartition détaillée par faisceau et région.",
                        onClick = { onOpenSection(ProgresSection.SOUS_MUSCLES) }
                    )
                    HorizontalDivider(color = colors.border)
                    AdvancedStatRow(
                        icon = TrackSelfIcons.BarChart,
                        iconTint = colors.chartPalette.getOrElse(3) { colors.accent },
                        title = "Séries par groupe musculaire",
                        subtitle = "Volume hebdomadaire ou mensuel par région.",
                        onClick = { onOpenSection(ProgresSection.GROUPES_MUSCULAIRES) }
                    )
                    HorizontalDivider(color = colors.border)
                    AdvancedStatRow(
                        icon = TrackSelfIcons.Schedule,
                        iconTint = colors.chartPalette.getOrElse(4) { colors.accent },
                        title = "Heures d'entraînement",
                        subtitle = "Évolution de la durée d'entraînement.",
                        onClick = { onOpenSection(ProgresSection.HEURES_ENTRAINEMENT) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdvancedStatRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

// -----------------------------------------------------------------------------
// Section 1: Progrès par exercice (preserved existing progression view)
// -----------------------------------------------------------------------------
/** Metric of one session: 0 = max load, 1 = estimated 1RM, 2 = volume. Always minutes for cardio. */
internal fun exerciseMetricValue(
    sets: List<WorkoutSetLogEntity>,
    metricIndex: Int,
    isCardio: Boolean
): Double = when {
    isCardio -> sets.sumOf { it.reps }.toDouble()
    metricIndex == 0 -> sets.maxOf { it.weightKg }
    metricIndex == 1 -> sets.maxOf { FormatUtils.estimateOneRepMax(it.weightKg, it.reps) }
    else -> sets.sumOf { it.weightKg * it.reps }
}

@Composable
private fun ExerciseProgressSection(
    exercises: List<ExerciseEntity>,
    sessions: List<WorkoutSessionWithSets>,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors

    val loggedExerciseIds = remember(sessions) {
        sessions.flatMap { it.sets }.map { it.exerciseId }.toSet()
    }
    val trackedExercises = remember(exercises, loggedExerciseIds) {
        exercises.filter { it.id in loggedExerciseIds }
    }

    var selectedExerciseId by remember(trackedExercises) {
        mutableStateOf(trackedExercises.firstOrNull()?.id)
    }
    var metricIndex by remember { mutableIntStateOf(0) } // 0 = Charge max, 1 = 1RM estimé, 2 = Volume
    var showExercisePicker by remember { mutableStateOf(false) }

    val selectedExercise = trackedExercises.firstOrNull { it.id == selectedExerciseId }
        ?: trackedExercises.firstOrNull()
    val isCardio = selectedExercise?.isCardioExercise == true
    val metricUnit = if (isCardio) "min" else "kg"

    val sessionCountByExerciseId = remember(sessions) {
        buildMap<Long, Int> {
            sessions.forEach { sws ->
                sws.sets
                    .asSequence()
                    .filter { it.isCompleted }
                    .map { it.exerciseId }
                    .distinct()
                    .forEach { exId ->
                        put(exId, (get(exId) ?: 0) + 1)
                    }
            }
        }
    }

    val chartPoints = remember(selectedExercise, sessions, metricIndex) {
        if (selectedExercise == null) return@remember emptyList<ChartPoint>()
        val zone = ZoneId.systemDefault()
        sessions
            .sortedBy { it.session.finishedAt }
            .mapNotNull { sws ->
                val exSets = sws.sets.filter { it.exerciseId == selectedExercise.id && it.isCompleted }
                if (exSets.isEmpty()) return@mapNotNull null
                val metricVal = exerciseMetricValue(exSets, metricIndex, isCardio)
                val epochDay = Instant.ofEpochMilli(sws.session.finishedAt).atZone(zone).toLocalDate().toEpochDay()
                ChartPoint(label = FormatUtils.formatShortDate(epochDay), value = metricVal)
            }
    }

    // Only read for cardio, where each point is the duration of a session
    val maxMinutes = chartPoints.maxOfOrNull { it.value } ?: 0.0
    val totalMinutes = chartPoints.sumOf { it.value }
    val bestWeight = remember(selectedExercise, sessions) {
        if (selectedExercise == null) 0.0
        else sessions.flatMap { it.sets }
            .filter { it.exerciseId == selectedExercise.id }
            .maxOfOrNull { it.weightKg } ?: 0.0
    }
    val best1Rm = remember(selectedExercise, sessions) {
        if (selectedExercise == null) 0.0
        else sessions.flatMap { it.sets }
            .filter { it.exerciseId == selectedExercise.id }
            .maxOfOrNull { FormatUtils.estimateOneRepMax(it.weightKg, it.reps) } ?: 0.0
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "PROGRÈS PAR EXERCICE",
                subtitle = "${trackedExercises.size} exercice${if (trackedExercises.size > 1) "s" else ""} suivi${if (trackedExercises.size > 1) "s" else ""}",
                helpTitle = "Suivi de ta force",
                helpMessage = "Sélectionne un exercice pour visualiser l'évolution de ta charge max, de ton 1RM estimé (formule d'Epley) ou de ton volume total par séance. Pour le cardio, c'est la durée de chaque séance qui est suivie.",
                onBack = onBack
            )
        }

        if (trackedExercises.isEmpty()) {
            item {
                TrackSelfCard(contentPadding = PaddingValues(24.dp)) {
                    Text(
                        text = "Tes courbes de progression apparaîtront ici dès que tu auras validé ta première séance de musculation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            selectedExercise?.let { currentExercise ->
                val effectiveSubMuscle = currentExercise.effectiveSubMuscle()
                val groupLabel = if (effectiveSubMuscle.isNotBlank()) {
                    "${currentExercise.muscleGroup} · $effectiveSubMuscle"
                } else {
                    currentExercise.muscleGroup
                }
                item {
                    TrackSelfCard(
                        onClick = { showExercisePicker = true },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = TrackSelfIcons.FitnessCenter,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = groupLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = currentExercise.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.accentSoft)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Changer",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Changer d'exercice",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Cardio only has a duration
            if (!isCardio) {
                item {
                    SegmentedBar(
                        items = listOf("Charge max", "1RM estimé", "Volume"),
                        selectedIndex = metricIndex,
                        onSelect = { metricIndex = it }
                    )
                }
            }

            item {
                val latestValue = chartPoints.lastOrNull()?.value ?: 0.0
                TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedExercise?.name ?: "",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${chartPoints.size} séance${if (chartPoints.size > 1) "s" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (isCardio) "DERNIÈRE DURÉE" else "DERNIÈRE VALEUR",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "${FormatUtils.formatWeight(latestValue)} $metricUnit",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = colors.accent
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    SmoothLineChart(
                        points = chartPoints,
                        lineColor = colors.accent,
                        unitSuffix = metricUnit
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TrackSelfCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Text(if (isCardio) "DURÉE MAX" else "RECORD CHARGE", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${FormatUtils.formatWeight(if (isCardio) maxMinutes else bestWeight)} $metricUnit",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = colors.emerald
                        )
                    }

                    TrackSelfCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Text(if (isCardio) "DURÉE TOTALE" else "1RM ESTIMÉ MAX", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${FormatUtils.formatWeight(if (isCardio) totalMinutes else best1Rm)} $metricUnit",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = colors.accent
                        )
                    }
                }
            }
        }
    }

    if (showExercisePicker && trackedExercises.isNotEmpty()) {
        ExercisePickerBottomSheet(
            trackedExercises = trackedExercises,
            selectedExerciseId = selectedExercise?.id,
            sessionCountByExerciseId = sessionCountByExerciseId,
            onSelectExercise = { ex ->
                selectedExerciseId = ex.id
                showExercisePicker = false
            },
            onDismiss = { showExercisePicker = false }
        )
    }
}

private fun ExerciseEntity.effectiveSubMuscle(): String =
    subMuscle.ifBlank { ExerciseSeedData.defaultSubMuscleFor(name, muscleGroup) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePickerBottomSheet(
    trackedExercises: List<ExerciseEntity>,
    selectedExerciseId: Long?,
    sessionCountByExerciseId: Map<Long, Int>,
    onSelectExercise: (ExerciseEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val filtered = remember(trackedExercises, search) {
        val query = search.trim()
        if (query.isEmpty()) {
            trackedExercises
        } else {
            trackedExercises.filter { ex ->
                ex.name.contains(query, ignoreCase = true) ||
                    ex.muscleGroup.contains(query, ignoreCase = true) ||
                    ex.effectiveSubMuscle().contains(query, ignoreCase = true)
            }
        }
    }

    val grouped = remember(filtered) {
        val order = ExerciseSeedData.muscleGroups
        filtered
            .groupBy { it.muscleGroup }
            .entries
            .sortedBy { (group, _) ->
                val idx = order.indexOf(group)
                if (idx >= 0) idx else Int.MAX_VALUE
            }
            .map { it.key to it.value }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = "CHOISIR UN EXERCICE",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${trackedExercises.size} exercice${if (trackedExercises.size > 1) "s" else ""} suivi${if (trackedExercises.size > 1) "s" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Rechercher un exercice...", color = colors.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Effacer",
                                tint = colors.textMuted
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border,
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )

            Spacer(Modifier.height(14.dp))

            if (grouped.isEmpty()) {
                TrackSelfCard(contentPadding = PaddingValues(20.dp)) {
                    Text(
                        text = "Aucun exercice suivi ne correspond à « $search ».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(24.dp))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(grouped, key = { it.first }) { (muscle, groupExercises) ->
                        val isExpanded = expandedGroups[muscle] ?: true

                        TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedGroups[muscle] = !isExpanded }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (isExpanded) colors.accentSoft else colors.cardElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = TrackSelfIcons.FitnessCenter,
                                        contentDescription = null,
                                        tint = if (isExpanded) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = muscle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${groupExercises.size}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textSecondary
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (isExpanded) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                    tint = colors.textSecondary
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column {
                                    groupExercises.forEach { ex ->
                                        HorizontalDivider(color = colors.border)
                                        val isSelected = ex.id == selectedExerciseId
                                        val subMuscle = ex.effectiveSubMuscle()
                                        val sessionCount = sessionCountByExerciseId[ex.id] ?: 0
                                        val countLabel = "$sessionCount séance${if (sessionCount > 1) "s" else ""}"
                                        val detailText = if (subMuscle.isNotBlank()) {
                                            "$subMuscle · $countLabel"
                                        } else {
                                            countLabel
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (isSelected) colors.accentSoft else Color.Transparent)
                                                .clickable { onSelectExercise(ex) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ex.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = detailText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isSelected) {
                                                Spacer(Modifier.width(10.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Sélectionné",
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(20.dp)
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
    }
}

// -----------------------------------------------------------------------------
// Section 2: Régularité (Mois / Année / Plusieurs années)
// -----------------------------------------------------------------------------
@Composable
private fun ConsistencySection(
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate,
    onBack: () -> Unit
) {
    val consistency = remember(sessions, today) {
        computeConsistencySummary(sessions, today)
    }
    ConsistencyCalendarScreen(
        consistency = consistency,
        today = today,
        onBack = onBack
    )
}

// -----------------------------------------------------------------------------
// Section 3: Séries par sous-muscle
// -----------------------------------------------------------------------------
@Composable
private fun SubMuscleSetsSection(
    exercises: List<ExerciseEntity>,
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    var filterState by remember {
        mutableStateOf(
            AnalyticsFilterState(
                timeRange = AnalyticsTimeRange.THREE_MONTHS,
                granularity = AnalyticsGranularity.WEEK
            )
        )
    }
    var regionFilter by remember { mutableStateOf<String?>(null) }

    val result = remember(exercises, sessions, filterState, regionFilter, today, colors.chartPalette) {
        computeSubMuscleLineSeries(
            sessions = sessions,
            range = filterState.timeRange,
            granularity = filterState.granularity,
            regionFilter = regionFilter,
            today = today,
            palette = colors.chartPalette,
            exercises = exercises
        )
    }

    var expandedKey by remember(regionFilter, filterState) { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "PAR SOUS-MUSCLE",
                subtitle = "Séries effectives par faisceau musculaire",
                onBack = onBack
            )
        }

        item {
            TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                AnalyticsCardHeader(
                    icon = TrackSelfIcons.Layers,
                    iconTint = colors.accent,
                    title = "Séries par sous-muscle",
                    subtitle = "${result.totalSets} série${if (result.totalSets > 1) "s" else ""} effective${if (result.totalSets > 1) "s" else ""}"
                )

                Spacer(Modifier.height(14.dp))

                AnalyticsTimeRangeBar(
                    selected = filterState.timeRange,
                    onSelect = { filterState = filterState.selectTimeRange(it) }
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    AnalyticsGranularityBar(
                        selected = filterState.granularity,
                        monthEnabled = filterState.isMonthEnabled,
                        onSelect = { filterState = filterState.selectGranularity(it) }
                    )
                }

                Spacer(Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        AccentFilterChip(
                            label = "Tout",
                            selected = regionFilter == null,
                            onClick = { regionFilter = null }
                        )
                    }
                    items(muscleRegions) { region ->
                        AccentFilterChip(
                            label = region,
                            selected = regionFilter == region,
                            onClick = {
                                regionFilter = if (regionFilter == region) null else region
                            }
                        )
                    }
                }

                if (result.series.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "${result.series.size} faisceau${if (result.series.size > 1) "x" else ""} · Appuie sur un sous-muscle pour voir l'évolution",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        item {
            TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cardElevated)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SOUS-MUSCLE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                    Text(
                        text = result.periodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                if (result.series.isEmpty()) {
                    Text(
                        text = "Aucune série enregistrée sur cette période.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    val maxSets = result.series.maxOf { it.totalSets }.coerceAtLeast(1)
                    val bucketCount = result.bucketLabels.size.coerceAtLeast(1)
                    val avgUnit = if (filterState.granularity == AnalyticsGranularity.MONTH) "/mois" else "/sem"

                    result.series.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            HorizontalDivider(color = colors.border)
                        }
                        val isExpanded = expandedKey == item.key
                        val fraction = (item.totalSets.toFloat() / maxSets.toFloat()).coerceIn(0.04f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = fraction,
                            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                            label = "subMuscleBar_${item.key}"
                        )
                        val avgPerBucket = item.totalSets.toDouble() / bucketCount
                        val avgText = String.format(Locale.FRANCE, "%.1f", avgPerBucket)
                        val sharePct = if (result.totalSets > 0) {
                            (item.totalSets * 100.0 / result.totalSets).roundToInt()
                        } else {
                            0
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedKey = if (isExpanded) null else item.key }
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(item.color)
                                )
                                Spacer(Modifier.width(10.dp))
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.subMuscle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (regionFilter == null && item.muscleGroup.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "· ${item.muscleGroup}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${item.totalSets}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = colors.textPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Replier" else "Déplier",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.cardElevated)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(item.color)
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$avgText sér.$avgUnit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "$sharePct %",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = item.color
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                SubMuscleMiniBarChart(
                                    values = item.values,
                                    bucketLabels = result.bucketLabels,
                                    tooltipTitles = result.bucketTooltipTitles,
                                    avgPerBucket = avgPerBucket,
                                    avgUnit = avgUnit,
                                    barColor = item.color,
                                    modifier = Modifier.padding(top = 12.dp)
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
private fun SubMuscleMiniBarChart(
    values: List<Double>,
    bucketLabels: List<String>,
    tooltipTitles: List<String>,
    avgPerBucket: Double,
    avgUnit: String,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    var selectedIndex by remember(values) { mutableStateOf<Int?>(null) }
    var revealed by remember(values) { mutableStateOf(false) }
    LaunchedEffect(values) {
        revealed = true
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "miniBarReveal"
    )
    val maxVal = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val maxInt = values.maxOfOrNull { it.roundToInt() } ?: 0
    val avgFraction = (avgPerBucket / maxVal).toFloat().coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val activeIdx = selectedIndex
            if (activeIdx != null && activeIdx in values.indices) {
                val activeCount = values[activeIdx].roundToInt()
                Text(
                    text = tooltipTitles.getOrElse(activeIdx) { bucketLabels.getOrElse(activeIdx) { "" } },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$activeCount série${if (activeCount > 1) "s" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = barColor
                )
            } else {
                Text(
                    text = "Moy. ${String.format(Locale.FRANCE, "%.1f", avgPerBucket)} sér.$avgUnit",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Pic : $maxInt sér.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
        ) {
            val avgDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = size.height * (1f - avgFraction)
                drawLine(
                    color = barColor.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = avgDashEffect
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                values.forEachIndexed { idx, value ->
                    val isSelected = selectedIndex == idx
                    val barAlpha = if (selectedIndex == null || isSelected) 1f else 0.35f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                selectedIndex = if (isSelected) null else idx
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (value <= 0.0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(colors.border)
                            )
                        } else {
                            val heightFraction = (value / maxVal).toFloat().coerceIn(0.08f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight((heightFraction * revealProgress).coerceIn(0.02f, 1f))
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(barColor.copy(alpha = barAlpha))
                            )
                        }
                    }
                }
            }
        }

        if (bucketLabels.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = bucketLabels.first(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                if (bucketLabels.size >= 5) {
                    Text(
                        text = bucketLabels[bucketLabels.size / 2],
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
                if (bucketLabels.size > 1) {
                    Text(
                        text = bucketLabels.last(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Section 4: Séries par groupe musculaire
// -----------------------------------------------------------------------------
@Composable
private fun MuscleGroupSetsSection(
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    var filterState by remember {
        mutableStateOf(
            AnalyticsFilterState(
                timeRange = AnalyticsTimeRange.THREE_MONTHS,
                granularity = AnalyticsGranularity.WEEK
            )
        )
    }

    val result = remember(sessions, filterState, today, colors.chartPalette) {
        computeSetsByMuscleGroup(
            sessions = sessions,
            range = filterState.timeRange,
            granularity = filterState.granularity,
            today = today,
            palette = colors.chartPalette
        )
    }

    val radarResult = remember(sessions, filterState.timeRange, today) {
        computeMuscleDistributionRadar(
            sessions = sessions,
            range = filterState.timeRange,
            today = today
        )
    }

    val bucketLabels = remember(result.buckets) { result.buckets.map { it.label } }
    val tooltipTitles = remember(result.buckets) { result.buckets.map { it.tooltipTitle } }
    val groupSeries = remember(result) {
        result.legend.mapNotNull { (groupName, groupColor) ->
            val values = result.buckets.map { bucket ->
                bucket.segments.filter { it.label == groupName }.sumOf { it.value }
            }
            val totalSets = values.sum().roundToInt()
            if (totalSets > 0) {
                Triple(groupName, groupColor, values to totalSets)
            } else {
                null
            }
        }.sortedByDescending { it.third.second }
    }
    var expandedGroup by remember(filterState) { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "GROUPE MUSCULAIRE",
                subtitle = "Séries effectives par région",
                onBack = onBack
            )
        }

        item {
            TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                AnalyticsCardHeader(
                    icon = TrackSelfIcons.Layers,
                    iconTint = colors.accent,
                    title = "Répartition musculaire",
                    subtitle = "${radarResult.totalCurrentSets} série${if (radarResult.totalCurrentSets > 1) "s" else ""} · ${filterState.timeRange.label}"
                )

                Spacer(Modifier.height(14.dp))

                AnalyticsTimeRangeBar(
                    selected = filterState.timeRange,
                    onSelect = { filterState = filterState.selectTimeRange(it) }
                )

                Spacer(Modifier.height(14.dp))

                HexagonRadarChart(
                    axes = radarResult.axes.map {
                        RadarChartAxis(
                            label = it.region,
                            currentValue = it.currentSets,
                            previousValue = it.previousSets
                        )
                    },
                    showPrevious = radarResult.hasPreviousPeriod,
                    currentColor = colors.accent,
                    previousColor = colors.textMuted
                )
            }
        }

        item {
            TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                AnalyticsCardHeader(
                    icon = TrackSelfIcons.BarChart,
                    iconTint = colors.accent,
                    title = "Séries par groupe musculaire",
                    subtitle = "${result.totalSets} série${if (result.totalSets > 1) "s" else ""} effective${if (result.totalSets > 1) "s" else ""}"
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    AnalyticsGranularityBar(
                        selected = filterState.granularity,
                        monthEnabled = filterState.isMonthEnabled,
                        onSelect = { filterState = filterState.selectGranularity(it) }
                    )
                }

                if (groupSeries.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "${groupSeries.size} groupe${if (groupSeries.size > 1) "s" else ""} · Appuie sur un groupe pour voir l'évolution",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        item {
            TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cardElevated)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GROUPE MUSCULAIRE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                    Text(
                        text = filterState.timeRange.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                if (groupSeries.isEmpty()) {
                    Text(
                        text = "Aucune série enregistrée sur cette période.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    val maxSets = groupSeries.maxOf { it.third.second }.coerceAtLeast(1)
                    val bucketCount = bucketLabels.size.coerceAtLeast(1)
                    val avgUnit = if (filterState.granularity == AnalyticsGranularity.MONTH) "/mois" else "/sem"

                    groupSeries.forEachIndexed { idx, (groupName, groupColor, data) ->
                        val (values, totalSets) = data
                        if (idx > 0) {
                            HorizontalDivider(color = colors.border)
                        }
                        val isExpanded = expandedGroup == groupName
                        val fraction = (totalSets.toFloat() / maxSets.toFloat()).coerceIn(0.04f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = fraction,
                            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                            label = "muscleGroupBar_$groupName"
                        )
                        val avgPerBucket = totalSets.toDouble() / bucketCount
                        val avgText = String.format(Locale.FRANCE, "%.1f", avgPerBucket)
                        val sharePct = if (result.totalSets > 0) {
                            (totalSets * 100.0 / result.totalSets).roundToInt()
                        } else {
                            0
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedGroup = if (isExpanded) null else groupName }
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(groupColor)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = groupName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "$totalSets",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = colors.textPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Replier" else "Déplier",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.cardElevated)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(groupColor)
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$avgText sér.$avgUnit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "$sharePct %",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = groupColor
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                SubMuscleMiniBarChart(
                                    values = values,
                                    bucketLabels = bucketLabels,
                                    tooltipTitles = tooltipTitles,
                                    avgPerBucket = avgPerBucket,
                                    avgUnit = avgUnit,
                                    barColor = groupColor,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Section 5: Heures d'entraînement
// -----------------------------------------------------------------------------
@Composable
private fun HoursTrainedSection(
    sessions: List<WorkoutSessionWithSets>,
    today: LocalDate,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    var filterState by remember {
        mutableStateOf(
            AnalyticsFilterState(
                timeRange = AnalyticsTimeRange.SIX_MONTHS,
                granularity = AnalyticsGranularity.MONTH
            )
        )
    }

    val result = remember(sessions, filterState, today) {
        computeHoursTrained(sessions, filterState.timeRange, filterState.granularity, today)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "HEURES D'ENTRAÎNEMENT",
                subtitle = "Durée d'entraînement dans le temps",
                onBack = onBack
            )
        }

        // 3 KPI cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnalyticsKpiCard(
                    label = "TOTAL",
                    value = "${FormatUtils.formatWeight(result.totalHours)} h",
                    valueColor = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsKpiCard(
                    label = "MOY. / ${filterState.granularity.label}",
                    value = "${FormatUtils.formatWeight(result.avgHoursPerBucket)} h",
                    valueColor = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsKpiCard(
                    label = "MOY. / SÉANCE",
                    value = "${result.avgSessionMinutes} min",
                    valueColor = colors.sky,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            TrackSelfCard(contentPadding = PaddingValues(18.dp)) {
                AnalyticsCardHeader(
                    icon = TrackSelfIcons.Schedule,
                    iconTint = colors.accent,
                    title = "Heures d'entraînement",
                    subtitle = "Durée cumulée sur la période"
                )

                Spacer(Modifier.height(14.dp))

                AnalyticsTimeRangeBar(
                    selected = filterState.timeRange,
                    onSelect = { filterState = filterState.selectTimeRange(it) }
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    AnalyticsGranularityBar(
                        selected = filterState.granularity,
                        monthEnabled = filterState.isMonthEnabled,
                        onSelect = { filterState = filterState.selectGranularity(it) }
                    )
                }

                Spacer(Modifier.height(16.dp))

                SmoothLineChart(
                    points = result.points,
                    lineColor = colors.accent,
                    unitSuffix = "h",
                    showPoints = false,
                    enableTouchTooltip = true
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Shared Analytics UI Helpers (French, Theme accent active styling)
// -----------------------------------------------------------------------------
@Composable
private fun AnalyticsCardHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    TrackSelfCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            letterSpacing = 0.2.sp,
            color = colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailStatBadge(
    label: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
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
private fun AnalyticsTimeRangeBar(
    selected: AnalyticsTimeRange,
    onSelect: (AnalyticsTimeRange) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.cardElevated)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AnalyticsTimeRange.entries.forEach { range ->
            val isSelected = range == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) colors.accent else Color.Transparent)
                    .clickable { onSelect(range) }
                    .padding(vertical = 7.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = range.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) colors.onAccent else colors.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun AnalyticsGranularityBar(
    selected: AnalyticsGranularity,
    onSelect: (AnalyticsGranularity) -> Unit,
    monthEnabled: Boolean = true
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.cardElevated)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AnalyticsGranularity.entries.forEach { gran ->
            val isEnabled = gran != AnalyticsGranularity.MONTH || monthEnabled
            val isSelected = gran == selected && isEnabled
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) colors.accent else Color.Transparent)
                    .clickable(enabled = isEnabled) { onSelect(gran) }
                    .padding(vertical = 6.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = gran.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        !isEnabled -> colors.textMuted.copy(alpha = 0.45f)
                        isSelected -> colors.onAccent
                        else -> colors.textSecondary
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun AccentFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accent else colors.cardElevated)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.onAccent else colors.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}
