package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import java.io.File

private val mpvLogger = AppLogging.logger("DesktopMpvPlaybackController")

class DesktopMpvPlaybackController(
    ioDispatcher: CoroutineDispatcher,
    defaultDispatcher: CoroutineDispatcher
) : CommonPlaybackController(defaultDispatcher) {

    private val mpv: MpvNative = MpvNative.INSTANCE
    private var mpvHandle: Pointer? = null
    private var isCurrentStreamGst: Boolean = false
    private var isCurrentStreamHls: Boolean = false
    private val scope = CoroutineScope(ioDispatcher + SupervisorJob())
    private val renderer = DesktopMpvRenderer(mpv, scope)
    private val subtitleLoader = DesktopMpvSubtitleLoader(
        mpv = mpv,
        scope = scope,
        handleProvider = { mpvHandle },
        currentTimeProvider = { state.currentTime },
        onSubtitleTextChanged = { state.currentSubtitleText = it }
    )
    private val streamRecovery = DesktopMpvStreamRecovery(
        scope = scope,
        retryDelayMs = DesktopMpvStreamRecovery.DEFAULT_RECOVERY_RETRY_DELAY_MS,
        onReloadStream = ::executeLoadFile
    )
    private val dispatcher = DesktopMpvEventDispatcher(
        mpv = mpv,
        scope = scope,
        state = state,
        handleProvider = { mpvHandle },
        renderer = renderer,
        callbacks = DesktopMpvCallbacks(
            onSetBuffering = ::setBuffering,
            onUpdateTime = { timeSec ->
                updateTime(timeSec)
                subtitleLoader.onTimeUpdate(timeSec)
                streamRecovery.onPlaybackProgress(timeSec)
            },
            onSetTracks = { audio, subs ->
                if (!isCurrentStreamGst) {
                    val effectiveSubs = subs.ifEmpty { subtitleTracks }
                    setTracks(audio, effectiveSubs)
                }
            },
            onFileLoaded = { subtitleLoader.reapplySelectedIfNeeded() },
            onPlaybackError = { httpCode ->
                streamRecovery.tryRecoverAfterError(state.currentTime, httpCode)
            }
        )
    )

    val bufferPool: TripleBufferPool?
        get() = renderer.bufferPool

    val frameCount: StateFlow<Long>
        get() = renderer.frameCount

    override val currentPositionMs: Long
        get() = (state.currentTime * MILLIS_PER_SECOND).toLong().coerceAtLeast(0L)

    override val stopHandler: (() -> Unit)
        get() = {
            streamRecovery.cancel()
            dispatcher.onNewLoad()
            subtitleLoader.reset("")
            mpvHandle?.let { handle -> val _ = mpv.mpv_command(handle, arrayOf("stop")) }
            state.isPlaying = false
            setBuffering(true)
            state.currentTime = 0.0
        }

    override val frameStepHandler: ((Int) -> Unit)
        get() = { direction ->
            mpvHandle?.let { handle ->
                pause()
                val cmd = if (direction >= 0) "frame-step" else "frame-back-step"
                val _ = mpv.mpv_command(handle, arrayOf(cmd))
            }
        }

    override val keyPressHandler: ((String) -> Unit)
        get() = { key ->
            mpvHandle?.let { handle ->
                mpvLogger.d { "[MPV] Sending keypress: $key" }
                val _ = mpv.mpv_command(handle, arrayOf("keypress", key))
            }
        }

    init {
        MpvNative.initLocale()
        val handle = mpv.mpv_create() ?: throw MpvInitializationException("mpv_create returned null")
        mpvHandle = handle
        val mpvConfigDir = DesktopMpvResources.applyDefaultOptions(mpv, handle)

        val initRes = mpv.mpv_initialize(handle)
        if (initRes < 0) {
            mpv.mpv_destroy(handle)
            mpvHandle = null
            throw MpvInitializationException("mpv_initialize failed with error code: $initRes")
        }

        val scriptsDir = File(mpvConfigDir, "scripts")
        if (scriptsDir.exists()) {
            scriptsDir
                .listFiles { _, name -> name.endsWith(".lua") || name.endsWith(".js") }
                ?.forEach { scriptFile ->
                    mpvLogger.d { "[MPV] Loading user script: ${scriptFile.absolutePath}" }
                    val _ = mpv.mpv_command(handle, arrayOf("load-script", scriptFile.absolutePath))
                }
        }

        val _ = mpv.mpv_request_log_messages(handle, "v")
        renderer.initializeAndStartLoop(handle)
        dispatcher.startObserving(handle)
    }

    fun loadMedia(url: String, startPositionSeconds: Double = 0.0) {
        val nextIsGst = StreamUrlResolver.isGstStream(url)
        isCurrentStreamGst = nextIsGst
        isCurrentStreamHls = nextIsGst || url.contains(".m3u8", ignoreCase = true)
        streamRecovery.onNewStream(url)
        subtitleLoader.reset(url)
        if (!nextIsGst) {
            clearAllTracks()
        }
        executeLoadFile(url, startPositionSeconds)
    }

    private fun executeLoadFile(url: String, startPositionSeconds: Double) {
        val handle = mpvHandle ?: return
        dispatcher.onNewLoad()
        state.currentTime = startPositionSeconds
        state.duration = 0.0
        setBuffering(true)
        state.bufferAheadSeconds = 0.0
        state.playbackError = null

        mpvLogger.d { "[MPV] loadMedia: url=$url, startPositionSeconds=$startPositionSeconds" }
        DesktopMpvResources.applyStreamDemuxerOptions(mpv, handle, url)

        if (startPositionSeconds > 0.0) {
            val startSecondsInt = startPositionSeconds.toLong()
            val _ = mpv.mpv_command(
                handle,
                arrayOf("loadfile", url, "replace", "-1", "start=$startSecondsInt")
            )
        } else {
            val _ = mpv.mpv_command(handle, arrayOf("loadfile", url, "replace"))
        }
        val _ = mpv.mpv_set_property_string(handle, "pause", "no")
        state.isPlaying = true
    }

    override fun play() {
        val handle = mpvHandle ?: return
        val _ = mpv.mpv_set_property_string(handle, "pause", "no")
        state.isPlaying = true
    }

    override fun pause() {
        val handle = mpvHandle ?: return
        val _ = mpv.mpv_set_property_string(handle, "pause", "yes")
        state.isPlaying = false
    }

    override fun togglePlayPause() {
        if (state.isPlaying) pause() else play()
    }

    override fun seek(time: Double) {
        val isWithinBuffer =
            time >= state.currentTime && time <= (state.currentTime + state.bufferAheadSeconds)
        if (!isWithinBuffer) {
            setBuffering(true)
        }
        updateTime(time)
        subtitleLoader.onTimeUpdate(time)
        val handle = mpvHandle ?: return
        val seekMode = if (isCurrentStreamHls) "absolute+keyframes" else "absolute+exact"
        val _ = mpv.mpv_command(handle, arrayOf("seek", time.toString(), seekMode))
    }

    override fun setVolume(volume: Double) {
        val clamped = volume.coerceIn(0.0, 1.0)
        state.volume = clamped
        val handle = mpvHandle ?: return
        val volInt = (clamped * VOLUME_PERCENT_SCALE).toInt().toString()
        val _ = mpv.mpv_set_property_string(handle, "volume", volInt)
    }

    override fun setMuted(muted: Boolean) {
        state.isMuted = muted
        val handle = mpvHandle ?: return
        val _ = mpv.mpv_set_property_string(handle, "mute", if (muted) "yes" else "no")
    }

    override fun setPlaybackRate(rate: Float) {
        val handle = mpvHandle ?: return
        val clamped = rate.coerceIn(MIN_PLAYBACK_RATE, MAX_PLAYBACK_RATE)
        val _ = mpv.mpv_set_property_string(handle, "speed", clamped.toString())
    }

    override fun selectAudioTrack(track: AudioTrack) {
        super.selectAudioTrack(track)
        if (isCurrentStreamGst) return
        val handle = mpvHandle ?: return
        val trackId = track.id.toIntOrNull() ?: return
        val _ = mpv.mpv_set_property_string(handle, "aid", trackId.toString())
    }

    override fun selectSubtitleTrack(track: SubtitleTrack?) {
        setSelectedSubtitleTrackOnly(track)
        subtitleLoader.select(track)
    }

    override fun release() {
        streamRecovery.cancel()
        subtitleLoader.release()
        dispatcher.release()
        scope.cancel()
        super.release()
        renderer.release()
        mpvHandle?.let { handle ->
            mpv.mpv_terminate_destroy(handle)
            mpvHandle = null
        }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val VOLUME_PERCENT_SCALE = 100
        const val MIN_PLAYBACK_RATE = 0.25f
        const val MAX_PLAYBACK_RATE = 4.0f
    }
}

class MpvInitializationException(message: String) : RuntimeException(message)
