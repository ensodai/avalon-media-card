package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import kotlin.uuid.Uuid
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HardExclusionSet
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HydratedInputMedia
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.NormalizedTitle
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalInt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalLong
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.RawLlmCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbResolutionBatchResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate
import org.koin.core.annotation.Single

private const val MAX_CONCURRENT_TMDB_REQUESTS = 10
private const val YEAR_BUCKET_DIVISOR = 2

@Single
class TmdbAiResolver(
    private val candidateLookup: TmdbCandidateLookup,
    private val inputHydrator: TmdbInputHydrator,
    private val userHistoryLoader: TmdbUserHistoryLoader
) {
    private val tmdbSemaphore = Semaphore(MAX_CONCURRENT_TMDB_REQUESTS)

    suspend fun hydrateInputs(
        userId: Uuid,
        items: List<AiRecommendationInputItemDto>
    ): Pair<List<HydratedInputMedia>, HardExclusionSet> = coroutineScope {
        val userMediaMetaDeferred = async { userHistoryLoader.loadUserMediaMeta(userId) }
        val exclusionBaseDeferred = async { userHistoryLoader.loadUserWatchedExclusions(userId) }

        val hydrated = items.map { item ->
            async {
                tmdbSemaphore.withPermit {
                    inputHydrator.hydrate(item)
                }
            }
        }.awaitAll().filterNotNull()

        val userMeta = userMediaMetaDeferred.await()
        val enriched = hydrated.map { media ->
            val meta = userMeta[media.tmdbId]
            media.copy(
                userRating = meta?.rating?.let(OptionalInt::Present) ?: OptionalInt.Absent,
                watchedAtEpochMs = meta?.watchedAtEpochMs?.let(OptionalLong::Present) ?: OptionalLong.Absent
            )
        }

        val exclusionSet = buildExclusionSet(exclusionBaseDeferred.await(), hydrated)
        enriched to exclusionSet
    }

    suspend fun resolveAndFilterCandidates(
        rawCandidates: List<RawLlmCandidate>,
        exclusionSet: HardExclusionSet,
        includeRemakeOriginals: Boolean
    ): TmdbResolutionBatchResult = coroutineScope {
        val deduplicatedRaw = rawCandidates.distinctBy {
            val normalizedTitle = TmdbMatchScorer.normalizeTitle(it.originalTitle.value)
            val yearBucket = it.releaseYear / YEAR_BUCKET_DIVISOR
            "${it.mediaType.name}:$normalizedTitle:$yearBucket"
        }

        val resolutions = deduplicatedRaw.map { candidate ->
            async {
                tmdbSemaphore.withPermit {
                    candidate to candidateLookup.resolveCandidate(candidate)
                }
            }
        }.awaitAll()

        filterResolvedCandidates(
            resolutions = resolutions,
            totalRawUnique = deduplicatedRaw.size,
            exclusionSet = exclusionSet,
            includeRemakeOriginals = includeRemakeOriginals
        )
    }

    private fun buildExclusionSet(
        baseExclusions: UserWatchedExclusions,
        hydrated: List<HydratedInputMedia>
    ): HardExclusionSet {
        val inputMovieIds = hydrated.filter { it.mediaType == EntityType.MOVIE }.map { it.tmdbId }
        val inputTvIds = hydrated.filter { it.mediaType == EntityType.TV }.map { it.tmdbId }
        val inputCollections = hydrated.mapNotNull { (it.collectionId as? OptionalInt.Present)?.value }
        val inputTitles = hydrated.flatMap {
            listOf(
                TmdbMatchScorer.normalizeTitle(it.title.value),
                TmdbMatchScorer.normalizeTitle(it.originalTitle.value)
            )
        }.filter { it.isNotEmpty() }

        return HardExclusionSet(
            excludedMovieTmdbIds = baseExclusions.movieIds + inputMovieIds,
            excludedTvTmdbIds = baseExclusions.tvIds + inputTvIds,
            excludedCollectionIds = inputCollections.toSet(),
            excludedNormalizedTitles = inputTitles.map(::NormalizedTitle).toSet()
        )
    }

    private fun filterResolvedCandidates(
        resolutions: List<Pair<RawLlmCandidate, VerifiedTmdbCandidate?>>,
        totalRawUnique: Int,
        exclusionSet: HardExclusionSet,
        includeRemakeOriginals: Boolean
    ): TmdbResolutionBatchResult {
        val seenVerifiedKeys = mutableSetOf<String>()
        val verified = mutableListOf<VerifiedTmdbCandidate>()
        val unresolved = mutableListOf<RawLlmCandidate>()
        var filteredOutCount = 0

        for ((raw, resolved) in resolutions) {
            if (resolved == null) {
                unresolved.add(raw)
            } else {
                val uniqueKey = "${resolved.mediaType.name}:${resolved.tmdbId}"
                val isExcluded = !seenVerifiedKeys.add(uniqueKey) || exclusionSet.isExcluded(
                    tmdbId = resolved.tmdbId,
                    mediaType = resolved.mediaType,
                    collectionId = resolved.collectionId,
                    normalizedTitle = NormalizedTitle(TmdbMatchScorer.normalizeTitle(resolved.title.value)),
                    normalizedOriginalTitle = NormalizedTitle(
                        TmdbMatchScorer.normalizeTitle(resolved.originalTitle.value)
                    ),
                    includeRemakeOriginals = includeRemakeOriginals
                )
                if (isExcluded) {
                    filteredOutCount++
                } else {
                    verified.add(resolved)
                }
            }
        }

        return TmdbResolutionBatchResult(
            verified = verified.shuffled(),
            totalRawUnique = totalRawUnique,
            filteredOutCount = filteredOutCount,
            unresolvedCandidates = unresolved
        )
    }
}
