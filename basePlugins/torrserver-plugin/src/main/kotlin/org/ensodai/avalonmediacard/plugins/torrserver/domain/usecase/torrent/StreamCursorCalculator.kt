package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamCursor

fun calculateTargetCursor(streams: List<MediaStream>): StreamCursor? {
    val mapped = streams.filter { it.isMapped }
    val first = mapped.firstOrNull()
    val recent = mapped
        .filter { it.isWatched || it.watchedProgressSeconds != null }
        .maxWithOrNull(
            compareBy<MediaStream> { it.lastWatchedAtEpochMs ?: 0L }
                .thenBy { it.seasonNumber ?: 0 }
                .thenBy { it.episodeNumber ?: 0 }
        )
    return when {
        first == null -> null
        recent != null -> resolveRecentCursor(mapped, recent) ?: defaultCursorFor(first)
        else -> defaultCursorFor(first)
    }
}

private fun resolveRecentCursor(mapped: List<MediaStream>, recent: MediaStream): StreamCursor? {
    val season = recent.seasonNumber ?: 1
    val episode = recent.episodeNumber ?: 1
    return if (!recent.isWatched) {
        StreamCursor(season, episode, recent.watchedProgressSeconds, recent.episodeName)
    } else {
        mapped.find { it.seasonNumber == season && it.episodeNumber == episode + 1 }?.let { nextEp ->
            StreamCursor(season, episode + 1, null, nextEp.episodeName)
        }
    }
}

private fun defaultCursorFor(stream: MediaStream): StreamCursor = StreamCursor(
    season = stream.seasonNumber ?: 1,
    episode = stream.episodeNumber ?: 1,
    progressSeconds = stream.watchedProgressSeconds,
    episodeName = stream.episodeName
)

fun resolveTargetStream(
    mappedStreams: List<MediaStream>,
    targetSeason: Int? = null,
    targetEpisode: Int? = null
): Pair<MediaStream, StreamCursor?>? {
    val mapped = mappedStreams.filter { it.isMapped }
    return when {
        mapped.isEmpty() -> mappedStreams.firstOrNull()?.let { it to null }
        targetSeason != null && targetEpisode != null -> findExplicitTarget(mapped, targetSeason, targetEpisode)
        else -> findSeasonOrResumeTarget(mapped, targetSeason)
    }
}

private fun findExplicitTarget(
    mapped: List<MediaStream>,
    targetSeason: Int,
    targetEpisode: Int
): Pair<MediaStream, StreamCursor?>? {
    val target = mapped.find { it.seasonNumber == targetSeason && it.episodeNumber == targetEpisode }
        ?: mapped.firstOrNull { it.seasonNumber == targetSeason }
        ?: mapped.firstOrNull()
    return target?.let {
        it to StreamCursor(
            season = it.seasonNumber ?: targetSeason,
            episode = it.episodeNumber ?: targetEpisode,
            progressSeconds = it.watchedProgressSeconds,
            episodeName = it.episodeName
        )
    }
}

private fun findSeasonOrResumeTarget(
    mapped: List<MediaStream>,
    targetSeason: Int?
): Pair<MediaStream, StreamCursor?>? {
    val candidates = if (targetSeason != null) {
        mapped.filter { it.seasonNumber == targetSeason }.ifEmpty { mapped }
    } else {
        mapped
    }
    val cursor = calculateTargetCursor(candidates)
    val stream = if (cursor != null) {
        candidates.find { it.seasonNumber == cursor.season && it.episodeNumber == cursor.episode }
            ?: candidates.firstOrNull()
    } else {
        candidates.firstOrNull()
    }
    return stream?.let { it to cursor }
}
