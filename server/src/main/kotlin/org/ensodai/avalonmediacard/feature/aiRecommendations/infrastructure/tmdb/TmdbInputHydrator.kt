package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HydratedInputMedia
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
            else -> hydrateMovie(numericId, item)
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
            title = detail.title ?: item.title,
            originalTitle = detail.originalTitle ?: detail.title ?: item.title,
            releaseYear = year,
            overview = overview,
            tagline = detail.tagline?.takeIf { it.isNotBlank() },
            genres = detail.genres.map { it.name },
            keywords = keywords,
            directorOrCreators = directors,
            leadActors = actors,
            collectionId = detail.belongsToCollection?.id,
            status = null,
            numberOfSeasons = null,
            numberOfEpisodes = null,
            userRating = null,
            watchedAtEpochMs = null
        )
    }

    private suspend fun hydrateTv(tmdbId: Int, item: AiRecommendationInputItemDto): HydratedInputMedia? {
        val detail = tmdbApi.getTvGroundingDetail(tmdbId) ?: return null
        val overview = detail.overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getTvGroundingDetail(tmdbId, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()
        val year = TmdbMatchScorer.parseYear(detail.firstAirDate) ?: item.releaseYear
        val creators = detail.createdBy.map { it.name }.ifEmpty {
            extractCrewByJobs(detail.credits?.crew, setOf(CREW_JOB_DIRECTOR, CREW_JOB_CREATOR))
        }
        val actors = detail.credits?.cast?.take(TOP_CAST_LIMIT)?.map { it.name }.orEmpty()
        val keywords = detail.keywords?.results?.map { it.name }.orEmpty()

        return HydratedInputMedia(
            tmdbId = detail.id,
            mediaType = EntityType.TV,
            title = detail.name ?: item.title,
            originalTitle = detail.originalName ?: detail.name ?: item.title,
            releaseYear = year,
            overview = overview,
            tagline = detail.tagline?.takeIf { it.isNotBlank() },
            genres = detail.genres.map { it.name },
            keywords = keywords,
            directorOrCreators = creators,
            leadActors = actors,
            collectionId = null,
            status = detail.status,
            numberOfSeasons = detail.numberOfSeasons,
            numberOfEpisodes = detail.numberOfEpisodes,
            userRating = null,
            watchedAtEpochMs = null
        )
    }

    private fun extractCrewByJobs(crew: List<TmdbCrewResponse>?, jobs: Set<String>): List<String> =
        crew?.filter { member -> jobs.any { job -> member.job.equals(job, ignoreCase = true) } }
            ?.map { it.name }
            .orEmpty()
}
