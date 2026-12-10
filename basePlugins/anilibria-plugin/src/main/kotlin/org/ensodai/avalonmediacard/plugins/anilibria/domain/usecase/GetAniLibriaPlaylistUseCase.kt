package org.ensodai.avalonmediacard.plugins.anilibria.domain.usecase

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaEpisode
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaReleaseDetails
import org.ensodai.avalonmediacard.plugins.anilibria.domain.repository.AniLibriaRepository

/**
 * **Get AniLibria Playlist UseCase (Reference Implementation)**
 *
 * Constructs the complete playback playlist of [MediaStream] items for the video player.
 *
 * ### Key Responsibilities:
 * 1. **Release Resolution**: Fetches release details from AniLibria API using `sourceId` or title matching.
 * 2. **TMDB Season & Episode Resolution**:
 *    - Maps continuous absolute episode numbering (e.g. Naruto 370..500) into relative TMDB seasons and episodes.
 *    - Uses cumulative season episode counts with lazy catalog validation if metadata cache is incomplete.
 *    - Employs dual-matching: by `episodeNumber` and fallback to 0-based list index.
 * 3. **Stream Enrichment**:
 *    - Attaches episode title and still image URLs from TMDB metadata.
 *    - Attaches all available quality tiers (`1080p`, `720p`, `480p`).
 * 4. **User Progress Integration**:
 *    - Matches and attaches user watch progress, ratings, and completion status.
 *
 * @property context Host plugin context providing catalog, logger, and user storage.
 * @property repository AniLibria domain repository.
 */
