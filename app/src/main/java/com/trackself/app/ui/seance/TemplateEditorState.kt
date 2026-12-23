package com.trackself.app.ui.seance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackself.app.data.db.WorkoutTemplateEntity
import com.trackself.app.data.repository.TemplateExerciseDraft
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.util.parsePerSetReps
import com.trackself.app.util.serializePerSetReps
import kotlinx.coroutines.launch

/** What the editor saves, in a form where undoing a change by hand gives back an equal value. */
internal data class TemplateEditorSnapshot(
    val name: String,
    val strength: List<Exercise>,
    val cardio: List<Exercise>
) {
    data class Exercise(
        val exerciseId: Long,
        val targetSets: Int,
        val target: String,
        val restSeconds: Int,
        val note: String
    )
}

internal fun templateEditorSnapshot(
    name: String,
    strength: List<TemplateExerciseDraft>,
    cardio: List<TemplateExerciseDraft>
): TemplateEditorSnapshot = TemplateEditorSnapshot(
    name = name.trim(),
    strength = strength.map { it.toSnapshot() },
    cardio = cardio.map { it.toSnapshot() }
)

private fun TemplateExerciseDraft.toSnapshot() = TemplateEditorSnapshot.Exercise(
    exerciseId = exerciseId,
    targetSets = targetSets,
    target = if (isCardio) targetRepRange.trim() else serializePerSetReps(resolvedPerSetReps(), targetSets),
    restSeconds = restSeconds,
    note = note.trim()
)

internal fun TemplateExerciseDraft.resolvedPerSetReps(): List<String> =
    if (perSetReps.size == targetSets) perSetReps else parsePerSetReps(targetRepRange, targetSets)

/** @param initial null until the template is loaded: there is nothing to lose yet. */
internal fun hasUnsavedChanges(initial: TemplateEditorSnapshot?, current: TemplateEditorSnapshot): Boolean =
    initial != null && initial != current

/** Survives rotations and theme changes, unlike the composition. */
internal class TemplateEditorViewModel : ViewModel() {
    var name by mutableStateOf("")
    val strengthDrafts = mutableStateListOf<TemplateExerciseDraft>()
    val cardioDrafts = mutableStateListOf<TemplateExerciseDraft>()
    var loadedTemplate by mutableStateOf<WorkoutTemplateEntity?>(null)
        private set
    var isLoaded by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    /** The work asked by the user is done: the screen can close. */
    var isDone by mutableStateOf(false)
        private set

    private var initialSnapshot by mutableStateOf<TemplateEditorSnapshot?>(null)
    private var nextDraftKey = 1L

    val hasUnsavedChanges: Boolean
        get() = hasUnsavedChanges(initialSnapshot, templateEditorSnapshot(name, strengthDrafts, cardioDrafts))

    fun allocateDraftKey(): Long = nextDraftKey++

    /** Only the first call loads: a rotation must never overwrite the edits in progress. */
    suspend fun loadIfNeeded(templateId: Long?, repository: TrackSelfRepository) {
        if (isLoaded) return
        val loaded = templateId?.takeIf { it > 0L }?.let { repository.getTemplate(it) }
        if (loaded != null) {
            loadedTemplate = loaded.template
            name = loaded.template.name
            val (cardio, strength) = loaded.items
                .sortedBy { it.link.sortOrder }
                .map { item ->
                    TemplateExerciseDraft(
                        exerciseId = item.exercise.id,
                        exerciseName = item.exercise.name,
                        muscleGroup = item.exercise.muscleGroup,
                        isCardio = item.exercise.isCardio,
                        targetSets = item.link.targetSets,
                        targetRepRange = item.link.targetRepRange,
                        perSetReps = if (item.exercise.isCardio) {
                            emptyList()
                        } else {
                            parsePerSetReps(item.link.targetRepRange, item.link.targetSets)
                        },
                        restSeconds = item.link.restSeconds,
                        note = item.exercise.lastNote,
                        localKey = allocateDraftKey()
                    )
                }
                .partition { it.isCardio }
            strengthDrafts.addAll(strength)
            cardioDrafts.addAll(cardio)
        }
        initialSnapshot = templateEditorSnapshot(name, strengthDrafts, cardioDrafts)
        isLoaded = true
    }

    /** Runs outside the composition, so that a rotation cannot interrupt a save. */
    fun runThenClose(action: suspend () -> Unit) {
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            try {
                action()
                isDone = true
            } catch (e: Exception) {
                isSaving = false
                throw e
            }
        }
    }
}
