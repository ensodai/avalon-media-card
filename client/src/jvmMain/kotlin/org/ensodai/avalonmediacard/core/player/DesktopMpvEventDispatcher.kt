package org.ensodai.avalonmediacard.core.player

import org.ensodai.avalonmediacard.contract.logging.AppLogging

import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackState

private val mpvLogger = AppLogging.logger("DesktopMpvEventDispatcher")

internal class DesktopMpvCallbacks(
    val onSetBuffering: (Boolean) -> Unit,
    val onUpdateTime: (Double) -> Unit,
    val onSetTracks: (List<AudioTrack>, List<SubtitleTrack>) -> Unit,
    val onFileLoaded: () -> Unit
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
            MpvNative.MPV_EVENT_LOG_MESSAGE -> logDesktopMpvMessage(event.data)
            MpvNative.MPV_EVENT_FILE_LOADED -> {
                mpvLogger.d { "[MPV Event] FILE_LOADED" }
                state.isPlaying = true
                handleProvider()?.let { extractAndApplyTracks(mpv, it, callbacks.onSetTracks) }
                callbacks.onFileLoaded()
                renderer.requestImmediateRedraw()
            }
            MpvNative.MPV_EVENT_PLAYBACK_RESTART -> {
                mpvLogger.d { "[MPV Event] PLAYBACK_RESTART" }
                state.isBuffering = false
                state.isPlaying = true
                renderer.requestImmediateRedraw()
            }
            MpvNative.MPV_EVENT_END_FILE -> handleEndFileEvent(event.data, state)
        }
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

private const val VOLUME_PERCENT_SCALE = 100.0
private const val SOURCE_UNAVAILABLE_ERROR =
    "Источник недоступен (ошибка 503 / сбой загрузки потока). " +
        "Пожалуйста, выберите другой источник."

private fun logDesktopMpvMessage(dataPtr: Pointer?) {
    if (dataPtr == null) return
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
}

private const val EOS_ERROR_TOLERANCE_SEC = 45.0

private fun handleEndFileEvent(dataPtr: Pointer?, state: PlaybackState) {
    val endFile = if (dataPtr != null) MpvNative.MpvEventEndFile(dataPtr) else null
    val reason = endFile?.reason ?: 0
    val error = endFile?.error ?: 0
    mpvLogger.d { "[MPV Event] END_FILE reason=$reason error=$error" }
    state.isBuffering = false
    state.isPlaying = false
    val isNearEndOfStream = state.duration > 0.0 &&
        (state.duration - state.currentTime) <= EOS_ERROR_TOLERANCE_SEC
    if (reason == MpvNative.MPV_END_FILE_REASON_ERROR && !isNearEndOfStream) {
        state.playbackError = SOURCE_UNAVAILABLE_ERROR
    }
}

private fun applyTypedPropertyValue(
    prop: MpvNative.MpvEventProperty,
    state: PlaybackState,
    renderer: DesktopMpvRenderer,
    onSetBuffering: (Boolean) -> Unit,
    onUpdateTime: (Double) -> Unit
) {
    val data = prop.data ?: return
    when (prop.format) {
        MpvNative.MPV_FORMAT_DOUBLE ->
            applyDoubleProperty(prop.name, data.getDouble(0), state, onUpdateTime)
        MpvNative.MPV_FORMAT_FLAG ->
            applyFlagProperty(prop.name, data.getInt(0) != 0, state, onSetBuffering)
        MpvNative.MPV_FORMAT_INT64 ->
            applyInt64Property(prop.name, data.getLong(0).toInt(), renderer)
    }
}

private fun applyDoubleProperty(
    name: String?,
    value: Double,
    state: PlaybackState,
    onUpdateTime: (Double) -> Unit
) {
    when (name) {
        "time-pos" -> onUpdateTime(value)
        "duration" -> state.duration = value
        "demuxer-cache-duration" -> state.bufferAheadSeconds = value.coerceAtLeast(0.0)
        "container-fps" -> if (state.fps == null || state.fps == 0.0) state.fps = value
        "estimated-vf-fps" -> if (value > 0.0) state.fps = value
        "volume" -> state.volume = (value / VOLUME_PERCENT_SCALE).coerceIn(0.0, 1.0)
    }
}

private fun applyFlagProperty(
    name: String?,
    value: Boolean,
    state: PlaybackState,
    onSetBuffering: (Boolean) -> Unit
) {
    when (name) {
        "pause" -> state.isPlaying = !value
        "paused-for-cache" -> onSetBuffering(value)
        "eof-reached" -> if (value) state.isPlaying = false
        "mute" -> state.isMuted = value
    }
}

private fun applyInt64Property(
    name: String?,
    value: Int,
    renderer: DesktopMpvRenderer
) {
    when (name) {
        "dwidth" -> renderer.updateVideoDimension(width = value)
        "dheight" -> renderer.updateVideoDimension(height = value)
    }
}

private fun extractAndApplyTracks(
    mpv: MpvNative,
    handle: Pointer,
    onSetTracks: (List<AudioTrack>, List<SubtitleTrack>) -> Unit
) {
    val count = getMpvPropertyString(mpv, handle, "track-list/count")?.toIntOrNull() ?: 0
    val rawAudioList = mutableListOf<MpvRawAudioTrack>()
    val rawSubList = mutableListOf<MpvRawSubtitleTrack>()

    for (i in 0 until count) {
        val type = getMpvPropertyString(mpv, handle, "track-list/$i/type") ?: continue
        val id = getMpvPropertyString(mpv, handle, "track-list/$i/id") ?: (i + 1).toString()
        val title = getMpvPropertyString(mpv, handle, "track-list/$i/title")
        val lang = getMpvPropertyString(mpv, handle, "track-list/$i/lang")
        val isSelected = getMpvPropertyString(mpv, handle, "track-list/$i/selected") == "yes"
        val isDefault = getMpvPropertyString(mpv, handle, "track-list/$i/default") == "yes"

        when (type) {
            "audio" -> rawAudioList.add(readRawAudioTrack(mpv, handle, i, id, title, lang, isSelected, isDefault))
            "sub" -> rawSubList.add(MpvRawSubtitleTrack(id, title, lang, false, null, isSelected))
        }
    }
    val finalAudio = MpvTrackMapper.mapAudioTracks(rawAudioList)
    val (subList, _) = MpvTrackMapper.mapSubtitleTracks(rawSubList)
    onSetTracks(finalAudio, subList)
}

@Suppress("LongParameterList")
private fun readRawAudioTrack(
    mpv: MpvNative,
    handle: Pointer,
    index: Int,
    id: String,
    title: String?,
    lang: String?,
    isSelected: Boolean,
    isDefault: Boolean
): MpvRawAudioTrack {
    val bitrate =
        getMpvPropertyString(mpv, handle, "track-list/$index/demux-bitrate")?.toLongOrNull()
            ?: getMpvPropertyString(mpv, handle, "track-list/$index/hls-bitrate")?.toLongOrNull()
    return MpvRawAudioTrack(
        id = id,
        title = title,
        lang = lang,
        codec = getMpvPropertyString(mpv, handle, "track-list/$index/codec"),
        channels = getMpvPropertyString(mpv, handle, "track-list/$index/audio-channels")?.toIntOrNull(),
        bitrate = bitrate,
        isSelected = isSelected,
        isDefault = isDefault
    )
}

private fun getMpvPropertyString(mpv: MpvNative, handle: Pointer, name: String): String? {
    val ptr = mpv.mpv_get_property_string(handle, name) ?: return null
    return try {
        ptr.getString(0)
    } finally {
        mpv.mpv_free(ptr)
    }
}