class GetAniLibriaPlaylistUseCase(
    private val context: PluginContext,
    private val repository: AniLibriaRepository
) {
    /**
     * Executes playlist generation for the given media and release identifier.
     *
     * @param key The canonical [MediaKey] of the movie or series.
     * @param sourceId The release identifier (e.g. `"413"` or `"anilibria_413"`).
     * @param userId Optional user UUID for fetching personalized watch progress.
     * @return List of enriched [MediaStream] items ready for playback.
     */
    suspend fun execute(
        key: MediaKey,
        sourceId: String,
        userId: Uuid?
    ): List<MediaStream> {
        val details = resolveReleaseDetails(key, sourceId) ?: run {
            context.logger.warn("AniLibria: Failed to retrieve release details for key=$key, sourceId=$sourceId")
            return emptyList()
        }

        val tvKey = if (key.type == EntityType.MOVIE && details.episodes.size > 1) {
            key.copy(type = EntityType.TV)
        } else {
            key
        }
        val mediaMetadata = suspendRunCatching { context.catalog.getMediaDetails(tvKey) }.getOrNull()
        val tmdbSeasons = mediaMetadata?.seasons
            ?.filter { it.seasonNumber > 0 }
            ?.sortedBy { it.seasonNumber }
            ?: emptyList()
        val seasonCache = mutableMapOf<Int, List<EpisodeItem>>()
        val progressHistory = loadUserProgress(userId, key)

        return details.episodes.mapNotNull { ep ->
            buildEpisodeStream(ep, details, tvKey, tmdbSeasons, seasonCache, progressHistory)
        }
    }

    private suspend fun resolveReleaseDetails(key: MediaKey, sourceId: String): AniLibriaReleaseDetails? {
        val releaseId = sourceId.removePrefix("anilibria_").toLongOrNull() ?: sourceId.toLongOrNull()
        if (releaseId != null) return repository.getReleaseDetails(releaseId)

        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }.getOrNull()
        val searchTitles = listOfNotNull(metadata?.title, metadata?.originalTitle).distinct()
        return searchTitles.firstNotNullOfOrNull { query ->
            val firstRelease = repository.searchReleases(query).firstOrNull() ?: return@firstNotNullOfOrNull null
            repository.getReleaseDetails(firstRelease.id)
        }
    }

    private suspend fun loadUserProgress(userId: Uuid?, key: MediaKey) =
        if (userId != null) {
            suspendRunCatching { context.userEpisodes.getEpisodesProgress(userId, key.id) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

    private suspend fun buildEpisodeStream(
        ep: AniLibriaEpisode,
        details: AniLibriaReleaseDetails,
        tvKey: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        seasonCache: MutableMap<Int, List<EpisodeItem>>,
        progressHistory: List<UserEpisodeProgress>
    ): MediaStream? {
        val hlsUrl = ep.bestHlsUrl ?: return null
        val (resolvedSeason, tmdbEp) = resolveTmdbEpisode(tvKey, tmdbSeasons, seasonCache, ep.ordinal)
        val epNum = tmdbEp?.episodeNumber ?: ep.ordinal
        val progress = progressHistory.find {
            (it.season == resolvedSeason && it.episode == epNum) ||
                (it.season == 1 && it.episode == ep.ordinal)
        }
        val finalEpisodeName = resolveEpisodeName(tmdbEp, ep)
        val finalDuration = tmdbEp?.runtime?.toDouble()?.let { it * 60 } ?: ep.durationSeconds

        return MediaStream(
            id = "s${resolvedSeason}e$epNum",
            title = "${details.titleRu} • $finalEpisodeName",
            url = hlsUrl,
            type = StreamType.Hls,
            quality = ep.bestQuality,
            format = "HLS",
            videoCodec = "H.264",
            sourceName = "AniLibria",
            durationSeconds = finalDuration,
            isMapped = true,
            seasonNumber = resolvedSeason,
            episodeNumber = epNum,
            episodeName = finalEpisodeName,
            episodePosterUrl = tmdbEp?.stillUrl,
            watchedProgressSeconds = progress?.progressSeconds,
            isWatched = progress?.isWatched ?: false,
            userRating = progress?.userRating,
            lastWatchedAtEpochMs = progress?.lastWatchedAtEpochMs,
            qualityVariants = ep.qualityVariants
        )
    }

    private suspend fun resolveEpisodeName(tmdbEp: EpisodeItem?, ep: AniLibriaEpisode): String =
        tmdbEp?.name?.takeIf { it.isNotBlank() }
            ?: ep.name?.takeIf { it.isNotBlank() }
            ?: context.i18n.t("episode.ordinal_fmt", ep.ordinal)

    private suspend fun resolveTmdbEpisode(
        tvKey: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        seasonCache: MutableMap<Int, List<EpisodeItem>>,
        ordinal: Int
    ): Pair<Int, EpisodeItem?> = when {
        tmdbSeasons.isEmpty() -> resolveSingleSeasonEpisode(tvKey, 1, ordinal, seasonCache)
        tmdbSeasons.size == 1 -> resolveSingleSeasonEpisode(
            tvKey,
            tmdbSeasons.first().seasonNumber,
            ordinal,
            seasonCache
        )
        else -> resolveMultiSeasonEpisode(tvKey, tmdbSeasons, ordinal, seasonCache)
    }

    private suspend fun resolveSingleSeasonEpisode(
        tvKey: MediaKey,
        seasonNumber: Int,
        ordinal: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): Pair<Int, EpisodeItem?> {
        val episodes = loadSeasonEpisodesCached(tvKey, seasonNumber, seasonCache)
        val match = episodes.find { it.episodeNumber == ordinal } ?: episodes.getOrNull(ordinal - 1)
        return seasonNumber to match
    }

    private suspend fun resolveMultiSeasonEpisode(
        tvKey: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        ordinal: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): Pair<Int, EpisodeItem?> {
        var accumulated = 0
        for (season in tmdbSeasons) {
            val loadedEpisodes = if (season.episodeCount > 0 && ordinal > accumulated + season.episodeCount) {
                null
            } else {
                loadSeasonEpisodesCached(tvKey, season.seasonNumber, seasonCache)
            }
            val episodesCount = loadedEpisodes?.takeIf { it.isNotEmpty() }?.size ?: season.episodeCount
            if (episodesCount > 0 && ordinal in (accumulated + 1)..(accumulated + episodesCount)) {
                val actual = loadedEpisodes ?: loadSeasonEpisodesCached(tvKey, season.seasonNumber, seasonCache)
                val relativeNumber = ordinal - accumulated
                val match = actual.find { it.episodeNumber == relativeNumber } ?: actual.getOrNull(relativeNumber - 1)
                return season.seasonNumber to match
            }
            accumulated += episodesCount
        }
        return 1 to null
    }

    private suspend fun loadSeasonEpisodesCached(
        tvKey: MediaKey,
        seasonNumber: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): List<EpisodeItem> = seasonCache.getOrPut(seasonNumber) {
        suspendRunCatching { context.catalog.getSeasonDetails(tvKey, seasonNumber) }
            .onFailure {
                context.logger.debug("AniLibria: Failed to load TMDB season $seasonNumber for $tvKey: ${it.message}")
            }
            .getOrDefault(emptyList())
    }
}
