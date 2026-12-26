package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeDurationFilter
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeIdPrefix
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalDuration
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalInt
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfoLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository

private const val SINGLE_SEARCH_LIMIT = 50
private const val MAX_SINGLE_STREAMS = 5
private const val YEAR_PREFIX_LENGTH = 4
private const val DEFAULT_SEASON_NUMBER = 1
private const val DEFAULT_AUTHOR_NAME = "Rutube"

private data class DirectStreamSpec(
    val idPrefix: RutubeIdPrefix,
    val seasonNumber: RutubeOptionalInt,
    val episodeNumber: RutubeOptionalInt,
    val fallbackSubtitle: RutubeOptionalText
)

/**
 * Discovers, verifies, and builds Rutube HLS [MediaStream] results for movies,
 * specific TV episodes, or full season-grouped series releases.
 */
class SearchRutubeStreamsUseCase(
    private val context: PluginContext,
    private val repository: RutubeRepository
) {
    private val episodeMatcher = EpisodeMatcher()
    private val seasonCoordinator = RutubeSeasonSearchCoordinator(
        context = context,
        repository = repository,
        episodeMatcher = episodeMatcher,
        releaseBuilder = RutubeSeasonReleaseBuilder(context, repository)
    )

    suspend fun execute(
        key: MediaKey,
        season: RutubeOptionalInt,
        episode: RutubeOptionalInt
    ): List<MediaStream> {
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure { error ->
                context.logger.warn("Rutube: Failed to fetch TMDB details for key=$key: ${error.message.orEmpty()}")
            }
            .getOrNull() ?: return emptyList()

        val mainTitle = RutubeTextValue(metadata.title.trim())
        val originalTitle = extractOriginalTitle(metadata)
        val year = extractReleaseYear(metadata)
        val runtime = metadata.runtime?.let(RutubeOptionalInt::Present) ?: RutubeOptionalInt.Absent
        val totalSeasons = metadata.numberOfSeasons?.let(RutubeOptionalInt::Present) ?: RutubeOptionalInt.Absent

        return when {
            key.type == EntityType.MOVIE -> searchMovieStreams(runtime, mainTitle, originalTitle, year)
            episode is RutubeOptionalInt.Present -> searchSpecificEpisodeStreams(
                targetSeason = (season as? RutubeOptionalInt.Present)?.value ?: DEFAULT_SEASON_NUMBER,
                targetEpisode = episode.value,
                mainTitle = mainTitle,
                originalTitle = originalTitle
            )
            else -> seasonCoordinator.searchSeasonGroupedStreams(
                SeasonSearchRequest(
                    key = key,
                    meta = SeasonSearchMeta(season, metadata.seasons, totalSeasons, runtime),
                    titles = SeasonSearchTitles(mainTitle, originalTitle)
                )
            )
        }
    }

    private fun extractOriginalTitle(metadata: MediaMetadata): RutubeOptionalText {
        val cleaned = metadata.originalTitle?.trim().orEmpty()
        return if (cleaned.isNotBlank()) {
            RutubeOptionalText.Present(RutubeTextValue(cleaned))
        } else {
            RutubeOptionalText.Absent
        }
    }

    private fun extractReleaseYear(metadata: MediaMetadata): RutubeOptionalInt =
        metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
            ?.let(RutubeOptionalInt::Present)
            ?: RutubeOptionalInt.Absent

    private suspend fun searchMovieStreams(
        expectedRuntimeMinutes: RutubeOptionalInt,
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        year: RutubeOptionalInt
    ): List<MediaStream> {
        val searchQueries = RutubeQueryBuilder.buildMovieQueries(mainTitle, originalTitle, year)
        context.logger.info(
            "Rutube: Searching movie streams for '${mainTitle.value}' (queries=${searchQueries.map { it.value }})"
        )

        val foundVideos = collectMatchingVideos(
            queries = searchQueries,
            duration = RutubeOptionalDuration.Present(RutubeDurationFilter("movie"))
        ) { item -> isMatchingMovieCandidate(item, expectedRuntimeMinutes) }

        val streams = buildDirectStreams(
            videos = foundVideos,
            spec = DirectStreamSpec(
                idPrefix = RutubeIdPrefix("rutube_"),
                seasonNumber = RutubeOptionalInt.Absent,
                episodeNumber = RutubeOptionalInt.Absent,
                fallbackSubtitle = RutubeOptionalText.Absent
            )
        )
        context.logger.info("Rutube: Resolved ${streams.size} movie streams for '${mainTitle.value}'")
        return streams
    }

    private suspend fun searchSpecificEpisodeStreams(
        targetSeason: Int,
        targetEpisode: Int,
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText
    ): List<MediaStream> {
        val searchQueries = RutubeQueryBuilder.buildSpecificEpisodeQueries(
            mainTitle,
            originalTitle,
            targetSeason,
            targetEpisode
        )
        context.logger.info(
            "Rutube: Searching specific episode S${targetSeason}E$targetEpisode for '${mainTitle.value}'"
        )

        val foundVideos = collectMatchingVideos(
            queries = searchQueries,
            duration = RutubeOptionalDuration.Absent
        ) { item -> isMatchingEpisodeCandidate(item, episodeMatcher, mainTitle, targetSeason, targetEpisode) }

        val streams = buildDirectStreams(
            videos = foundVideos,
            spec = DirectStreamSpec(
                idPrefix = RutubeIdPrefix("rutube_ep_"),
                seasonNumber = RutubeOptionalInt.Present(targetSeason),
                episodeNumber = RutubeOptionalInt.Present(targetEpisode),
                fallbackSubtitle = RutubeOptionalText.Present(RutubeTextValue("S${targetSeason}E$targetEpisode"))
            )
        )
        context.logger.info(
            "Rutube: Resolved ${streams.size} streams for S${targetSeason}E$targetEpisode of '${mainTitle.value}'"
        )
        return streams
    }

    private suspend fun collectMatchingVideos(
        queries: List<RutubeQuery>,
        duration: RutubeOptionalDuration,
        predicate: (RutubeVideoItem) -> Boolean
    ): List<RutubeVideoItem> {
        val foundVideos = mutableListOf<RutubeVideoItem>()
        val seenIds = mutableSetOf<RutubeVideoId>()
        for (query in queries) {
            val results = repository.searchVideos(
                query = query,
                duration = duration,
                limit = SINGLE_SEARCH_LIMIT,
                page = 1
            )
            results.filterTo(foundVideos) { seenIds.add(it.id) && predicate(it) }
            if (foundVideos.size >= MAX_SINGLE_STREAMS) break
        }
        return foundVideos.take(MAX_SINGLE_STREAMS)
    }

    private suspend fun buildDirectStreams(
        videos: List<RutubeVideoItem>,
        spec: DirectStreamSpec
    ): List<MediaStream> = videos.mapNotNull { video ->
        val streamLookup = repository.getStreamInfo(video.id)
        if (streamLookup !is RutubeStreamInfoLookup.Found) return@mapNotNull null
        val streamInfo = streamLookup.info
        val bestQuality = streamInfo.qualities.firstOrNull()?.label ?: "Auto"
        val authorRaw = (video.authorName as? RutubeOptionalText.Present)?.text?.value
        val authorClean = authorRaw?.replace("✔", "")?.trim()
        val channelSubtitle = if (!authorClean.isNullOrBlank() && authorClean != DEFAULT_AUTHOR_NAME) {
            "Канал «$authorClean»"
        } else {
            (spec.fallbackSubtitle as? RutubeOptionalText.Present)?.text?.value
        }

        MediaStream(
            id = "${spec.idPrefix.value}${video.id.value}",
            title = video.title.value,
            url = streamInfo.masterHlsUrl.value,
            type = StreamType.Hls,
            quality = bestQuality,
            format = "HLS",
            videoCodec = "H.264",
            sourceName = DEFAULT_AUTHOR_NAME,
            durationSeconds = video.durationSeconds,
            isMapped = true,
            seasonNumber = (spec.seasonNumber as? RutubeOptionalInt.Present)?.value,
            episodeNumber = (spec.episodeNumber as? RutubeOptionalInt.Present)?.value,
            episodeName = channelSubtitle,
            qualityVariants = streamInfo.qualities
        )
    }
}
