package com.trackself.app.ui.navigation

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.trackself.app.AppContainer
import com.trackself.app.R
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.prefs.UserPrefsState
import com.trackself.app.data.repository.EPHEMERAL_TEMPLATE_ID
import com.trackself.app.ui.components.UpdateAvailableDialog
import com.trackself.app.ui.profil.ExerciseLibraryScreen
import com.trackself.app.ui.profil.ProfilScreen
import com.trackself.app.ui.seance.ActiveWorkoutScreen
import com.trackself.app.ui.seance.SeanceScreen
import com.trackself.app.ui.seance.TemplateEditorScreen
import com.trackself.app.ui.seance.WorkoutSummaryScreen
import com.trackself.app.ui.suivi.CheckInEditorScreen
import com.trackself.app.ui.suivi.CompareCheckInsScreen
import com.trackself.app.ui.suivi.StepsAnalyticsScreen
import com.trackself.app.ui.suivi.SuiviScreen
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.workout.WorkoutDraftState
import com.trackself.app.workout.WorkoutInactivityController
import com.trackself.app.workout.WorkoutInactivityNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

object Routes {
    const val MAIN = "main"
    const val SEANCE = "seance"
    const val SUIVI = "suivi"
    const val PROFIL = "profil"
    const val TEMPLATE_EDITOR = "template_editor/{templateId}"
    const val ACTIVE_WORKOUT = "active_workout/{templateId}"
    const val WORKOUT_SUMMARY = "workout_summary/{sessionId}"
    const val CHECKIN_EDITOR = "checkin_editor/{checkInId}"
    const val COMPARE_CHECKINS = "compare_checkins"
    const val EXERCISE_LIBRARY = "exercise_library"
    const val STEPS_ANALYTICS = "steps_analytics/{epochDay}"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.SEANCE, "Séance", TrackSelfIcons.FitnessCenter),
    BottomTab(Routes.SUIVI, "Suivi", TrackSelfIcons.TrendingUp),
    BottomTab(Routes.PROFIL, "Profil", TrackSelfIcons.PersonOutline)
)

private class BoundsHolder(var value: Rect = Rect.Zero)

private data class WorkoutLaunchBurst(
    val id: Long,
    val centerLocal: Offset
)

