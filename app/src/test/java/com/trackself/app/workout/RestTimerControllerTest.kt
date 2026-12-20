package com.trackself.app.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

class RestTimerControllerTest {

    @Test
    fun computeAdjustedEndTimeAddsAndSubtractsFifteenSecondsCorrectly() {
        val now = 1_000_000L
        val endTime = now + 60_000L // 60s remaining

        assertEquals(now + 75_000L, computeAdjustedEndTime(endTime, now, +15))
        assertEquals(now + 45_000L, computeAdjustedEndTime(endTime, now, -15))
    }

    @Test
    fun computeAdjustedEndTimeReturnsNullWhenResultAtOrBeforeNow() {
        val now = 1_000_000L

        // Exactly 15s remaining -> -15s hits 0 -> null (stop timer)
        assertNull(computeAdjustedEndTime(now + 15_000L, now, -15))

        // Less than 15s remaining -> -15s goes negative -> null (stop timer)
        assertNull(computeAdjustedEndTime(now + 8_000L, now, -15))
    }

    @Test
    fun formatCompactRestClockFormatsMinutesAndPaddedSeconds() {
        assertEquals("0:42", RestTimerNotificationHelper.formatCompactRestClock(42))
        assertEquals("1:30", RestTimerNotificationHelper.formatCompactRestClock(90))
        assertEquals("1:05", RestTimerNotificationHelper.formatCompactRestClock(65))
        assertEquals("0:00", RestTimerNotificationHelper.formatCompactRestClock(0))
        assertEquals("0:00", RestTimerNotificationHelper.formatCompactRestClock(-5))
    }

    @Test
    fun formatRestExerciseLabelHandlesAllCombinations() {
        assertEquals(
            "Tirage poulie haute banc · série 1",
            RestTimerNotificationHelper.formatRestExerciseLabel("Tirage poulie haute banc", 1)
        )
        assertEquals(
            "Tirage poulie haute banc · série 1",
            RestTimerNotificationHelper.formatRestExerciseLabel("  Tirage poulie haute banc  ", 1)
        )
        assertEquals(
            "Développé couché",
            RestTimerNotificationHelper.formatRestExerciseLabel("Développé couché", 0)
        )
        assertEquals(
            "Série 3",
            RestTimerNotificationHelper.formatRestExerciseLabel("   ", 3)
        )
        assertEquals(
            "Temps de repos",
            RestTimerNotificationHelper.formatRestExerciseLabel("", 0)
        )
    }

    @Test
    fun formatNotificationExerciseTitleAndSetLabelHandleEdgeCases() {
        assertEquals(
            "Élévations Latérales Machine",
            RestTimerNotificationHelper.formatNotificationExerciseTitle("  Élévations Latérales Machine  ")
        )
        assertEquals(
            "Temps de repos",
            RestTimerNotificationHelper.formatNotificationExerciseTitle("   ")
        )
        assertEquals("série 1", RestTimerNotificationHelper.formatNotificationSetLabel(1))
        assertEquals("série 4", RestTimerNotificationHelper.formatNotificationSetLabel(4))
        assertNull(RestTimerNotificationHelper.formatNotificationSetLabel(0))
        assertNull(RestTimerNotificationHelper.formatNotificationSetLabel(-2))
    }

    @Test
    fun computeNotificationTimerColorBrightensElectricVioletToLavender() {
        val result = RestTimerNotificationHelper.computeNotificationTimerColor(0xFF7B5CFF.toInt())
        assertEquals(0xFFAB97FF.toInt(), result)
        assertEquals(0xFF, (result ushr 24) and 0xFF)
    }

    @Test
    fun restTimerDoneWavResourceIsValidAudibleAndClickFree() {
        val candidates = listOf(
            File("src/main/res/raw/rest_timer_done.wav"),
            File("app/src/main/res/raw/rest_timer_done.wav")
        )
        val wavFile = candidates.firstOrNull { it.exists() }
        assertTrue("rest_timer_done.wav must exist in res/raw", wavFile != null)
        val bytes = wavFile!!.readBytes()
        assertTrue("WAV file must be larger than header", bytes.size > 44)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val audioFormat = bb.getShort(20).toInt()
        val channels = bb.getShort(22).toInt()
        val sampleRate = bb.getInt(24)
        val bitsPerSample = bb.getShort(34).toInt()
        assertEquals("PCM format expected", 1, audioFormat)
        assertEquals("Mono expected", 1, channels)
        assertEquals("44100 Hz expected", 44_100, sampleRate)
        assertEquals("16-bit expected", 16, bitsPerSample)

        val dataSize = bb.getInt(40)
        val sampleCount = dataSize / 2
        val durationMs = (sampleCount * 1000.0) / sampleRate
        assertTrue("Duration should be between 300ms and 500ms, was $durationMs", durationMs in 300.0..500.0)

        var peak = 0
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val s = bb.getShort(44 + i * 2).toInt()
            val a = abs(s)
            if (a > peak) peak = a
            sumSq += s.toDouble() * s.toDouble()
        }
        val rms = sqrt(sumSq / sampleCount)
        assertEquals("First sample must be 0 to avoid clicks", 0.toShort(), bb.getShort(44))
        assertEquals("Last sample must be 0 to avoid clicks", 0.toShort(), bb.getShort(44 + (sampleCount - 1) * 2))
        assertTrue("Peak amplitude must be clearly audible, was $peak", peak > 10_000)
        assertTrue("Peak amplitude must stay unclipped, was $peak", peak < Short.MAX_VALUE)
        assertTrue("RMS must be non-zero and audible, was $rms", rms > 1_000.0)
    }
}
