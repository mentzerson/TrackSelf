package com.trackself.app.ui.seance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackself.app.data.db.ExerciseEntity
import com.trackself.app.data.db.ExerciseSeedData
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfIcons
import com.trackself.app.ui.profil.ExerciseDialog
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import kotlinx.coroutines.launch

/**
 * Mid-workout exercise picker, with inline creation. A null [replacedBlock] adds an exercise or a
 * cardio; otherwise only exercises of the same type are offered, since a block keeps its targets
 * and rest time, which mean nothing for the other type.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExercisePickerSheet(
    replacedBlock: ActiveExerciseBlock?,
    allExercises: List<ExerciseEntity>,
    repository: TrackSelfRepository,
    onDismiss: () -> Unit,
    onSelectExercise: (ExerciseEntity) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val cardioOnly = replacedBlock?.isCardio

    var search by remember { mutableStateOf("") }
    var showCreateForm by remember { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }
    val categories = remember(cardioOnly) {
        when (cardioOnly) {
            true -> emptyList()
            false -> listOf(PICKER_ALL) + ExerciseSeedData.muscleGroups
            null -> listOf(PICKER_ALL, PICKER_CARDIO) + ExerciseSeedData.muscleGroups
        }
    }
    var category by remember(replacedBlock?.templateExerciseId) {
        mutableStateOf(replacedBlock?.muscleGroup?.takeIf { it in categories } ?: PICKER_ALL)
    }
    val filtered = remember(allExercises, search, category, cardioOnly) {
        filterPickerExercises(allExercises, search, category, cardioOnly)
    }

    fun openCreateForm() {
        focusManager.clearFocus()
        showCreateForm = true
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (replacedBlock != null) "CHANGER D'EXERCICE" else "AJOUTER À LA SÉANCE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentSoft)
                        .clickable(onClickLabel = "Créer un exercice") { openCreateForm() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, null, tint = colors.accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Créer",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            }
            if (replacedBlock != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Remplacer « ${replacedBlock.exerciseName} » pour cette séance",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
            if (categories.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { option ->
                        PillFilterChip(
                            label = option,
                            selected = category == option,
                            onClick = { category = option }
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.height(420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filtered.isEmpty()) {
                    item(key = "empty_search") {
                        EmptyPickerCard(
                            search = search.trim(),
                            category = category.takeIf { it != PICKER_ALL && categories.isNotEmpty() },
                            onCreate = { openCreateForm() }
                        )
                    }
                }
                items(filtered, key = { it.id }) { ex ->
                    PickerExerciseCard(
                        exercise = ex,
                        isReplacing = replacedBlock != null,
                        isCurrent = ex.id == replacedBlock?.exerciseId,
                        onClick = { onSelectExercise(ex) }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCreateForm) {
        val initialMuscle = category.takeIf { it in ExerciseSeedData.muscleGroups }
            ?: ExerciseSeedData.muscleGroups.first()
        ExerciseDialog(
            title = "Nouvel exercice",
            initialName = search.trim(),
            initialIsCardio = cardioOnly ?: (category == PICKER_CARDIO),
            initialMuscle = initialMuscle,
            initialSubMuscles = ExerciseSeedData.subMusclesForGroup(initialMuscle).take(1),
            initialCardioZone = null,
            initialCardioDurationMinutes = null,
            showDelete = false,
            isCategoryLocked = cardioOnly != null,
            onDismiss = { showCreateForm = false },
            onSave = { name, isCardio, muscle, subMuscles, cardioZone, cardioDurationMinutes ->
                when (val check = checkNewExercise(name, isCardio, muscle, allExercises)) {
                    NewExerciseCheck.BlankName -> Unit
                    is NewExerciseCheck.Existing -> onSelectExercise(check.exercise)
                    is NewExerciseCheck.Valid -> if (!isCreating) {
                        isCreating = true
                        scope.launch {
                            try {
                                val id = repository.addExercise(
                                    name = check.name,
                                    muscleGroup = check.muscleGroup,
                                    subMuscle = if (isCardio) {
                                        ExerciseSeedData.formatCardioConfig(cardioZone, cardioDurationMinutes)
                                    } else {
                                        ExerciseSeedData.formatSubMuscles(subMuscles)
                                    },
                                    isCardio = isCardio
                                )
                                repository.getExercise(id)?.let(onSelectExercise)
                            } finally {
                                isCreating = false
                            }
                        }
                    }
                }
            },
            onDelete = {}
        )
    }
}

@Composable
private fun EmptyPickerCard(
    search: String,
    category: String?,
    onCreate: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    TrackSelfCard(
        onClick = onCreate,
        borderColor = colors.accent.copy(alpha = 0.5f),
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = if (category != null) "Aucun résultat dans « $category »" else "Aucun exercice trouvé",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (search.isEmpty()) "Créer un exercice" else "Créer « $search »",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PickerExerciseCard(
    exercise: ExerciseEntity,
    isReplacing: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val isCardio = exercise.isCardioExercise
    TrackSelfCard(
        onClick = onClick,
        borderColor = if (isCurrent) colors.accent.copy(alpha = 0.6f) else colors.border,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isCardio) {
                Icon(
                    imageVector = TrackSelfIcons.DirectionsWalk,
                    contentDescription = null,
                    tint = colors.emerald,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                Text(
                    text = if (isCardio) {
                        listOf("Cardio", exercise.subMuscle.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
                    } else {
                        exercise.muscleGroup
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.accentSoft)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Actuel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            } else {
                Icon(
                    imageVector = if (isReplacing) TrackSelfIcons.SwapHoriz else Icons.Rounded.Add,
                    contentDescription = "Choisir ${exercise.name}",
                    tint = if (isCardio) colors.emerald else colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
