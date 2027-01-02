package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Pointer
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackState

private const val VOLUME_PERCENT_SCALE = 100.0

internal fun applyTypedPropertyValue(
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

internal fun extractAndApplyTracks(
    mpv: MpvNative,
    handle: Pointer,
    onSetTracks: (List<AudioTrack>, List<SubtitleTrack>) -> Unit
) {
    val count = getMpvPropertyString(mpv, handle, "track-list/count")?.toIntOrNull() ?: 0
    val rawAudioList = mutableListOf<MpvRawAudioTrack>()
    val rawSubList = mutableListOf<MpvRawSubtitleTrack>()

    for (index in 0 until count) {
        val type = getMpvPropertyString(mpv, handle, "track-list/$index/type") ?: continue
        val header = readTrackHeader(mpv, handle, index)
        when (type) {
            "audio" -> rawAudioList.add(readRawAudioTrack(mpv, handle, index, header))
            "sub" -> rawSubList.add(
                MpvRawSubtitleTrack(
                    id = header.id,
                    title = header.title,
                    lang = header.lang,
                    isExternal = false,
                    externalUrl = null,
                    isSelected = header.isSelected
                )
            )
        }
    }
    val finalAudio = MpvTrackMapper.mapAudioTracks(rawAudioList)
    val (subList, _) = MpvTrackMapper.mapSubtitleTracks(rawSubList)
    onSetTracks(finalAudio, subList)
}

internal fun getMpvPropertyString(mpv: MpvNative, handle: Pointer, name: String): String? {
    val ptr = mpv.mpv_get_property_string(handle, name) ?: return null
    return try {
        ptr.getString(0)
    } finally {
        mpv.mpv_free(ptr)
    }
}

private data class MpvTrackHeader(
    val id: String,
    val title: String?,
    val lang: String?,
    val isSelected: Boolean,
    val isDefault: Boolean
)

private fun readTrackHeader(mpv: MpvNative, handle: Pointer, index: Int): MpvTrackHeader =
    MpvTrackHeader(
        id = getMpvPropertyString(mpv, handle, "track-list/$index/id") ?: (index + 1).toString(),
        title = getMpvPropertyString(mpv, handle, "track-list/$index/title"),
        lang = getMpvPropertyString(mpv, handle, "track-list/$index/lang"),
        isSelected = getMpvPropertyString(mpv, handle, "track-list/$index/selected") == "yes",
        isDefault = getMpvPropertyString(mpv, handle, "track-list/$index/default") == "yes"
    )

private fun readRawAudioTrack(
    mpv: MpvNative,
    handle: Pointer,
    index: Int,
    header: MpvTrackHeader
): MpvRawAudioTrack {
    val bitrate =
        getMpvPropertyString(mpv, handle, "track-list/$index/demux-bitrate")?.toLongOrNull()
            ?: getMpvPropertyString(mpv, handle, "track-list/$index/hls-bitrate")?.toLongOrNull()
    return MpvRawAudioTrack(
        id = header.id,
        title = header.title,
        lang = header.lang,
        codec = getMpvPropertyString(mpv, handle, "track-list/$index/codec"),
        channels = getMpvPropertyString(mpv, handle, "track-list/$index/audio-channels")?.toIntOrNull(),
        bitrate = bitrate,
        isSelected = header.isSelected,
        isDefault = header.isDefault
    )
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
