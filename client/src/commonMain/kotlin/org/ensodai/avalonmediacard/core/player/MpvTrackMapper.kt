package org.ensodai.avalonmediacard.core.player

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack

private const val CHANNELS_STEREO = 2
private const val CHANNELS_MONO = 1
private const val CHANNELS_SURROUND_5_1 = 6
private const val CHANNELS_SURROUND_7_1 = 8

internal data class MpvRawAudioTrack(
    val id: String,
    val title: String?,
    val lang: String?,
    val codec: String?,
    val channels: Int?,
    val bitrate: Long?,
    val isSelected: Boolean,
    val isDefault: Boolean
)

internal data class MpvRawSubtitleTrack(
    val id: String,
    val title: String?,
    val lang: String?,
    val isExternal: Boolean,
    val externalUrl: String?,
    val isSelected: Boolean
)

internal object MpvTrackMapper {

    fun mapAudioTracks(
        rawAudioList: List<MpvRawAudioTrack>,
        defaultFallbackName: String = "Default Audio"
    ): List<AudioTrack> {
        return when {
            rawAudioList.isEmpty() -> emptyList()
            isHlsDuplicateRenditions(rawAudioList) -> {
                val best = rawAudioList.find { it.isSelected }
                    ?: rawAudioList.maxByOrNull { it.bitrate ?: 0L }
                    ?: rawAudioList.first()
                listOf(
                    AudioTrack(
                        id = best.id,
                        name = best.lang?.takeIf { it.isNotBlank() } ?: defaultFallbackName,
                        language = best.lang,
                        channels = best.channels,
                        isDefault = true
                    )
                )
            }
            else -> {
                val langCounts = rawAudioList
                    .groupingBy { it.title?.ifBlank { null } ?: it.lang ?: "Audio" }
                    .eachCount()
                rawAudioList.mapIndexed { index, track ->
                    mapSingleAudioTrack(index, track, langCounts)
                }
            }
        }
    }

    fun mapSubtitleTracks(
        rawSubList: List<MpvRawSubtitleTrack>
    ): Pair<List<SubtitleTrack>, SubtitleTrack?> {
        var selected: SubtitleTrack? = null
        val mapped = rawSubList.mapIndexed { index, item ->
            val displayName = item.title?.takeIf { it.isNotBlank() }
                ?: item.lang?.takeIf { it.isNotBlank() }
                ?: "Subtitles ${index + 1}"
            SubtitleTrack(
                id = item.id,
                name = displayName,
                language = item.lang,
                isExternal = item.isExternal,
                url = item.externalUrl
            ).also { track ->
                if (item.isSelected) selected = track
            }
        }
        return mapped to selected
    }

    private fun isHlsDuplicateRenditions(rawAudioList: List<MpvRawAudioTrack>): Boolean =
        rawAudioList.size > 1 &&
            rawAudioList.all { it.title.isNullOrBlank() } &&
            rawAudioList.map { it.lang }.distinct().size == 1 &&
            rawAudioList.map { it.codec }.distinct().size == 1 &&
            rawAudioList.map { it.channels }.distinct().size == 1

    private fun mapSingleAudioTrack(
        index: Int,
        track: MpvRawAudioTrack,
        langCounts: Map<String, Int>
    ): AudioTrack {
        val baseName = track.title?.takeIf { it.isNotBlank() }
            ?: track.lang?.takeIf { it.isNotBlank() }
            ?: "Audio ${index + 1}"
        val displayName = if ((langCounts[baseName] ?: 0) > 1) {
            formatDisambiguatedName(baseName, index, track)
        } else {
            baseName
        }
        return AudioTrack(
            id = track.id,
            name = displayName,
            language = track.lang,
            channels = track.channels,
            isDefault = track.isSelected || track.isDefault
        )
    }

    private fun formatDisambiguatedName(
        baseName: String,
        index: Int,
        track: MpvRawAudioTrack
    ): String {
        val codecLabel = track.codec?.uppercase()?.takeIf { it.isNotBlank() }
        val chLabel = when (track.channels) {
            CHANNELS_SURROUND_5_1 -> "5.1"
            CHANNELS_SURROUND_7_1 -> "7.1"
            CHANNELS_STEREO -> "2.0"
            CHANNELS_MONO -> "1.0"
            else -> null
        }
        val techSpecs = listOfNotNull(codecLabel, chLabel).joinToString(" ")
        return if (techSpecs.isNotBlank()) "$baseName ($techSpecs)" else "$baseName #${index + 1}"
    }
}