@Composable
fun TrackSelfRoot(
    container: AppContainer,
    prefs: UserPrefsState,
    prefsReady: Boolean = true,
    healthConnectConnected: Boolean,
    healthHistoryGranted: Boolean,
    supportsHealthHistory: Boolean,
    onRequestHealthPermissions: () -> Unit,
    onSyncHealthNow: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val navController = rememberNavController()
    val updateState by container.updateManager.state.collectAsState()
    val popupRelease by container.updateManager.popupRelease.collectAsState()

    // One Flow instance per query: a root recomposition must not restart the Room reads
    val repository = container.repository
    val templatesState by remember(repository) { repository.observeTemplates() }.collectAsState(initial = null)
    val templatesReady = templatesState != null
    val initialDataReady by container.isInitialDataReady.collectAsState()
    val templates = templatesState ?: emptyList()
    val exercises by remember(repository) { repository.observeExercises() }.collectAsState(initial = emptyList())
    val sessions by remember(repository) { repository.observeSessions() }.collectAsState(initial = emptyList())
    val checkIns by remember(repository) { repository.observeCheckIns() }.collectAsState(initial = emptyList())
    val dailyHealthLogs by remember(repository) { repository.observeDailyHealth() }.collectAsState(initial = emptyList())

    val isAppReady = prefsReady && templatesReady && initialDataReady
    fun navigateSingleTop(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }
    val contentScale by animateFloatAsState(
        targetValue = if (isAppReady) 1f else 0.985f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "appRevealScale"
    )

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { bottomTabs.size })
    val coroutineScope = rememberCoroutineScope()

    val rootBoundsHolder = remember { BoundsHolder() }
    val navHostBoundsHolder = remember { BoundsHolder() }
    var workoutLaunchOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    var launchBurst by remember { mutableStateOf<WorkoutLaunchBurst?>(null) }
    var preloadedWorkoutTemplateId by remember { mutableStateOf<Long?>(null) }
    var preloadedWorkoutPrevLogs by remember { mutableStateOf<Map<Long, List<WorkoutSetLogEntity>>?>(null) }
    var isLaunchingWorkout by remember { mutableStateOf(false) }

    fun prepareWorkoutLaunch(originInRoot: Offset) {
        val rootBounds = rootBoundsHolder.value
        if (originInRoot != Offset.Unspecified && rootBounds.width > 0f && rootBounds.height > 0f) {
            val navBounds = navHostBoundsHolder.value
            val navWidth = navBounds.width.takeIf { it > 0f } ?: rootBounds.width
            val navTop = if (navBounds.width > 0f) navBounds.top else rootBounds.top
            val navHeight = navBounds.height.takeIf { it > 0f } ?: rootBounds.height
            val pivotX = ((originInRoot.x - navBounds.left) / navWidth).coerceIn(0.05f, 0.95f)
            val pivotY = ((originInRoot.y - navTop) / navHeight).coerceIn(0.05f, 0.95f)
            workoutLaunchOrigin = TransformOrigin(pivotX, pivotY)
            launchBurst = WorkoutLaunchBurst(
                id = System.nanoTime(),
                centerLocal = originInRoot - rootBounds.topLeft
            )
        } else {
            workoutLaunchOrigin = TransformOrigin.Center
        }
    }

    LaunchedEffect(isAppReady) {
        if (isAppReady) {
            container.updateManager.checkForUpdates(manual = false)
        }
    }

    val openBrowser: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "Impossible d'ouvrir le lien.", Toast.LENGTH_SHORT).show()
        }
    }

    val requestInstallPermission: () -> Unit = {
        Toast.makeText(
            context,
            "Autorise l'installation d'applications inconnues pour TrackSelf, puis appuie sur « Installer ».",
            Toast.LENGTH_LONG
        ).show()
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    if (popupRelease != null) {
        UpdateAvailableDialog(
            release = popupRelease!!,
            updateState = updateState,
            currentVersion = container.updateManager.currentVersion,
            onDownloadAndInstall = { release ->
                container.updateManager.downloadAndInstall(
                    release = release,
                    onRequestInstallPermission = requestInstallPermission,
                    onOpenBrowserFallback = openBrowser
                )
            },
            onInstallReadyApk = { apkFile ->
                container.updateManager.installDownloadedApk(
                    apkFile = apkFile,
                    onRequestInstallPermission = requestInstallPermission
                )
            },
            onOpenReleasePage = openBrowser,
            onDismiss = { container.updateManager.dismissPopup() },
            onIgnoreVersion = { tag -> container.updateManager.ignoreRelease(tag) }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .onGloballyPositioned { rootBoundsHolder.value = it.boundsInRoot() }
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.MAIN,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                }
                .background(colors.background)
                .statusBarsPadding()
                .onGloballyPositioned { navHostBoundsHolder.value = it.boundsInRoot() },
            enterTransition = {
                fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(durationMillis = 240, easing = FastOutSlowInEasing)) { it / 8 }
            },
            exitTransition = {
                fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { -it / 12 }
            },
            popEnterTransition = {
                fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(durationMillis = 240, easing = FastOutSlowInEasing)) { -it / 10 }
            },
            popExitTransition = {
                fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { it / 8 }
            }
        ) {
            composable(
                route = Routes.MAIN,
                exitTransition = {
                    if (targetState.destination.route == Routes.ACTIVE_WORKOUT) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { -it / 12 }
                    }
                },
                popEnterTransition = {
                    if (initialState.destination.route == Routes.ACTIVE_WORKOUT) {
                        fadeIn(
                            animationSpec = tween(
                                durationMillis = 320,
                                delayMillis = 100,
                                easing = FastOutSlowInEasing
                            )
                        )
                    } else {
                        fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(durationMillis = 240, easing = FastOutSlowInEasing)) { -it / 10 }
                    }
                }
            ) {
                // Collected here, so saving the draft during a workout does not recompose anything
                val workoutDraftState by container.workoutDraftStore.state.collectAsState()
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = colors.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        TrackSelfBottomBar(
                            selectedIndex = pagerState.targetPage,
                            pagePositionProvider = {
                                (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                    .coerceIn(0f, (bottomTabs.size - 1).toFloat())
                            },
                            onSelectTab = { index ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        page = index,
                                        animationSpec = spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioNoBouncy
                                        )
                                    )
                                }
                            }
                        )
                    }
                ) { mainPadding ->
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = if (isAppReady) 1 else 0,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(mainPadding)
                    ) { page ->
                        when (page) {
                            0 -> SeanceScreen(
                                templates = templates,
                                interruptedWorkout = (workoutDraftState as? WorkoutDraftState.Ready)?.draft,
                                onResumeWorkout = { originInRoot ->
                                    val draft = container.workoutDraftStore.currentDraft
                                    if (draft != null && !isLaunchingWorkout) {
                                        prepareWorkoutLaunch(originInRoot)
                                        // The screen finds the draft by itself, whatever the id
                                        navigateSingleTop("active_workout/${draft.templateId ?: EPHEMERAL_TEMPLATE_ID}")
                                    }
                                },
                                onDiscardWorkout = {
                                    container.workoutDraftStore.clear()
                                    // Its countdown may still be running if the app was killed
                                    WorkoutInactivityController.stopSession(context)
                                    WorkoutInactivityNotificationHelper.cancelAutoStopped(context)
                                },
                                onStartTemplate = { id, originInRoot ->
                                    if (isLaunchingWorkout) return@SeanceScreen
                                    isLaunchingWorkout = true
                                    prepareWorkoutLaunch(originInRoot)
                                    coroutineScope.launch {
                                        try {
                                            val template = templates.firstOrNull { it.template.id == id }
                                            val prevLogs = withContext(Dispatchers.IO) {
                                                val ids = template?.items?.map { it.exercise.id }.orEmpty()
                                                container.repository.getReferenceSetsForExercises(
                                                    exerciseIds = ids,
                                                    templateId = id,
                                                    templateName = template?.template?.name.orEmpty()
                                                )
                                            }
                                            preloadedWorkoutTemplateId = id
                                            preloadedWorkoutPrevLogs = prevLogs
                                            container.workoutDraftStore.clear()
                                            navigateSingleTop("active_workout/$id")
                                        } finally {
                                            isLaunchingWorkout = false
                                        }
                                    }
                                },
                                onEditTemplate = { id -> navigateSingleTop("template_editor/$id") },
                                onCreateTemplate = { navigateSingleTop("template_editor/0") },
                                onRestoreTemplate = { id ->
                                    coroutineScope.launch {
                                        container.repository.setTemplateArchived(id, false)
                                    }
                                }
                            )
                            1 -> SuiviScreen(
                                prefs = prefs,
                                exercises = exercises,
                                templates = templates,
                                sessions = sessions,
                                checkIns = checkIns,
                                dailyHealthLogs = dailyHealthLogs,
                                healthConnectConnected = healthConnectConnected,
                                repository = container.repository,
                                onRequestHealthPermissions = onRequestHealthPermissions,
                                onSyncHealthNow = onSyncHealthNow,
                                onOpenNewBilan = { navigateSingleTop("checkin_editor/0") },
                                onEditBilan = { id -> navigateSingleTop("checkin_editor/$id") },
                                onCompareBilans = { navigateSingleTop(Routes.COMPARE_CHECKINS) },
                                onOpenWorkoutSummary = { sessionId -> navigateSingleTop("workout_summary/$sessionId") },
                                onOpenStepsAnalytics = { epochDay -> navigateSingleTop("steps_analytics/$epochDay") },
                                isActivePage = pagerState.currentPage == 1
                            )
                            2 -> ProfilScreen(
                                prefs = prefs,
                                preferences = container.preferences,
                                repository = container.repository,
                                database = container.database,
                                sessions = sessions,
                                exerciseCount = exercises.size,
                                healthConnectConnected = healthConnectConnected,
                                backupManager = container.backupManager,
                                updateManager = container.updateManager,
                                onOpenExerciseLibrary = { navigateSingleTop(Routes.EXERCISE_LIBRARY) },
                                onRequestHealthPermissions = onRequestHealthPermissions,
                                onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                                isActivePage = pagerState.currentPage == 2
                            )
                        }
                    }
                }
            }

            composable(
                route = Routes.TEMPLATE_EDITOR,
                arguments = listOf(navArgument("templateId") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("templateId")?.takeIf { it > 0L }
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    TemplateEditorScreen(
                        templateId = id,
                        allExercises = exercises,
                        repository = container.repository,
                        onBack = { navController.safePopBackStack() },
                        onDone = { navController.safePopWhenResumed(entry) }
                    )
                }
            }

            composable(
                route = Routes.ACTIVE_WORKOUT,
                arguments = listOf(navArgument("templateId") { type = NavType.LongType }),
                enterTransition = {
                    scaleIn(
                        initialScale = 0.08f,
                        transformOrigin = workoutLaunchOrigin,
                        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing))
                },
                popExitTransition = {
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 420, easing = FastOutLinearInEasing),
                        targetOffsetY = { it / 2 }
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 380, easing = FastOutLinearInEasing)
                    )
                }
            ) { entry ->
                val templateId = entry.arguments?.getLong("templateId") ?: 0L
                val initialTemplate = remember(templateId) {
                    templates.firstOrNull { it.template.id == templateId }
                }
                val initialPrevLogs = remember(templateId) {
                    if (preloadedWorkoutTemplateId == templateId) preloadedWorkoutPrevLogs else null
                }
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    ActiveWorkoutScreen(
                        templateId = templateId,
                        repository = container.repository,
                        draftStore = container.workoutDraftStore,
                        onCancel = { navController.safePopWhenResumed(entry) },
                        onFinished = { sessionId ->
                            navController.navigate("workout_summary/$sessionId") {
                                popUpTo(Routes.MAIN) { inclusive = false }
                            }
                        },
                        initialTemplate = initialTemplate,
                        initialPrevLogs = initialPrevLogs,
                        allExercises = exercises
                    )
                }
            }

            composable(
                route = Routes.WORKOUT_SUMMARY,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                enterTransition = {
                    fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(durationMillis = 260, easing = FastOutSlowInEasing)) { it / 10 }
                },
                popExitTransition = {
                    fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                        slideOutVertically(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { it / 10 }
                }
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: 0L
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    WorkoutSummaryScreen(
                        sessionId = sessionId,
                        repository = container.repository,
                        onClose = { navController.safePopWhenResumed(entry) }
                    )
                }
            }

            composable(
                route = Routes.CHECKIN_EDITOR,
                arguments = listOf(navArgument("checkInId") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("checkInId")?.takeIf { it > 0L }
                val latestWeight = remember(checkIns) {
                    checkIns.firstOrNull { it.weightKg != null }?.weightKg
                }
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    CheckInEditorScreen(
                        checkInId = id,
                        latestWeight = latestWeight,
                        repository = container.repository,
                        onDone = { navController.safePopWhenResumed(entry) }
                    )
                }
            }

            composable(Routes.COMPARE_CHECKINS) {
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    CompareCheckInsScreen(
                        checkIns = checkIns,
                        onBack = { navController.safePopBackStack() }
                    )
                }
            }

            composable(Routes.EXERCISE_LIBRARY) {
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    ExerciseLibraryScreen(
                        exercises = exercises,
                        repository = container.repository,
                        onBack = { navController.safePopBackStack() }
                    )
                }
            }

            composable(
                route = Routes.STEPS_ANALYTICS,
                arguments = listOf(navArgument("epochDay") { type = NavType.LongType })
            ) { entry ->
                val epochDay = entry.arguments?.getLong("epochDay") ?: LocalDate.now().toEpochDay()
            
    Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    StepsAnalyticsScreen(
                        referenceDate = LocalDate.ofEpochDay(epochDay),
                        prefs = prefs,
                        preferences = container.preferences,
                        dailyHealthLogs = dailyHealthLogs,
                        checkIns = checkIns,
                        healthConnectConnected = healthConnectConnected,
                        healthHistoryGranted = healthHistoryGranted,
                        supportsHealthHistory = supportsHealthHistory,
                        repository = container.repository,
                        onRequestHealthPermissions = onRequestHealthPermissions,
                        onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                        onBack = { navController.safePopBackStack() }
                    )
                }
            }
        }

        launchBurst?.let { burst ->
            WorkoutLaunchBurstOverlay(
                burst = burst,
                onFinished = {
                    if (launchBurst?.id == burst.id) launchBurst = null
                }
            )
        }

        AnimatedVisibility(
            visible = !isAppReady,
            exit = fadeOut(tween(durationMillis = 190, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 1.04f,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                )
        ) {
            TrackSelfLaunchOverlay()
        }
    }
}

