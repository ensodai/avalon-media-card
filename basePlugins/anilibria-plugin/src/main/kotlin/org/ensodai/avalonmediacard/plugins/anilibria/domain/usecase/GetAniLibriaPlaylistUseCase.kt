package org.ensodai.avalonmediacard.plugins.anilibria.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaDetailsLookup
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaEpisode
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaEpisodeName
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalDouble
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalText
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaReleaseDetails
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaSearchQuery
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaSourceId
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaUserOwner
import org.ensodai.avalonmediacard.plugins.anilibria.domain.repository.AniLibriaRepository

private const val SECONDS_PER_MINUTE = 60.0

private sealed interface TmdbEpisodeMatch {
    data class Matched(val seasonNumber: Int, val episode: EpisodeItem) : TmdbEpisodeMatch
    data class Missing(val seasonNumber: Int) : TmdbEpisodeMatch

    val season: Int
        get() = when (this) {
            is Matched -> seasonNumber
            is Missing -> seasonNumber
        }
}

private sealed interface BuiltStreamResult {
    data object Skipped : BuiltStreamResult
    data class Ready(val stream: MediaStream) : BuiltStreamResult
}

/**
 * **Get AniLibria Playlist UseCase (Reference Implementation)**
 */
class GetAniLibriaPlaylistUseCase(
    private val context: PluginContext,
    private val repository: AniLibriaRepository
) {
    suspend fun execute(
        key: MediaKey,
        sourceId: AniLibriaSourceId,
        owner: AniLibriaUserOwner
    ): List<MediaStream> {
        val lookup = resolveReleaseDetails(key, sourceId)
        val details = when (lookup) {
            is AniLibriaDetailsLookup.NotFound -> {
                context.logger.warn(
                    "AniLibria: Failed to retrieve release details for key=$key, sourceId=${sourceId.value}"
                )
                return emptyList()
            }
            is AniLibriaDetailsLookup.Found -> lookup.details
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
            .orEmpty()
        val seasonCache = mutableMapOf<Int, List<EpisodeItem>>()
        val progressHistory = loadUserProgress(owner, key)

        return details.episodes.mapNotNull { ep ->
            val built = buildEpisodeStream(ep, details, tvKey, tmdbSeasons, seasonCache, progressHistory)
            (built as? BuiltStreamResult.Ready)?.stream
        }
    }

    private suspend fun resolveReleaseDetails(
        key: MediaKey,
        sourceId: AniLibriaSourceId
    ): AniLibriaDetailsLookup {
        val releaseId = sourceId.value.removePrefix("anilibria_").toLongOrNull() ?: sourceId.value.toLongOrNull()
        if (releaseId != null) return repository.getReleaseDetails(releaseId)

        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }.getOrNull()
        val searchTitles = listOfNotNull(metadata?.title, metadata?.originalTitle)
            .distinct()
            .map { AniLibriaSearchQuery(it) }
        for (query in searchTitles) {
            val firstRelease = repository.searchReleases(query).firstOrNull() ?: continue
            val lookup = repository.getReleaseDetails(firstRelease.id)
            if (lookup is AniLibriaDetailsLookup.Found) return lookup
        }
        return AniLibriaDetailsLookup.NotFound
    }

    private suspend fun loadUserProgress(owner: AniLibriaUserOwner, key: MediaKey): List<UserEpisodeProgress> =
        when (owner) {
            is AniLibriaUserOwner.Anonymous -> emptyList()
            is AniLibriaUserOwner.Authenticated -> suspendRunCatching {
                context.userEpisodes.getEpisodesProgress(owner.userId, key.id)
            }.getOrDefault(emptyList())
        }

    private suspend fun buildEpisodeStream(
        ep: AniLibriaEpisode,
        details: AniLibriaReleaseDetails,
        tvKey: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        seasonCache: MutableMap<Int, List<EpisodeItem>>,
        progressHistory: List<UserEpisodeProgress>
    ): BuiltStreamResult {
        val hlsUrl = (ep.bestHlsUrl as? AniLibriaOptionalText.Present)?.text?.value
            ?: return BuiltStreamResult.Skipped
        val match = resolveTmdbEpisode(tvKey, tmdbSeasons, seasonCache, ep.ordinal)
        val tmdbEp = (match as? TmdbEpisodeMatch.Matched)?.episode
        val resolvedSeason = match.season
        val epNum = tmdbEp?.episodeNumber ?: ep.ordinal
        val progress = progressHistory.find {
            (it.season == resolvedSeason && it.episode == epNum) ||
                (it.season == 1 && it.episode == ep.ordinal)
        }
        val finalEpisodeName = resolveEpisodeName(match, ep).value
        val epDuration = (ep.durationSeconds as? AniLibriaOptionalDouble.Present)?.value
        val finalDuration = tmdbEp?.runtime?.toDouble()?.let { it * SECONDS_PER_MINUTE } ?: epDuration

        return BuiltStreamResult.Ready(
            MediaStream(
                id = "s${resolvedSeason}e$epNum",
                title = "${details.names.titleRu.value} • $finalEpisodeName",
                url = hlsUrl,
                type = StreamType.Hls,
                quality = ep.bestQuality.value,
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
        )
    }

    private suspend fun resolveEpisodeName(match: TmdbEpisodeMatch, ep: AniLibriaEpisode): AniLibriaEpisodeName {
        val tmdbName = (match as? TmdbEpisodeMatch.Matched)?.episode?.name?.takeIf { it.isNotBlank() }
        val epName = (ep.name as? AniLibriaOptionalText.Present)?.text?.value?.takeIf { it.isNotBlank() }
        val name = tmdbName ?: epName ?: context.i18n.t("episode.ordinal_fmt", ep.ordinal)
        return AniLibriaEpisodeName(name)
    }

    private suspend fun resolveTmdbEpisode(
        tvKey: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        seasonCache: MutableMap<Int, List<EpisodeItem>>,
        ordinal: Int
    ): TmdbEpisodeMatch = when {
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
    ): TmdbEpisodeMatch {
        val episodes = loadSeasonEpisodesCached(tvKey, seasonNumber, seasonCache)
        val match = episodes.find { it.episodeNumber == ordinal } ?: episodes.getOrNull(ordinal - 1)
        return if (match != null) {
            TmdbEpisodeMatch.Matched(seasonNumber, match)
        } else {
            TmdbEpisodeMatch.Missing(seasonNumber)
        }
    }

    private suspend fun resolveMultiSeasonEpisode(
        tvKey: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        ordinal: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): TmdbEpisodeMatch {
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
                return if (match != null) {
                    TmdbEpisodeMatch.Matched(season.seasonNumber, match)
                } else {
                    TmdbEpisodeMatch.Missing(season.seasonNumber)
                }
            }
            accumulated += episodesCount
        }
        return TmdbEpisodeMatch.Missing(1)
    }

    private suspend fun loadSeasonEpisodesCached(
        tvKey: MediaKey,
        seasonNumber: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): List<EpisodeItem> = seasonCache.getOrPut(seasonNumber) {
        suspendRunCatching { context.catalog.getSeasonDetails(tvKey, seasonNumber) }
            .onFailure {
                context.logger.debug(
                    "AniLibria: Failed to load TMDB season $seasonNumber for $tvKey: ${it.message.orEmpty()}"
                )
            }
            .getOrDefault(emptyList())
    }
}
