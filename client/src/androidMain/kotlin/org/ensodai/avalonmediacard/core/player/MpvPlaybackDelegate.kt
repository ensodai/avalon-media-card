package org.ensodai.avalonmediacard.core.player

import android.util.Log
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackState

@Serializable
private data class AndroidMpvTrackItem(
    val id: Int,
    val type: String,
    val title: String? = null,
    val lang: String? = null,
    val default: Boolean? = null,
    val selected: Boolean? = null,
    val external: Boolean? = null,
    val codec: String? = null,
    @SerialName("demux-bitrate") val demuxBitrate: Long? = null,
    @SerialName("external-filename") val externalFilename: String? = null,
    @SerialName("audio-channels") val audioChannels: Long? = null
)

internal class MpvPlaybackDelegate(
    private val mpv: MPV,
    private val state: PlaybackState,
    private val scope: CoroutineScope,
    private val isAutoPlay: () -> Boolean,
    private val consumePendingSeekSeconds: () -> Double,
    private val onSetBuffering: (Boolean) -> Unit,
    private val onUpdateTime: (Double) -> Unit,
    private val onSetTracks: (List<AudioTrack>, List<SubtitleTrack>, AudioTrack?, SubtitleTrack?) -> Unit
) {
    private val logger = AppLogging.logger("MpvPlaybackController")
    private val json = Json { ignoreUnknownKeys = true }

    val logObserver = object : MPV.LogObserver {
        override fun logMessage(prefix: String, level: Int, text: String) {
            val trimmed = text.trim()
            val isNoisy =
                trimmed.isBlank() ||
                    prefix.startsWith("cache") ||
                    trimmed.contains("Linearizing discontinuity")
            if (!isNoisy) {
                Log.d("POMODORO_MPV_NATIVE", "[$prefix][$level] $trimmed")
            }
        }
    }

    val eventObserver = object : MPV.EventObserver {
        override fun eventProperty(property: String) = Unit

        override fun eventProperty(property: String, value: Long) {
            when (property) {
                "time-pos" -> onUpdateTime(value.toDouble())
                "duration" -> if (value > 0) state.duration = value.toDouble()
            }
        }

        override fun eventProperty(property: String, value: Boolean) {
            when (property) {
                "pause" -> state.isPlaying = !value
                "paused-for-cache" -> onSetBuffering(value)
            }
        }

        override fun eventProperty(property: String, value: Double) {
            when (property) {
                "time-pos" -> onUpdateTime(value)
                "duration" -> if (value > 0.0) state.duration = value
                "demuxer-cache-time" -> state.bufferAheadSeconds = value.coerceAtLeast(0.0)
            }
        }

        override fun eventProperty(property: String, value: String) {
            if (property == "track-list") parseAndApplyTrackList(value)
        }

        override fun eventProperty(property: String, value: MPVNode) = Unit

        override fun event(eventId: Int, data: MPVNode) {
            handleMpvLifecycleEvent(eventId)
        }
    }

    fun observeCoreProperties() {
        mpv.observeProperty("time-pos", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("pause", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("paused-for-cache", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("demuxer-cache-time", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("track-list", MPV.mpvFormat.MPV_FORMAT_STRING)
    }

    private fun handleMpvLifecycleEvent(eventId: Int) {
        when (eventId) {
            MPV.mpvEvent.MPV_EVENT_START_FILE -> onSetBuffering(true)
            MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> onFileLoaded()
            MPV.mpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                onSetBuffering(false)
                if (isAutoPlay()) state.isPlaying = true
            }
            MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                onSetBuffering(false)
                state.isPlaying = false
                if (state.duration <= 0.0) {
                    state.playbackError = SOURCE_UNAVAILABLE_ERROR
                }
            }
        }
    }

    private fun onFileLoaded() {
        onSetBuffering(false)
        if (isAutoPlay()) state.isPlaying = true
        val seekSec = consumePendingSeekSeconds()
        if (seekSec > 0.0) {
            val secInt = seekSec.toInt()
            scope.launch(Dispatchers.IO) { mpv.setPropertyInt("time-pos", secInt) }
        }
        scope.launch(Dispatchers.IO) {
            val trackListStr = mpv.getPropertyString("track-list")
            if (!trackListStr.isNullOrBlank()) {
                scope.launch(Dispatchers.Main) { parseAndApplyTrackList(trackListStr) }
            }
        }
    }

    private fun parseAndApplyTrackList(jsonString: String) {
        try {
            val items = json.decodeFromString<List<AndroidMpvTrackItem>>(jsonString)
            val rawAudio = items.filter { it.type == "audio" }.map {
                MpvRawAudioTrack(
                    id = it.id.toString(),
                    title = it.title,
                    lang = it.lang,
                    codec = it.codec,
                    channels = it.audioChannels?.toInt(),
                    bitrate = it.demuxBitrate,
                    isSelected = it.selected == true,
                    isDefault = it.default == true
                )
            }
            val rawSubs = items.filter { it.type == "sub" }.map {
                MpvRawSubtitleTrack(
                    id = it.id.toString(),
                    title = it.title,
                    lang = it.lang,
                    isExternal = it.external == true,
                    externalUrl = it.externalFilename,
                    isSelected = it.selected == true
                )
            }
            val finalAudio = MpvTrackMapper.mapAudioTracks(rawAudio)
            val (finalSubs, selectedSub) = MpvTrackMapper.mapSubtitleTracks(rawSubs)
            val selectedAudio = finalAudio.find { it.isDefault } ?: finalAudio.firstOrNull()
            onSetTracks(finalAudio, finalSubs, selectedAudio, selectedSub)
        } catch (e: SerializationException) {
            logger.e(e) { "Failed to parse track-list JSON" }
        }
    }

    private companion object {
        const val SOURCE_UNAVAILABLE_ERROR =
            "Источник недоступен (ошибка 503 / сбой загрузки). " +
                "Пожалуйста, выберите другой источник."
    }
}
