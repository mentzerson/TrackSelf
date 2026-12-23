package com.trackself.app.workout

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.trackself.app.BuildConfig
import com.trackself.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal interface FocusReleaseScheduler {
    fun postDelayed(runnable: Runnable, delayMs: Long)
    fun removeCallbacks(runnable: Runnable)
}

/**
 * Deterministic, thread-safe transient audio ducking lifecycle controller.
 *
 * Guarantees that:
 * - Only one active focus token is held at any time (rapid consecutive plays extend the
 *   pending release deadline on the exact same token instead of leaking orphan requests).
 * - If focus acquisition fails or is denied, no release is scheduled and abandon is never called.
 * - On expiry or explicit [release], the active SoundPool stream is stopped (if any) before
 *   abandoning the exact focus token, and the active reference is cleared.
 */
internal class AudioFocusDuckController<T : Any>(
    private val scheduler: FocusReleaseScheduler,
    private val acquireFocus: () -> T?,
    private val abandonFocus: (T) -> Unit,
    private val stopStream: (Int) -> Unit
) {
    private val lock = Any()
    private var activeToken: T? = null
    private var pendingRelease: Runnable? = null
    private var activeStreamId: Int = 0

    fun acquireOrExtend(holdDurationMs: Long): Boolean {
        val safeDelayMs = holdDurationMs.coerceAtLeast(0L)
        synchronized(lock) {
            if (activeToken != null) {
                scheduleReleaseLocked(safeDelayMs)
                return true
            }
            val acquired = runCatching { acquireFocus() }.getOrNull()
            if (acquired != null) {
                activeToken = acquired
                scheduleReleaseLocked(safeDelayMs)
                return true
            }
            return false
        }
    }

    fun setActiveStreamId(streamId: Int) {
        if (streamId == 0) return
        synchronized(lock) {
            if (activeToken != null) {
                activeStreamId = streamId
            }
        }
    }

    fun release() {
        val taskToCancel: Runnable?
        val tokenToAbandon: T?
        val streamIdToStop: Int
        synchronized(lock) {
            taskToCancel = pendingRelease
            pendingRelease = null
            tokenToAbandon = activeToken
            activeToken = null
            streamIdToStop = activeStreamId
            activeStreamId = 0
            if (taskToCancel != null) {
                scheduler.removeCallbacks(taskToCancel)
            }
        }
        if (streamIdToStop != 0) {
            runCatching { stopStream(streamIdToStop) }
        }
        if (tokenToAbandon != null) {
            runCatching { abandonFocus(tokenToAbandon) }
        }
    }

    private fun scheduleReleaseLocked(delayMs: Long) {
        pendingRelease?.let { scheduler.removeCallbacks(it) }
        lateinit var releaseTask: Runnable
        releaseTask = Runnable {
            val tokenToAbandon: T?
            val streamIdToStop: Int
            synchronized(lock) {
                if (pendingRelease !== releaseTask) {
                    return@Runnable
                }
                pendingRelease = null
                tokenToAbandon = activeToken
                activeToken = null
                streamIdToStop = activeStreamId
                activeStreamId = 0
            }
            if (streamIdToStop != 0) {
                runCatching { stopStream(streamIdToStop) }
            }
            if (tokenToAbandon != null) {
                runCatching { abandonFocus(tokenToAbandon) }
            }
        }
        pendingRelease = releaseTask
        scheduler.postDelayed(releaseTask, delayMs)
    }
}

internal fun parseWavDurationMs(bytes: ByteArray): Long? {
    if (bytes.size < 44) return null
    if (bytes[0] != 'R'.code.toByte() ||
        bytes[1] != 'I'.code.toByte() ||
        bytes[2] != 'F'.code.toByte() ||
        bytes[3] != 'F'.code.toByte() ||
        bytes[8] != 'W'.code.toByte() ||
        bytes[9] != 'A'.code.toByte() ||
        bytes[10] != 'V'.code.toByte() ||
        bytes[11] != 'E'.code.toByte()
    ) {
        return null
    }

    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    var byteRate = 0L
    var dataSize = -1L
    var offset = 12

    while (offset + 8 <= bytes.size) {
        val id0 = bytes[offset]
        val id1 = bytes[offset + 1]
        val id2 = bytes[offset + 2]
        val id3 = bytes[offset + 3]
        val chunkSize = buffer.getInt(offset + 4).toLong() and 0xFFFF_FFFFL
        val chunkDataOffset = offset + 8

        val isFmt = id0 == 'f'.code.toByte() &&
            id1 == 'm'.code.toByte() &&
            id2 == 't'.code.toByte() &&
            id3 == ' '.code.toByte()
        val isData = id0 == 'd'.code.toByte() &&
            id1 == 'a'.code.toByte() &&
            id2 == 't'.code.toByte() &&
            id3 == 'a'.code.toByte()

        if (isFmt && chunkSize >= 16L && chunkDataOffset + 12 <= bytes.size) {
            byteRate = buffer.getInt(chunkDataOffset + 8).toLong() and 0xFFFF_FFFFL
        } else if (isData) {
            dataSize = chunkSize
            if (byteRate > 0L) break
        }

        val paddedSize = chunkSize + (chunkSize and 1L)
        val nextOffset = chunkDataOffset.toLong() + paddedSize
        if (nextOffset <= offset || nextOffset > Int.MAX_VALUE) break
        offset = nextOffset.toInt()
    }

    if (byteRate <= 0L || dataSize <= 0L) return null
    return (dataSize * 1000L) / byteRate
}

