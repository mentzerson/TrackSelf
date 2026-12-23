package com.trackself.app.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RestTimerSoundPlayerTest {

    private class FakeScheduler : FocusReleaseScheduler {
        data class Entry(val runnable: Runnable, val triggerAtMs: Long)

        var nowMs: Long = 0L
        private val scheduled = mutableListOf<Entry>()

        override fun postDelayed(runnable: Runnable, delayMs: Long) {
            scheduled.add(Entry(runnable, nowMs + delayMs))
        }

        override fun removeCallbacks(runnable: Runnable) {
            scheduled.removeAll { it.runnable === runnable }
        }

        fun advanceBy(deltaMs: Long) {
            nowMs += deltaMs
            while (true) {
                val due = scheduled
                    .filter { it.triggerAtMs <= nowMs }
                    .minByOrNull { it.triggerAtMs }
                    ?: break
                scheduled.remove(due)
                due.runnable.run()
            }
        }

        fun pendingCount(): Int = scheduled.size
    }

    @Test
    fun singlePlay_acquiresOnceAndReleasesOnceAfterDelay() {
        val scheduler = FakeScheduler()
        var acquireCount = 0
        val abandoned = mutableListOf<String>()
        val stoppedStreams = mutableListOf<Int>()
        val events = mutableListOf<String>()

        val controller = AudioFocusDuckController(
            scheduler = scheduler,
            acquireFocus = {
                acquireCount++
                events += "acquire#$acquireCount"
                "token-$acquireCount"
            },
            abandonFocus = { token ->
                abandoned += token
                events += "abandon:$token"
            },
            stopStream = { streamId ->
                stoppedStreams += streamId
                events += "stop:$streamId"
            }
        )

        assertTrue(controller.acquireOrExtend(750L))
        controller.setActiveStreamId(42)
        assertEquals(1, acquireCount)
        assertTrue(abandoned.isEmpty())

        scheduler.advanceBy(749L)
        assertTrue(abandoned.isEmpty())
        assertTrue(stoppedStreams.isEmpty())

        scheduler.advanceBy(1L)
        assertEquals(listOf(42), stoppedStreams)
        assertEquals(listOf("token-1"), abandoned)
        assertEquals(listOf("acquire#1", "stop:42", "abandon:token-1"), events)
        assertEquals(0, scheduler.pendingCount())
    }

    @Test
    fun rapidConsecutivePlays_reuseSingleTokenAndExtendReleaseDeadline() {
        val scheduler = FakeScheduler()
        var acquireCount = 0
        val abandoned = mutableListOf<String>()
        val stoppedStreams = mutableListOf<Int>()

        val controller = AudioFocusDuckController(
            scheduler = scheduler,
            acquireFocus = {
                acquireCount++
                "token-$acquireCount"
            },
            abandonFocus = { abandoned += it },
            stopStream = { stoppedStreams += it }
        )

        // First play at t=0 -> release due at t=750
        assertTrue(controller.acquireOrExtend(750L))
        controller.setActiveStreamId(1)

        // Second play at t=300 -> must NOT acquire a second token, release pushed to t=1050
        scheduler.advanceBy(300L)
        assertTrue(controller.acquireOrExtend(750L))
        controller.setActiveStreamId(2)
        assertEquals(1, acquireCount)
        assertEquals(1, scheduler.pendingCount())

        // At original deadline (t=750), focus must still be held
        scheduler.advanceBy(450L)
        assertTrue(abandoned.isEmpty())
        assertTrue(stoppedStreams.isEmpty())

        // At t=1050, single release fires once with the latest stream and exact token
        scheduler.advanceBy(300L)
        assertEquals(listOf(2), stoppedStreams)
        assertEquals(listOf("token-1"), abandoned)
        assertEquals(0, scheduler.pendingCount())

        // A subsequent play after clean release starts a fresh cycle
        assertTrue(controller.acquireOrExtend(750L))
        assertEquals(2, acquireCount)
        scheduler.advanceBy(750L)
        assertEquals(listOf("token-1", "token-2"), abandoned)
    }

    @Test
    fun release_cancelsPendingTaskAndAbandonsImmediatelyWithoutLeak() {
        val scheduler = FakeScheduler()
        val abandoned = mutableListOf<String>()
        val stoppedStreams = mutableListOf<Int>()

        val controller = AudioFocusDuckController(
            scheduler = scheduler,
            acquireFocus = { "token-1" },
            abandonFocus = { abandoned += it },
            stopStream = { stoppedStreams += it }
        )

        assertTrue(controller.acquireOrExtend(1000L))
        controller.setActiveStreamId(7)
        assertEquals(1, scheduler.pendingCount())

        controller.release()
        assertEquals(0, scheduler.pendingCount())
        assertEquals(listOf(7), stoppedStreams)
        assertEquals(listOf("token-1"), abandoned)

        // Calling release again or advancing time must be a safe no-op
        controller.release()
        scheduler.advanceBy(5000L)
        assertEquals(listOf("token-1"), abandoned)
    }

    @Test
    fun deniedFocus_doesNotScheduleOrCallAbandon() {
        val scheduler = FakeScheduler()
        var abandonCount = 0
        var stopCount = 0

        val controller = AudioFocusDuckController<String>(
            scheduler = scheduler,
            acquireFocus = { null },
            abandonFocus = { abandonCount++ },
            stopStream = { stopCount++ }
        )

        assertFalse(controller.acquireOrExtend(750L))
        controller.setActiveStreamId(99)
        assertEquals(0, scheduler.pendingCount())

        scheduler.advanceBy(2000L)
        controller.release()
        assertEquals(0, abandonCount)
        assertEquals(0, stopCount)
    }

    @Test
    fun parseWavDurationMs_readsStandardPcmHeader() {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + 88_200)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(44_100) // sampleRate
            putInt(88_200) // byteRate
            putShort(2) // blockAlign
            putShort(16) // bitsPerSample
            put("data".toByteArray())
            putInt(88_200) // 1 second of audio
        }.array()

        assertEquals(1000L, parseWavDurationMs(header))
        assertNull(parseWavDurationMs(ByteArray(12)))
        assertNull(parseWavDurationMs("NOT_A_WAV_FILE_HEADER_PADDING_BYTES_0123456789".toByteArray()))
    }
}
