package com.trackself.app.ui.suivi

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.db.DailyHealthLogEntity
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.WorkoutSessionWithSets
import com.trackself.app.data.db.WorkoutTemplateWithExercises
import com.trackself.app.data.prefs.UserPrefsState
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.ChartSelectionState
import com.trackself.app.ui.components.SegmentedBar
import com.trackself.app.ui.components.dismissChartSelectionOnOutsidePress
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.ui.theme.ambientAccentGlow

@Composable
fun SuiviScreen(
    prefs: UserPrefsState,
    exercises: List<ExerciseEntity>,
    templates: List<WorkoutTemplateWithExercises>,
    sessions: List<WorkoutSessionWithSets>,
    checkIns: List<BodyCheckInEntity>,
    dailyHealthLogs: List<DailyHealthLogEntity>,
    healthConnectConnected: Boolean,
    repository: TrackSelfRepository,
    onRequestHealthPermissions: () -> Unit,
    onSyncHealthNow: () -> Unit,
    onOpenNewBilan: () -> Unit,
    onEditBilan: (Long) -> Unit,
    onCompareBilans: () -> Unit,
    onOpenWorkoutSummary: (Long) -> Unit,
    onOpenStepsAnalytics: (Long) -> Unit,
    isActivePage: Boolean = true
) {
    val colors = TrackSelfThemeTokens.colors
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
    val evolutionChartSelection = remember { ChartSelectionState() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .ambientAccentGlow()
            .dismissChartSelectionOnOutsidePress(evolutionChartSelection)
    ) {
        SegmentedBar(
            items = listOf("Santé", "Bilan", "Progrès", "Historique"),
            selectedIndex = selectedSubTab,
            onSelect = { selectedSubTab = it },
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
        )

        AnimatedContent(
            targetState = selectedSubTab,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { width ->
                        direction * (width / 10)
                    }) togetherWith (
                    fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(durationMillis = 180, easing = FastOutSlowInEasing)) { width ->
                            -direction * (width / 14)
                        }
                    )
            },
            label = "suiviSubTabTransition"
        ) { tabIndex ->
            when (tabIndex) {
                0 -> SanteTab(
                    prefs = prefs,
                    dailyHealthLogs = dailyHealthLogs,
                    checkIns = checkIns,
                    healthConnectConnected = healthConnectConnected,
                    onRequestHealthPermissions = onRequestHealthPermissions,
                    onSyncHealthNow = onSyncHealthNow,
                    onOpenStepsAnalytics = onOpenStepsAnalytics,
                    isActivePage = isActivePage
                )
                1 -> BilanTab(
                    checkIns = checkIns,
                    repository = repository,
                    onOpenNewBilan = onOpenNewBilan,
                    onEditBilan = onEditBilan,
                    onCompareBilans = onCompareBilans,
                    evolutionChartSelection = evolutionChartSelection,
                    isActivePage = isActivePage
                )
                2 -> ProgresTab(
                    exercises = exercises,
                    sessions = sessions,
                    isActivePage = isActivePage
                )
                3 -> HistoriqueTab(
                    templates = templates,
                    sessions = sessions,
                    repository = repository,
                    onOpenSummary = onOpenWorkoutSummary
                )
            }
        }
    }
}
