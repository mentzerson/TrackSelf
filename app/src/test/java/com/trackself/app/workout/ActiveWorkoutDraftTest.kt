package com.trackself.app.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ActiveWorkoutDraftTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file by lazy { File(folder.root, ActiveWorkoutDraftStore.FILE_NAME) }

    @After
    fun tearDown() = scope.cancel()

    private fun set(number: Int, weight: String = "", reps: String = "", done: Boolean = false) = DraftSet(
        setNumber = number,
        targetReps = "8-12",
        previousWeight = "80",
        previousReps = "10",
        weightInput = weight,
        repsInput = reps,
        isCompleted = done
    )

    private val draft = ActiveWorkoutDraft(
        templateId = 7L,
        workoutTitle = "Épaules & « dos »",
        startedAtMillis = 1_766_500_000_000L,
        lastActivityAtMillis = 1_766_500_900_000L,
        hasTemplateStructureChanged = true,
        initialItems = listOf(DraftTemplateItem(10L, 1L), DraftTemplateItem(11L, 2L)),
        blocks = listOf(
            DraftBlock(
                blockId = 10L, exerciseId = 1L, isCardio = false, targetReps = "8,10,12", restSeconds = 150,
                note = "Réglage \"4\" \\ siège\nligne 2\tété 💪 \u0001", isReplaced = true,
                sets = listOf(set(1, "82.5", "10", done = true), set(2, "82,5"), set(3))
            ),
            DraftBlock(
                blockId = -1L, exerciseId = 3L, isCardio = true, targetReps = "45 min", restSeconds = 0,
                note = "", isReplaced = false, sets = listOf(set(1, "0", "40", done = true))
            )
        )
    )

    // --- Codec ---

    @Test
    fun templateWorkoutSurvivesARoundTrip() {
        assertEquals(draft, ActiveWorkoutDraftCodec.decode(ActiveWorkoutDraftCodec.encode(draft)))
        assertEquals(2, draft.completedSets)
    }

    @Test
    fun workoutWithoutTemplateOrBlockSurvivesARoundTrip() {
        val ephemeral = draft.copy(
            templateId = null, workoutTitle = "Séance libre", hasTemplateStructureChanged = false,
            initialItems = emptyList(), blocks = emptyList()
        )
        assertEquals(ephemeral, ActiveWorkoutDraftCodec.decode(ActiveWorkoutDraftCodec.encode(ephemeral)))
    }

    @Test
    fun everyTruncationIsRejectedWithoutThrowing() {
        val json = ActiveWorkoutDraftCodec.encode(draft)
        json.indices.forEach { length -> assertNull(ActiveWorkoutDraftCodec.decode(json.take(length))) }
    }

    @Test
    fun corruptOrUnknownContentIsRejectedWithoutThrowing() {
        val json = ActiveWorkoutDraftCodec.encode(draft)
        val newerVersion = json.replace("\"draftVersion\":1", "\"draftVersion\":2")
        assertNotEquals(json, newerVersion)
        val duplicateBlock = ActiveWorkoutDraftCodec.encode(draft.copy(blocks = draft.blocks + draft.blocks))
        listOf(
            newerVersion, duplicateBlock, "$json}", json.replace("\"restSeconds\":150", "\"restSeconds\":\"150\""),
            "", "null", "[]", "{}", "pas du JSON", "\u0000\u0000", "[".repeat(200_000)
        ).forEach { assertNull(ActiveWorkoutDraftCodec.decode(it)) }
    }

    // --- File ---

    @Test
    fun fileIsWrittenReplacedReadAndDeleted() {
        val draftFile = ActiveWorkoutDraftFile(file)
        assertNull(draftFile.read())
        assertTrue(draftFile.write(draft))
        assertTrue(draftFile.write(draft.copy(workoutTitle = "Dos")))
        assertEquals("Dos", ActiveWorkoutDraftFile(file).read()?.workoutTitle)
        assertEquals(listOf(file.name), folder.root.list()?.toList())
        draftFile.delete()
        assertNull(draftFile.read())
        assertFalse(file.exists())
    }

    @Test
    fun corruptFileIsDeletedOnRead() {
        file.writeText(ActiveWorkoutDraftCodec.encode(draft).dropLast(20))
        assertNull(ActiveWorkoutDraftFile(file).read())
        assertFalse(file.exists())
    }

    @Test
    fun interruptedWriteLeavesThePreviousDraftReadable() {
        ActiveWorkoutDraftFile(file).write(draft)
        File(file.path + ".tmp").writeText("{\"draftVersion\":1,")
        assertEquals(draft, ActiveWorkoutDraftFile(file).read())
    }

    // --- Store ---

    private suspend fun waitUntil(condition: () -> Boolean) =
        withTimeout(5_000L) { while (!condition()) delay(10L) }

    private fun onDisk(): ActiveWorkoutDraft? =
        runCatching { file.readText() }.getOrNull()?.let(ActiveWorkoutDraftCodec::decode)

    @Test
    fun storeReloadsTheDraftOfAKilledProcess() = runBlocking {
        val store = ActiveWorkoutDraftStore(file, scope)
        assertNull(store.awaitDraft())
        store.save(draft, immediate = true)
        waitUntil { onDisk() == draft }
        assertEquals(draft, ActiveWorkoutDraftStore(file, scope).awaitDraft())
    }

    @Test
    fun typedChangesAreVisibleAtOnceAndWrittenAfterAPause() = runBlocking {
        val store = ActiveWorkoutDraftStore(file, scope)
        store.awaitDraft()
        val typed = (1..5).map { draft.copy(workoutTitle = "Saisie $it") }
        typed.forEach { store.save(it, immediate = false) }
        assertEquals(typed.last(), store.currentDraft)
        waitUntil { onDisk() == typed.last() }
    }

    @Test
    fun clearedDraftNeverComesBack() = runBlocking {
        val store = ActiveWorkoutDraftStore(file, scope)
        store.awaitDraft()
        store.save(draft, immediate = true)
        waitUntil { file.exists() }
        store.save(draft.copy(workoutTitle = "Saisie en attente"), immediate = false)
        store.clear()
        assertNull(store.currentDraft)
        waitUntil { !file.exists() }
        delay(600L)
        assertFalse(file.exists())
        assertNull(ActiveWorkoutDraftStore(file, scope).awaitDraft())
    }
}
