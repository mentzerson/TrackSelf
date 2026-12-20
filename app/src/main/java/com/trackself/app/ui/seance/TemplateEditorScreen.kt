package com.trackself.app.ui.seance

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.db.WorkoutTemplateEntity
import com.trackself.app.data.repository.TemplateExerciseDraft
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfNumericField
import com.trackself.app.ui.components.TrackSelfNumericKeypadOverlay
import com.trackself.app.ui.components.applyNumericKeypadBackspace
import com.trackself.app.ui.components.applyNumericKeypadInput
import com.trackself.app.ui.components.applyNumericKeypadStep
import com.trackself.app.ui.components.pressScale
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.formatRepTargetSummary
import com.trackself.app.util.parsePerSetReps
import com.trackself.app.util.serializePerSetReps
import kotlinx.coroutines.launch

private val restTimePresets = listOf(
    60 to "1 min",
    90 to "1 min 30",
    120 to "2 min",
    150 to "2 min 30",
    180 to "3 min",
    240 to "4 min"
)

private val cardioDurationPresets = listOf(
    "10 min",
    "15 min",
    "20 min",
    "30 min",
    "45 min"
)

private sealed interface TemplateKeypadTarget {
    data class StrengthSetReps(val exerciseIndex: Int, val setIndex: Int) : TemplateKeypadTarget
    data class CardioDuration(val index: Int) : TemplateKeypadTarget
}

private fun extractCardioMinutesDigits(raw: String): String =
    Regex("""\d{1,3}""").find(raw)?.value ?: ""

