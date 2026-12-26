package org.ensodai.avalonmediacard.plugins.anilibria.domain.usecase

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaDetailsLookup
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalDouble
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalInt
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalText
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaRelease
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaReleaseDetails
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaSearchQuery
import org.ensodai.avalonmediacard.plugins.anilibria.domain.repository.AniLibriaRepository

private sealed interface CandidateStreamResult {
    data object Skipped : CandidateStreamResult
    data class Ready(val stream: MediaStream) : CandidateStreamResult
}

/**
 * **Search AniLibria Streams UseCase (Reference Implementation)**
 */
class SearchAniLibriaStreamsUseCase(
    private val context: PluginContext,
    private val repository: AniLibriaRepository
) {
    private val logger = context.logger

    suspend fun execute(
        key: MediaKey,
        season: AniLibriaOptionalInt,
        episode: AniLibriaOptionalInt
    ): List<MediaStream> {
        val targetSeason = (season as? AniLibriaOptionalInt.Present)?.value ?: 1
        val targetEpisode = (episode as? AniLibriaOptionalInt.Present)?.value ?: 1
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure { logger.warn("AniLibria: Failed to fetch TMDB details for key=$key: ${it.message.orEmpty()}") }
            .getOrNull()
        val searchTitles = if (metadata != null && metadata.isAnime) {
            listOfNotNull(metadata.title, metadata.originalTitle).distinct().map { AniLibriaSearchQuery(it) }
        } else {
            emptyList()
        }
        val titleText = metadata?.title.orEmpty()
        val foundReleases = if (searchTitles.isNotEmpty()) {
            logger.info(
                "AniLibria: Searching anime for '$titleText' " +
                    "(titles=${searchTitles.map { it.value }}) [S${targetSeason}E$targetEpisode]"
            )
            searchDistinctReleases(searchTitles)
        } else {
            emptyList()
        }
        if (foundReleases.isEmpty()) {
            if (searchTitles.isNotEmpty()) {
                logger.info("AniLibria: No releases found for queries: ${searchTitles.map { it.value }}")
            }
            return emptyList()
        }

        val detailsList = coroutineScope {
            foundReleases.take(MAX_RELEASE_CANDIDATES).map { release ->
                async { release to repository.getReleaseDetails(release.id) }
            }.awaitAll()
        }
        val streams = detailsList.mapNotNull { (release, lookup) ->
            val details = (lookup as? AniLibriaDetailsLookup.Found)?.details ?: return@mapNotNull null
            val candidate = buildStreamCandidate(release, details, targetSeason, targetEpisode)
            (candidate as? CandidateStreamResult.Ready)?.stream
        }
        logger.info("AniLibria: Found ${streams.size} streams for '$titleText'")
        return streams
    }

    private suspend fun searchDistinctReleases(searchTitles: List<AniLibriaSearchQuery>): List<AniLibriaRelease> {
        val seenIds = mutableSetOf<Long>()
        return buildList {
            searchTitles.forEach { query ->
                repository.searchReleases(query).forEach { release ->
                    if (seenIds.add(release.id)) add(release)
                }
            }
        }
    }

    private suspend fun buildStreamCandidate(
        release: AniLibriaRelease,
        details: AniLibriaReleaseDetails,
        targetSeason: Int,
        targetEpisode: Int
    ): CandidateStreamResult {
        val ep = details.episodes.find { it.ordinal == targetEpisode } ?: details.episodes.firstOrNull()
        val hlsUrl = (ep?.bestHlsUrl as? AniLibriaOptionalText.Present)?.text?.value
            ?: return CandidateStreamResult.Skipped

        val episodesCount = details.episodes.size
        val episodesTotal = (release.episodesTotal as? AniLibriaOptionalInt.Present)?.value ?: episodesCount
        val epSummary = when {
            episodesCount >= episodesTotal && episodesTotal > 0 ->
                context.i18n.t("episodes.all_fmt", episodesTotal)
            episodesCount > 0 ->
                context.i18n.t("episodes.count_of_total_fmt", episodesCount, episodesTotal)
            else ->
                context.i18n.t("episode.ordinal_fmt", ep.ordinal)
        }

        return CandidateStreamResult.Ready(
            MediaStream(
                id = "anilibria_season_${release.id}",
                title = release.names.titleRu.value,
                url = hlsUrl,
                type = StreamType.Hls,
                quality = ep.bestQuality.value,
                format = "HLS",
                videoCodec = "H.264",
                sourceName = "AniLibria",
                durationSeconds = (ep.durationSeconds as? AniLibriaOptionalDouble.Present)?.value,
                isMapped = true,
                seasonNumber = targetSeason,
                episodeNumber = null,
                episodesCount = episodesCount,
                episodesTotal = episodesTotal,
                episodeName = "AniLibria • $epSummary",
                qualityVariants = ep.qualityVariants
            )
        )
    }

    private companion object {
        const val MAX_RELEASE_CANDIDATES = 5
    }
}