@Composable
private fun WorkoutLaunchBurstOverlay(
    burst: WorkoutLaunchBurst,
    onFinished: () -> Unit
) {
    val accent = TrackSelfThemeTokens.colors.accent
    val progress = remember(burst.id) { Animatable(0f) }
    val density = LocalDensity.current
    val startRadiusPx = remember(density) { with(density) { 23.dp.toPx() } }
    val endRadiusPx = remember(density) { with(density) { 130.dp.toPx() } }

    LaunchedEffect(burst.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = progress.value
        val radius = startRadiusPx + (endRadiusPx - startRadiusPx) * t
        drawCircle(
            color = accent.copy(alpha = 0.26f * (1f - t)),
            radius = radius,
            center = burst.centerLocal
        )
    }
}

@Composable
private fun TrackSelfLaunchOverlay() {
    val colors = TrackSelfThemeTokens.colors
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
    }
    val p = entrance.value


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = p
                scaleX = 0.94f + 0.06f * p
                scaleY = 0.94f + 0.06f * p
            }
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "TrackSelf",
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(colors.textPrimary),
                modifier = Modifier.size(116.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "TRACKSELF",
                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.5.sp),
                fontWeight = FontWeight.Black,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(22.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(116.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50)),
                color = colors.accent,
                trackColor = colors.cardElevated
            )
        }
    }
}

