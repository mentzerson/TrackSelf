package com.trackself.app.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The draft on disk. Blocking: only [ActiveWorkoutDraftStore] calls it, from a single coroutine. */
internal class ActiveWorkoutDraftFile(private val file: File) {
    private val tempFile = File(file.path + ".tmp")

    /** An unreadable draft is deleted, so it can neither crash nor come back. */
    fun read(): ActiveWorkoutDraft? {
        val text = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull() ?: return null
        return ActiveWorkoutDraftCodec.decode(text).also { if (it == null) delete() }
    }

    /** Written aside then moved: a kill in the middle leaves the previous draft intact. */
    fun write(draft: ActiveWorkoutDraft): Boolean = runCatching {
        file.parentFile?.mkdirs()
        FileOutputStream(tempFile).use { output ->
            output.write(ActiveWorkoutDraftCodec.encode(draft).toByteArray())
            output.fd.sync()
        }
        Files.move(
            tempFile.toPath(),
            file.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING
        )
    }.isSuccess

    fun delete() {
        runCatching { tempFile.delete() }
        runCatching { file.delete() }
    }
}

sealed interface WorkoutDraftState {
    /** The file has not been read yet. */
    data object Loading : WorkoutDraftState
    data class Ready(val draft: ActiveWorkoutDraft?) : WorkoutDraftState
}

/**
 * Draft of the workout in progress. The memory state is the truth, and a single coroutine copies the
 * latest one to disk: writes can neither overlap nor bring back a draft that was cleared.
 *
 * It lives in filesDir, outside Room and the JSON backups. [save] and [clear] are called from the
 * main thread and never block it.
 */
class ActiveWorkoutDraftStore(file: File, private val scope: CoroutineScope) {
    private val draftFile = ActiveWorkoutDraftFile(file)
    private val writeRequests = Channel<Unit>(Channel.CONFLATED)
    private var pendingWrite: Job? = null

    private val _state = MutableStateFlow<WorkoutDraftState>(WorkoutDraftState.Loading)
    val state: StateFlow<WorkoutDraftState> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            var onDisk = draftFile.read()
            _state.compareAndSet(WorkoutDraftState.Loading, WorkoutDraftState.Ready(onDisk))
            for (request in writeRequests) {
                val latest = (_state.value as? WorkoutDraftState.Ready)?.draft
                if (latest == null) {
                    draftFile.delete()
                    onDisk = null
                } else if (latest != onDisk && draftFile.write(latest)) {
                    onDisk = latest
                }
            }
        }
    }

    /** Null while loading too: use [awaitDraft] when the difference matters. */
    val currentDraft: ActiveWorkoutDraft?
        get() = (_state.value as? WorkoutDraftState.Ready)?.draft

    suspend fun awaitDraft(): ActiveWorkoutDraft? =
        _state.filterIsInstance<WorkoutDraftState.Ready>().first().draft

    /** @param immediate false while typing, to write once the user pauses. */
    fun save(draft: ActiveWorkoutDraft, immediate: Boolean) {
        _state.value = WorkoutDraftState.Ready(draft)
        pendingWrite?.cancel()
        if (immediate) {
            writeRequests.trySend(Unit)
        } else {
            pendingWrite = scope.launch {
                delay(TYPING_DEBOUNCE_MS)
                writeRequests.trySend(Unit)
            }
        }
    }

    fun clear() {
        pendingWrite?.cancel()
        _state.value = WorkoutDraftState.Ready(null)
        writeRequests.trySend(Unit)
    }

    companion object {
        const val FILE_NAME = "active_workout_draft.json"
        private const val TYPING_DEBOUNCE_MS = 400L
    }
}
