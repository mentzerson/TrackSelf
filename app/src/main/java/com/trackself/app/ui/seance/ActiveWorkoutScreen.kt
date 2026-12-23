package com.trackself.app.ui.seance

import com.trackself.app.ui.components.TrackSelfIcons
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.TemplateExerciseWithDetail
import com.trackself.app.data.db.WorkoutSetLogEntity
import com.trackself.app.data.db.WorkoutTemplateWithExercises
import com.trackself.app.data.repository.EPHEMERAL_TEMPLATE_ID
import com.trackself.app.data.repository.EPHEMERAL_WORKOUT_NAME
import com.trackself.app.data.repository.TemplateExerciseDraft
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfNumericKeypadOverlay
import com.trackself.app.ui.components.applyNumericKeypadBackspace
import com.trackself.app.ui.components.applyNumericKeypadInput
import com.trackself.app.ui.components.applyNumericKeypadStep
import com.trackself.app.ui.components.pressScale
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.ui.theme.accentShimmer
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.parseTargetReps
import com.trackself.app.util.repHintForSet
import com.trackself.app.workout.ActiveWorkoutDraft
import com.trackself.app.workout.ActiveWorkoutDraftStore
import com.trackself.app.workout.OverloadFactor
import com.trackself.app.workout.OverloadSet
import com.trackself.app.workout.ProgressiveOverloadEngine
import com.trackself.app.workout.ProgressiveOverloadResult
import com.trackself.app.workout.RestTimerController
import com.trackself.app.workout.RestTimerNotificationHelper
import com.trackself.app.workout.WorkoutInactivityController
import com.trackself.app.workout.WorkoutInactivityNotificationHelper
import com.trackself.app.workout.WorkoutDraftState
import com.trackself.app.workout.WorkoutInactivityPhase
import com.trackself.app.workout.computeInactivityThresholds
import com.trackself.app.workout.resolveInactivityEnd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class KeypadField {
    WEIGHT,
    REPS,
    CARDIO_MINUTES
}

private data class ActiveKeypadTarget(
    val templateExerciseId: Long,
    val setIndex: Int,
    val field: KeypadField
)

private data class PendingSwap(val blockId: Long, val exercise: ExerciseEntity)

/** Slightly longer than the opening animation of the keypad, which shrinks the list. */
private const val KEYPAD_OPENING_MS = 240L

private class SetPosition(val topInList: Int, val topInCard: Int, val height: Int, val listHeight: Int)

/** Live coordinates, only read when the keypad opens on a set: scrolling never triggers anything. */
private class SetPositions {
    var list: LayoutCoordinates? = null
    val cards = mutableMapOf<Long, LayoutCoordinates>()
    val rows = mutableMapOf<Pair<Long, Int>, LayoutCoordinates>()

    fun find(blockId: Long, setIndex: Int): SetPosition? {
        val list = list?.takeIf { it.isAttached } ?: return null
        val card = cards[blockId]?.takeIf { it.isAttached } ?: return null
        val row = rows[blockId to setIndex]?.takeIf { it.isAttached } ?: return null
        return SetPosition(
            topInList = list.localPositionOf(row, Offset.Zero).y.roundToInt(),
            topInCard = card.localPositionOf(row, Offset.Zero).y.roundToInt(),
            height = row.size.height,
            listHeight = list.size.height
        )
    }
}

internal fun applyKeypadInput(current: String, key: String, allowDecimal: Boolean): String =
    applyNumericKeypadInput(current, key, allowDecimal)

internal fun applyKeypadBackspace(current: String): String =
    applyNumericKeypadBackspace(current)

internal fun applyKeypadStep(
    current: String,
    fallbackHint: String,
    delta: Double,
    allowDecimal: Boolean
): String = applyNumericKeypadStep(current, fallbackHint, delta, allowDecimal)

data class ActiveSetRow(
    val setNumber: Int,
    val targetRepsHint: String,
    val previousWeightHint: String = "",
    val previousRepsHint: String = "",
    val baselineWeightKg: Double? = null,
    val baselineReps: Int? = null,
    val weightText: String = "",
    val repsText: String = "",
    val isCompleted: Boolean = false
)

private data class OverloadPopupData(
    val id: Long = System.nanoTime(),
    val exerciseName: String,
    val initials: String,
    val highlights: List<String>
)

private fun exerciseInitials(name: String): String {
    val words = name
        .trim()
        .split(Regex("[\\s\\-_/()]+"))
        .map { w -> w.firstOrNull { it.isLetterOrDigit() } }
        .filterNotNull()
    return when {
        words.size >= 2 -> "${words[0]}${words[1]}".uppercase()
        else -> {
            val chars = name.filter { it.isLetterOrDigit() }
            if (chars.isNotEmpty()) chars.take(2).uppercase() else "EX"
        }
    }
}

private data class SetOverload(
    val previous: OverloadSet,
    val current: OverloadSet,
    val result: ProgressiveOverloadResult
)

/**
 * Reads the row exactly as it is saved: an empty weight means bodyweight (0 kg), empty reps fall
 * back to the previous performance, then to the target.
 */
internal fun ActiveSetRow.toOverloadSet(): OverloadSet {
    val reps = repsText.toIntOrNull()
        ?: previousRepsHint.toIntOrNull()
        ?: parseTargetReps(targetRepsHint)
    val weight = weightText.ifBlank { previousWeightHint }.replace(",", ".").toDoubleOrNull() ?: 0.0
    return OverloadSet(weightKg = weight, reps = reps)
}

private fun evaluateSetOverload(row: ActiveSetRow): SetOverload? {
    if (!row.isCompleted) return null
    val previous = OverloadSet(
        weightKg = row.baselineWeightKg ?: return null,
        reps = row.baselineReps ?: return null
    )
    val current = row.toOverloadSet()
    return ProgressiveOverloadEngine.evaluateSet(current, previous)
        .takeIf { it.isOverload }
        ?.let { SetOverload(previous, current, it) }
}

internal fun evaluateProgressiveOverload(row: ActiveSetRow): ProgressiveOverloadResult? =
    evaluateSetOverload(row)?.result

private fun buildOverloadPopup(
    exerciseName: String,
    setNumber: Int,
    overload: SetOverload
): OverloadPopupData {
    val (previous, current, result) = overload
    val highlights = buildList {
        result.factors.forEach { factor ->
            when (factor) {
                OverloadFactor.LOAD -> add("Charge en hausse · ${result.labelFor(factor)}")
                OverloadFactor.REPS -> add("Plus de répétitions · ${result.labelFor(factor)}")
                OverloadFactor.ESTIMATED_1RM -> {
                    val oneRepMax = FormatUtils.estimateOneRepMax(current.weightKg, current.reps)
                    add("Meilleur 1RM estimé · ${FormatUtils.formatWeight(oneRepMax)} kg")
                }
                // Exercise-level factors, never returned for a single set
                OverloadFactor.VOLUME, OverloadFactor.SETS -> Unit
            }
        }
        if (current.weightKg > 0.0) {
            if (result.volumeDeltaKg > 0.05) {
                val volume = FormatUtils.formatWeight(current.weightKg * current.reps)
                add("Meilleur volume de série · $volume kg")
            }
        } else {
            add("Série $setNumber · ${previous.reps} → ${current.reps} reps")
        }
    }

    return OverloadPopupData(
        exerciseName = exerciseName,
        initials = exerciseInitials(exerciseName),
        highlights = highlights
    )
}

data class ActiveExerciseBlock(
    val templateExerciseId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val isCardio: Boolean = false,
    val targetRepRange: String = "8-12",
    val targetCardioLabel: String = "",
    val restSeconds: Int,
    val note: String,
    val sets: List<ActiveSetRow>,
    val isReplaced: Boolean = false
)

internal data class InitialTemplateItemSnapshot(
    val templateExerciseId: Long,
    val exerciseId: Long
)

internal data class TemplateStructureChanges(
    val removedCount: Int,
    val replacedCount: Int,
    val orderChanged: Boolean,
    val addedCount: Int = 0
) {
    val hasChanged: Boolean
        get() = removedCount > 0 || replacedCount > 0 || addedCount > 0 || orderChanged
}

internal fun computeTemplateStructureChanges(
    templateId: Long,
    initialSnapshot: List<InitialTemplateItemSnapshot>,
    currentBlocks: List<ActiveExerciseBlock>
): TemplateStructureChanges {
    if (templateId <= 0L) {
        return TemplateStructureChanges(removedCount = 0, replacedCount = 0, orderChanged = false)
    }
    val initialByLinkId = initialSnapshot.associateBy { it.templateExerciseId }
    val currentLinkIds = currentBlocks.map { it.templateExerciseId }.toSet()
    val removedCount = initialSnapshot.count { it.templateExerciseId !in currentLinkIds }
    val replacedCount = currentBlocks.count { block ->
        val orig = initialByLinkId[block.templateExerciseId]
        orig != null && orig.exerciseId != block.exerciseId
    }
    val remainingInitialIds = initialSnapshot
        .map { it.templateExerciseId }
        .filter { it in currentLinkIds }
    val currentOriginalIds = currentBlocks
        .map { it.templateExerciseId }
        .filter { it in initialByLinkId }
    val orderChanged = remainingInitialIds.size > 1 && currentOriginalIds != remainingInitialIds
    return TemplateStructureChanges(
        removedCount = removedCount,
        replacedCount = replacedCount,
        orderChanged = orderChanged,
        addedCount = currentBlocks.count { it.templateExerciseId !in initialByLinkId }
    )
}