@Composable
private fun TrackSelfBottomBar(
    selectedIndex: Int,
    pagePositionProvider: () -> Float,
    onSelectTab: (Int) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val pillWidth = 66.dp
    val pillHeight = 36.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val slotWidth = maxWidth / bottomTabs.size

        
    Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .width(pillWidth)
                    .height(pillHeight)
                    .graphicsLayer {
                        val slotPx = slotWidth.toPx()
                        val pillPx = pillWidth.toPx()
                        translationX = pagePositionProvider() * slotPx + (slotPx - pillPx) / 2f
                    }
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentSoft)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomTabs.forEachIndexed { idx, tab ->
                    val selected = selectedIndex == idx
                    val interaction = remember { MutableInteractionSource() }
                    // Anime la sélection et non la couleur, pour rester synchrone avec le fondu du thème.
                    val selectedFraction by animateFloatAsState(
                        targetValue = if (selected) 1f else 0f,
                        animationSpec = tween(durationMillis = 180),
                        label = "bottomBarSelection_$idx"
                    )
                    val iconTint = lerp(colors.textSecondary, colors.accent, selectedFraction)
                    val labelColor = lerp(colors.textSecondary, colors.textPrimary, selectedFraction)
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.1f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "bottomBarIconScale_$idx"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { onSelectTab(idx) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                    
    Box(
                            modifier = Modifier
                                .width(pillWidth)
                                .height(pillHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor
                        )
                    }
                }
            }
        }
    }
}
