package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeEpisodeProgressLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeLanguageCode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMappedEpisode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMappedEpisodeLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMetadataLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeSourceId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfo
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeUserMovieLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem

private const val SECONDS_PER_MINUTE = 60
private val SEASON_FROM_SOURCE_REGEX = Regex("""_(\d+)_(?:author|composite)""")
private val SEASON_PREFIX_REGEX = Regex("""rutube_season_(\d+)""")
private val SEASON_IN_TITLE_REGEX = Regex("""(?<!\d)(\d{1,2})\s*(?:сезон|season|s)""", RegexOption.IGNORE_CASE)
private val EPISODE_IN_TITLE_REGEX = Regex("""(?<!\d)(\d{1,3})\s*(?:серия|сер|эпизод|ep|e)""", RegexOption.IGNORE_CASE)

internal data class MappedSeasonStreamInput(
    val mapping: SourceMapping,
    val seasonNum: Int,
    val userLang: RutubeLanguageCode,
    val metadata: RutubeMetadataLookup,
    val tmdbEpisodes: List<EpisodeItem>,
    val progressList: List<UserEpisodeProgress>
)

internal fun extractSeasonNumber(sourceId: RutubeSourceId, dbMappings: List<SourceMapping>): Int =
    dbMappings.firstOrNull()?.seasons?.firstOrNull()
        ?: SEASON_FROM_SOURCE_REGEX.find(sourceId.value)?.groupValues?.get(1)?.toIntOrNull()
        ?: SEASON_PREFIX_REGEX.find(sourceId.value)?.groupValues?.get(1)?.toIntOrNull()
        ?: 1

internal fun buildSeasonQueries(
    mainTitle: RutubeTextValue,
    originalTitle: RutubeOptionalText,
    seasonNum: Int
): List<RutubeQuery> = buildList {
    if (mainTitle.value.isNotBlank()) {
        add(RutubeQuery("${mainTitle.value} $seasonNum сезон"))
        add(RutubeQuery(mainTitle.value))
    }
    if (originalTitle is RutubeOptionalText.Present &&
        originalTitle.text.value.isNotBlank() &&
        originalTitle.text.value != mainTitle.value
    ) {
        add(RutubeQuery("${originalTitle.text.value} Season $seasonNum"))
    }
}.distinct()

internal fun mapVideoToSeasonEpisode(
    matcher: EpisodeMatcher,
    item: RutubeVideoItem,
    mainTitle: RutubeTextValue,
    seasonNum: Int
): RutubeMappedEpisodeLookup = when (val match = matcher.parse(mainTitle.value, item.title.value)) {
    is MappingResult.Success -> mapSuccessEpisode(item, match, seasonNum)
    is MappingResult.Partial -> when (val ep = match.episodes.firstOrNull()) {
        null -> RutubeMappedEpisodeLookup.Unmatched
        else -> RutubeMappedEpisodeLookup.Matched(RutubeMappedEpisode(item, seasonNum, ep))
    }
    is MappingResult.Failed -> mapFailedEpisode(item, seasonNum)
}

private fun mapSuccessEpisode(
    item: RutubeVideoItem,
    match: MappingResult.Success,
    seasonNum: Int
): RutubeMappedEpisodeLookup {
    val season = match.seasons.firstOrNull() ?: seasonNum
    val episode = match.episodes.firstOrNull()
    return if (season == seasonNum && episode != null) {
        RutubeMappedEpisodeLookup.Matched(RutubeMappedEpisode(item, season, episode))
    } else {
        RutubeMappedEpisodeLookup.Unmatched
    }
}

private fun mapFailedEpisode(
    item: RutubeVideoItem,
    seasonNum: Int
): RutubeMappedEpisodeLookup {
    val season = SEASON_IN_TITLE_REGEX.find(item.title.value)?.groupValues?.get(1)?.toIntOrNull() ?: seasonNum
    val episode = EPISODE_IN_TITLE_REGEX.find(item.title.value)?.groupValues?.get(1)?.toIntOrNull()
    return if (season == seasonNum && episode != null) {
        RutubeMappedEpisodeLookup.Matched(RutubeMappedEpisode(item, season, episode))
    } else {
        RutubeMappedEpisodeLookup.Unmatched
    }
}

internal fun toMovieMediaStream(
    videoId: RutubeVideoId,
    streamInfo: RutubeStreamInfo,
    metadataLookup: RutubeMetadataLookup,
    movieLookup: RutubeUserMovieLookup
): MediaStream {
    val metadata = (metadataLookup as? RutubeMetadataLookup.Loaded)?.metadata
    val movieItem = (movieLookup as? RutubeUserMovieLookup.Loaded)?.movie
    val finalTitle = metadata?.title ?: streamInfo.title.value
    return MediaStream(
        id = "rutube_${videoId.value}",
        title = finalTitle,
        url = streamInfo.masterHlsUrl.value,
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
    videoId: RutubeVideoId,
    streamInfo: RutubeStreamInfo,
    metadataLookup: RutubeMetadataLookup,
    progressLookup: RutubeEpisodeProgressLookup
): MediaStream {
    val metadata = (metadataLookup as? RutubeMetadataLookup.Loaded)?.metadata
    val progress = (progressLookup as? RutubeEpisodeProgressLookup.Loaded)?.progress
    val title = if (metadata?.title?.isNotBlank() == true) {
        "${metadata.title} • ${streamInfo.title.value}"
    } else {
        streamInfo.title.value
    }
    return MediaStream(
        id = "rutube_ep_${videoId.value}",
        title = title,
        url = streamInfo.masterHlsUrl.value,
        type = StreamType.Hls,
        quality = streamInfo.qualities.firstOrNull()?.label ?: "1080p",
        format = "HLS",
        videoCodec = "H.264",
        sourceName = "Rutube",
        durationSeconds = metadata?.runtime?.toDouble()?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = 1,
        episodeNumber = 1,
        episodeName = streamInfo.title.value,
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
    input: MappedSeasonStreamInput
): MediaStream {
    val metadata = (input.metadata as? RutubeMetadataLookup.Loaded)?.metadata
    val epNum = input.mapping.episodes?.firstOrNull() ?: 1
    val tmdbEp = input.tmdbEpisodes.find { it.episodeNumber == epNum }
    val progress = input.progressList.find { it.season == input.seasonNum && it.episode == epNum }
    val episodeName = tmdbEp?.name?.ifBlank { null }
        ?: context.i18n.tForLocale(input.userLang.value, "rutube.episode_title_fmt", epNum)
    val finalTitle = if (metadata?.title?.isNotBlank() == true) {
        "${metadata.title} • S${input.seasonNum}E${epNum} «$episodeName»"
    } else {
        "S${input.seasonNum}E${epNum} «$episodeName»"
    }
    return MediaStream(
        id = "rutube_ep_${input.mapping.itemKey}",
        title = finalTitle,
        url = input.mapping.streamUrl.orEmpty(),
        type = StreamType.Hls,
        quality = input.mapping.quality ?: "1080p",
        format = "HLS",
        videoCodec = "H.264",
        sourceName = "Rutube",
        durationSeconds = (tmdbEp?.runtime ?: metadata?.runtime)?.toDouble()?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = input.seasonNum,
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
