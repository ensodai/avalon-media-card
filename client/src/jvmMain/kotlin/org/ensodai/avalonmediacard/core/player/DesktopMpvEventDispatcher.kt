package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackState

private val mpvLogger = AppLogging.logger("DesktopMpvEventDispatcher")

internal class DesktopMpvCallbacks(
    val onSetBuffering: (Boolean) -> Unit,
    val onUpdateTime: (Double) -> Unit,
    val onSetTracks: (List<AudioTrack>, List<SubtitleTrack>) -> Unit,
    val onFileLoaded: () -> Unit,
    val onPlaybackError: (httpCode: Int?) -> Boolean
)

internal class DesktopMpvEventDispatcher(
    private val mpv: MpvNative,
    private val scope: CoroutineScope,
    private val state: PlaybackState,
    private val handleProvider: () -> Pointer?,
    private val renderer: DesktopMpvRenderer,
    private val callbacks: DesktopMpvCallbacks
) {
    private var eventJob: Job? = null
    private var isDisposed = false
    private val hlsFailureTracker = DesktopMpvHlsFailureTracker(
        failureThreshold = DesktopMpvHlsFailureTracker.DEFAULT_SEGMENT_FAILURE_THRESHOLD
    )

    @Volatile
    private var abortHandledForCurrentLoad = false

    @Volatile
    private var suppressNextStopEndFile = false

    @Volatile
    private var reachedVodTailEos = false

    fun onNewLoad() {
        resetFailureState()
    }

    fun startObserving(handle: Pointer) {
        OBSERVED_PROPERTIES.forEachIndexed { idx, (name, fmt) ->
            val _ = mpv.mpv_observe_property(handle, (idx + 1).toLong(), name, fmt)
        }
        eventJob = scope.launch {
            while (isActive && !isDisposed) {
                val event = mpv.mpv_wait_event(handle, EVENT_WAIT_TIMEOUT_SEC)
                if (event != null && event.event_id != MpvNative.MPV_EVENT_NONE) {
                    handleMpvEvent(event)
                }
            }
        }
    }

    fun release() {
        isDisposed = true
        eventJob?.cancel()
        eventJob = null
    }

    private fun handleMpvEvent(event: MpvNative.MpvEvent) {
        when (event.event_id) {
            MpvNative.MPV_EVENT_PROPERTY_CHANGE -> handlePropertyChange(event.data)
            MpvNative.MPV_EVENT_LOG_MESSAGE ->
                logDesktopMpvMessage(event.data, hlsFailureTracker)?.let(::handleHlsSegmentAbort)

            MpvNative.MPV_EVENT_FILE_LOADED -> {
                mpvLogger.d { "[MPV Event] FILE_LOADED" }
                resetFailureState()
                state.isPlaying = true
                handleProvider()?.let { extractAndApplyTracks(mpv, it, callbacks.onSetTracks) }
                callbacks.onFileLoaded()
                renderer.requestImmediateRedraw()
            }

            MpvNative.MPV_EVENT_PLAYBACK_RESTART -> {
                mpvLogger.d { "[MPV Event] PLAYBACK_RESTART" }
                hlsFailureTracker.reset()
                reachedVodTailEos = false
                callbacks.onSetBuffering(false)
                state.isPlaying = true
                renderer.requestImmediateRedraw()
            }

            MpvNative.MPV_EVENT_END_FILE -> handleEndFile(event.data)
        }
    }

    private fun resetFailureState() {
        hlsFailureTracker.reset()
        abortHandledForCurrentLoad = false
        suppressNextStopEndFile = false
        reachedVodTailEos = false
    }

    private fun handleHlsSegmentAbort(signal: HlsSegmentAbortSignal) {
        if (abortHandledForCurrentLoad) return
        val bufferedEdgeSec = maxOf(state.currentTime, state.currentTime + state.bufferAheadSeconds)
        val isNearTail = DesktopMpvStreamRecovery.isNearVodEndOfStream(bufferedEdgeSec, state.duration)
        hlsFailureTracker.reset()
        if (isNearTail) {
            reachedVodTailEos = true
            if (state.bufferAheadSeconds <= 0.0) {
                abortHandledForCurrentLoad = true
                stopMpvForRecovery()
                state.isPlaying = false
                callbacks.onSetBuffering(false)
                state.playbackError = null
            }
            return
        }
        abortHandledForCurrentLoad = true
        mpvLogger.w {
            "[MPV Event] Aborting stuck HLS loop after ${signal.consecutiveFailures} segment failures " +
                    "(http=${signal.httpCode ?: 0})"
        }
        stopMpvForRecovery()
        state.isPlaying = false
        applyStreamFailureOutcome(signal.httpCode, state, callbacks)
    }

    private fun stopMpvForRecovery() {
        suppressNextStopEndFile = true
        handleProvider()?.let { handle -> val _ = mpv.mpv_command(handle, arrayOf("stop")) }
    }

    private fun handleEndFile(dataPtr: Pointer?) {
        val endFile = if (dataPtr != null) MpvNative.MpvEventEndFile(dataPtr) else null
        val reason = endFile?.reason ?: 0
        if (suppressNextStopEndFile && reason == MpvNative.MPV_END_FILE_REASON_STOP) {
            suppressNextStopEndFile = false
            hlsFailureTracker.reset()
            return
        }
        if (abortHandledForCurrentLoad) {
            hlsFailureTracker.reset()
            return
        }
        val context = EndFileContext(
            reason = reason,
            error = endFile?.error ?: 0,
            httpCode = hlsFailureTracker.currentHttpErrorCode(),
            wasTailEos = reachedVodTailEos
        )
        resetFailureState()
        handleEndFileEvent(context, state, callbacks)
    }

    private fun handlePropertyChange(dataPtr: Pointer?) {
        if (dataPtr == null) return
        val prop = MpvNative.MpvEventProperty(dataPtr)
        val handle = handleProvider() ?: return
        when (prop.name) {
            "vf" ->
                mpvLogger.d { "[MPV Filter Change] Active vf: '${getMpvPropertyString(mpv, handle, "vf") ?: "none"}'" }

            "glsl-shaders" ->
                mpvLogger.d { "[MPV Shaders Change] '${getMpvPropertyString(mpv, handle, "glsl-shaders") ?: "none"}'" }

            "track-list/count" -> extractAndApplyTracks(mpv, handle, callbacks.onSetTracks)
            else -> applyTypedPropertyValue(
                prop,
                state,
                renderer,
                callbacks.onSetBuffering,
                callbacks.onUpdateTime
            )
        }
    }

    private companion object {
        const val EVENT_WAIT_TIMEOUT_SEC = 0.05
        val OBSERVED_PROPERTIES = listOf(
            "time-pos" to MpvNative.MPV_FORMAT_DOUBLE,
            "duration" to MpvNative.MPV_FORMAT_DOUBLE,
            "pause" to MpvNative.MPV_FORMAT_FLAG,
            "paused-for-cache" to MpvNative.MPV_FORMAT_FLAG,
            "dwidth" to MpvNative.MPV_FORMAT_INT64,
            "dheight" to MpvNative.MPV_FORMAT_INT64,
            "track-list/count" to MpvNative.MPV_FORMAT_INT64,
            "eof-reached" to MpvNative.MPV_FORMAT_FLAG,
            "demuxer-cache-duration" to MpvNative.MPV_FORMAT_DOUBLE,
            "container-fps" to MpvNative.MPV_FORMAT_DOUBLE,
            "estimated-vf-fps" to MpvNative.MPV_FORMAT_DOUBLE,
            "vf" to MpvNative.MPV_FORMAT_STRING,
            "glsl-shaders" to MpvNative.MPV_FORMAT_STRING,
            "volume" to MpvNative.MPV_FORMAT_DOUBLE,
            "mute" to MpvNative.MPV_FORMAT_FLAG
        )
    }
}