internal fun parseWavDurationMs(inputStream: InputStream): Long? {
    val maxBytes = 256 * 1024
    val out = ByteArrayOutputStream()
    val buf = ByteArray(4096)
    var total = 0
    while (total < maxBytes) {
        val read = inputStream.read(buf, 0, minOf(buf.size, maxBytes - total))
        if (read <= 0) break
        out.write(buf, 0, read)
        total += read
    }
    return parseWavDurationMs(out.toByteArray())
}

object RestTimerSoundPlayer {

    private const val TAG = "RestTimerSound"
    internal const val DEFAULT_WAV_DURATION_MS = 1200L
    internal const val MIN_WAV_DURATION_MS = 500L
    internal const val MAX_WAV_DURATION_MS = 3500L
    internal const val FOCUS_RELEASE_TAIL_MS = 250L

    private sealed interface ActiveFocusToken {
        data class Api26(val request: AudioFocusRequest) : ActiveFocusToken
        data object Legacy : ActiveFocusToken
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val mainScheduler: FocusReleaseScheduler by lazy {
        object : FocusReleaseScheduler {
            override fun postDelayed(runnable: Runnable, delayMs: Long) {
                mainHandler.postDelayed(runnable, delayMs)
            }

            override fun removeCallbacks(runnable: Runnable) {
                mainHandler.removeCallbacks(runnable)
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        debugLog("AudioFocus change=$focusChange")
    }

    private val lock = Any()
    private var soundPool: SoundPool? = null
    private var loadedSoundId: Int = 0
    private var isLoaded: Boolean = false
    private var pendingPlay: Boolean = false
    private var appContextRef: Context? = null
    private var duckController: AudioFocusDuckController<ActiveFocusToken>? = null
    private var duckControllerAudioManager: AudioManager? = null

    @Volatile
    private var wavDurationMs: Long = DEFAULT_WAV_DURATION_MS

    private val mediaAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    private fun resolveWavDurationMs(appContext: Context): Long {
        val fromHeader = runCatching {
            appContext.resources.openRawResource(R.raw.rest_timer_done).use { input ->
                parseWavDurationMs(input)
            }
        }.onFailure {
            Log.w(TAG, "Failed to parse WAV header duration", it)
        }.getOrNull()

        val rawMs = fromHeader ?: runCatching {
            appContext.resources.openRawResourceFd(R.raw.rest_timer_done).use { afd ->
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }.onFailure {
            Log.w(TAG, "Failed to read WAV duration via MediaMetadataRetriever", it)
        }.getOrNull() ?: DEFAULT_WAV_DURATION_MS

        val clamped = rawMs.coerceIn(MIN_WAV_DURATION_MS, MAX_WAV_DURATION_MS)
        debugLog("Resolved WAV duration raw=${rawMs}ms clamped=${clamped}ms")
        return clamped
    }

    private fun ensureDuckController(audioManager: AudioManager): AudioFocusDuckController<ActiveFocusToken> {
        synchronized(lock) {
            val existing = duckController
            if (existing != null && duckControllerAudioManager === audioManager) {
                return existing
            }
            val created = AudioFocusDuckController<ActiveFocusToken>(
                scheduler = mainScheduler,
                acquireFocus = {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                                .setAudioAttributes(mediaAttributes)
                                .setAcceptsDelayedFocusGain(false)
                                .setWillPauseWhenDucked(false)
                                .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
                                .build()
                            val res = audioManager.requestAudioFocus(req)
                            debugLog("AudioFocus request result=$res")
                            if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                                ActiveFocusToken.Api26(req)
                            } else {
                                null
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            val res = audioManager.requestAudioFocus(
                                focusChangeListener,
                                AudioManager.STREAM_MUSIC,
                                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                            )
                            debugLog("AudioFocus legacy request result=$res")
                            if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                                ActiveFocusToken.Legacy
                            } else {
                                null
                            }
                        }
                    }.onFailure {
                        Log.e(TAG, "AudioFocus request failed (continuing playback)", it)
                    }.getOrNull()
                },
                abandonFocus = { token ->
                    try {
                        val res = when (token) {
                            is ActiveFocusToken.Api26 -> {
                                audioManager.abandonAudioFocusRequest(token.request)
                            }

                            ActiveFocusToken.Legacy -> {
                                @Suppress("DEPRECATION")
                                audioManager.abandonAudioFocus(focusChangeListener)
                            }
                        }
                        debugLog("AudioFocus abandoned result=$res")
                    } catch (e: Exception) {
                        Log.e(TAG, "AudioFocus abandon failed", e)
                    }
                },
                stopStream = { streamId ->
                    val pool = synchronized(lock) { soundPool }
                    if (pool != null && streamId != 0) {
                        runCatching {
                            pool.stop(streamId)
                            debugLog("SoundPool stopped streamId=$streamId before focus abandon")
                        }.onFailure {
                            Log.w(TAG, "SoundPool.stop failed for streamId=$streamId", it)
                        }
                    }
                }
            )
            duckController = created
            duckControllerAudioManager = audioManager
            return created
        }
    }

