package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import org.ensodai.avalonmediacard.contract.model.EntityType

enum class TmdbPopularityTier {
    DEEP_CUT,
    CULT_MID_TIER,
    MAINSTREAM
}

data class HydratedInputMedia(
    val tmdbId: Int,
    val mediaType: EntityType,
    val title: String,
    val originalTitle: String,
    val releaseYear: Int?,
    val overview: String,
    val tagline: String?,
    val genres: List<String>,
    val keywords: List<String>,
    val directorOrCreators: List<String>,
    val leadActors: List<String>,
    val collectionId: Int?,
    val status: String?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val userRating: Int?,
    val watchedAtEpochMs: Long?
)

data class HardExclusionSet(
    val excludedMovieTmdbIds: Set<Int>,
    val excludedTvTmdbIds: Set<Int>,
    val excludedCollectionIds: Set<Int>,
    val excludedNormalizedTitles: Set<String>
) {
    fun isExcluded(
        tmdbId: Int,
        mediaType: EntityType,
        collectionId: Int?,
        normalizedTitle: String,
        normalizedOriginalTitle: String,
        includeRemakeOriginals: Boolean
    ): Boolean {
        val isIdExcluded = isTmdbIdExcluded(tmdbId, mediaType)
        val isCollectionExcluded = collectionId != null && collectionId in excludedCollectionIds
        val isTitleExcluded = !includeRemakeOriginals &&
            isNormalizedTitleExcluded(normalizedTitle, normalizedOriginalTitle)
        return isIdExcluded || isCollectionExcluded || isTitleExcluded
    }

    private fun isTmdbIdExcluded(tmdbId: Int, mediaType: EntityType): Boolean = when (mediaType) {
        EntityType.MOVIE -> tmdbId in excludedMovieTmdbIds
        EntityType.TV -> tmdbId in excludedTvTmdbIds
        else -> tmdbId in excludedMovieTmdbIds || tmdbId in excludedTvTmdbIds
    }

    private fun isNormalizedTitleExcluded(
        normalizedTitle: String,
        normalizedOriginalTitle: String
    ): Boolean =
        normalizedTitle in excludedNormalizedTitles || normalizedOriginalTitle in excludedNormalizedTitles
}

data class RawLlmCandidate(
    val originalTitle: String,
    val englishTitle: String,
    val releaseYear: Int,
    val director: String,
    val leadActors: List<String>,
    val originalLanguage: String,
    val mediaType: EntityType,
    val structuralMatchHypothesis: String,
    val howItDivergesFromSurface: String,
    val noveltyTierClaim: String
)

data class VerifiedTmdbCandidate(
    val tmdbId: Int,
    val mediaType: EntityType,
    val title: String,
    val originalTitle: String,
    val releaseYear: Int,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val voteAverage: Double,
    val voteCount: Int,
    val popularityTier: TmdbPopularityTier,
    val originalLanguage: String,
    val originCountries: List<String>,
    val genres: List<String>,
    val directors: List<String>,
    val collectionId: Int?,
    val status: String?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val structuralMatchHypothesis: String,
    val howItDivergesFromSurface: String
)

data class TmdbResolutionBatchResult(
    val verified: List<VerifiedTmdbCandidate>,
    val totalRawUnique: Int,
    val filteredOutCount: Int,
    val unresolvedCandidates: List<RawLlmCandidate>
)