/** One row per target. Each row reads the reference set with its own number, never by position. */
internal fun buildStrengthRows(
    targetRepsHints: List<String>,
    referenceSets: List<WorkoutSetLogEntity>
): List<ActiveSetRow> = targetRepsHints.mapIndexed { index, targetRepsHint ->
    val setNumber = index + 1
    val previous = referenceSets.firstOrNull { it.setNumber == setNumber }
    val previousReps = previous?.reps?.takeIf { it > 0 }
    ActiveSetRow(
        setNumber = setNumber,
        targetRepsHint = targetRepsHint,
        previousWeightHint = previous?.let { FormatUtils.formatWeightInput(it.weightKg) }.orEmpty(),
        previousRepsHint = previousReps?.toString().orEmpty(),
        baselineWeightKg = previous?.weightKg,
        baselineReps = previousReps
    )
}

/**
 * Active workout logger matching Screenshot 101730:
 * - Upper header with session name, live elapsed violet timer pill, close button, and progress bar
 * - Expandable cards with violet active border, numbered violet badge, interactive rest countdown
 * - Last session reference ("Première fois sur cet exercice" or previous sets)
 * - # | CHARGE | REPS | ✓ dashed/solid check button
 * - "Note pour la prochaine fois (sensations, réglage machine...)" persisted per exercise
 * - Big electric violet "✓ TERMINER LA SÉANCE" CTA
 */