private fun formatCardioDurationTarget(digits: String): String =
    if (digits.isBlank()) "" else "${digits.trim()} min"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateEditorScreen(
    templateId: Long?,
    allExercises: List<ExerciseEntity>,
    repository: TrackSelfRepository,
    onDone: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var name by remember { mutableStateOf("") }
    val strengthDrafts = remember { mutableStateListOf<TemplateExerciseDraft>() }
    val cardioDrafts = remember { mutableStateListOf<TemplateExerciseDraft>() }

    var showStrengthPicker by remember { mutableStateOf(false) }
    var showCardioPicker by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var loadedTemplateEntity by remember { mutableStateOf<WorkoutTemplateEntity?>(null) }
    var activeKeypadTarget by remember { mutableStateOf<TemplateKeypadTarget?>(null) }
    var nextDraftKey by remember { mutableLongStateOf(1L) }
    var isLoaded by remember(templateId) { mutableStateOf(templateId == null || templateId <= 0L) }
    var isSaving by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var showReorderDialog by remember { mutableStateOf(false) }

    fun allocateDraftKey(): Long = nextDraftKey++

    BackHandler(enabled = activeKeypadTarget != null) {
        activeKeypadTarget = null
    }

    fun currentPerSetReps(draft: TemplateExerciseDraft): MutableList<String> =
        if (draft.perSetReps.size == draft.targetSets) {
            draft.perSetReps.toMutableList()
        } else {
            parsePerSetReps(draft.targetRepRange, draft.targetSets).toMutableList()
        }

    LaunchedEffect(templateId) {
        if (templateId != null && templateId > 0L) {
            isLoaded = false
            try {
                val loaded = repository.getTemplate(templateId)
                if (loaded != null) {
                    loadedTemplateEntity = loaded.template
                    name = loaded.template.name
                    strengthDrafts.clear()
                    cardioDrafts.clear()
                    loaded.items.sortedBy { it.link.sortOrder }.forEach { item ->
                        val draft = TemplateExerciseDraft(
                            exerciseId = item.exercise.id,
                            exerciseName = item.exercise.name,
                            muscleGroup = item.exercise.muscleGroup,
                            isCardio = item.exercise.isCardio,
                            targetSets = item.link.targetSets,
                            targetRepRange = item.link.targetRepRange,
                            perSetReps = if (item.exercise.isCardio) emptyList() else parsePerSetReps(item.link.targetRepRange, item.link.targetSets),
                            restSeconds = item.link.restSeconds,
                            note = item.exercise.lastNote,
                            localKey = allocateDraftKey()
                        )
                        if (item.exercise.isCardio) {
                            cardioDrafts.add(draft)
                        } else {
                            strengthDrafts.add(draft)
                        }
                    }
                }
            } finally {
                isLoaded = true
            }
        } else {
            isLoaded = true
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
                TrackSelfNumericKeypadOverlay(
                    visible = activeKeypadTarget != null,
                    allowDecimal = false,
                    separatorKey = null,
                    stepDelta = 1.0,
                    onDigit = { key ->
                        when (val target = activeKeypadTarget) {
                            is TemplateKeypadTarget.StrengthSetReps -> {
                                if (target.exerciseIndex in strengthDrafts.indices) {
                                    val current = strengthDrafts[target.exerciseIndex]
                                    val reps = currentPerSetReps(current)
                                    if (target.setIndex in reps.indices) {
                                        reps[target.setIndex] = applyNumericKeypadInput(
                                            current = reps[target.setIndex],
                                            key = key,
                                            allowDecimal = false,
                                            maxLength = 3
                                        )
                                        strengthDrafts[target.exerciseIndex] = current.copy(
                                            perSetReps = reps,
                                            targetRepRange = serializePerSetReps(reps, current.targetSets)
                                        )
                                    }
                                }
                            }
                            is TemplateKeypadTarget.CardioDuration -> {
                                if (target.index in cardioDrafts.indices) {
                                    val current = cardioDrafts[target.index]
                                    val nextDigits = applyNumericKeypadInput(
                                        current = extractCardioMinutesDigits(current.targetRepRange),
                                        key = key,
                                        allowDecimal = false,
                                        maxLength = 3
                                    )
                                    cardioDrafts[target.index] = current.copy(
                                        targetRepRange = formatCardioDurationTarget(nextDigits)
                                    )
                                }
                            }
                            null -> Unit
                        }
                    },
                    onBackspace = {
                        when (val target = activeKeypadTarget) {
                            is TemplateKeypadTarget.StrengthSetReps -> {
                                if (target.exerciseIndex in strengthDrafts.indices) {
                                    val current = strengthDrafts[target.exerciseIndex]
                                    val reps = currentPerSetReps(current)
                                    if (target.setIndex in reps.indices) {
                                        reps[target.setIndex] = applyNumericKeypadBackspace(reps[target.setIndex])
                                        strengthDrafts[target.exerciseIndex] = current.copy(
                                            perSetReps = reps,
                                            targetRepRange = serializePerSetReps(reps, current.targetSets)
                                        )
                                    }
                                }
                            }
                            is TemplateKeypadTarget.CardioDuration -> {
                                if (target.index in cardioDrafts.indices) {
                                    val current = cardioDrafts[target.index]
                                    val nextDigits = applyNumericKeypadBackspace(
                                        extractCardioMinutesDigits(current.targetRepRange)
                                    )
                                    cardioDrafts[target.index] = current.copy(
                                        targetRepRange = formatCardioDurationTarget(nextDigits)
                                    )
                                }
                            }
                            null -> Unit
                        }
                    },
                    onStep = { delta ->
                        when (val target = activeKeypadTarget) {
                            is TemplateKeypadTarget.StrengthSetReps -> {
                                if (target.exerciseIndex in strengthDrafts.indices) {
                                    val current = strengthDrafts[target.exerciseIndex]
                                    val reps = currentPerSetReps(current)
                                    if (target.setIndex in reps.indices) {
                                        reps[target.setIndex] = applyNumericKeypadStep(
                                            current = reps[target.setIndex],
                                            fallbackHint = "10",
                                            delta = delta,
                                            allowDecimal = false,
                                            minValue = 1.0,
                                            maxValue = 999.0
                                        )
                                        strengthDrafts[target.exerciseIndex] = current.copy(
                                            perSetReps = reps,
                                            targetRepRange = serializePerSetReps(reps, current.targetSets)
                                        )
                                    }
                                }
                            }
                            is TemplateKeypadTarget.CardioDuration -> {
                                if (target.index in cardioDrafts.indices) {
                                    val current = cardioDrafts[target.index]
                                    val nextDigits = applyNumericKeypadStep(
                                        current = extractCardioMinutesDigits(current.targetRepRange),
                                        fallbackHint = "15",
                                        delta = delta,
                                        allowDecimal = false,
                                        minValue = 1.0,
                                        maxValue = 300.0
                                    )
                                    cardioDrafts[target.index] = current.copy(
                                        targetRepRange = formatCardioDurationTarget(nextDigits)
                                    )
                                }
                            }
                            null -> Unit
                        }
                    },
                    onConfirm = {
                        val target = activeKeypadTarget
                        if (target is TemplateKeypadTarget.StrengthSetReps && target.exerciseIndex in strengthDrafts.indices) {
                            val current = strengthDrafts[target.exerciseIndex]
                            if (target.setIndex + 1 < current.targetSets) {
                                activeKeypadTarget = target.copy(setIndex = target.setIndex + 1)
                            } else {
                                activeKeypadTarget = null
                            }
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
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Button(
                            enabled = isLoaded && !isSaving,
                            onClick = {
                                if (!isLoaded || isSaving) return@Button
                                isSaving = true
                                scope.launch {
                                    try {
                                        repository.saveTemplate(
                                            existingId = templateId,
                                            name = name.ifBlank { "Nouvelle séance" },
                                            exercises = strengthDrafts.toList() + cardioDrafts.toList()
                                        )
                                        onDone()
                                    } catch (e: Exception) {
                                        isSaving = false
                                        throw e
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ENREGISTRER LA SÉANCE",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            val layoutInfo = lazyListState.layoutInfo
                            val adjustedY = startOffset.y - layoutInfo.beforeContentPadding
                            val hitItem = layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                adjustedY >= item.offset && adjustedY <= item.offset + item.size
                            }
                            val hitKey = hitItem?.key as? String ?: return@detectDragGesturesAfterLongPress
                            val canReorder = (hitKey.startsWith("strength_") && strengthDrafts.size > 1) ||
                                (hitKey.startsWith("cardio_") && cardioDrafts.size > 1)
                            if (canReorder) {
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
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ScreenTitleHeader(
                    title = if (templateId == null || templateId <= 0L) "NOUVELLE SÉANCE" else "MODIFIER",
                    onBack = onDone,
                    trailing = if (loadedTemplateEntity != null) {
                        {
                            val entity = loadedTemplateEntity!!
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    enabled = !isSaving,
                                    onClick = {
                                        if (isSaving) return@IconButton
                                        if (entity.isArchived) {
                                            isSaving = true
                                            scope.launch {
                                                try {
                                                    repository.setTemplateArchived(entity.id, false)
                                                    onDone()
                                                } catch (e: Exception) {
                                                    isSaving = false
                                                    throw e
                                                }
                                            }
                                        } else {
                                            showArchiveConfirm = true
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (entity.isArchived) TrackSelfIcons.Unarchive else TrackSelfIcons.Archive,
                                        contentDescription = if (entity.isArchived) "Désarchiver" else "Archiver",
                                        tint = if (entity.isArchived) colors.accent else colors.textSecondary
                                    )
                                }
                                IconButton(
                                    enabled = !isSaving,
                                    onClick = { showDeleteConfirm = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Supprimer",
                                        tint = colors.coral
                                    )
                                }
                            }
                        }
                    } else null
                )
            }

            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la séance (ex: Upper A, Push, Legs...)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) activeKeypadTarget = null },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
            }

            // --- SECTION 1: EXERCICES DE MUSCULATION ---
            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("EXERCICES (${strengthDrafts.size})")
                    if (strengthDrafts.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.cardElevated)
                                .clickable {
                                    activeKeypadTarget = null
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    showReorderDialog = true
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.SwapVert,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Réorganiser",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = strengthDrafts,
                key = { _, item -> "strength_${item.localKey}" }
            ) { index, draft ->
                TrackSelfCard(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(durationMillis = 200),
                            fadeOutSpec = tween(durationMillis = 160),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .animateContentSize(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        ),
                    borderColor = colors.border,
                    borderWidth = 1.dp,
                    contentPadding = PaddingValues(15.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = draft.exerciseName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = draft.muscleGroup,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }

                        IconButton(
                            onClick = {
                                activeKeypadTarget = null
                                val liveIdx = strengthDrafts.indexOfFirst { it.localKey == draft.localKey }
                                if (liveIdx in strengthDrafts.indices) {
                                    strengthDrafts.removeAt(liveIdx)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, "Retirer", tint = colors.coral, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    val repsList = currentPerSetReps(draft)
                    val repSummary = formatRepTargetSummary(serializePerSetReps(repsList, draft.targetSets))

                    // Row 1: Séries stepper + résumé dynamique
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Séries", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val stepperInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .pressScale(pressedScale = 0.92f, interactionSource = stepperInteraction)
                                        .clip(CircleShape)
                                        .background(colors.cardElevated)
                                        .clickable(
                                            interactionSource = stepperInteraction,
                                            indication = LocalIndication.current
                                        ) {
                                            if (draft.targetSets > 1) {
                                                val nextSets = draft.targetSets - 1
                                                val nextReps = repsList.take(nextSets)
                                                val currentTarget = activeKeypadTarget
                                                if (currentTarget is TemplateKeypadTarget.StrengthSetReps &&
                                                    currentTarget.exerciseIndex == index &&
                                                    currentTarget.setIndex >= nextSets
                                                ) {
                                                    activeKeypadTarget = null
                                                }
                                                val liveIdx = strengthDrafts.indexOfFirst { it.localKey == draft.localKey }
                                                if (liveIdx in strengthDrafts.indices) {
                                                    val current = strengthDrafts[liveIdx]
                                                    strengthDrafts[liveIdx] = current.copy(
                                                        targetSets = nextSets,
                                                        perSetReps = nextReps,
                                                        targetRepRange = serializePerSetReps(nextReps, nextSets)
                                                    )
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(TrackSelfIcons.Remove, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }
                                AnimatedContent(
                                    targetState = draft.targetSets,
                                    transitionSpec = {
                                        val dir = if (targetState > initialState) 1 else -1
                                        (slideInVertically(tween(160, easing = FastOutSlowInEasing)) { dir * it } + fadeIn(tween(140))) togetherWith
                                            (slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -dir * it } + fadeOut(tween(120)))
                                    },
                                    label = "setCountRoll"
                                ) { setsCount ->
                                    Text(
                                        text = "$setsCount",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.textPrimary
                                    )
                                }
                                val plusInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .pressScale(pressedScale = 0.92f, interactionSource = plusInteraction)
                                        .clip(CircleShape)
                                        .background(colors.cardElevated)
                                        .clickable(
                                            interactionSource = plusInteraction,
                                            indication = LocalIndication.current
                                        ) {
                                            if (draft.targetSets < 12) {
                                                val nextSets = draft.targetSets + 1
                                                val lastVal = repsList.lastOrNull()?.takeIf { it.isNotBlank() } ?: "10"
                                                val nextReps = repsList + lastVal
                                                val liveIdx = strengthDrafts.indexOfFirst { it.localKey == draft.localKey }
                                                if (liveIdx in strengthDrafts.indices) {
                                                    val current = strengthDrafts[liveIdx]
                                                    strengthDrafts[liveIdx] = current.copy(
                                                        targetSets = nextSets,
                                                        perSetReps = nextReps,
                                                        targetRepRange = serializePerSetReps(nextReps, nextSets)
                                                    )
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = "${draft.targetSets} × $repSummary",
                            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                            label = "repSummaryFade"
                        ) { summaryText ->
                            Text(
                                text = summaryText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Grille 2 colonnes de reps par série
                    Text("Reps par série", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0 until draft.targetSets).chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { setIdx ->
                                    TrackSelfNumericField(
                                        label = "Série ${setIdx + 1}",
                                        value = repsList.getOrElse(setIdx) { "" },
                                        placeholder = "10",
                                        suffix = "reps",
                                        isSelected = activeKeypadTarget == TemplateKeypadTarget.StrengthSetReps(index, setIdx),
                                        onClick = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            activeKeypadTarget = TemplateKeypadTarget.StrengthSetReps(index, setIdx)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Row 2: Temps de repos via boutons presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = TrackSelfIcons.Timer,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Temps de repos",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        AnimatedContent(
                            targetState = FormatUtils.formatRestDuration(draft.restSeconds),
                            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                            label = "restDurationFade"
                        ) { restLabel ->
                            Text(
                                text = restLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(restTimePresets) { (seconds, label) ->
                            val selected = draft.restSeconds == seconds
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) colors.accent else colors.cardElevated,
                                animationSpec = tween(durationMillis = 180),
                                label = "restPillBg"
                            )
                            val pillText by animateColorAsState(
                                targetValue = if (selected) colors.onAccent else colors.textSecondary,
                                animationSpec = tween(durationMillis = 180),
                                label = "restPillText"
                            )
                            val pillInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .pressScale(pressedScale = 0.96f, interactionSource = pillInteraction)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(pillBg)
                                    .clickable(
                                        interactionSource = pillInteraction,
                                        indication = LocalIndication.current
                                    ) {
                                        val liveIdx = strengthDrafts.indexOfFirst { it.localKey == draft.localKey }
                                        if (liveIdx in strengthDrafts.indices) {
                                            strengthDrafts[liveIdx] = strengthDrafts[liveIdx].copy(restSeconds = seconds)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = pillText
                                )
                            }
                        }
                    }
                }
            }

            item {
                TrackSelfCard(
                    onClick = { showStrengthPicker = true },
                    borderColor = colors.accent.copy(alpha = 0.5f),
                    contentPadding = PaddingValues(15.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.accent)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ajouter un exercice",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.accent
                        )
                    }
                }
            }

            // --- SECTION 2: CARDIO (SÉPARÉE) ---
            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("CARDIO (${cardioDrafts.size})")
                    if (cardioDrafts.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.cardElevated)
                                .clickable {
                                    activeKeypadTarget = null
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    showReorderDialog = true
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.SwapVert,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Réorganiser",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = cardioDrafts,
                key = { _, item -> "cardio_${item.localKey}" }
            ) { index, cardio ->
                TrackSelfCard(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(durationMillis = 200),
                            fadeOutSpec = tween(durationMillis = 160),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .animateContentSize(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        ),
                    borderColor = colors.emerald.copy(alpha = 0.35f),
                    borderWidth = 1.dp,
                    contentPadding = PaddingValues(15.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = TrackSelfIcons.DirectionsWalk,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cardio.exerciseName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Cardio",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.emerald
                            )
                        }
                        IconButton(
                            onClick = {
                                activeKeypadTarget = null
                                val liveIdx = cardioDrafts.indexOfFirst { it.localKey == cardio.localKey }
                                if (liveIdx in cardioDrafts.indices) {
                                    cardioDrafts.removeAt(liveIdx)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, "Retirer", tint = colors.coral, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Text("Durée cible", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(cardioDurationPresets) { preset ->
                            val selected = cardio.targetRepRange.equals(preset, ignoreCase = true)
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) colors.emerald else colors.cardElevated,
                                animationSpec = tween(durationMillis = 180),
                                label = "cardioPillBg"
                            )
                            val pillText by animateColorAsState(
                                targetValue = if (selected) colors.onSecondary else colors.textSecondary,
                                animationSpec = tween(durationMillis = 180),
                                label = "cardioPillText"
                            )
                            val pillInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .pressScale(pressedScale = 0.96f, interactionSource = pillInteraction)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(pillBg)
                                    .clickable(
                                        interactionSource = pillInteraction,
                                        indication = LocalIndication.current
                                    ) {
                                        activeKeypadTarget = null
                                        val liveIdx = cardioDrafts.indexOfFirst { it.localKey == cardio.localKey }
                                        if (liveIdx in cardioDrafts.indices) {
                                            cardioDrafts[liveIdx] = cardioDrafts[liveIdx].copy(targetRepRange = preset)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = pillText
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    TrackSelfNumericField(
                        label = "Durée (min)",
                        value = extractCardioMinutesDigits(cardio.targetRepRange),
                        placeholder = "15",
                        suffix = "min",
                        isSelected = activeKeypadTarget == TemplateKeypadTarget.CardioDuration(index),
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            activeKeypadTarget = TemplateKeypadTarget.CardioDuration(index)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = cardio.note,
                        onValueChange = { newNote ->
                            val liveIdx = cardioDrafts.indexOfFirst { it.localKey == cardio.localKey }
                            if (liveIdx in cardioDrafts.indices) {
                                cardioDrafts[liveIdx] = cardioDrafts[liveIdx].copy(note = newNote)
                            }
                        },
                        label = { Text("Note (pente, vitesse, sensations...)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (it.isFocused) activeKeypadTarget = null },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.emerald,
                            unfocusedBorderColor = colors.border,
                            focusedContainerColor = colors.cardElevated,
                            unfocusedContainerColor = colors.cardElevated,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )
                }
            }

            item {
                TrackSelfCard(
                    onClick = { showCardioPicker = true },
                    borderColor = colors.emerald.copy(alpha = 0.5f),
                    contentPadding = PaddingValues(15.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.emerald)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ajouter un cardio",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.emerald
                        )
                    }
                }
            }
        }
        }

        ExerciseReorderOverlay(
            visible = showReorderDialog,
            strengthItems = strengthDrafts.map { draft ->
                val seriesLabel = if (draft.targetSets > 1) "${draft.targetSets} séries" else "1 série"
                ReorderableExerciseItem(
                    key = draft.localKey,
                    name = draft.exerciseName,
                    isCardio = false,
                    badge = seriesLabel
                )
            },
            cardioItems = cardioDrafts.map { draft ->
                ReorderableExerciseItem(
                    key = draft.localKey,
                    name = draft.exerciseName,
                    isCardio = true,
                    badge = draft.targetRepRange.ifBlank { "15 min" }
                )
            },
            onDismiss = { showReorderDialog = false },
            onConfirm = { orderedStrengthKeys, orderedCardioKeys ->
                val strengthByKey = strengthDrafts.associateBy { it.localKey }
                val cardioByKey = cardioDrafts.associateBy { it.localKey }
                val newStrength = orderedStrengthKeys.mapNotNull { key -> strengthByKey[key] }
                val newCardio = orderedCardioKeys.mapNotNull { key -> cardioByKey[key] }
                if (newStrength.size == strengthDrafts.size) {
                    strengthDrafts.clear()
                    strengthDrafts.addAll(newStrength)
                }
                if (newCardio.size == cardioDrafts.size) {
                    cardioDrafts.clear()
                    cardioDrafts.addAll(newCardio)
                }
                showReorderDialog = false
            }
        )
    }

    // Picker for STRENGTH exercises (excludes Cardio)
    if (showStrengthPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var search by remember { mutableStateOf("") }
        var selectedMuscle by remember { mutableStateOf("Tous") }
        val strengthMuscles = remember {
            listOf("Tous") + ExerciseSeedData.muscleGroups.filter { it != "Cardio" }
        }

        val filtered = remember(allExercises, search, selectedMuscle) {
            allExercises
                .filter { ex ->
                    !ex.isCardio &&
                        (selectedMuscle == "Tous" || ex.muscleGroup == selectedMuscle) &&
                        (search.isBlank() || ex.name.contains(search, ignoreCase = true))
                }
                .distinctBy { it.name.trim().lowercase() to it.muscleGroup.trim().lowercase() }
        }

        ModalBottomSheet(
            onDismissRequest = { showStrengthPicker = false },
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
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Rechercher un exercice...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = colors.textMuted) },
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
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(strengthMuscles) { muscle ->
                        PillFilterChip(
                            label = muscle,
                            selected = selectedMuscle == muscle,
                            onClick = { selectedMuscle = muscle }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { ex ->
                        TrackSelfCard(
                            onClick = {
                                strengthDrafts.add(
                                    TemplateExerciseDraft(
                                        exerciseId = ex.id,
                                        exerciseName = ex.name,
                                        muscleGroup = ex.muscleGroup,
                                        isCardio = false,
                                        targetSets = 3,
                                        targetRepRange = "10,10,10",
                                        perSetReps = listOf("10", "10", "10"),
                                        restSeconds = 150,
                                        localKey = allocateDraftKey()
                                    )
                                )
                                showStrengthPicker = false
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text(ex.muscleGroup, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                Icon(Icons.Rounded.Add, null, tint = colors.accent)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Picker for CARDIO activities only
    if (showCardioPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val cardioOptions = remember(allExercises) {
            allExercises
                .filter { it.isCardio || it.muscleGroup == "Cardio" }
                .distinctBy { it.name.trim().lowercase() }
        }

        ModalBottomSheet(
            onDismissRequest = { showCardioPicker = false },
            sheetState = sheetState,
            containerColor = colors.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "AJOUTER UN CARDIO",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tu peux aussi créer d'autres activités Cardio dans Profil → Exercices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(14.dp))
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(cardioOptions, key = { it.id }) { ex ->
                        val cardioCfg = ExerciseSeedData.parseCardioConfig(ex.subMuscle)
                        TrackSelfCard(
                            onClick = {
                                cardioDrafts.add(
                                    TemplateExerciseDraft(
                                        exerciseId = ex.id,
                                        exerciseName = ex.name,
                                        muscleGroup = "Cardio",
                                        isCardio = true,
                                        targetSets = 1,
                                        targetRepRange = cardioCfg.durationMinutes?.let { "$it min" } ?: "15 min",
                                        restSeconds = 0,
                                        note = ex.lastNote,
                                        localKey = allocateDraftKey()
                                    )
                                )
                                showCardioPicker = false
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = TrackSelfIcons.DirectionsWalk,
                                    contentDescription = null,
                                    tint = colors.emerald,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary
                                    )
                                    if (ex.subMuscle.isNotBlank()) {
                                        Text(
                                            text = ex.subMuscle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                Icon(Icons.Rounded.Add, null, tint = colors.emerald)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showArchiveConfirm && loadedTemplateEntity != null) {
        val entity = loadedTemplateEntity!!
        AlertDialog(
            onDismissRequest = { if (!isSaving) showArchiveConfirm = false },
            containerColor = colors.card,
            title = { Text("Archiver cette séance ?", color = colors.textPrimary) },
            text = {
                Text(
                    "Cette séance sera masquée de tes séances actives et du volume semaine, tout en conservant tout ton historique et tes statistiques. Tu pourras la restaurer à tout moment.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@TextButton
                        isSaving = true
                        scope.launch {
                            try {
                                repository.setTemplateArchived(entity.id, true)
                                showArchiveConfirm = false
                                onDone()
                            } catch (e: Exception) {
                                isSaving = false
                                throw e
                            }
                        }
                    }
                ) {
                    Text("Archiver", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }

    if (showDeleteConfirm && loadedTemplateEntity != null) {
        val entity = loadedTemplateEntity!!
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            containerColor = colors.card,
            title = { Text("Supprimer cette séance ?", color = colors.textPrimary) },
            text = {
                Text(
                    "Il est préférable d'archiver les séances que tu as déjà effectuées : si tu la supprimes, elles ne seront plus comptabilisées dans ton historique des séances ni dans tes statistiques.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!entity.isArchived) {
                        TextButton(
                            enabled = !isSaving,
                            onClick = {
                                if (isSaving) return@TextButton
                                isSaving = true
                                scope.launch {
                                    try {
                                        repository.setTemplateArchived(entity.id, true)
                                        showDeleteConfirm = false
                                        onDone()
                                    } catch (e: Exception) {
                                        isSaving = false
                                        throw e
                                    }
                                }
                            }
                        ) {
                            Text("Archiver", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(
                        enabled = !isSaving,
                        onClick = {
                            if (isSaving) return@TextButton
                            isSaving = true
                            scope.launch {
                                try {
                                    repository.deleteTemplate(entity)
                                    showDeleteConfirm = false
                                    onDone()
                                } catch (e: Exception) {
                                    isSaving = false
                                    throw e
                                }
                            }
                        }
                    ) {
                        Text("Supprimer", color = colors.coral, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }
}
