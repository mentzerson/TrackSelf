package com.trackself.app.ui.profil

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfNumericField
import com.trackself.app.ui.components.TrackSelfNumericKeypadOverlay
import com.trackself.app.ui.components.applyNumericKeypadBackspace
import com.trackself.app.ui.components.applyNumericKeypadInput
import com.trackself.app.ui.components.applyNumericKeypadStep
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import kotlinx.coroutines.launch

/**
 * Exercise Library matching Screenshots 124729 through 124902:
 * - Header EXERCICES + count + "+ Nouveau" electric violet button
 * - Search bar + horizontal muscle filter chips
 * - Collapsible muscle group cards with BASE badge & edit pencil
 */
@Composable
fun ExerciseLibraryScreen(
    exercises: List<ExerciseEntity>,
    repository: TrackSelfRepository,
    onBack: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val scope = rememberCoroutineScope()

    var search by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf("Tous") }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var pendingDeletion by remember { mutableStateOf<ExerciseDeletion?>(null) }

    val muscleChips = remember { listOf("Tous") + ExerciseSeedData.muscleGroups + listOf("Cardio") }

    val filtered = remember(exercises, search, selectedMuscle) {
        exercises.filter { ex ->
            val isCardioEx = ex.isCardio || ex.muscleGroup == "Cardio"
            val effectiveSubMuscles = if (isCardioEx) {
                emptyList()
            } else {
                ExerciseSeedData.effectiveSubMusclesFor(ex.name, ex.muscleGroup, ex.subMuscle)
            }
            val matchesMuscle = when (selectedMuscle) {
                "Tous" -> true
                "Cardio" -> isCardioEx
                else -> !isCardioEx && ex.muscleGroup == selectedMuscle
            }
            val matchesSearch = search.isBlank() ||
                ex.name.contains(search, ignoreCase = true) ||
                ex.muscleGroup.contains(search, ignoreCase = true) ||
                (isCardioEx && ex.subMuscle.contains(search, ignoreCase = true)) ||
                effectiveSubMuscles.any { it.contains(search, ignoreCase = true) }
            matchesMuscle && matchesSearch
        }
    }

    val grouped = remember(filtered) {
        val map = filtered.groupBy { if (it.isCardio || it.muscleGroup == "Cardio") "Cardio" else it.muscleGroup }
        val order = ExerciseSeedData.muscleGroups + "Cardio"
        map.entries.sortedBy { (group, _) ->
            val idx = order.indexOf(group)
            if (idx >= 0) idx else 999
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "EXERCICES",
                subtitle = "${exercises.size} exercices",
                onBack = onBack,
                trailing = {
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nouveau", color = colors.onAccent, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // Search input
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Rechercher un exercice...", color = colors.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = colors.textMuted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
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

        // Muscle group filter pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(muscleChips) { muscle ->
                    PillFilterChip(
                        label = muscle,
                        selected = selectedMuscle == muscle,
                        onClick = {
                            selectedMuscle = muscle
                            if (muscle != "Tous") {
                                expandedGroups[muscle] = true
                            }
                        }
                    )
                }
            }
        }

        // Grouped muscle cards
        items(grouped, key = { it.key }) { (muscle, list) ->
            val isExpanded = expandedGroups[muscle] ?: (selectedMuscle != "Tous" || search.isNotBlank())

            TrackSelfCard(contentPadding = PaddingValues(0.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedGroups[muscle] = !isExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isCardioGroup = muscle == "Cardio"
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                when {
                                    isCardioGroup -> colors.emeraldSoft
                                    isExpanded -> colors.accentSoft
                                    else -> colors.cardElevated
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCardioGroup) TrackSelfIcons.DirectionsWalk else TrackSelfIcons.FitnessCenter,
                            contentDescription = null,
                            tint = when {
                                isCardioGroup -> colors.emerald
                                isExpanded -> colors.accent
                                else -> colors.textSecondary
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = muscle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${list.size}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textSecondary
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column {
                        list.forEach { ex ->
                            val isCardioEx = ex.isCardio || ex.muscleGroup == "Cardio"
                            val effectiveSubMuscleText = if (isCardioEx) {
                                ex.subMuscle.trim()
                            } else {
                                ExerciseSeedData.formatSubMusclesDisplay(
                                    ExerciseSeedData.effectiveSubMusclesFor(
                                        ex.name,
                                        ex.muscleGroup,
                                        ex.subMuscle
                                    )
                                )
                            }
                            HorizontalDivider(color = colors.border)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingExercise = ex }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (effectiveSubMuscleText.isNotBlank()) {
                                        Text(
                                            text = effectiveSubMuscleText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (ex.isBase) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "BASE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.cardElevated)
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                IconButton(
                                    onClick = { editingExercise = ex },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, "Modifier", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Exercise Dialog
    if (showCreateDialog) {
        val startAsCardio = selectedMuscle == "Cardio"
        val initialMuscle = if (selectedMuscle != "Tous" && selectedMuscle != "Cardio") {
            selectedMuscle
        } else {
            ExerciseSeedData.muscleGroups.first()
        }
        val initialSubMuscles = ExerciseSeedData.subMusclesForGroup(initialMuscle)
            .firstOrNull()
            ?.let(::listOf)
            ?: emptyList()
        ExerciseDialog(
            title = "Nouvel exercice",
            initialName = "",
            initialIsCardio = startAsCardio,
            initialMuscle = initialMuscle,
            initialSubMuscles = initialSubMuscles,
            initialCardioZone = null,
            initialCardioDurationMinutes = null,
            showDelete = false,
            onDismiss = { showCreateDialog = false },
            onSave = { name, isCardio, muscle, subMuscles, cardioZone, cardioDurationMinutes ->
                scope.launch {
                    val savedMuscle = if (isCardio) "Cardio" else muscle
                    val savedSubMuscle = if (isCardio) {
                        ExerciseSeedData.formatCardioConfig(cardioZone, cardioDurationMinutes)
                    } else {
                        ExerciseSeedData.formatSubMuscles(subMuscles)
                    }
                    repository.addExercise(name, savedMuscle, savedSubMuscle, isCardio = isCardio)
                    showCreateDialog = false
                }
            },
            onDelete = {}
        )
    }

    // Edit Exercise Dialog
    editingExercise?.let { target ->
        val targetIsCardio = target.isCardio || target.muscleGroup == "Cardio"
        val cardioCfg = remember(target.id, target.subMuscle) {
            ExerciseSeedData.parseCardioConfig(target.subMuscle)
        }
        val initialMuscle = if (targetIsCardio || target.muscleGroup !in ExerciseSeedData.muscleGroups) {
            ExerciseSeedData.muscleGroups.first()
        } else {
            target.muscleGroup
        }
        val initialSubMuscles = if (targetIsCardio) {
            ExerciseSeedData.subMusclesForGroup(initialMuscle).firstOrNull()?.let(::listOf) ?: emptyList()
        } else {
            ExerciseSeedData.effectiveSubMusclesFor(target.name, initialMuscle, target.subMuscle)
        }
        ExerciseDialog(
            title = "Modifier l'exercice",
            initialName = target.name,
            initialIsCardio = targetIsCardio,
            initialMuscle = initialMuscle,
            initialSubMuscles = initialSubMuscles,
            initialCardioZone = if (targetIsCardio) cardioCfg.zoneId else null,
            initialCardioDurationMinutes = if (targetIsCardio) cardioCfg.durationMinutes else null,
            showDelete = !target.isBase,
            onDismiss = { editingExercise = null },
            onSave = { name, isCardio, muscle, subMuscles, cardioZone, cardioDurationMinutes ->
                scope.launch {
                    val savedMuscle = if (isCardio) "Cardio" else muscle
                    val savedSubMuscle = if (isCardio) {
                        ExerciseSeedData.formatCardioConfig(cardioZone, cardioDurationMinutes)
                    } else {
                        ExerciseSeedData.formatSubMuscles(subMuscles)
                    }
                    repository.updateExercise(
                        target.copy(
                            name = name.trim(),
                            muscleGroup = savedMuscle,
                            subMuscle = savedSubMuscle,
                            isCardio = isCardio
                        )
                    )
                    editingExercise = null
                }
            },
            onDelete = {
                scope.launch {
                    pendingDeletion = ExerciseDeletion(
                        exercise = target,
                        templateNames = repository.getTemplateNamesUsingExercise(target.id)
                    )
                }
            }
        )
    }

    pendingDeletion?.let { deletion ->
        AlertDialog(
            onDismissRequest = { pendingDeletion = null },
            containerColor = colors.card,
            title = { Text("Supprimer « ${deletion.exercise.name} » ?", color = colors.textPrimary) },
            text = { Text(exerciseDeletionMessage(deletion.templateNames), color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeletion = null
                        scope.launch {
                            repository.deleteExercise(deletion.exercise)
                            editingExercise = null
                        }
                    }
                ) {
                    Text("Supprimer", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletion = null }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }
}

private data class ExerciseDeletion(val exercise: ExerciseEntity, val templateNames: List<String>)

internal fun exerciseDeletionMessage(templateNames: List<String>): String {
    val impact = if (templateNames.isEmpty()) {
        "Aucun modèle de séance ne l'utilise."
    } else {
        "Cet exercice sera retiré de : ${templateNames.joinToString(", ")}."
    }
    return "$impact Tes séances déjà enregistrées sont conservées."
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ExerciseDialog(
    title: String,
    initialName: String,
    initialIsCardio: Boolean,
    initialMuscle: String,
    initialSubMuscles: List<String>,
    initialCardioZone: String?,
    initialCardioDurationMinutes: Int?,
    showDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        isCardio: Boolean,
        muscle: String,
        subMuscles: List<String>,
        cardioZone: String?,
        cardioDurationMinutes: Int?
    ) -> Unit,
    onDelete: () -> Unit,
    isCategoryLocked: Boolean = false
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var name by remember { mutableStateOf(initialName) }
    var isCardio by remember { mutableStateOf(initialIsCardio) }
    var muscle by remember { mutableStateOf(initialMuscle) }
    var selectedSubMuscles by remember { mutableStateOf(initialSubMuscles) }
    var selectedCardioZone by remember { mutableStateOf(initialCardioZone) }
    var cardioDurationText by remember { mutableStateOf(initialCardioDurationMinutes?.toString() ?: "") }
    var isDurationKeypadOpen by remember { mutableStateOf(false) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = colors.textPrimary
                    )
                    if (showDelete) {
                        TextButton(onClick = onDelete) {
                            Text("Supprimer", color = colors.coral)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isCardio) "Nom de l'activité cardio" else "Nom de l'exercice") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) isDurationKeypadOpen = false },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isCardio) colors.emerald else colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.cardElevated,
                        unfocusedContainerColor = colors.cardElevated,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )

                if (!isCategoryLocked) {
                Text(
                    text = "Catégorie",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val muscuSelected = !isCardio
                    val cardioSelected = isCardio
                    val muscuBg by animateColorAsState(
                        targetValue = if (muscuSelected) colors.accentSoft else colors.cardElevated,
                        animationSpec = tween(durationMillis = 180),
                        label = "muscuBg"
                    )
                    val muscuBorder by animateColorAsState(
                        targetValue = if (muscuSelected) colors.accent else colors.border,
                        animationSpec = tween(durationMillis = 180),
                        label = "muscuBorder"
                    )
                    val muscuContent by animateColorAsState(
                        targetValue = if (muscuSelected) colors.accent else colors.textSecondary,
                        animationSpec = tween(durationMillis = 180),
                        label = "muscuContent"
                    )
                    val cardioBg by animateColorAsState(
                        targetValue = if (cardioSelected) colors.emeraldSoft else colors.cardElevated,
                        animationSpec = tween(durationMillis = 180),
                        label = "cardioBg"
                    )
                    val cardioBorder by animateColorAsState(
                        targetValue = if (cardioSelected) colors.emerald else colors.border,
                        animationSpec = tween(durationMillis = 180),
                        label = "cardioBorder"
                    )
                    val cardioContent by animateColorAsState(
                        targetValue = if (cardioSelected) colors.emerald else colors.textSecondary,
                        animationSpec = tween(durationMillis = 180),
                        label = "cardioContent"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(muscuBg)
                            .border(
                                BorderStroke(1.dp, muscuBorder),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                isCardio = false
                                isDurationKeypadOpen = false
                                if (muscle !in ExerciseSeedData.muscleGroups) {
                                    muscle = ExerciseSeedData.muscleGroups.first()
                                }
                                if (selectedSubMuscles.isEmpty()) {
                                    selectedSubMuscles = ExerciseSeedData.subMusclesForGroup(muscle)
                                        .firstOrNull()?.let(::listOf) ?: emptyList()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.FitnessCenter,
                            contentDescription = null,
                            tint = muscuContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Musculation",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (muscuSelected) FontWeight.Bold else FontWeight.Medium,
                            color = muscuContent,
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardioBg)
                            .border(
                                BorderStroke(1.dp, cardioBorder),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { isCardio = true }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TrackSelfIcons.DirectionsWalk,
                            contentDescription = null,
                            tint = cardioContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Cardio",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (cardioSelected) FontWeight.Bold else FontWeight.Medium,
                            color = cardioContent,
                            maxLines = 1
                        )
                    }
                }
                }

                AnimatedContent(
                    targetState = isCardio,
                    transitionSpec = {
                        val direction = if (targetState) 1 else -1
                        (slideInHorizontally(
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                        ) { fullWidth -> direction * (fullWidth / 8) } + fadeIn(
                            animationSpec = tween(durationMillis = 200)
                        )) togetherWith (slideOutHorizontally(
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                        ) { fullWidth -> -direction * (fullWidth / 8) } + fadeOut(
                            animationSpec = tween(durationMillis = 150)
                        )) using SizeTransform(
                            clip = true,
                            sizeAnimationSpec = { _, _ -> tween(durationMillis = 220, easing = FastOutSlowInEasing) }
                        )
                    },
                    label = "exerciseCategoryContent"
                ) { targetIsCardio ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!targetIsCardio) {
                    Text("Groupe musculaire", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExerciseSeedData.muscleGroups) { g ->
                            PillFilterChip(
                                label = g,
                                selected = muscle == g,
                                onClick = {
                                    muscle = g
                                    val nextOptions = ExerciseSeedData.subMusclesForGroup(g)
                                    val kept = selectedSubMuscles.filter { it in nextOptions }
                                    selectedSubMuscles = kept.ifEmpty {
                                        nextOptions.firstOrNull()?.let(::listOf) ?: emptyList()
                                    }
                                }
                            )
                        }
                    }
                    val baseSubMuscles = ExerciseSeedData.subMusclesForGroup(muscle)
                    if (baseSubMuscles.isNotEmpty()) {
                        val subMuscleOptions = (baseSubMuscles + selectedSubMuscles).distinct()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sous-muscles",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "Plusieurs choix possibles",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subMuscleOptions.forEach { sm ->
                                val isSelected = sm in selectedSubMuscles
                                PillFilterChip(
                                    label = sm,
                                    selected = isSelected,
                                    onClick = {
                                        selectedSubMuscles = if (isSelected) {
                                            if (selectedSubMuscles.size > 1) {
                                                selectedSubMuscles.filterNot { it == sm }
                                            } else {
                                                selectedSubMuscles
                                            }
                                        } else {
                                            selectedSubMuscles + sm
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Cardio: optional duration
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Temps de cardio (min)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "Optionnel",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    TrackSelfNumericField(
                        label = null,
                        value = cardioDurationText,
                        placeholder = "Ex. 20",
                        suffix = "min",
                        isSelected = isDurationKeypadOpen,
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            isDurationKeypadOpen = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(10, 15, 20, 30, 45).forEach { preset ->
                            val isSelected = cardioDurationText.toIntOrNull() == preset
                            PillFilterChip(
                                label = "$preset min",
                                selected = isSelected,
                                onClick = {
                                    cardioDurationText = if (isSelected) "" else preset.toString()
                                }
                            )
                        }
                    }

                    // Cardio: optional heart-rate zone
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zone de cardio",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "Optionnel",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExerciseSeedData.cardioZones.forEach { zone ->
                            val isSelected = selectedCardioZone == zone.id
                            PillFilterChip(
                                label = zone.id,
                                selected = isSelected,
                                onClick = {
                                    selectedCardioZone = if (isSelected) null else zone.id
                                }
                            )
                        }
                    }

                    val activeZoneInfo = ExerciseSeedData.cardioZoneById(selectedCardioZone)
                    if (activeZoneInfo != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.emeraldSoft)
                                .border(
                                    BorderStroke(1.dp, colors.emerald.copy(alpha = 0.5f)),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "${activeZoneInfo.id} · ${activeZoneInfo.name}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.emerald
                            )
                            Text(
                                text = activeZoneInfo.bpmRange,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = activeZoneInfo.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val saveContainerColor by animateColorAsState(
                        targetValue = if (isCardio) colors.emerald else colors.accent,
                        animationSpec = tween(durationMillis = 180),
                        label = "saveContainerColor"
                    )
                    val saveContentColor by animateColorAsState(
                        targetValue = if (isCardio) colors.onSecondary else colors.onAccent,
                        animationSpec = tween(durationMillis = 180),
                        label = "saveContentColor"
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("Annuler", color = colors.textSecondary)
                    }
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onSave(
                                    name,
                                    isCardio,
                                    if (isCardio) "Cardio" else muscle,
                                    if (isCardio) emptyList() else selectedSubMuscles,
                                    if (isCardio) selectedCardioZone else null,
                                    if (isCardio) cardioDurationText.toIntOrNull()?.takeIf { it > 0 } else null
                                )
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = saveContainerColor,
                            contentColor = saveContentColor
                        )
                    ) {
                        Text(
                            text = "ENREGISTRER",
                            fontWeight = FontWeight.Black,
                            color = saveContentColor
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            TrackSelfNumericKeypadOverlay(
                visible = isCardio && isDurationKeypadOpen,
                allowDecimal = false,
                stepDelta = 5.0,
                onDigit = { key ->
                    cardioDurationText = applyNumericKeypadInput(
                        current = cardioDurationText,
                        key = key,
                        allowDecimal = false,
                        maxLength = 3
                    )
                },
                onBackspace = {
                    cardioDurationText = applyNumericKeypadBackspace(cardioDurationText)
                },
                onStep = { delta ->
                    cardioDurationText = applyNumericKeypadStep(
                        current = cardioDurationText,
                        delta = delta,
                        allowDecimal = false,
                        minValue = 0.0,
                        maxValue = 999.0
                    )
                },
                onConfirm = { isDurationKeypadOpen = false },
                onDismiss = { isDurationKeypadOpen = false }
            )
        }
    }
}