private fun buildActiveBlocks(
    sortedItems: List<TemplateExerciseWithDetail>,
    prevLogsByExercise: Map<Long, List<WorkoutSetLogEntity>> = emptyMap()
): List<ActiveExerciseBlock> = sortedItems.map { item ->
    val prevLogs = prevLogsByExercise[item.exercise.id].orEmpty()

    val rows = if (item.exercise.isCardio) {
        buildCardioRows(item.link.targetRepRange, prevLogs)
    } else {
        buildStrengthRows(
            targetRepsHints = (0 until item.link.targetSets).map { setIndex ->
                repHintForSet(item.link.targetRepRange, setIndex, item.link.targetSets)
            },
            referenceSets = prevLogs
        )
    }

    ActiveExerciseBlock(
        templateExerciseId = item.link.id,
        exerciseId = item.exercise.id,
        exerciseName = item.exercise.name,
        muscleGroup = item.exercise.muscleGroup,
        isCardio = item.exercise.isCardio,
        targetRepRange = item.link.targetRepRange,
        targetCardioLabel = item.link.targetRepRange,
        restSeconds = item.link.restSeconds,
        note = item.exercise.lastNote,
        sets = rows
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal class ActiveWorkoutViewModel : ViewModel() {
    var isInitialized by mutableStateOf(false)
        private set
    var templateId: Long = EPHEMERAL_TEMPLATE_ID
        private set
    var templateName by mutableStateOf("SÉANCE")
    var startedAt: Long = System.currentTimeMillis()
        private set

    /** Last change made to the workout, unlike the inactivity countdown that "Oui" also restarts. */
    var lastActivityAt: Long = startedAt
    val blocks = mutableStateListOf<ActiveExerciseBlock>()
    var initialSnapshot by mutableStateOf<List<InitialTemplateItemSnapshot>>(emptyList())
    val dirtyNotes = mutableMapOf<Long, String>()
    var isSaving by mutableStateOf(false)
    var hasExitedWorkout by mutableStateOf(false)
    var hasStartedWatchdog: Boolean = false
    var hasLoadedFromRepo: Boolean = false
    private var addedBlockCount = 0L

    /** Never reused, even after a removal, and never mistaken for a template link (positive). */
    fun nextAddedBlockId(): Long = -(++addedBlockCount)

    fun initializeIfNeeded(
        templateId: Long,
        initialTemplate: WorkoutTemplateWithExercises?,
        initialPrevLogs: Map<Long, List<WorkoutSetLogEntity>>?
    ) {
        if (isInitialized) return
        this.templateId = templateId
        startedAt = System.currentTimeMillis()
        lastActivityAt = startedAt
        val isEphemeral = templateId <= 0L
        templateName = if (isEphemeral) {
            EPHEMERAL_WORKOUT_NAME
        } else {
            initialTemplate?.template?.name ?: "SÉANCE"
        }
        blocks.clear()
        val sortedItems = initialTemplate?.items?.sortedBy { it.link.sortOrder }.orEmpty()
        if (sortedItems.isNotEmpty()) {
            blocks.addAll(buildActiveBlocks(sortedItems, initialPrevLogs.orEmpty()))
        }
        initialSnapshot = blocks.map { InitialTemplateItemSnapshot(it.templateExerciseId, it.exerciseId) }
        dirtyNotes.clear()
        isSaving = false
        hasExitedWorkout = false
        hasStartedWatchdog = false
        hasLoadedFromRepo = isEphemeral || (initialTemplate != null && initialPrevLogs != null)
        isInitialized = true
    }

    /**
     * Rebuilds the workout interrupted by Android. If its template was deleted in the meantime, it
     * goes on as a workout without a template.
     */
    suspend fun resume(draft: ActiveWorkoutDraft, repository: TrackSelfRepository) {
        val template = draft.templateId?.let { repository.getTemplate(it)?.template }
        val resumedTemplateId = template?.id ?: EPHEMERAL_TEMPLATE_ID
        val resumedName = template?.name ?: EPHEMERAL_WORKOUT_NAME
        val exerciseIds = draft.blocks.map { it.exerciseId }.distinct()
        val exercisesById = exerciseIds.mapNotNull { repository.getExercise(it) }.associateBy { it.id }
        val referenceSets = repository.getReferenceSetsForExercises(
            exerciseIds = exerciseIds,
            templateId = resumedTemplateId,
            templateName = resumedName
        )
        if (isInitialized) return
        templateId = resumedTemplateId
        templateName = resumedName
        startedAt = draft.startedAtMillis
        lastActivityAt = draft.lastActivityAtMillis
        blocks.clear()
        blocks.addAll(draft.restoreBlocks(exercisesById, referenceSets))
        initialSnapshot = draft.restoreInitialSnapshot(exercisesById)
        addedBlockCount = blocks.minOfOrNull { it.templateExerciseId }?.let { -it }?.coerceAtLeast(0L) ?: 0L
        hasLoadedFromRepo = true
        isInitialized = true
    }

    fun toDraft(): ActiveWorkoutDraft = buildActiveWorkoutDraft(
        templateId = templateId,
        workoutTitle = templateName,
        startedAtMillis = startedAt,
        lastActivityAtMillis = lastActivityAt,
        initialSnapshot = initialSnapshot,
        blocks = blocks.toList()
    )
}

/**
 * A draft found here is always the workout to resume, whether the user asked for it or Android
 * restored this screen after killing the app: starting a new workout clears the draft first.
 */
@Composable
fun ActiveWorkoutScreen(
    templateId: Long,
    repository: TrackSelfRepository,
    draftStore: ActiveWorkoutDraftStore,
    onCancel: () -> Unit,
    onFinished: (Long) -> Unit,
    initialTemplate: WorkoutTemplateWithExercises? = null,
    initialPrevLogs: Map<Long, List<WorkoutSetLogEntity>>? = null,
    allExercises: List<ExerciseEntity> = emptyList()
) {
    val vm: ActiveWorkoutViewModel = viewModel()
    if (!vm.isInitialized) {
        val draftState = draftStore.state.value
        if (draftState !is WorkoutDraftState.Ready || draftState.draft != null) {
            LaunchedEffect(Unit) {
                val draft = draftStore.awaitDraft()
                if (draft != null) {
                    vm.resume(draft, repository)
                } else {
                    vm.initializeIfNeeded(templateId, initialTemplate, initialPrevLogs)
                }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(TrackSelfThemeTokens.colors.background)
            )
            return
        }
        vm.initializeIfNeeded(templateId, initialTemplate, initialPrevLogs)
    }
    ActiveWorkoutContent(
        vm = vm,
        repository = repository,
        draftStore = draftStore,
        onCancel = onCancel,
        onFinished = onFinished,
        initialTemplate = initialTemplate,
        initialPrevLogs = initialPrevLogs,
        allExercises = allExercises
    )
}

@Composable
private fun ActiveWorkoutContent(
    vm: ActiveWorkoutViewModel,
    repository: TrackSelfRepository,
    draftStore: ActiveWorkoutDraftStore,
    onCancel: () -> Unit,
    onFinished: (Long) -> Unit,
    initialTemplate: WorkoutTemplateWithExercises?,
    initialPrevLogs: Map<Long, List<WorkoutSetLogEntity>>?,
    allExercises: List<ExerciseEntity>
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val templateId = vm.templateId

    var templateName by vm::templateName
    val startedAt = vm.startedAt
    val blocks = vm.blocks

    var askedNotificationPermission by remember { mutableStateOf(false) }
    var hasExitedWorkout by vm::hasExitedWorkout
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            RestTimerController.refreshNotificationIfRunning(context)
        }
    }

    LaunchedEffect(Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission &&
            !RestTimerNotificationHelper.hasNotificationPermission(context)
        ) {
            askedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun saveDraft(immediate: Boolean) {
        if (vm.isSaving || vm.hasExitedWorkout || !vm.hasLoadedFromRepo) return
        draftStore.save(vm.toDraft(), immediate)
    }

    /** To call after every change made by the user to the workout. */
    fun onWorkoutEdited(immediate: Boolean = true) {
        if (vm.isSaving || vm.hasExitedWorkout) return
        vm.lastActivityAt = System.currentTimeMillis()
        WorkoutInactivityController.recordActivity(context)
        saveDraft(immediate)
    }

    val inactivityThresholds = computeInactivityThresholds(pendingCardioMinutes(blocks))

    // Declared before the lifecycle observer, whose checkNow would otherwise read the countdown left
    // by a killed process and stop the workout being resumed right away
    DisposableEffect(Unit) {
        if (!vm.hasStartedWatchdog) {
            vm.hasStartedWatchdog = true
            WorkoutInactivityController.startSession(context, templateName, inactivityThresholds)
        }
        onDispose {
            if (context.findActivity()?.isChangingConfigurations != true) {
                WorkoutInactivityController.stopSession(context)
            }
        }
    }

    LaunchedEffect(inactivityThresholds) {
        WorkoutInactivityController.updateThresholds(context, inactivityThresholds)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    RestTimerController.isAppInForeground = true
                    RestTimerNotificationHelper.cancelFinished(context)
                    WorkoutInactivityNotificationHelper.cancelAutoStopped(context)
                    WorkoutInactivityController.checkNow(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    RestTimerController.isAppInForeground = false
                    saveDraft(immediate = true)
                }
                Lifecycle.Event.ON_STOP -> saveDraft(immediate = true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            RestTimerController.isAppInForeground = true
            if (context.findActivity()?.isChangingConfigurations != true) {
                RestTimerController.stop(context)
            }
        }
    }

    LaunchedEffect(templateName) {
        WorkoutInactivityController.updateWorkoutName(templateName, context)
    }

    fun startRest(seconds: Int, exerciseName: String, setNumber: Int = 0) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission &&
            !RestTimerNotificationHelper.hasNotificationPermission(context)
        ) {
            askedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        RestTimerController.start(context, seconds, exerciseName, colors.accent.toArgb(), setNumber)
    }

    var showCancelDialog by remember { mutableStateOf(false) }
    var showEmptyFinishDialog by remember { mutableStateOf(false) }
    var initialSnapshot by vm::initialSnapshot
    var showReorderDialog by remember { mutableStateOf(false) }
    var showUpdateTemplateDialog by remember { mutableStateOf(false) }
    var isSaving by vm::isSaving

    val lazyListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var activeOverloadPopup by remember { mutableStateOf<OverloadPopupData?>(null) }
    var lastOverloadPopup by remember { mutableStateOf<OverloadPopupData?>(null) }
    var setMenuTarget by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var restPickerTargetId by remember { mutableStateOf<Long?>(null) }
    var replaceTargetId by remember { mutableStateOf<Long?>(null) }
    var pendingSwap by remember { mutableStateOf<PendingSwap?>(null) }
    var showAddPicker by remember { mutableStateOf(false) }
    var activeKeypadTarget by remember { mutableStateOf<ActiveKeypadTarget?>(null) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Declared first, so the keypad and the reorder overlay below take precedence. Always enabled:
    // leaving while the workout is being saved would cancel the save.
    BackHandler {
        if (!isSaving && !hasExitedWorkout) showCancelDialog = true
    }

    BackHandler(enabled = activeKeypadTarget != null) {
        activeKeypadTarget = null
    }

    fun openKeypad(target: ActiveKeypadTarget) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        activeKeypadTarget = target
    }

    val setPositions = remember { SetPositions() }
    val isKeypadVisible = activeKeypadTarget != null
    var isKeypadOpened by remember { mutableStateOf(false) }

    LaunchedEffect(isKeypadVisible) {
        isKeypadOpened = false
        if (isKeypadVisible) {
            delay(KEYPAD_OPENING_MS)
            isKeypadOpened = true
        }
    }

    // The keypad sits in the bottom bar, so the list already ends above it: once it is open, the
    // edited set only has to be scrolled back into the area that is left.
    LaunchedEffect(activeKeypadTarget?.templateExerciseId, activeKeypadTarget?.setIndex, isKeypadOpened) {
        val target = activeKeypadTarget ?: return@LaunchedEffect
        if (!isKeypadOpened) return@LaunchedEffect
        withFrameNanos { }
        val setNumber = blocks
            .firstOrNull { it.templateExerciseId == target.templateExerciseId }
            ?.sets?.getOrNull(target.setIndex)?.setNumber
            ?: return@LaunchedEffect
        val itemIndex = findSetItemIndex(blocks, target.templateExerciseId, setNumber) ?: return@LaunchedEffect
        val position = setPositions.find(target.templateExerciseId, target.setIndex)
        if (position == null) {
            lazyListState.animateScrollToItem(itemIndex)
            return@LaunchedEffect
        }
        val scrollOffset = resolveSetScrollOffset(
            rowTop = position.topInList,
            rowHeight = position.height,
            rowOffsetInItem = position.topInCard,
            viewportHeight = position.listHeight
        ) ?: return@LaunchedEffect
        lazyListState.animateScrollToItem(itemIndex, scrollOffset)
    }

    fun updateActiveFieldValue(
        transform: (current: String, hint: String, allowDecimal: Boolean) -> String
    ) {
        val target = activeKeypadTarget ?: return
        val blockIndex = blocks.indexOfFirst { it.templateExerciseId == target.templateExerciseId }
        if (blockIndex !in blocks.indices) return
        val block = blocks[blockIndex]
        val setIndex = target.setIndex
        if (setIndex !in block.sets.indices) return
        val setRow = block.sets[setIndex]

        val updatedRow = when (target.field) {
            KeypadField.WEIGHT -> {
                val nextVal = transform(setRow.weightText, setRow.previousWeightHint, true)
                setRow.copy(weightText = nextVal)
            }
            KeypadField.REPS -> {
                val nextVal = transform(setRow.repsText, setRow.previousRepsHint, false)
                setRow.copy(repsText = nextVal)
            }
            KeypadField.CARDIO_MINUTES -> {
                val nextVal = transform(setRow.repsText, setRow.previousRepsHint, false)
                setRow.copy(repsText = nextVal)
            }
        }

        val updatedSets = block.sets.toMutableList()
        updatedSets[setIndex] = updatedRow
        blocks[blockIndex] = block.copy(sets = updatedSets)
        onWorkoutEdited(immediate = false)

        if (target.field != KeypadField.CARDIO_MINUTES &&
            setRow.isCompleted &&
            evaluateProgressiveOverload(setRow) == null
        ) {
            evaluateSetOverload(updatedRow)?.let { overload ->
                activeOverloadPopup = buildOverloadPopup(
                    exerciseName = block.exerciseName,
                    setNumber = updatedRow.setNumber,
                    overload = overload
                )
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    LaunchedEffect(activeOverloadPopup?.id) {
        val current = activeOverloadPopup
        if (current != null) {
            lastOverloadPopup = current
            val totalDurationMs = (current.highlights.size.coerceAtLeast(1) * 1750L + 350L)
                .coerceIn(3200L, 6000L)
            delay(totalDurationMs)
            activeOverloadPopup = null
        }
    }

    // Load template + previous session performances only if not already preloaded before navigation
    LaunchedEffect(templateId) {
        if (vm.hasLoadedFromRepo || (initialTemplate != null && initialPrevLogs != null)) {
            vm.hasLoadedFromRepo = true
            return@LaunchedEffect
        }

        val loaded = withContext(Dispatchers.IO) {
            initialTemplate ?: repository.getTemplate(templateId)
        } ?: return@LaunchedEffect

        val sortedItems = loaded.items.sortedBy { it.link.sortOrder }
        val prevLogsByExercise = withContext(Dispatchers.IO) {
            initialPrevLogs ?: repository.getReferenceSetsForExercises(
                exerciseIds = sortedItems.map { it.exercise.id },
                templateId = templateId,
                templateName = loaded.template.name
            )
        }
        val enrichedBlocks = buildActiveBlocks(sortedItems, prevLogsByExercise)

        templateName = loaded.template.name
        if (blocks.isEmpty()) {
            blocks.addAll(enrichedBlocks)
            initialSnapshot = enrichedBlocks.map { InitialTemplateItemSnapshot(it.templateExerciseId, it.exerciseId) }
        } else {
            val enrichedById = enrichedBlocks.associateBy { it.templateExerciseId }
            blocks.indices.forEach { index ->
                val current = blocks[index]
                val enriched = enrichedById[current.templateExerciseId] ?: return@forEach
                val updatedSets = current.sets.map { row ->
                    val prevRow = enriched.sets.firstOrNull { it.setNumber == row.setNumber }
                        ?: return@map row
                    row.copy(
                        previousWeightHint = prevRow.previousWeightHint,
                        previousRepsHint = prevRow.previousRepsHint,
                        baselineWeightKg = prevRow.baselineWeightKg,
                        baselineReps = prevRow.baselineReps
                    )
                }
                blocks[index] = current.copy(sets = updatedSets)
            }
        }
        vm.hasLoadedFromRepo = true
    }

    val totalSets = blocks.sumOf { it.sets.size }
    val completedSets = blocks.sumOf { b -> b.sets.count { it.isCompleted } }
    val structureChanges = computeTemplateStructureChanges(
        templateId = templateId,
        initialSnapshot = initialSnapshot,
        currentBlocks = blocks
    )
    val removedCount = structureChanges.removedCount
    val replacedCount = structureChanges.replacedCount
    val addedCount = structureChanges.addedCount
    val orderChanged = structureChanges.orderChanged

    fun removeBlock(templateExerciseId: Long) {
        if (activeKeypadTarget?.templateExerciseId == templateExerciseId) {
            activeKeypadTarget = null
        }
        if (setMenuTarget?.first == templateExerciseId) {
            setMenuTarget = null
        }
        if (restPickerTargetId == templateExerciseId) {
            restPickerTargetId = null
        }
        if (replaceTargetId == templateExerciseId) {
            replaceTargetId = null
        }
        val idx = blocks.indexOfFirst { it.templateExerciseId == templateExerciseId }
        if (idx in blocks.indices) {
            blocks.removeAt(idx)
            onWorkoutEdited()
        }
    }

    val noteSaveJobs = remember { mutableMapOf<Long, Job>() }
    val dirtyNotes = vm.dirtyNotes

    fun updateExerciseNote(exerciseId: Long, newNote: String) {
        blocks.forEachIndexed { idx, b ->
            if (b.exerciseId == exerciseId) {
                blocks[idx] = b.copy(note = newNote)
            }
        }
        dirtyNotes[exerciseId] = newNote
        onWorkoutEdited(immediate = false)
        noteSaveJobs[exerciseId]?.cancel()
        noteSaveJobs[exerciseId] = scope.launch {
            delay(250L)
            repository.saveExerciseNote(exerciseId, newNote)
            if (dirtyNotes[exerciseId] == newNote) {
                dirtyNotes.remove(exerciseId)
            }
        }
    }

    suspend fun flushPendingNotes() {
        noteSaveJobs.values.forEach { it.cancel() }
        noteSaveJobs.clear()
        val pending = dirtyNotes.toMap()
        dirtyNotes.clear()
        pending.forEach { (exerciseId, text) ->
            repository.saveExerciseNote(exerciseId, text)
        }
    }

    fun openAddPicker() {
        activeKeypadTarget = null
        setMenuTarget = null
        focusManager.clearFocus()
        keyboardController?.hide()
        showAddPicker = true
    }

    fun addExerciseToWorkout(exercise: ExerciseEntity) {
        if (!showAddPicker) return
        showAddPicker = false
        scope.launch {
            val prevLogs = withContext(Dispatchers.IO) {
                repository.getReferenceSetsForExercises(
                    exerciseIds = listOf(exercise.id),
                    templateId = templateId,
                    templateName = templateName
                )[exercise.id].orEmpty()
            }
            if (isSaving || hasExitedWorkout) return@launch
            blocks.add(
                buildAddedBlock(
                    blockId = vm.nextAddedBlockId(),
                    exercise = exercise,
                    referenceSets = prevLogs,
                    note = blocks.firstOrNull { it.exerciseId == exercise.id }?.note
                        ?: dirtyNotes[exercise.id]
                        ?: exercise.lastNote
                )
            )
            onWorkoutEdited()
            lazyListState.animateScrollToItem(blocks.lastIndex)
        }
    }

    fun replaceExercise(blockId: Long, newEx: ExerciseEntity) {
        val expectedExerciseId = blocks.firstOrNull { it.templateExerciseId == blockId }?.exerciseId ?: return
        scope.launch {
            val prevLogs = withContext(Dispatchers.IO) {
                repository.getReferenceSetsForExercises(
                    exerciseIds = listOf(newEx.id),
                    templateId = templateId,
                    templateName = templateName
                )[newEx.id].orEmpty()
            }
            if (isSaving || hasExitedWorkout) return@launch
            val liveIdx = blocks.indexOfFirst { it.templateExerciseId == blockId }
            if (liveIdx !in blocks.indices) return@launch
            val currentBlock = blocks[liveIdx]
            if (currentBlock.exerciseId != expectedExerciseId) return@launch
            val originalExerciseId = initialSnapshot
                .firstOrNull { it.templateExerciseId == blockId }
                ?.exerciseId
            blocks[liveIdx] = currentBlock.replacedBy(
                exercise = newEx,
                referenceSets = prevLogs,
                note = dirtyNotes[newEx.id] ?: newEx.lastNote,
                isReplaced = originalExerciseId != null && originalExerciseId != newEx.id
            )
            onWorkoutEdited()
        }
    }

    fun exitWorkoutPreservingNotes(fromDialog: Boolean = false) {
        if (isSaving || hasExitedWorkout) return
        hasExitedWorkout = true
        draftStore.clear()
        RestTimerController.stop(context)
        WorkoutInactivityController.stopSession(context)
        scope.launch {
            flushPendingNotes()
            if (fromDialog) delay(90L)
            onCancel()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (context.findActivity()?.isChangingConfigurations == true) return@onDispose
            val pending = dirtyNotes.toMap()
            if (pending.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    pending.forEach { (exerciseId, text) ->
                        repository.saveExerciseNote(exerciseId, text)
                    }
                }
            }
        }
    }

    fun finishWorkout(updateTemplate: Boolean, endedAtMillis: Long? = null) {
        if (isSaving || hasExitedWorkout) return
        isSaving = true
        RestTimerController.stop(context)
        WorkoutInactivityController.stopSession(context)
        scope.launch {
            val endedAt = endedAtMillis ?: System.currentTimeMillis()
            val logs = buildList {
                blocks.forEach { block ->
                    block.sets.forEach { row ->
                        if (row.isCompleted) {
                            val performed = row.toOverloadSet()
                            add(
                                WorkoutSetLogEntity(
                                    sessionId = 0L,
                                    exerciseId = block.exerciseId,
                                    exerciseName = block.exerciseName,
                                    muscleGroup = block.muscleGroup,
                                    setNumber = row.setNumber,
                                    weightKg = performed.weightKg,
                                    reps = performed.reps,
                                    isCompleted = true,
                                    loggedAt = endedAt
                                )
                            )
                        }
                    }
                }
            }
            val notesMap = dirtyNotes.toMap() + blocks.associate { it.exerciseId to it.note }
            noteSaveJobs.values.forEach { it.cancel() }
            noteSaveJobs.clear()
            dirtyNotes.clear()
            val templateUpdate = if (updateTemplate && templateId > 0L) {
                val updatedDrafts = blocks.map { block ->
                    TemplateExerciseDraft(
                        exerciseId = block.exerciseId,
                        exerciseName = block.exerciseName,
                        muscleGroup = block.muscleGroup,
                        isCardio = block.isCardio,
                        targetSets = if (block.isCardio) 1 else block.sets.size.coerceIn(1, 15),
                        targetRepRange = if (block.isCardio) {
                            block.targetCardioLabel.ifBlank { "15 min" }
                        } else {
                            block.targetRepRange.ifBlank { "8-12" }
                        },
                        restSeconds = if (block.isCardio) 0 else block.restSeconds.coerceIn(0, 600),
                        note = block.note
                    )
                }
                updatedDrafts
            } else {
                null
            }
            // The draft goes away with the save, never before nor without it: leaving the screen in
            // between must neither lose the workout nor let it be resumed and saved twice
            val sessionId = withContext(NonCancellable) {
                if (templateUpdate != null) {
                    repository.updateTemplateStructure(templateId = templateId, exercises = templateUpdate)
                }
                repository.saveCompletedWorkout(
                    templateId = templateId,
                    templateName = templateName,
                    startedAt = startedAt,
                    finishedAt = endedAt,
                    sets = logs,
                    exerciseNotes = notesMap
                ).also { draftStore.clear() }
            }
            onFinished(sessionId)
        }
    }

    val currentStopFromInactivity by rememberUpdatedState<(Boolean) -> Unit> { autoStopped ->
        if (isSaving || hasExitedWorkout) return@rememberUpdatedState
        activeKeypadTarget = null
        showCancelDialog = false
        showEmptyFinishDialog = false
        showUpdateTemplateDialog = false
        replaceTargetId = null
        pendingSwap = null
        showAddPicker = false
        RestTimerController.stop(context)
        val currentCompletedSets = blocks.sumOf { b -> b.sets.count { it.isCompleted } }
        if (autoStopped && !RestTimerController.isAppInForeground) {
            WorkoutInactivityNotificationHelper.showAutoStoppedNotification(
                context = context,
                workoutName = templateName,
                savedSetsCount = currentCompletedSets
            )
        }
        if (currentCompletedSets > 0) {
            finishWorkout(
                updateTemplate = false,
                endedAtMillis = resolveInactivityEnd(startedAt, vm.lastActivityAt)
            )
        } else {
            exitWorkoutPreservingNotes()
        }
    }

    DisposableEffect(Unit) {
        WorkoutInactivityController.setStopHandler { autoStopped ->
            currentStopFromInactivity(autoStopped)
        }
        onDispose {
            if (context.findActivity()?.isChangingConfigurations != true) {
                WorkoutInactivityController.setStopHandler(null)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = colors.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
            ) {
                // Full-width rest countdown bar isolated in its own leaf composable
                ActiveWorkoutRestTimerBanner(
                    onAdjust = { delta -> RestTimerController.adjustBy(context, delta) },
                    onSkip = { RestTimerController.stop(context) }
                )

                val allowDecimal = activeKeypadTarget?.field == KeypadField.WEIGHT
                TrackSelfNumericKeypadOverlay(
                    visible = activeKeypadTarget != null,
                    allowDecimal = allowDecimal,
                    stepDelta = if (allowDecimal) 2.5 else 1.0,
                    onDigit = { key ->
                        updateActiveFieldValue { current, _, dec ->
                            applyKeypadInput(current, key, dec)
                        }
                    },
                    onBackspace = {
                        updateActiveFieldValue { current, _, _ ->
                            applyKeypadBackspace(current)
                        }
                    },
                    onStep = { delta ->
                        updateActiveFieldValue { current, hint, dec ->
                            applyKeypadStep(current, hint, delta, dec)
                        }
                    },
                    onConfirm = {
                        val current = activeKeypadTarget
                        if (current != null && current.field == KeypadField.WEIGHT) {
                            activeKeypadTarget = current.copy(field = KeypadField.REPS)
                        } else {
                            activeKeypadTarget = null
                        }
                    },
                    onDismiss = { activeKeypadTarget = null }
                )

                AnimatedVisibility(
                    visible = activeKeypadTarget == null,
                    enter = expandVertically(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Bottom
                    ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                    exit = shrinkVertically(
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Bottom
                    ) + fadeOut(animationSpec = tween(durationMillis = 140))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Button(
                            onClick = {
                                when (resolveFinishAction(templateId, completedSets, structureChanges)) {
                                    WorkoutFinishAction.CONFIRM_EMPTY -> showEmptyFinishDialog = true
                                    WorkoutFinishAction.PROMPT_TEMPLATE_UPDATE -> showUpdateTemplateDialog = true
                                    WorkoutFinishAction.SAVE -> finishWorkout(updateTemplate = false)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "TERMINER LA SÉANCE",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = colors.onAccent
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
            // Collapsible top bar isolated so collapse animations and 1 Hz ticks never recompose LazyColumn
            val strengthCount = blocks.count { !it.isCardio }
            val cardioCount = blocks.count { it.isCardio }
            val canReorderExercises = strengthCount > 1 || cardioCount > 1
            ActiveWorkoutHeader(
                lazyListState = lazyListState,
                templateName = templateName,
                startedAt = startedAt,
                strengthCount = strengthCount,
                cardioCount = cardioCount,
                completedSets = completedSets,
                totalSets = totalSets,
                canReorder = canReorderExercises,
                onOpenReorder = {
                    activeKeypadTarget = null
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    showReorderDialog = true
                },
                onCancelClick = { showCancelDialog = true }
            )

            // Exercise cards list
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .onPlaced { setPositions.list = it }
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                if (blocks.count { !it.isCardio } <= 1 && blocks.count { it.isCardio } <= 1) {
                                    return@detectDragGesturesAfterLongPress
                                }
                                val layoutInfo = lazyListState.layoutInfo
                                val adjustedY = startOffset.y - layoutInfo.beforeContentPadding
                                val hitItem = layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    adjustedY >= item.offset && adjustedY <= item.offset + item.size
                                }
                                if (hitItem?.key is Long) {
                                    activeKeypadTarget = null
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showReorderDialog = true
                                }
                            },
                            onDrag = { _, _ -> },
                            onDragEnd = {},
                            onDragCancel = {}
                        )
                    },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (blocks.isEmpty() && vm.hasLoadedFromRepo) {
                    item(key = "empty_workout_state") {
                        TrackSelfCard(contentPadding = PaddingValues(24.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Aucun exercice dans cette séance",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (initialSnapshot.isEmpty()) {
                                        "Ajoute tes exercices au fur et à mesure."
                                    } else {
                                        "Tu as retiré tous les exercices de la séance en cours."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { openAddPicker() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    )
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Ajouter un exercice / cardio",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                itemsIndexed(
                    items = blocks,
                    key = { _, block -> block.templateExerciseId },
                    contentType = { _, block -> if (block.isCardio) "cardio" else "strength" }
                ) { blockIndex, block ->
                    val doneCount = block.sets.count { it.isCompleted }
                    val allDone = doneCount == block.sets.size && block.sets.isNotEmpty()
                    val cardBorder = if (allDone) colors.emerald.copy(alpha = 0.7f) else colors.border
                    var strengthNumber = 0
                    for (i in 0..blockIndex) {
                        if (!blocks[i].isCardio) strengthNumber++
                    }

                    TrackSelfCard(
                        modifier = Modifier
                            .animateItem()
                            .onPlaced { setPositions.cards[block.templateExerciseId] = it },
                        cornerRadius = 16.dp,
                        borderColor = cardBorder,
                        borderWidth = 1.dp,
                        contentPadding = PaddingValues(15.dp)
                    ) {
                        // Exercise Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            allDone -> colors.emerald
                                            block.isCardio -> colors.emeraldSoft
                                            else -> colors.accent
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (block.isCardio) {
                                    Icon(
                                        imageVector = TrackSelfIcons.DirectionsWalk,
                                        contentDescription = "Cardio",
                                        tint = if (allDone) colors.onSecondary else colors.emerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = "$strengthNumber",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (allDone) colors.onSecondary else colors.onAccent
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = block.exerciseName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (block.isCardio) {
                                    Text(
                                        text = "Cardio · ${block.targetCardioLabel.ifBlank { "15 min" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.emerald
                                    )
                                } else {
                                    Spacer(Modifier.height(5.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.accentSoft)
                                            .clickable {
                                                activeKeypadTarget = null
                                                restPickerTargetId = block.templateExerciseId
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = TrackSelfIcons.Timer,
                                            contentDescription = "Configurer le repos",
                                            tint = colors.accent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (block.restSeconds <= 0) {
                                                "Repos : Désactivé"
                                            } else {
                                                "Repos ${FormatUtils.formatRestDuration(block.restSeconds)}"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.cardElevated)
                                        .clickable {
                                            activeKeypadTarget = null
                                            setMenuTarget = null
                                            replaceTargetId = block.templateExerciseId
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = TrackSelfIcons.SwapHoriz,
                                        contentDescription = "Changer ${block.exerciseName}",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // A cardio has no set to delete: one added by mistake is removed directly
                                val canRemove = if (block.isCardio) {
                                    block.isAddedMidWorkout && !allDone
                                } else {
                                    block.sets.isEmpty()
                                }
                                if (canRemove) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(colors.dangerSoft)
                                            .clickable { removeBlock(block.templateExerciseId) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Retirer ${block.exerciseName}",
                                            tint = colors.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (block.isCardio) {
                                            if (allDone) "Fait ✓" else "À faire"
                                        } else {
                                            "$doneCount/${block.sets.size}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (allDone) colors.emerald else colors.textSecondary
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.padding(top = 12.dp)) {
                                if (block.isCardio) {
                                    val cardioRow = block.sets.firstOrNull()
                                    if (cardioRow != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onPlaced { setPositions.rows[block.templateExerciseId to 0] = it },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SetValueBox(
                                                value = cardioRow.repsText,
                                                placeholder = if (cardioRow.previousRepsHint.isNotBlank()) {
                                                    "${cardioRow.previousRepsHint} min"
                                                } else {
                                                    block.targetCardioLabel.ifBlank { "15 min" }
                                                },
                                                isCompleted = cardioRow.isCompleted,
                                                isSelected = activeKeypadTarget == ActiveKeypadTarget(
                                                    block.templateExerciseId,
                                                    0,
                                                    KeypadField.CARDIO_MINUTES
                                                ),
                                                onClick = {
                                                    openKeypad(
                                                        ActiveKeypadTarget(
                                                            block.templateExerciseId,
                                                            0,
                                                            KeypadField.CARDIO_MINUTES
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            DashedCheckButton(
                                                checked = cardioRow.isCompleted,
                                                onClick = {
                                                    val nowDone = !cardioRow.isCompleted
                                                    val liveIdx = blocks.indexOfFirst { it.templateExerciseId == block.templateExerciseId }
                                                    if (liveIdx in blocks.indices) {
                                                        val currentBlock = blocks[liveIdx]
                                                        val currentRow = currentBlock.sets.firstOrNull() ?: cardioRow
                                                        blocks[liveIdx] = currentBlock.copy(
                                                            sets = listOf(
                                                                currentRow.copy(
                                                                    isCompleted = nowDone,
                                                                    repsText = if (nowDone && currentRow.repsText.isBlank()) {
                                                                        currentRow.previousRepsHint
                                                                    } else {
                                                                        currentRow.repsText
                                                                    }
                                                                )
                                                            )
                                                        )
                                                        onWorkoutEdited()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    CompactNoteField(
                                        value = block.note,
                                        placeholder = "Note cardio (pente, vitesse...)",
                                        accentColor = colors.emerald,
                                        onFocus = { activeKeypadTarget = null },
                                        onValueChange = { newNote ->
                                            updateExerciseNote(block.exerciseId, newNote)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    if (block.sets.isNotEmpty() && block.sets.all { it.baselineWeightKg == null && it.baselineReps == null }) {
                                        Text(
                                            text = if (templateId > 0L) {
                                                "Première fois sur cet exercice dans ce modèle"
                                            } else {
                                                "Première fois sur cet exercice"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    // Table column headers: # | CHARGE | REPS | ✓
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            modifier = Modifier.width(30.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "CHARGE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "REPS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Spacer(Modifier.width(38.dp))
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    // Set rows
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        block.sets.forEachIndexed { setIndex, setRow ->
                                            val isSetOverload = evaluateProgressiveOverload(setRow) != null
                                            var wasOverload by remember(block.templateExerciseId, setRow.setNumber) {
                                                mutableStateOf(isSetOverload)
                                            }
                                            val overloadPopScale = remember(block.templateExerciseId, setRow.setNumber) {
                                                Animatable(1f)
                                            }
                                            var shimmerOverload by remember(block.templateExerciseId, setRow.setNumber) {
                                                mutableStateOf(false)
                                            }
                                            LaunchedEffect(isSetOverload) {
                                                if (!isSetOverload) shimmerOverload = false
                                                if (isSetOverload && !wasOverload) {
                                                    shimmerOverload = true
                                                    overloadPopScale.animateTo(
                                                        targetValue = 1.18f,
                                                        animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing)
                                                    )
                                                    overloadPopScale.animateTo(
                                                        targetValue = 1f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMedium
                                                        )
                                                    )
                                                }
                                                wasOverload = isSetOverload
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onPlaced {
                                                        setPositions.rows[block.templateExerciseId to setIndex] = it
                                                    },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val isMenuOpen = setMenuTarget == (block.templateExerciseId to setIndex)
                                                val setBadgeBg by animateColorAsState(
                                                    targetValue = when {
                                                        isMenuOpen -> colors.accentSoft
                                                        isSetOverload -> colors.amberSoft
                                                        else -> Color.Transparent
                                                    },
                                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                                    label = "setBadgeBg"
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .graphicsLayer {
                                                            scaleX = overloadPopScale.value
                                                            scaleY = overloadPopScale.value
                                                        }
                                                        .size(width = 30.dp, height = 38.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(setBadgeBg)
                                                        .accentShimmer(color = colors.highlight, enabled = shimmerOverload)
                                                        .clickable { setMenuTarget = block.templateExerciseId to setIndex },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSetOverload) {
                                                        Icon(
                                                            imageVector = TrackSelfIcons.EmojiEvents,
                                                            contentDescription = "Progression",
                                                            tint = colors.amber,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = "${setRow.setNumber}",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = if (isMenuOpen) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                            color = if (isMenuOpen) colors.accent else colors.textSecondary,
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }

                                                    DropdownMenu(
                                                        expanded = isMenuOpen,
                                                        onDismissRequest = { setMenuTarget = null },
                                                        containerColor = colors.card
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = "Supprimer la série",
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = colors.coral
                                                                )
                                                            },
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Delete,
                                                                    contentDescription = null,
                                                                    tint = colors.coral,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            },
                                                            onClick = {
                                                                setMenuTarget = null
                                                                activeKeypadTarget = null
                                                                val liveIdx = blocks.indexOfFirst { it.templateExerciseId == block.templateExerciseId }
                                                                if (liveIdx in blocks.indices) {
                                                                    val currentBlock = blocks[liveIdx]
                                                                    if (setIndex in currentBlock.sets.indices) {
                                                                        val updatedSets = currentBlock.sets
                                                                            .toMutableList()
                                                                            .apply { removeAt(setIndex) }
                                                                            .mapIndexed { idx, row -> row.copy(setNumber = idx + 1) }
                                                                        blocks[liveIdx] = currentBlock.copy(sets = updatedSets)
                                                                        onWorkoutEdited()
                                                                    }
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(4.dp))

                                                SetValueBox(
                                                    value = setRow.weightText,
                                                    placeholder = setRow.previousWeightHint.ifBlank { "kg" },
                                                    isCompleted = setRow.isCompleted,
                                                    isGold = isSetOverload,
                                                    isSelected = activeKeypadTarget == ActiveKeypadTarget(
                                                        block.templateExerciseId,
                                                        setIndex,
                                                        KeypadField.WEIGHT
                                                    ),
                                                    onClick = {
                                                        openKeypad(
                                                            ActiveKeypadTarget(
                                                                block.templateExerciseId,
                                                                setIndex,
                                                                KeypadField.WEIGHT
                                                            )
                                                        )
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )

                                                Spacer(Modifier.width(6.dp))

                                                SetValueBox(
                                                    value = setRow.repsText,
                                                    placeholder = setRow.previousRepsHint.ifBlank { setRow.targetRepsHint },
                                                    isCompleted = setRow.isCompleted,
                                                    isGold = isSetOverload,
                                                    isSelected = activeKeypadTarget == ActiveKeypadTarget(
                                                        block.templateExerciseId,
                                                        setIndex,
                                                        KeypadField.REPS
                                                    ),
                                                    onClick = {
                                                        openKeypad(
                                                            ActiveKeypadTarget(
                                                                block.templateExerciseId,
                                                                setIndex,
                                                                KeypadField.REPS
                                                            )
                                                        )
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )

                                                Spacer(Modifier.width(6.dp))

                                                DashedCheckButton(
                                                    checked = setRow.isCompleted,
                                                    isGold = isSetOverload,
                                                    onClick = {
                                                        val liveIdx = blocks.indexOfFirst { it.templateExerciseId == block.templateExerciseId }
                                                        if (liveIdx !in blocks.indices) return@DashedCheckButton
                                                        val currentBlock = blocks[liveIdx]
                                                        if (setIndex !in currentBlock.sets.indices) return@DashedCheckButton
                                                        val currentRow = currentBlock.sets[setIndex]
                                                        val nowDone = !currentRow.isCompleted
                                                        val updatedSets = currentBlock.sets.toMutableList()
                                                        val updatedRow = currentRow.copy(
                                                            isCompleted = nowDone,
                                                            weightText = if (nowDone) {
                                                                currentRow.weightText.ifBlank { currentRow.previousWeightHint }
                                                            } else {
                                                                currentRow.weightText
                                                            },
                                                            repsText = if (nowDone) {
                                                                currentRow.repsText.ifBlank { currentRow.previousRepsHint }
                                                            } else {
                                                                currentRow.repsText
                                                            }
                                                        )
                                                        updatedSets[setIndex] = updatedRow
                                                        blocks[liveIdx] = currentBlock.copy(sets = updatedSets)
                                                        onWorkoutEdited()
                                                        if (nowDone) {
                                                            if (currentBlock.restSeconds > 0) {
                                                                startRest(currentBlock.restSeconds, currentBlock.exerciseName, updatedRow.setNumber)
                                                            }
                                                            evaluateSetOverload(updatedRow)?.let { overload ->
                                                                activeOverloadPopup = buildOverloadPopup(
                                                                    exerciseName = currentBlock.exerciseName,
                                                                    setNumber = updatedRow.setNumber,
                                                                    overload = overload
                                                                )
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))

                                    // Compact footer: + Série + inline note
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.accentSoft)
                                                .clickable {
                                                    val liveIdx = blocks.indexOfFirst { it.templateExerciseId == block.templateExerciseId }
                                                    if (liveIdx in blocks.indices) {
                                                        val currentBlock = blocks[liveIdx]
                                                        val last = currentBlock.sets.lastOrNull()
                                                        val nextNum = currentBlock.sets.size + 1
                                                        val extra = ActiveSetRow(
                                                            setNumber = nextNum,
                                                            targetRepsHint = last?.targetRepsHint ?: "8-12",
                                                            previousWeightHint = last?.weightText?.ifBlank { last.previousWeightHint } ?: "",
                                                            previousRepsHint = last?.repsText?.ifBlank { last.previousRepsHint } ?: "",
                                                            weightText = "",
                                                            repsText = ""
                                                        )
                                                        blocks[liveIdx] = currentBlock.copy(sets = currentBlock.sets + extra)
                                                        onWorkoutEdited()
                                                    }
                                                }
                                                .padding(horizontal = 10.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, null, tint = colors.accent, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = "Série",
                                                color = colors.accent,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Spacer(Modifier.width(8.dp))

                                        CompactNoteField(
                                            value = block.note,
                                            placeholder = "Note (réglage, sensations...)",
                                            accentColor = colors.accent,
                                            onFocus = { activeKeypadTarget = null },
                                            onValueChange = { newNote ->
                                                updateExerciseNote(block.exerciseId, newNote)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                    }
                }
                if (blocks.isNotEmpty() && vm.hasLoadedFromRepo) {
                    item(key = "add_exercise") {
                        TrackSelfCard(
                            modifier = Modifier.animateItem(),
                            onClick = { openAddPicker() },
                            cornerRadius = 16.dp,
                            borderColor = colors.accent.copy(alpha = 0.5f),
                            contentPadding = PaddingValues(15.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Ajouter un exercice / cardio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }
            }

            AnimatedVisibility(
                visible = activeOverloadPopup != null,
                enter = slideInVertically(initialOffsetY = { -it }) +
                    fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                    scaleIn(
                        initialScale = 0.90f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ),
                exit = slideOutVertically(targetOffsetY = { -it }) +
                    fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .zIndex(10f)
            ) {
                lastOverloadPopup?.let { data ->
                    val trophyScale = remember(data.id) { Animatable(0.65f) }
                    var highlightIndex by remember(data.id) { mutableIntStateOf(0) }
                    LaunchedEffect(data.id) {
                        launch {
                            trophyScale.snapTo(0.65f)
                            trophyScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                        if (data.highlights.size > 1) {
                            while (highlightIndex < data.highlights.lastIndex) {
                                delay(1750L)
                                highlightIndex++
                            }
                        }
                    }
                    val currentHighlight = data.highlights.getOrElse(highlightIndex) {
                        data.highlights.firstOrNull().orEmpty()
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .widthIn(min = 276.dp, max = 368.dp)
                            .clickable { activeOverloadPopup = null }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 22.dp, top = 11.dp, bottom = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceHighlight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = data.initials,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = data.exerciseName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = TrackSelfIcons.EmojiEvents,
                                        contentDescription = "Progression",
                                        tint = colors.amber,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .graphicsLayer {
                                                scaleX = trophyScale.value
                                                scaleY = trophyScale.value
                                            }
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    AnimatedContent(
                                        targetState = currentHighlight,
                                        transitionSpec = {
                                            (slideInVertically(tween(durationMillis = 220, easing = FastOutSlowInEasing)) { it / 2 } +
                                                fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing))) togetherWith
                                                (slideOutVertically(tween(durationMillis = 180, easing = FastOutSlowInEasing)) { -it / 2 } +
                                                    fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)))
                                        },
                                        label = "overloadHighlightCycle"
                                    ) { highlight ->
                                        Text(
                                            text = highlight,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.amber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

        val strengthBlocks = blocks.filter { !it.isCardio }
        val cardioBlocks = blocks.filter { it.isCardio }
        ExerciseReorderOverlay(
            visible = showReorderDialog,
            strengthItems = strengthBlocks.map { block ->
                val count = block.sets.size
                val seriesLabel = if (count > 1) "$count séries" else "$count série"
                ReorderableExerciseItem(
                    key = block.templateExerciseId,
                    name = block.exerciseName,
                    isCardio = false,
                    badge = seriesLabel
                )
            },
            cardioItems = cardioBlocks.map { block ->
                ReorderableExerciseItem(
                    key = block.templateExerciseId,
                    name = block.exerciseName,
                    isCardio = true,
                    badge = block.targetCardioLabel.ifBlank { "15 min" }
                )
            },
            onDismiss = { showReorderDialog = false },
            onConfirm = { orderedStrengthKeys, orderedCardioKeys ->
                val blocksById = blocks.associateBy { it.templateExerciseId }
                val reordered = (orderedStrengthKeys + orderedCardioKeys).mapNotNull { key ->
                    blocksById[key as? Long]
                }
                if (reordered.size == blocks.size) {
                    blocks.clear()
                    blocks.addAll(reordered)
                    onWorkoutEdited()
                }
                showReorderDialog = false
            }
        )
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            containerColor = colors.card,
            title = { Text("Quitter la séance ?", color = colors.textPrimary) },
            text = {
                Text(
                    "Si tu quittes maintenant, les séries en cours ne seront pas enregistrées.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showCancelDialog = false; exitWorkoutPreservingNotes(fromDialog = true) }) {
                    Text("Quitter", color = colors.coral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Continuer", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showEmptyFinishDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyFinishDialog = false },
            containerColor = colors.card,
            title = { Text("Es-tu sûr d'arrêter ?", color = colors.textPrimary) },
            text = {
                Text(
                    "La séance ne sera pas comptabilisée.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showEmptyFinishDialog = false; exitWorkoutPreservingNotes(fromDialog = true) }) {
                    Text("Arrêter", color = colors.coral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyFinishDialog = false }) {
                    Text("Continuer", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showUpdateTemplateDialog) {
        val changeSummary = remember(removedCount, replacedCount, addedCount, orderChanged) {
            buildList {
                if (addedCount > 0) add("$addedCount exercice${if (addedCount > 1) "s" else ""} ajouté${if (addedCount > 1) "s" else ""}")
                if (replacedCount > 0) add("$replacedCount exercice${if (replacedCount > 1) "s" else ""} remplacé${if (replacedCount > 1) "s" else ""}")
                if (removedCount > 0) add("$removedCount exercice${if (removedCount > 1) "s" else ""} retiré${if (removedCount > 1) "s" else ""}")
                if (orderChanged) add("ordre modifié")
            }.joinToString(" · ")
        }
        AlertDialog(
            onDismissRequest = { showUpdateTemplateDialog = false },
            containerColor = colors.card,
            title = { Text("Mettre à jour le modèle de séance ?", color = colors.textPrimary) },
            text = {
                Text(
                    buildString {
                        if (changeSummary.isNotBlank()) {
                            append("Changements détectés : ")
                            append(changeSummary)
                            append(".\n\n")
                        }
                        append("Souhaites-tu les appliquer au modèle « $templateName » pour tes prochaines séances ?")
                    },
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUpdateTemplateDialog = false
                        finishWorkout(updateTemplate = true)
                    }
                ) {
                    Text("Mettre à jour le modèle", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUpdateTemplateDialog = false
                        finishWorkout(updateTemplate = false)
                    }
                ) {
                    Text("Uniquement cette séance", color = colors.textSecondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    ActiveWorkoutInactivityDialog(
        completedSets = completedSets,
        onConfirmStillHere = { WorkoutInactivityController.confirmStillHere(context) },
        onStopNow = { WorkoutInactivityController.requestStopNow(context, autoStopped = false) }
    )

    val pickerIdx = restPickerTargetId?.let { targetId ->
        blocks.indexOfFirst { it.templateExerciseId == targetId }.takeIf { it in blocks.indices }
    }
    if (pickerIdx != null) {
        val targetBlock = blocks[pickerIdx]
        RestTimerPickerSheet(
            exerciseName = targetBlock.exerciseName,
            initialSeconds = targetBlock.restSeconds,
            onDismiss = { restPickerTargetId = null },
            onConfirm = { newSeconds ->
                val liveIdx = blocks.indexOfFirst { it.templateExerciseId == targetBlock.templateExerciseId }
                if (liveIdx in blocks.indices) {
                    val currentBlock = blocks[liveIdx]
                    blocks[liveIdx] = currentBlock.copy(restSeconds = newSeconds)
                    onWorkoutEdited()
                }
                restPickerTargetId = null
                if (!targetBlock.isReplaced) {
                    scope.launch {
                        repository.updateTemplateExerciseRestSeconds(
                            linkId = targetBlock.templateExerciseId,
                            restSeconds = newSeconds
                        )
                    }
                }
            }
        )
    }

    val replaceIdx = replaceTargetId?.let { targetId ->
        blocks.indexOfFirst { it.templateExerciseId == targetId }.takeIf { it in blocks.indices }
    }
    if (replaceIdx != null) {
        val targetBlock = blocks[replaceIdx]
        ExercisePickerSheet(
            replacedBlock = targetBlock,
            allExercises = allExercises,
            repository = repository,
            onDismiss = { replaceTargetId = null },
            onSelectExercise = { newEx ->
                replaceTargetId = null
                activeKeypadTarget = null
                if (newEx.id == targetBlock.exerciseId) return@ExercisePickerSheet
                if (requiresSwapConfirmation(targetBlock)) {
                    pendingSwap = PendingSwap(targetBlock.templateExerciseId, newEx)
                } else {
                    replaceExercise(targetBlock.templateExerciseId, newEx)
                }
            }
        )
    }

    pendingSwap?.let { swap ->
        val swappedBlock = blocks.firstOrNull { it.templateExerciseId == swap.blockId } ?: return@let
        AlertDialog(
            onDismissRequest = { pendingSwap = null },
            containerColor = colors.card,
            title = { Text("Remplacer cet exercice ?", color = colors.textPrimary) },
            text = { Text(swapConfirmationMessage(swappedBlock), color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingSwap = null
                        replaceExercise(swap.blockId, swap.exercise)
                    }
                ) {
                    Text("Remplacer", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSwap = null }) {
                    Text("Annuler", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showAddPicker) {
        ExercisePickerSheet(
            replacedBlock = null,
            allExercises = allExercises,
            repository = repository,
            onDismiss = { showAddPicker = false },
            onSelectExercise = { exercise -> addExerciseToWorkout(exercise) }
        )
    }
}

@Composable
private fun ActiveWorkoutElapsedPill(
    startedAt: Long,
    collapseFractionProvider: () -> Float
) {
    val colors = TrackSelfThemeTokens.colors
    var elapsedSeconds by remember(startedAt) {
        mutableLongStateOf(((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L))
    }
    LaunchedEffect(startedAt) {
        while (true) {
            delay(1000L)
            elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
        }
    }
    val collapseFraction = collapseFractionProvider()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(lerp(12.dp, 10.dp, collapseFraction)))
            .background(colors.accentSoft)
            .padding(
                horizontal = lerp(12.dp, 9.dp, collapseFraction),
                vertical = lerp(7.dp, 5.dp, collapseFraction)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            TrackSelfIcons.Timer,
            null,
            tint = colors.accent,
            modifier = Modifier.size(lerp(19.dp, 15.dp, collapseFraction))
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = FormatUtils.formatTimer(elapsedSeconds),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = lerp(18.sp, 14.sp, collapseFraction),
                lineHeight = lerp(22.sp, 20.sp, collapseFraction)
            ),
            fontWeight = FontWeight.ExtraBold,
            color = colors.accent
        )
    }
}

@Composable
private fun ActiveWorkoutHeader(
    lazyListState: LazyListState,
    templateName: String,
    startedAt: Long,
    strengthCount: Int,
    cardioCount: Int,
    completedSets: Int,
    totalSets: Int,
    canReorder: Boolean,
    onOpenReorder: () -> Unit,
    onCancelClick: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val isHeaderCompact by remember(lazyListState) {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 36
        }
    }
    val collapseFraction by animateFloatAsState(
        targetValue = if (isHeaderCompact) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "activeWorkoutHeaderCollapse"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 14.dp,
                end = 14.dp,
                top = lerp(14.dp, 8.dp, collapseFraction),
                bottom = lerp(10.dp, 8.dp, collapseFraction)
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = templateName.uppercase(),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = lerp(32.sp, 21.sp, collapseFraction),
                        lineHeight = lerp(36.sp, 25.sp, collapseFraction)
                    ),
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val headerSub = remember(strengthCount, cardioCount, completedSets, totalSets) {
                    buildString {
                        append("$strengthCount exercice${if (strengthCount > 1) "s" else ""}")
                        if (cardioCount > 0) append(" · $cardioCount cardio")
                        append(" · $completedSets/$totalSets")
                    }
                }
                Text(
                    text = headerSub,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = lerp(15.sp, 12.sp, collapseFraction),
                        lineHeight = lerp(20.sp, 16.sp, collapseFraction)
                    ),
                    fontWeight = if (collapseFraction < 0.5f) FontWeight.Medium else FontWeight.Normal,
                    color = colors.textSecondary
                )
            }

            ActiveWorkoutElapsedPill(
                startedAt = startedAt,
                collapseFractionProvider = { collapseFraction }
            )

            if (canReorder) {
                Spacer(Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.cardElevated)
                        .clickable(onClick = onOpenReorder),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = TrackSelfIcons.SwapVert,
                        contentDescription = "Réorganiser les exercices",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.cardElevated)
                    .clickable(onClick = onCancelClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, "Quitter", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(lerp(12.dp, 8.dp, collapseFraction)))

        val targetSessionProgress = if (totalSets > 0) {
            (completedSets.toFloat() / totalSets.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val animatedSessionProgress by animateFloatAsState(
            targetValue = targetSessionProgress,
            animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            label = "activeWorkoutSessionProgress"
        )

        LinearProgressIndicator(
            progress = { animatedSessionProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(lerp(5.dp, 4.dp, collapseFraction))
                .clip(RoundedCornerShape(4.dp)),
            color = colors.accent,
            trackColor = colors.cardElevated
        )
    }
}

@Composable
private fun ActiveWorkoutRestTimerBanner(
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val restTimerState by RestTimerController.state.collectAsState()

    AnimatedVisibility(
        visible = restTimerState.isRunning && restTimerState.remainingSeconds > 0,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
    ) {
        val targetProgress = if (restTimerState.totalSeconds > 0) {
            (restTimerState.remainingSeconds.toFloat() / restTimerState.totalSeconds.toFloat())
                .coerceIn(0f, 1f)
        } else {
            0f
        }
        val animatedProgress by animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
            label = "restBarProgress"
        )
        val minusInteraction = remember { MutableInteractionSource() }
        val plusInteraction = remember { MutableInteractionSource() }
        val skipInteraction = remember { MutableInteractionSource() }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.card)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(colors.cardElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(4.dp)
                        .background(colors.accent)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .pressScale(pressedScale = 0.92f, interactionSource = minusInteraction)
                        .width(62.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardElevated)
                        .clickable(
                            interactionSource = minusInteraction,
                            indication = null
                        ) { onAdjust(-15) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "-15",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = FormatUtils.formatTimer(restTimerState.remainingSeconds.toLong()),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .pressScale(pressedScale = 0.92f, interactionSource = plusInteraction)
                        .width(62.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardElevated)
                        .clickable(
                            interactionSource = plusInteraction,
                            indication = null
                        ) { onAdjust(+15) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+15",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .pressScale(pressedScale = 0.92f, interactionSource = skipInteraction)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent)
                        .clickable(
                            interactionSource = skipInteraction,
                            indication = null
                        ) { onSkip() }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Passer",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveWorkoutInactivityDialog(
    completedSets: Int,
    onConfirmStillHere: () -> Unit,
    onStopNow: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val inactivityState by WorkoutInactivityController.state.collectAsState()

    if (inactivityState.phase == WorkoutInactivityPhase.AWAITING_CONFIRMATION) {
        val countdownText = FormatUtils.formatTimer(inactivityState.remainingGraceSeconds.toLong())
        val saveDetail = if (completedSets > 0) {
            "Tes $completedSets série${if (completedSets > 1) "s" else ""} validée${if (completedSets > 1) "s" else ""} seront enregistrées."
        } else {
            "Aucune série n'a été validée : la séance ne sera pas comptabilisée."
        }
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.card,
            title = { Text("Es-tu toujours là ?", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Aucune série n'a été entrée depuis ${inactivityState.warningMs / 60_000L} minutes.",
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Arrêt automatique dans $countdownText",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                    Text(
                        text = saveDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmStillHere) {
                    Text("Oui", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onStopNow) {
                    Text("Arrêter la séance", color = colors.coral, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SetValueBox(
    value: String,
    placeholder: String,
    isCompleted: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isGold: Boolean = false
) {
    val colors = TrackSelfThemeTokens.colors
    val bg = when {
        isSelected -> colors.card
        isCompleted && isGold -> colors.amberSoft
        isCompleted -> colors.emeraldSoft
        else -> colors.cardElevated
    }
    val textColor = when {
        isSelected -> colors.textPrimary
        isCompleted && isGold -> colors.amber
        isCompleted -> colors.emerald
        else -> colors.textPrimary
    }
    val placeholderColor = when {
        isCompleted && isGold -> colors.amber.copy(alpha = 0.5f)
        isCompleted -> colors.emerald.copy(alpha = 0.5f)
        else -> colors.textPrimary.copy(alpha = 0.30f)
    }

    val cursorAlpha = if (isSelected) {
        val infiniteTransition = rememberInfiniteTransition(label = "keypadCursor")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520),
                repeatMode = RepeatMode.Reverse
            ),
            label = "keypadCursorAlpha"
        )
        alpha
    } else {
        0f
    }

    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .then(
                when {
                    isSelected -> Modifier.border(2.dp, colors.accent, RoundedCornerShape(10.dp))
                    isCompleted && isGold -> Modifier.border(1.dp, colors.amber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    else -> Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = placeholderColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Spacer(Modifier.width(1.dp))
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(18.dp)
                        .alpha(cursorAlpha)
                        .background(colors.accent)
                )
            }
        }
    }
}

@Composable
private fun DashedCheckButton(
    checked: Boolean,
    onClick: () -> Unit,
    isGold: Boolean = false
) {
    val colors = TrackSelfThemeTokens.colors
    val strokeColor = if (checked) (if (isGold) colors.amber else colors.emerald) else colors.border
    val checkedBg = if (isGold) colors.amber else colors.emerald
    val targetBg = if (checked) checkedBg else Color.Transparent
    val targetTint = when {
        checked && isGold -> colors.onHighlight
        checked -> colors.onSecondary
        else -> colors.textMuted
    }

    var hasInitialized by remember { mutableStateOf(false) }
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (!hasInitialized) {
            hasInitialized = true
            return@LaunchedEffect
        }
        if (checked) {
            popScale.animateTo(0.84f, animationSpec = tween(durationMillis = 55))
            popScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else {
            popScale.animateTo(0.92f, animationSpec = tween(durationMillis = 50))
            popScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180),
        label = "checkBg"
    )
    val iconTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 180),
        label = "checkTint"
    )
    val dashAlpha by animateFloatAsState(
        targetValue = if (checked) 0f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "checkDashAlpha"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (checked) 1.05f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "checkIconScale"
    )

    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (dashAlpha > 0.01f) {
            val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f) }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = strokeColor.copy(alpha = dashAlpha),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = dashEffect
                    )
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Valider la série",
            tint = iconTint,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
    }
}

@Composable
private fun CompactNoteField(
    value: String,
    placeholder: String,
    accentColor: Color,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {}
) {
    val colors = TrackSelfThemeTokens.colors
    val hasNote = value.isNotBlank()
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (hasNote) accentColor.copy(alpha = 0.08f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (hasNote) accentColor.copy(alpha = 0.45f) else colors.border,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(
                color = colors.textPrimary
            ),
            cursorBrush = SolidColor(accentColor),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFocus() }
        )
    }
}

private fun formatWheelRestDuration(seconds: Int): String {
    if (seconds <= 0) return "Désactivé"
    if (seconds < 60) return "${seconds}s"
    val mins = seconds / 60
    val rem = seconds % 60
    return "${mins}min ${rem}s"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RestTimerPickerSheet(
    exerciseName: String,
    initialSeconds: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val options = remember(initialSeconds) {
        val base = buildList {
            add(0)
            for (s in 15..300 step 15) add(s)
            if (initialSeconds in 1..600 && initialSeconds !in this) {
                add(initialSeconds)
            }
        }
        base.sorted()
    }
    val initialIndex = remember(options, initialSeconds) {
        val exact = options.indexOf(initialSeconds)
        if (exact >= 0) exact else options.indexOfFirst { it >= 90 }.coerceAtLeast(0)
    }

    val wheelListState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = wheelListState)
    val selectedIndex by remember {
        derivedStateOf {
            val layoutInfo = wheelListState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                initialIndex
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visibleItems.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }?.index ?: initialIndex
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.textMuted.copy(alpha = 0.4f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Minuteur de Repos",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = exerciseName,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
            Spacer(Modifier.height(16.dp))

            val itemHeight = 52.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(itemHeight * 3),
                contentAlignment = Alignment.Center
            ) {
                // Center selection pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardElevated)
                )

                LazyColumn(
                    state = wheelListState,
                    flingBehavior = snapFlingBehavior,
                    contentPadding = PaddingValues(vertical = itemHeight),
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(options.size) { index ->
                        val sec = options[index]
                        val isCenter = index == selectedIndex
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clickable {
                                    scope.launch {
                                        wheelListState.animateScrollToItem(index)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatWheelRestDuration(sec),
                                fontSize = if (isCenter) 20.sp else 18.sp,
                                fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCenter) colors.textPrimary else colors.textMuted
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = { onConfirm(options[selectedIndex.coerceIn(options.indices)]) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Text(
                    text = "Terminé",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onAccent
                )
            }
        }
    }
}
