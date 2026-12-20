package com.trackself.app.workout

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.util.Log
import com.trackself.app.BuildConfig
import com.trackself.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object RestTimerSoundPlayer {

    private const val TAG = "RestTimerSound"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lock = Any()
    private var soundPool: SoundPool? = null
    private var loadedSoundId: Int = 0
    private var isLoaded: Boolean = false
    private var pendingPlay: Boolean = false
    private var appContextRef: Context? = null
    private var focusReleaseJob: Job? = null
    private var reusableFocusRequest: AudioFocusRequest? = null
    private var hasActiveFocus: Boolean = false

    private val mediaAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    private fun getOrCreateFocusRequest(): AudioFocusRequest =
        reusableFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(mediaAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .build()
            .also { reusableFocusRequest = it }

    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    private fun ensurePool(context: Context): SoundPool {
        val appContext = context.applicationContext
        synchronized(lock) {
            appContextRef = appContext
            soundPool?.let { return it }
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

    private fun playLoadedStream(context: Context, pool: SoundPool, soundId: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (BuildConfig.DEBUG && audioManager != null) {
            val vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            debugLog("Playing SoundPool chime (STREAM_MUSIC=$vol/$maxVol, ringerMode=${audioManager.ringerMode})")
        }

        // Best-effort transient ducking using a single reusable AudioFocusRequest so rapid
        // consecutive taps never leak focus tokens; NEVER block playback if focus is denied.
        var focusRequestToRelease: AudioFocusRequest? = null
        if (audioManager != null) {
            runCatching {
                val req = synchronized(lock) { getOrCreateFocusRequest() }
                val res = audioManager.requestAudioFocus(req)
                val granted = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                synchronized(lock) {
                    if (granted) {
                        hasActiveFocus = true
                        focusRequestToRelease = req
                    }
                }
                debugLog("AudioFocus request result=$res (granted=$granted)")
            }.onFailure { Log.e(TAG, "AudioFocus request failed (continuing playback)", it) }
        }

        val streamId = runCatching { pool.play(soundId, 1f, 1f, 1, 0, 1f) }
            .onFailure { Log.e(TAG, "SoundPool.play failed", it) }
            .getOrDefault(0)
        debugLog("SoundPool.play returned streamId=$streamId")

        if (audioManager != null && focusRequestToRelease != null) {
            synchronized(lock) {
                focusReleaseJob?.cancel()
                focusReleaseJob = scope.launch {
                    delay(600L)
                    val reqToAbandon = synchronized(lock) {
                        if (hasActiveFocus) {
                            hasActiveFocus = false
                            reusableFocusRequest
                        } else {
                            null
                        }
                    }
                    if (reqToAbandon != null) {
                        runCatching { audioManager.abandonAudioFocusRequest(reqToAbandon) }
                    }
                }
            }
        }
    }
}