    private fun ensurePool(context: Context): SoundPool {
        val appContext = context.applicationContext
        synchronized(lock) {
            appContextRef = appContext
            soundPool?.let { return it }
            wavDurationMs = resolveWavDurationMs(appContext)
            val pool = SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(mediaAttributes)
                .build()
            pool.setOnLoadCompleteListener { sp, sampleId, status ->
                debugLog("SoundPool onLoadComplete sampleId=$sampleId status=$status")
                val shouldPlayNow: Context?
                synchronized(lock) {
                    if (status == 0 && sampleId == loadedSoundId) {
                        isLoaded = true
                        if (pendingPlay) {
                            pendingPlay = false
                            shouldPlayNow = appContextRef
                        } else {
                            shouldPlayNow = null
                        }
                    } else {
                        if (status != 0) {
                            Log.e(TAG, "SoundPool failed to load soundId=$sampleId status=$status")
                            pendingPlay = false
                        }
                        shouldPlayNow = null
                    }
                }
                if (shouldPlayNow != null) {
                    scope.launch {
                        playLoadedStream(shouldPlayNow, sp, sampleId)
                    }
                }
            }
            loadedSoundId = pool.load(appContext, R.raw.rest_timer_done, 1)
            soundPool = pool
            debugLog("SoundPool initialized, loading R.raw.rest_timer_done (soundId=$loadedSoundId)")
            return pool
        }
    }

    fun preload(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching { ensurePool(appContext) }
                .onFailure { Log.e(TAG, "Failed to preload rest timer sound", it) }
        }
    }

    fun play(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val pool = ensurePool(appContext)
                val soundIdToPlay: Int?
                synchronized(lock) {
                    if (isLoaded && loadedSoundId != 0) {
                        soundIdToPlay = loadedSoundId
                    } else {
                        debugLog("Sound not loaded yet, queuing pendingPlay")
                        pendingPlay = true
                        soundIdToPlay = null
                    }
                }
                if (soundIdToPlay != null) {
                    playLoadedStream(appContext, pool, soundIdToPlay)
                }
            }.onFailure { Log.e(TAG, "Error playing rest timer chime", it) }
        }
    }

    fun release() {
        val controller: AudioFocusDuckController<ActiveFocusToken>?
        synchronized(lock) {
            controller = duckController
        }
        controller?.release()

        val poolToRelease: SoundPool?
        synchronized(lock) {
            poolToRelease = soundPool
            soundPool = null
            loadedSoundId = 0
            isLoaded = false
            pendingPlay = false
            appContextRef = null
        }
        if (poolToRelease != null) {
            runCatching { poolToRelease.release() }
                .onFailure { Log.w(TAG, "Failed to release SoundPool", it) }
        }
    }

    private fun playLoadedStream(context: Context, pool: SoundPool, soundId: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (BuildConfig.DEBUG && audioManager != null) {
            val vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            debugLog("Playing SoundPool chime (STREAM_MUSIC=$vol/$maxVol, ringerMode=${audioManager.ringerMode})")
        }

        // Best-effort transient ducking using a deterministic focus cycle on the main Handler.
        // Rapid consecutive plays reuse the active AudioFocusRequest and push back its single
        // release deadline; NEVER block playback if focus is denied or unavailable.
        val holdDurationMs = wavDurationMs + FOCUS_RELEASE_TAIL_MS
        val controller = audioManager?.let { ensureDuckController(it) }
        val focusGranted = controller?.acquireOrExtend(holdDurationMs) == true
        debugLog("AudioFocus acquireOrExtend granted=$focusGranted holdMs=$holdDurationMs")

        val streamId = runCatching { pool.play(soundId, 1f, 1f, 1, 0, 1f) }
            .onFailure { Log.e(TAG, "SoundPool.play failed", it) }
            .getOrDefault(0)
        debugLog("SoundPool.play returned streamId=$streamId")

        if (focusGranted && streamId != 0) {
            controller?.setActiveStreamId(streamId)
        }
    }
}
