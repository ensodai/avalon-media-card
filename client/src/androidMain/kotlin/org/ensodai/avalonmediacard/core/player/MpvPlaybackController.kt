package org.ensodai.avalonmediacard.core.player

import android.content.Context
import android.util.Log
import `is`.xyz.mpv.MPV
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack

class MpvPlaybackController(
    val context: Context
) : CommonPlaybackController(Dispatchers.Default) {

    val mpv = MPV()

    private val logger = AppLogging.logger("MpvPlaybackController")
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var currentUrl: String? = null
    private var isInitialized = false
    private var pendingSeekSeconds: Double = 0.0
    private var isAutoPlay: Boolean = true

    private val delegate = MpvPlaybackDelegate(
        mpv = mpv,
        state = state,
        scope = scope,
        isAutoPlay = { isAutoPlay },
        consumePendingSeekSeconds = {
            val sec = pendingSeekSeconds
            pendingSeekSeconds = 0.0
            sec
        },
        onSetBuffering = ::setBuffering,
        onUpdateTime = ::updateTime,
        onSetTracks = { audio, subs, selectedAudio, selectedSub ->
            setTracks(audio, subs)
            updateSelectedTracks(selectedAudio, selectedSub)
        }
    )

    override val currentPositionMs: Long
        get() = (state.currentTime * MILLIS_PER_SECOND).toLong().coerceAtLeast(0L)

    init {
        try {
            val appCtx = context.applicationContext
            val resolvedFontFamily = MpvEnvironmentHelper.setupFontsAndCerts(appCtx)
            mpv.create(appCtx)
            MpvEnvironmentHelper.applyDefaultMpvOptions(mpv, appCtx, resolvedFontFamily)
            mpv.init()
            logger.d { "MPV core initialized successfully with subtitles and fontconfig" }
            mpv.addLogObserver(delegate.logObserver)
            mpv.addObserver(delegate.eventObserver)
            delegate.observeCoreProperties()
            isInitialized = true
        } catch (e: UnsatisfiedLinkError) {
            Log.e("MpvPlaybackController", "Failed to initialize MPV", e)
            state.playbackError = "MPV initialization error: ${e.message}"
        } catch (e: IllegalStateException) {
            Log.e("MpvPlaybackController", "Failed to initialize MPV", e)
            state.playbackError = "MPV initialization error: ${e.message}"
        }
    }

    fun loadAndPlay(url: String, startPositionMs: Long, autoPlay: Boolean = true) {
        currentUrl = url
        isAutoPlay = autoPlay
        val startSec = (startPositionMs / MILLIS_PER_SECOND).coerceAtLeast(0.0)
        pendingSeekSeconds = startSec

        state.currentTime = startSec
        state.duration = 0.0
        state.isBuffering = true
        state.bufferAheadSeconds = 0.0
        state.playbackError = null
        clearAllTracks()

        scope.launch(Dispatchers.IO) {
            try {
                val isAvi =
                    url.contains(".avi", ignoreCase = true) ||
                        url.contains("format=avi", ignoreCase = true)
                val isHttp =
                    url.startsWith("http://", ignoreCase = true) ||
                        url.startsWith("https://", ignoreCase = true)
                val lavfOpts = when {
                    isAvi -> "fflags=+ignidx+genpts"
                    isHttp -> "fflags=+discardcorrupt+genpts"
                    else -> ""
                }
                mpv.setOptionString("demuxer-lavf-o", lavfOpts)
                mpv.command("loadfile", url)
                mpv.setPropertyBoolean("pause", !autoPlay)
                mpv.setPropertyString("vo", "gpu")
            } catch (e: IllegalStateException) {
                Log.e("MpvPlaybackController", "Failed to loadfile in MPV", e)
            } catch (e: IllegalArgumentException) {
                Log.e("MpvPlaybackController", "Failed to loadfile in MPV", e)
            }
        }
    }

    override fun play() {
        isAutoPlay = true
        scope.launch(Dispatchers.IO) { mpv.setPropertyBoolean("pause", false) }
    }

    override fun pause() {
        isAutoPlay = false
        scope.launch(Dispatchers.IO) { mpv.setPropertyBoolean("pause", true) }
    }

    override fun togglePlayPause() {
        scope.launch(Dispatchers.IO) { mpv.command("cycle", "pause") }
    }

    override fun seek(time: Double) {
        setBuffering(true)
        updateTime(time)
        scope.launch(Dispatchers.IO) {
            mpv.command("seek", time.toInt().toString(), "absolute", "keyframes")
        }
    }

    override fun setMuted(muted: Boolean) {
        state.isMuted = muted
        scope.launch(Dispatchers.IO) { mpv.setPropertyBoolean("mute", muted) }
    }

    override fun setVolume(volume: Double) {
        state.volume = volume
        if (!state.isMuted) {
            scope.launch(Dispatchers.IO) {
                mpv.setPropertyInt("volume", (volume * VOLUME_MAX_PERCENT).toInt())
            }
        }
    }

    override fun setPlaybackRate(rate: Float) {
        val clamped = rate.coerceIn(MIN_PLAYBACK_RATE, MAX_PLAYBACK_RATE).toDouble()
        scope.launch(Dispatchers.IO) { mpv.setPropertyDouble("speed", clamped) }
    }

    override fun selectAudioTrack(track: AudioTrack) {
        super.selectAudioTrack(track)
        val trackId = track.id.toIntOrNull() ?: return
        scope.launch(Dispatchers.IO) { mpv.setPropertyInt("aid", trackId) }
    }

    override fun selectSubtitleTrack(track: SubtitleTrack?) {
        super.selectSubtitleTrack(track)
        scope.launch(Dispatchers.IO) {
            if (track == null) {
                mpv.setPropertyString("sid", "no")
            } else {
                val trackId = track.id.toIntOrNull() ?: return@launch
                mpv.setPropertyInt("sid", trackId)
            }
        }
    }

    override fun release() {
        scope.cancel()
        super.release()
        try {
            mpv.removeLogObserver(delegate.logObserver)
            mpv.removeObserver(delegate.eventObserver)
            mpv.command("stop")
            mpv.destroy()
        } catch (e: IllegalStateException) {
            Log.e("MpvPlaybackController", "Error during MPV stop/destroy", e)
        } catch (e: UnsatisfiedLinkError) {
            Log.e("MpvPlaybackController", "Error during MPV stop/destroy", e)
        }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000.0
        const val VOLUME_MAX_PERCENT = 100
        const val MIN_PLAYBACK_RATE = 0.25f
        const val MAX_PLAYBACK_RATE = 4.0f
    }
}
