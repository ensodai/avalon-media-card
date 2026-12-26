package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.model.EntityType

@Serializable
@JvmInline
value class MediaTitleText(val value: String)

@JvmInline
value class NormalizedTitle(val value: String)

@JvmInline
value class MediaOverviewText(val value: String)

@JvmInline
value class MediaTagText(val value: String)

@Serializable
@JvmInline
value class PersonNameText(val value: String)

@JvmInline
value class MediaStatusText(val value: String)

@Serializable
@JvmInline
value class LanguageCode(val value: String)

@JvmInline
value class CountryCode(val value: String)

@JvmInline
value class ImagePath(val value: String)

@Serializable
@JvmInline
value class MatchReasoningText(val value: String)

@Serializable
@JvmInline
value class NoveltyTierClaim(val value: String)

sealed interface OptionalOverview {
    data object Absent : OptionalOverview
    data class Present(val text: MediaOverviewText) : OptionalOverview
}

sealed interface OptionalStatus {
    data object Absent : OptionalStatus
    data class Present(val status: MediaStatusText) : OptionalStatus
}

sealed interface OptionalImagePath {
    data object Absent : OptionalImagePath
    data class Present(val path: ImagePath) : OptionalImagePath
}

sealed interface OptionalInt {
    data object Absent : OptionalInt
    data class Present(val value: Int) : OptionalInt
}

sealed interface OptionalLong {
    data object Absent : OptionalLong
    data class Present(val value: Long) : OptionalLong
}

enum class TmdbPopularityTier {
    DEEP_CUT,
    CULT_MID_TIER,
    MAINSTREAM
}

data class HydratedInputMedia(
    val tmdbId: Int,
    val mediaType: EntityType,
    val title: MediaTitleText,
    val originalTitle: MediaTitleText,
    val releaseYear: OptionalInt,
    val overview: MediaOverviewText,
    val tagline: OptionalOverview,
    val genres: List<MediaTagText>,
    val keywords: List<MediaTagText>,
    val directorOrCreators: List<PersonNameText>,
    val leadActors: List<PersonNameText>,
    val collectionId: OptionalInt,
    val status: OptionalStatus,
    val numberOfSeasons: OptionalInt,
    val numberOfEpisodes: OptionalInt,
    val userRating: OptionalInt,
    val watchedAtEpochMs: OptionalLong
)

data class HardExclusionSet(
    val excludedMovieTmdbIds: Set<Int>,
    val excludedTvTmdbIds: Set<Int>,
    val excludedCollectionIds: Set<Int>,
    val excludedNormalizedTitles: Set<NormalizedTitle>
) {
    fun isExcluded(
        tmdbId: Int,
        mediaType: EntityType,
        collectionId: OptionalInt,
        normalizedTitle: NormalizedTitle,
        normalizedOriginalTitle: NormalizedTitle,
        includeRemakeOriginals: Boolean
    ): Boolean {
        val isIdExcluded = isTmdbIdExcluded(tmdbId, mediaType)
        val isCollectionExcluded = collectionId is OptionalInt.Present &&
            collectionId.value in excludedCollectionIds
        val isTitleExcluded = !includeRemakeOriginals &&
            isNormalizedTitleExcluded(normalizedTitle, normalizedOriginalTitle)
        return isIdExcluded || isCollectionExcluded || isTitleExcluded
    }

    private fun isTmdbIdExcluded(tmdbId: Int, mediaType: EntityType): Boolean = when (mediaType) {
        EntityType.MOVIE -> tmdbId in excludedMovieTmdbIds
        EntityType.TV -> tmdbId in excludedTvTmdbIds
        EntityType.PERSON,
        EntityType.CUSTOM -> tmdbId in excludedMovieTmdbIds || tmdbId in excludedTvTmdbIds
    }

    private fun isNormalizedTitleExcluded(
        normalizedTitle: NormalizedTitle,
        normalizedOriginalTitle: NormalizedTitle
    ): Boolean =
        normalizedTitle in excludedNormalizedTitles || normalizedOriginalTitle in excludedNormalizedTitles
}

data class RawLlmCandidate(
    val originalTitle: MediaTitleText,
    val englishTitle: MediaTitleText,
    val releaseYear: Int,
    val director: PersonNameText,
    val leadActors: List<PersonNameText>,
    val originalLanguage: LanguageCode,
    val mediaType: EntityType,
    val structuralMatchHypothesis: MatchReasoningText,
    val howItDivergesFromSurface: MatchReasoningText,
    val noveltyTierClaim: NoveltyTierClaim
)

data class VerifiedTmdbCandidate(
    val tmdbId: Int,
    val mediaType: EntityType,
    val title: MediaTitleText,
    val originalTitle: MediaTitleText,
    val releaseYear: Int,
    val overview: MediaOverviewText,
    val posterPath: OptionalImagePath,
    val backdropPath: OptionalImagePath,
    val voteAverage: Double,
    val voteCount: Int,
    val popularityTier: TmdbPopularityTier,
    val originalLanguage: LanguageCode,
    val originCountries: List<CountryCode>,
    val genres: List<MediaTagText>,
    val directors: List<PersonNameText>,
    val collectionId: OptionalInt,
    val status: OptionalStatus,
    val numberOfSeasons: OptionalInt,
    val numberOfEpisodes: OptionalInt,
    val structuralMatchHypothesis: MatchReasoningText,
    val howItDivergesFromSurface: MatchReasoningText
)

data class TmdbResolutionBatchResult(
    val verified: List<VerifiedTmdbCandidate>,
    val totalRawUnique: Int,
    val filteredOutCount: Int,
    val unresolvedCandidates: List<RawLlmCandidate>
)
