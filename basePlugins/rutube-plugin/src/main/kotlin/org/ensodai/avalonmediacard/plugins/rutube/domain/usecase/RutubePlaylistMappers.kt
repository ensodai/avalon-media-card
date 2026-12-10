package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMappedEpisode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfo
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem

private const val SECONDS_PER_MINUTE = 60
private val SEASON_FROM_SOURCE_REGEX = Regex("""_(\d+)_(?:author|composite)""")
private val SEASON_PREFIX_REGEX = Regex("""rutube_season_(\d+)""")
private val SEASON_IN_TITLE_REGEX = Regex("""(?<!\d)(\d{1,2})\s*(?:сезон|season|s)""", RegexOption.IGNORE_CASE)
private val EPISODE_IN_TITLE_REGEX = Regex("""(?<!\d)(\d{1,3})\s*(?:серия|сер|эпизод|ep|e)""", RegexOption.IGNORE_CASE)

internal fun extractSeasonNumber(sourceId: String, dbMappings: List<SourceMapping>): Int =
    dbMappings.firstOrNull()?.seasons?.firstOrNull()
        ?: SEASON_FROM_SOURCE_REGEX.find(sourceId)?.groupValues?.get(1)?.toIntOrNull()
        ?: SEASON_PREFIX_REGEX.find(sourceId)?.groupValues?.get(1)?.toIntOrNull()
        ?: 1

internal fun buildSeasonQueries(
    mainTitle: String,
    originalTitle: String?,
    seasonNum: Int
): List<String> = buildList {
    if (mainTitle.isNotBlank()) {
        add("$mainTitle $seasonNum сезон")
        add(mainTitle)
    }
    if (!originalTitle.isNullOrBlank() && originalTitle != mainTitle) {
        add("$originalTitle Season $seasonNum")
    }
}.distinct()

internal fun mapVideoToSeasonEpisode(
    matcher: EpisodeMatcher,
    item: RutubeVideoItem,
    mainTitle: String,
    seasonNum: Int
): RutubeMappedEpisode? = when (val match = matcher.parse(mainTitle, item.title)) {
    is MappingResult.Success -> mapSuccessEpisode(item, match, seasonNum)
    is MappingResult.Partial -> match.episodes.firstOrNull()?.let { ep ->
        RutubeMappedEpisode(item, seasonNum, ep)
    }
    is MappingResult.Failed -> mapFailedEpisode(item, seasonNum)
}

private fun mapSuccessEpisode(
    item: RutubeVideoItem,
    match: MappingResult.Success,
    seasonNum: Int
): RutubeMappedEpisode? {
    val season = match.seasons.firstOrNull() ?: seasonNum
    val episode = match.episodes.firstOrNull()
    return if (season == seasonNum && episode != null) RutubeMappedEpisode(item, season, episode) else null
}

private fun mapFailedEpisode(
    item: RutubeVideoItem,
    seasonNum: Int
): RutubeMappedEpisode? {
    val season = SEASON_IN_TITLE_REGEX.find(item.title)?.groupValues?.get(1)?.toIntOrNull() ?: seasonNum
    val episode = EPISODE_IN_TITLE_REGEX.find(item.title)?.groupValues?.get(1)?.toIntOrNull()
    return if (season == seasonNum && episode != null) RutubeMappedEpisode(item, season, episode) else null
}

internal fun toMovieMediaStream(
    videoId: String,
    streamInfo: RutubeStreamInfo,
    metadata: MediaMetadata?,
    movieItem: UserMovieItem?
): MediaStream {
    val finalTitle = metadata?.title ?: streamInfo.title
    return MediaStream(
        id = "rutube_$videoId",
        title = finalTitle,
        url = streamInfo.masterHlsUrl,
        type = StreamType.Hls,
        quality = streamInfo.qualities.firstOrNull()?.label ?: "1080p",
        format = "HLS",
        videoCodec = "H.264",
        sourceName = "Rutube",
        durationSeconds = metadata?.runtime?.toDouble()?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = null,
        episodeNumber = null,
        episodeName = finalTitle,
        episodePosterUrl = metadata?.posterUrl,
        watchedProgressSeconds = movieItem?.progressSeconds,
        isWatched = movieItem?.status == MediaStatus.COMPLETED,
        userRating = movieItem?.userRating,
        lastWatchedAtEpochMs = movieItem?.lastWatchedAt?.toEpochMilliseconds(),
        qualityVariants = streamInfo.qualities
    )
}

internal fun toSingleEpisodeMediaStream(
    videoId: String,
    streamInfo: RutubeStreamInfo,
    metadata: MediaMetadata?,
    progress: UserEpisodeProgress?
): MediaStream {
    val title = if (metadata?.title?.isNotBlank() == true) {
        "${metadata.title} • ${streamInfo.title}"
    } else {
        streamInfo.title
    }
    return MediaStream(
        id = "rutube_ep_$videoId",
        title = title,
        url = streamInfo.masterHlsUrl,
        type = StreamType.Hls,
        quality = streamInfo.qualities.firstOrNull()?.label ?: "1080p",
        format = "HLS",
        videoCodec = "H.264",
        sourceName = "Rutube",
        durationSeconds = metadata?.runtime?.toDouble()?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = 1,
        episodeNumber = 1,
        episodeName = streamInfo.title,
        episodePosterUrl = metadata?.posterUrl,
        watchedProgressSeconds = progress?.progressSeconds,
        isWatched = progress?.isWatched ?: false,
        userRating = progress?.userRating,
        lastWatchedAtEpochMs = progress?.lastWatchedAtEpochMs,
        qualityVariants = streamInfo.qualities
    )
}

internal fun toMappedSeasonStream(
    context: PluginContext,
    mapping: SourceMapping,
    seasonNum: Int,
    userLang: String,
    metadata: MediaMetadata?,
    tmdbEpisodes: List<EpisodeItem>,
    progressList: List<UserEpisodeProgress>
): MediaStream {
    val epNum = mapping.episodes?.firstOrNull() ?: 1
    val tmdbEp = tmdbEpisodes.find { it.episodeNumber == epNum }
    val progress = progressList.find { it.season == seasonNum && it.episode == epNum }
    val episodeName = tmdbEp?.name?.ifBlank { null }
        ?: context.i18n.tForLocale(userLang, "rutube.episode_title_fmt", epNum)
    val finalTitle = if (metadata?.title?.isNotBlank() == true) {
        "${metadata.title} • S${seasonNum}E${epNum} «$episodeName»"
    } else {
        "S${seasonNum}E${epNum} «$episodeName»"
    }
    return MediaStream(
        id = "rutube_ep_${mapping.itemKey}",
        title = finalTitle,
        url = mapping.streamUrl.orEmpty(),
        type = StreamType.Hls,
        quality = mapping.quality ?: "1080p",
        format = "HLS",
        videoCodec = "H.264",
        sourceName = "Rutube",
        durationSeconds = (tmdbEp?.runtime ?: metadata?.runtime)?.toDouble()?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = seasonNum,
        episodeNumber = epNum,
        episodeName = episodeName,
        episodePosterUrl = tmdbEp?.stillUrl ?: metadata?.posterUrl,
        watchedProgressSeconds = progress?.progressSeconds,
        isWatched = progress?.isWatched ?: false,
        userRating = progress?.userRating,
        lastWatchedAtEpochMs = progress?.lastWatchedAtEpochMs,
        qualityVariants = emptyList()
    )
}
