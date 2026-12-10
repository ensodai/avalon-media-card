package org.ensodai.avalonmediacard.core.player

import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack

internal data class ParsedExoTracks(
    val audioTracks: List<AudioTrack>,
    val subtitleTracks: List<SubtitleTrack>,
    val selectedAudio: AudioTrack?,
    val selectedSubtitle: SubtitleTrack?
)

internal object AndroidPlaybackTrackHelper {

    private const val COMPOSITE_TRACK_PARTS = 2

    fun parseTracks(tracks: Tracks): ParsedExoTracks {
        val audioTracks = mutableListOf<AudioTrack>()
        val subtitleTracks = mutableListOf<SubtitleTrack>()
        var selectedAudio: AudioTrack? = null
        var selectedSubtitle: SubtitleTrack? = null

        for ((groupIndex, group) in tracks.groups.withIndex()) {
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    val found = extractAudioGroup(groupIndex, group, audioTracks)
                    if (found != null) selectedAudio = found
                }
                C.TRACK_TYPE_TEXT -> {
                    val found = extractSubtitleGroup(groupIndex, group, subtitleTracks)
                    if (found != null) selectedSubtitle = found
                }
            }
        }
        return ParsedExoTracks(audioTracks, subtitleTracks, selectedAudio, selectedSubtitle)
    }

    private fun extractAudioGroup(
        groupIndex: Int,
        group: Tracks.Group,
        targetList: MutableList<AudioTrack>
    ): AudioTrack? {
        var selected: AudioTrack? = null
        for (trackIndex in 0 until group.length) {
            val format = group.getTrackFormat(trackIndex)
            val channels = format.channelCount
            val baseName = format.label ?: format.language ?: "Audio ${targetList.size + 1}"
            val isSelected = group.isTrackSelected(trackIndex)
            val track = AudioTrack(
                id = "$groupIndex:$trackIndex",
                name = if (channels > 0) "$baseName ($channels ch)" else baseName,
                language = format.language,
                channels = if (channels > 0) channels else null,
                isDefault = isSelected
            )
            targetList.add(track)
            if (isSelected) selected = track
        }
        return selected
    }

    private fun extractSubtitleGroup(
        groupIndex: Int,
        group: Tracks.Group,
        targetList: MutableList<SubtitleTrack>
    ): SubtitleTrack? {
        var selected: SubtitleTrack? = null
        for (trackIndex in 0 until group.length) {
            val format = group.getTrackFormat(trackIndex)
            val name = format.label ?: format.language ?: "Subtitles ${targetList.size + 1}"
            val isSelected = group.isTrackSelected(trackIndex)
            val track = SubtitleTrack(
                id = "$groupIndex:$trackIndex",
                name = name,
                language = format.language,
                isExternal = false,
                url = null
            )
            targetList.add(track)
            if (isSelected) selected = track
        }
        return selected
    }

    fun selectTrackById(exoPlayer: ExoPlayer, trackId: String, trackType: Int) {
        val target = resolveTrackTarget(exoPlayer, trackId, trackType) ?: return
        applyOverride(exoPlayer, target.first, target.second, trackType)
    }

    private fun resolveTrackTarget(
        exoPlayer: ExoPlayer,
        trackId: String,
        trackType: Int
    ): Pair<Tracks.Group, Int>? {
        val parts = trackId.split(":")
        val groups = exoPlayer.currentTracks.groups
        return if (parts.size == COMPOSITE_TRACK_PARTS) {
            val groupIdx = parts[0].toIntOrNull()
            val trackIdx = parts[1].toIntOrNull()
            if (groupIdx != null && trackIdx != null && groupIdx in groups.indices) {
                groups[groupIdx] to trackIdx
            } else {
                null
            }
        } else {
            trackId.toIntOrNull()?.let { flatIdx -> findFlatTrackTarget(groups, trackType, flatIdx) }
        }
    }

    private fun findFlatTrackTarget(
        groups: List<Tracks.Group>,
        trackType: Int,
        flatTargetIndex: Int
    ): Pair<Tracks.Group, Int>? {
        var runningIndex = 0
        for (group in groups) {
            if (group.type != trackType) continue
            for (i in 0 until group.length) {
                if (runningIndex == flatTargetIndex || (runningIndex + 1) == flatTargetIndex) {
                    return group to i
                }
                runningIndex++
            }
        }
        return null
    }

    private fun applyOverride(
        exoPlayer: ExoPlayer,
        group: Tracks.Group,
        trackIndex: Int,
        trackType: Int
    ) {
        val override = TrackSelectionOverride(group.mediaTrackGroup, trackIndex)
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(trackType)
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(override)
            .build()
    }
}
