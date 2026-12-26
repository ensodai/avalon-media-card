package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HydratedInputMedia
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaOverviewText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaStatusText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaTagText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaTitleText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalInt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalLong
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalOverview
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalStatus
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PersonNameText
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.extractTmdbNumericId
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCrewResponse
import org.koin.core.annotation.Single

private const val TOP_CAST_LIMIT = 5
private const val TMDB_ENGLISH_LANGUAGE = "en-US"
private const val CREW_JOB_DIRECTOR = "Director"
private const val CREW_JOB_CREATOR = "Creator"

@Single
class TmdbInputHydrator(
    private val tmdbApi: TmdbApi
) {

    internal suspend fun hydrate(item: AiRecommendationInputItemDto): HydratedInputMedia? {
        val numericId = extractTmdbNumericId(item.mediaId) ?: return null
        return when (item.mediaType) {
            EntityType.TV -> hydrateTv(numericId, item)
            EntityType.MOVIE,
            EntityType.PERSON,
            EntityType.CUSTOM -> hydrateMovie(numericId, item)
        }
    }

    private suspend fun hydrateMovie(tmdbId: Int, item: AiRecommendationInputItemDto): HydratedInputMedia? {
        val detail = tmdbApi.getMovieGroundingDetail(tmdbId) ?: return null
        val overview = detail.overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getMovieGroundingDetail(tmdbId, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()
        val year = TmdbMatchScorer.parseYear(detail.releaseDate) ?: item.releaseYear
        val directors = extractCrewByJobs(detail.credits?.crew, setOf(CREW_JOB_DIRECTOR))
        val actors = detail.credits?.cast?.take(TOP_CAST_LIMIT)?.map { it.name }.orEmpty()
        val keywords = detail.keywords?.keywords?.map { it.name }.orEmpty()

        return HydratedInputMedia(
            tmdbId = detail.id,
            mediaType = EntityType.MOVIE,
            title = MediaTitleText(detail.title ?: item.title),
            originalTitle = MediaTitleText(detail.originalTitle ?: detail.title ?: item.title),
            releaseYear = year.toOptionalInt(),
            overview = MediaOverviewText(overview),
            tagline = detail.tagline?.takeIf { it.isNotBlank() }
                ?.let { OptionalOverview.Present(MediaOverviewText(it)) } ?: OptionalOverview.Absent,
            genres = detail.genres.map { MediaTagText(it.name) },
            keywords = keywords.map(::MediaTagText),
            directorOrCreators = directors.map(::PersonNameText),
            leadActors = actors.map(::PersonNameText),
            collectionId = detail.belongsToCollection?.id.toOptionalInt(),
            status = OptionalStatus.Absent,
            numberOfSeasons = OptionalInt.Absent,
            numberOfEpisodes = OptionalInt.Absent,
            userRating = OptionalInt.Absent,
            watchedAtEpochMs = OptionalLong.Absent
        )
    }

    private suspend fun hydrateTv(tmdbId: Int, item: AiRecommendationInputItemDto): HydratedInputMedia? {
        val detail = tmdbApi.getTvGroundingDetail(tmdbId) ?: return null
        val overview = detail.overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getTvGroundingDetail(tmdbId, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()
        val year = TmdbMatchScorer.parseYear(detail.firstAirDate) ?: item.releaseYear
        val creators = resolveTvCreators(detail)
        val actors = detail.credits?.cast?.take(TOP_CAST_LIMIT)?.map { it.name }.orEmpty()
        val keywords = detail.keywords?.results?.map { it.name }.orEmpty()
        val originalTitle = detail.originalName ?: detail.name ?: item.title

        return HydratedInputMedia(
            tmdbId = detail.id,
            mediaType = EntityType.TV,
            title = MediaTitleText(detail.name ?: item.title),
            originalTitle = MediaTitleText(originalTitle),
            releaseYear = year.toOptionalInt(),
            overview = MediaOverviewText(overview),
            tagline = detail.tagline.toOptionalOverview(),
            genres = detail.genres.map { MediaTagText(it.name) },
            keywords = keywords.map(::MediaTagText),
            directorOrCreators = creators.map(::PersonNameText),
            leadActors = actors.map(::PersonNameText),
            collectionId = OptionalInt.Absent,
            status = detail.status.toOptionalStatus(),
            numberOfSeasons = detail.numberOfSeasons.toOptionalInt(),
            numberOfEpisodes = detail.numberOfEpisodes.toOptionalInt(),
            userRating = OptionalInt.Absent,
            watchedAtEpochMs = OptionalLong.Absent
        )
    }

    private fun resolveTvCreators(detail: TmdbAiTvGroundingDetail): List<String> =
        detail.createdBy.map { it.name }.ifEmpty {
            extractCrewByJobs(detail.credits?.crew, setOf(CREW_JOB_DIRECTOR, CREW_JOB_CREATOR))
        }

    private fun String?.toOptionalOverview(): OptionalOverview =
        this?.takeIf { it.isNotBlank() }
            ?.let { OptionalOverview.Present(MediaOverviewText(it)) } ?: OptionalOverview.Absent

    private fun String?.toOptionalStatus(): OptionalStatus =
        if (this != null) OptionalStatus.Present(MediaStatusText(this)) else OptionalStatus.Absent

    private fun extractCrewByJobs(crew: List<TmdbCrewResponse>?, jobs: Set<String>): List<String> =
        crew?.filter { member -> jobs.any { job -> member.job.equals(job, ignoreCase = true) } }
            ?.map { it.name }
            .orEmpty()

    private fun Int?.toOptionalInt(): OptionalInt =
        if (this != null) OptionalInt.Present(this) else OptionalInt.Absent
}
