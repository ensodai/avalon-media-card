package org.ensodai.avalonmediacard.presentation.screens.mediaSources.model

import androidx.compose.runtime.Immutable
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.slot.Action

private const val SECONDS_PER_HOUR = 3600
private const val SECONDS_PER_MINUTE = 60

/**
 * **Media Source UI Item (Sealed Interface)**
 *
 * Represents strongly-typed UI models for media sources displayed in the MediaSources drawer.
 */
@Immutable
sealed interface MediaSourceUiItem {
    val id: String
    val stream: MediaStream
    val clickAction: Action?
        get() = stream.clickAction
}

/**
 * 1. Torrent source item (Jackett / Prowlarr / TorrServer).
 */
@Immutable
data class TorrentSourceUiItem(
    override val stream: MediaStream,
    val title: String,
    val sizeBytes: Long?,
    val seeders: Int?,
    val leechers: Int?,
    val quality: String?,
    val format: String?,
    val videoCodec: String?,
    val audioCodec: String?,
    val isHdr: Boolean,
    val sourceName: String
) : MediaSourceUiItem {
    override val id: String = stream.id.ifBlank {
        stream.url.ifBlank { "${title}_${sizeBytes ?: "none"}_${seeders ?: "none"}" }
    }
}

/**
 * 2. Movie online source item (Rutube, VK, AniLibria, Collaps...).
 */
@Immutable
data class MovieSourceUiItem(
    override val stream: MediaStream,
    val title: String,
    val durationSeconds: Double?,
    val durationFormatted: String?,
    val quality: String,
    val channel: String?
) : MediaSourceUiItem {
    override val id: String = stream.id.ifBlank {
        stream.url.ifBlank { "${title}_${channel ?: "none"}_$quality" }
    }
}

/**
 * 3. Season group source item (Batch of episodes: Rutube, VK...).
 */
@Immutable
data class SeasonGroupSourceUiItem(
    override val stream: MediaStream,
    val title: String,
    val seasonNumber: Int,
    val episodesCount: Int,
    val episodesTotal: Int? = null,
    val quality: String,
    val channel: String?
) : MediaSourceUiItem {
    override val id: String = stream.id.ifBlank {
        stream.url.ifBlank { "${title}_${seasonNumber}_$episodesCount" }
    }
}

/**
 * 4. Single episode source item (Direct episode playback).
 */
@Immutable
data class SingleEpisodeSourceUiItem(
    override val stream: MediaStream,
    val title: String,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val durationSeconds: Double?,
    val durationFormatted: String?,
    val quality: String,
    val channel: String?
) : MediaSourceUiItem {
    override val id: String = stream.id.ifBlank {
        stream.url.ifBlank { "${title}_${seasonNumber ?: "none"}_${episodeNumber ?: "none"}_${channel ?: "none"}" }
    }
}

/**
 * Maps a canonical [MediaStream] into a strongly typed [MediaSourceUiItem].
 */
fun MediaStream.toSourceUiItem(isTvShow: Boolean): MediaSourceUiItem {
    val isTorrent = type == StreamType.Torrent || type == StreamType.Magnet
    val season = seasonNumber
    return when {
        isTorrent -> toTorrentUiItem()
        season != null && episodeNumber == null -> toSeasonGroupUiItem(season)
        !isTvShow -> toMovieUiItem()
        else -> toSingleEpisodeUiItem()
    }
}

private fun MediaStream.toTorrentUiItem(): TorrentSourceUiItem = TorrentSourceUiItem(
    stream = this,
    title = title.ifBlank { sourceName },
    sizeBytes = sizeBytes,
    seeders = seeders,
    leechers = leechers,
    quality = quality,
    format = format,
    videoCodec = videoCodec,
    audioCodec = audioCodec,
    isHdr = isHdr,
    sourceName = sourceName
)

private fun MediaStream.toSeasonGroupUiItem(season: Int): SeasonGroupSourceUiItem = SeasonGroupSourceUiItem(
    stream = this,
    title = title,
    seasonNumber = season,
    episodesCount = episodesCount ?: 1,
    episodesTotal = episodesTotal,
    quality = quality ?: "Auto",
    channel = episodeName
)

private fun MediaStream.toMovieUiItem(): MovieSourceUiItem = MovieSourceUiItem(
    stream = this,
    title = title.ifBlank { sourceName },
    durationSeconds = durationSeconds,
    durationFormatted = durationSeconds?.let { formatDuration(it.toLong()) },
    quality = quality ?: "Auto",
    channel = episodeName
)

private fun MediaStream.toSingleEpisodeUiItem(): SingleEpisodeSourceUiItem {
    val fallbackChannel = if (seasonNumber != null && episodeNumber != null) {
        "S${seasonNumber ?: "none"}E${episodeNumber ?: "none"}"
    } else {
        null
    }
    return SingleEpisodeSourceUiItem(
        stream = this,
        title = title.ifBlank { sourceName },
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        durationSeconds = durationSeconds,
        durationFormatted = durationSeconds?.let { formatDuration(it.toLong()) },
        quality = quality ?: "Auto",
        channel = episodeName ?: fallbackChannel
    )
}

private fun formatDuration(seconds: Long): String {
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = (seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}
