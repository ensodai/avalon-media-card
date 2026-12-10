package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository
import kotlin.uuid.Uuid

private const val SINGLE_SEARCH_LIMIT = 50
private const val MAX_SINGLE_STREAMS = 5
private const val YEAR_PREFIX_LENGTH = 4
private const val DEFAULT_SEASON_NUMBER = 1
private const val DEFAULT_AUTHOR_NAME = "Rutube"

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
        season: Int?,
        episode: Int?,
        userId: Uuid?
    ): List<MediaStream> {
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure { error ->
                context.logger.warn("Rutube: Failed to fetch TMDB details for key=$key: ${error.message}")
            }
            .getOrNull() ?: return emptyList()

        val mainTitle = metadata.title.trim()
        val originalTitle = metadata.originalTitle?.trim()
        val year = metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()

        return when {
            key.type == EntityType.MOVIE -> searchMovieStreams(metadata.runtime, mainTitle, originalTitle, year)
            episode != null -> searchSpecificEpisodeStreams(
                targetSeason = season ?: DEFAULT_SEASON_NUMBER,
                targetEpisode = episode,
                mainTitle = mainTitle,
                originalTitle = originalTitle
            )
            else -> seasonCoordinator.searchSeasonGroupedStreams(
                SeasonSearchRequest(
                    key = key,
                    targetSeasonHint = season,
                    metadataSeasons = metadata.seasons,
                    totalSeasonsCount = metadata.numberOfSeasons,
                    expectedRuntimeMinutes = metadata.runtime,
                    mainTitle = mainTitle,
                    originalTitle = originalTitle
                )
            )
        }
    }

    private suspend fun searchMovieStreams(
        expectedRuntimeMinutes: Int?,
        mainTitle: String,
        originalTitle: String?,
        year: Int?
    ): List<MediaStream> {
        val searchQueries = RutubeQueryBuilder.buildMovieQueries(mainTitle, originalTitle, year)
        context.logger.info("Rutube: Searching movie streams for '$mainTitle' (queries=$searchQueries)")

        val foundVideos = collectMatchingVideos(searchQueries, duration = "movie") { item ->
            isMatchingMovieCandidate(item, expectedRuntimeMinutes)
        }

        val streams = buildDirectStreams(
            videos = foundVideos,
            idPrefix = "rutube_",
            seasonNumber = null,
            episodeNumber = null,
            fallbackSubtitle = { null }
        )
        context.logger.info("Rutube: Resolved ${streams.size} movie streams for '$mainTitle'")
        return streams
    }

    private suspend fun searchSpecificEpisodeStreams(
        targetSeason: Int,
        targetEpisode: Int,
        mainTitle: String,
        originalTitle: String?
    ): List<MediaStream> {
        val searchQueries = RutubeQueryBuilder.buildSpecificEpisodeQueries(
            mainTitle,
            originalTitle,
            targetSeason,
            targetEpisode
        )
        context.logger.info(
            "Rutube: Searching specific episode S${targetSeason}E$targetEpisode for '$mainTitle'"
        )

        val foundVideos = collectMatchingVideos(searchQueries, duration = null) { item ->
            isMatchingEpisodeCandidate(item, episodeMatcher, mainTitle, targetSeason, targetEpisode)
        }

        val streams = buildDirectStreams(
            videos = foundVideos,
            idPrefix = "rutube_ep_",
            seasonNumber = targetSeason,
            episodeNumber = targetEpisode,
            fallbackSubtitle = { "S${targetSeason}E$targetEpisode" }
        )
        context.logger.info(
            "Rutube: Resolved ${streams.size} streams for S${targetSeason}E$targetEpisode of '$mainTitle'"
        )
        return streams
    }

    private suspend fun collectMatchingVideos(
        queries: List<String>,
        duration: String?,
        predicate: (RutubeVideoItem) -> Boolean
    ): List<RutubeVideoItem> {
        val foundVideos = mutableListOf<RutubeVideoItem>()
        val seenIds = mutableSetOf<String>()
        for (query in queries) {
            val results = repository.searchVideos(query = query, duration = duration, limit = SINGLE_SEARCH_LIMIT)
            results.filterTo(foundVideos) { seenIds.add(it.id) && predicate(it) }
            if (foundVideos.size >= MAX_SINGLE_STREAMS) break
        }
        return foundVideos.take(MAX_SINGLE_STREAMS)
    }

    private suspend fun buildDirectStreams(
        videos: List<RutubeVideoItem>,
        idPrefix: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
        fallbackSubtitle: () -> String?
    ): List<MediaStream> = videos.mapNotNull { video ->
        val streamInfo = repository.getStreamInfo(video.id) ?: return@mapNotNull null
        val bestQuality = streamInfo.qualities.firstOrNull()?.label ?: "Auto"
        val authorClean = video.authorName?.replace("✔", "")?.trim()
        val channelSubtitle = if (!authorClean.isNullOrBlank() && authorClean != DEFAULT_AUTHOR_NAME) {
            "Канал «$authorClean»"
        } else {
            fallbackSubtitle()
        }

        MediaStream(
            id = "$idPrefix${video.id}",
            title = video.title,
            url = streamInfo.masterHlsUrl,
            type = StreamType.Hls,
            quality = bestQuality,
            format = "HLS",
            videoCodec = "H.264",
            sourceName = DEFAULT_AUTHOR_NAME,
            durationSeconds = video.durationSeconds,
            isMapped = true,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeName = channelSubtitle,
            qualityVariants = streamInfo.qualities
        )
    }
}