private data class EndFileContext(
    val reason: Int,
    val error: Int,
    val httpCode: Int?,
    val wasTailEos: Boolean
)

private fun logDesktopMpvMessage(
    dataPtr: Pointer?,
    hlsFailureTracker: DesktopMpvHlsFailureTracker
): HlsSegmentAbortSignal? {
    if (dataPtr == null) return null
    val logMsg = MpvNative.MpvEventLogMessage(dataPtr)
    val prefix = logMsg.prefix ?: "mpv"
    val level = logMsg.level ?: "info"
    val text = (logMsg.text.orEmpty()).trim()
    val isNoisy =
        text.isBlank() ||
                prefix.startsWith("cache") ||
                text.contains("Linearizing discontinuity")
    if (!isNoisy) {
        mpvLogger.d { "[MPV Native][$prefix][$level] $text" }
    }
    return hlsFailureTracker.onLogMessage(text)
}

private fun handleEndFileEvent(
    context: EndFileContext,
    state: PlaybackState,
    callbacks: DesktopMpvCallbacks
) {
    mpvLogger.d {
        "[MPV Event] END_FILE reason=${context.reason} error=${context.error} httpCode=${context.httpCode ?: 0}"
    }
    state.isPlaying = false
    val bufferedEdgeSec = maxOf(state.currentTime, state.currentTime + state.bufferAheadSeconds)
    val isNearEndOfStream = context.wasTailEos ||
            DesktopMpvStreamRecovery.isNearVodEndOfStream(bufferedEdgeSec, state.duration)
    val isFailureReason = context.reason == MpvNative.MPV_END_FILE_REASON_ERROR ||
            (context.reason == MpvNative.MPV_END_FILE_REASON_EOF && context.httpCode != null)
    if (isFailureReason && !isNearEndOfStream) {
        applyStreamFailureOutcome(context.httpCode, state, callbacks)
    } else {
        callbacks.onSetBuffering(false)
    }
}

private fun applyStreamFailureOutcome(
    httpCode: Int?,
    state: PlaybackState,
    callbacks: DesktopMpvCallbacks
) {
    if (callbacks.onPlaybackError(httpCode)) {
        callbacks.onSetBuffering(true)
        state.playbackError = null
    } else {
        callbacks.onSetBuffering(false)
        state.playbackError = DesktopMpvStreamRecovery.formatPlaybackError(httpCode)
    }
}
