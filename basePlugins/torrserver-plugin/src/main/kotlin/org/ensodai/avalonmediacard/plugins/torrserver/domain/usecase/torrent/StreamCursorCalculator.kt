package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamCursor
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalStreamCursor
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalTargetStream

fun calculateTargetCursor(streams: List<MediaStream>): TorrOptionalStreamCursor {
    val mapped = streams.filter { it.isMapped }
    val first = mapped.firstOrNull() ?: return TorrOptionalStreamCursor.Absent
    val recent = mapped
        .filter { it.isWatched || it.watchedProgressSeconds != null }
        .maxWithOrNull(
            compareBy<MediaStream> { it.lastWatchedAtEpochMs ?: 0L }
                .thenBy { it.seasonNumber ?: 0 }
                .thenBy { it.episodeNumber ?: 0 }
        )
    return if (recent != null) {
        when (val resolved = resolveRecentCursor(mapped, recent)) {
            is TorrOptionalStreamCursor.Present -> resolved
            TorrOptionalStreamCursor.Absent -> TorrOptionalStreamCursor.Present(defaultCursorFor(first))
        }
    } else {
        TorrOptionalStreamCursor.Present(defaultCursorFor(first))
    }
}

private fun resolveRecentCursor(mapped: List<MediaStream>, recent: MediaStream): TorrOptionalStreamCursor {
    val season = recent.seasonNumber ?: 1
    val episode = recent.episodeNumber ?: 1
    return if (!recent.isWatched) {
        TorrOptionalStreamCursor.Present(
            StreamCursor(season, episode, recent.watchedProgressSeconds, recent.episodeName)
        )
    } else {
        val nextEp = mapped.find { it.seasonNumber == season && it.episodeNumber == episode + 1 }
        if (nextEp != null) {
            TorrOptionalStreamCursor.Present(StreamCursor(season, episode + 1, null, nextEp.episodeName))
        } else {
            TorrOptionalStreamCursor.Absent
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
    targetSeason: TorrOptionalInt,
    targetEpisode: TorrOptionalInt
): TorrOptionalTargetStream {
    val mapped = mappedStreams.filter { it.isMapped }
    return when {
        mapped.isEmpty() -> when (val first = mappedStreams.firstOrNull()) {
            null -> TorrOptionalTargetStream.Missing
            else -> TorrOptionalTargetStream.Found(first, TorrOptionalStreamCursor.Absent)
        }
        targetSeason is TorrOptionalInt.Present && targetEpisode is TorrOptionalInt.Present ->
            findExplicitTarget(mapped, targetSeason.value, targetEpisode.value)
        else -> findSeasonOrResumeTarget(mapped, targetSeason)
    }
}

private fun findExplicitTarget(
    mapped: List<MediaStream>,
    targetSeason: Int,
    targetEpisode: Int
): TorrOptionalTargetStream {
    val target = mapped.find { it.seasonNumber == targetSeason && it.episodeNumber == targetEpisode }
        ?: mapped.firstOrNull { it.seasonNumber == targetSeason }
        ?: mapped.firstOrNull()
        ?: return TorrOptionalTargetStream.Missing
    return TorrOptionalTargetStream.Found(
        stream = target,
        cursor = TorrOptionalStreamCursor.Present(
            StreamCursor(
                season = target.seasonNumber ?: targetSeason,
                episode = target.episodeNumber ?: targetEpisode,
                progressSeconds = target.watchedProgressSeconds,
                episodeName = target.episodeName
            )
        )
    )
}

private fun findSeasonOrResumeTarget(
    mapped: List<MediaStream>,
    targetSeason: TorrOptionalInt
): TorrOptionalTargetStream {
    val candidates = when (targetSeason) {
        is TorrOptionalInt.Present -> mapped.filter { it.seasonNumber == targetSeason.value }.ifEmpty { mapped }
        TorrOptionalInt.Absent -> mapped
    }
    val cursor = calculateTargetCursor(candidates)
    val stream = if (cursor is TorrOptionalStreamCursor.Present) {
        candidates.find { it.seasonNumber == cursor.cursor.season && it.episodeNumber == cursor.cursor.episode }
            ?: candidates.firstOrNull()
    } else {
        candidates.firstOrNull()
    }
    return if (stream != null) TorrOptionalTargetStream.Found(stream, cursor) else TorrOptionalTargetStream.Missing
}
