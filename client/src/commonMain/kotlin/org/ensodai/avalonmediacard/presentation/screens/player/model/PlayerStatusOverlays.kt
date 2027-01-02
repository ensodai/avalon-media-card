package org.ensodai.avalonmediacard.presentation.screens.player.model

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack

private const val CHANNELS_MONO = 1
private const val CHANNELS_STEREO = 2
private const val CHANNELS_SURROUND_5_1 = 6
private const val CHANNELS_SURROUND_7_1 = 8

sealed interface PlayerBufferingReason {
    data object Default : PlayerBufferingReason
    data class SwitchingAudio(val trackName: String) : PlayerBufferingReason
    data class SwitchingQuality(val qualityLabel: String) : PlayerBufferingReason
    data class LoadingEpisode(val episodeTitle: String) : PlayerBufferingReason
}

enum class PlayerOsdKind {
    AUDIO,
    SUBTITLE,
    SUBTITLE_OFF
}

data class PlayerOsdToast(
    val id: Long,
    val kind: PlayerOsdKind,
    val label: String
)

internal object PlayerTrackLabelFormatter {

    fun formatAudioTracks(tracks: List<AudioTrack>): List<Pair<AudioTrack, String>> {
        val baseLabels = tracks.map { formatAudioBaseLabel(it) }
        val counts = baseLabels.groupingBy { it }.eachCount()
        val seen = mutableMapOf<String, Int>()
        return tracks.mapIndexed { idx, track ->
            val base = baseLabels[idx]
            val label = if ((counts[base] ?: 0) > 1) {
                val ordinal = (seen[base] ?: 0) + 1
                seen[base] = ordinal
                "$base #$ordinal"
            } else {
                base
            }
            track to label
        }
    }

    fun formatSingleAudioLabel(track: AudioTrack, allTracks: List<AudioTrack>): String =
        formatAudioTracks(allTracks).find { it.first.id == track.id }?.second
            ?: formatAudioBaseLabel(track)

    fun formatSubtitleTracks(tracks: List<SubtitleTrack>): List<Pair<SubtitleTrack, String>> {
        val baseLabels = tracks.map { formatSubtitleBaseLabel(it) }
        val counts = baseLabels.groupingBy { it }.eachCount()
        val seen = mutableMapOf<String, Int>()
        return tracks.mapIndexed { idx, track ->
            val base = baseLabels[idx]
            val label = if ((counts[base] ?: 0) > 1) {
                val ordinal = (seen[base] ?: 0) + 1
                seen[base] = ordinal
                "$base #$ordinal"
            } else {
                base
            }
            track to label
        }
    }

    fun formatSingleSubtitleLabel(track: SubtitleTrack, allTracks: List<SubtitleTrack>): String =
        formatSubtitleTracks(allTracks).find { it.first.id == track.id }?.second
            ?: formatSubtitleBaseLabel(track)

    private fun formatAudioBaseLabel(track: AudioTrack): String {
        val base = track.name.trim().ifEmpty { track.language?.trim().orEmpty().ifEmpty { "Audio" } }
        val channelLabel = when (track.channels) {
            CHANNELS_MONO -> "1.0"
            CHANNELS_STEREO -> "2.0"
            CHANNELS_SURROUND_5_1 -> "5.1"
            CHANNELS_SURROUND_7_1 -> "7.1"
            else -> null
        }
        val shouldAppendChannel = channelLabel != null && !base.contains(channelLabel, ignoreCase = true)
        return if (shouldAppendChannel) "$base · $channelLabel" else base
    }

    private fun formatSubtitleBaseLabel(track: SubtitleTrack): String =
        track.name.trim().ifEmpty { track.language?.trim().orEmpty().ifEmpty { "Subtitle" } }
}
