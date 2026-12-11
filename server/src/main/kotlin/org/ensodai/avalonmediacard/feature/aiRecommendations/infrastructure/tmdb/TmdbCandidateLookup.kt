package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import kotlin.math.abs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.RawLlmCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.parseTmdbEntityType
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCrewResponse
import org.koin.core.annotation.Single

private const val MAX_SEARCH_HITS = 5
private const val MAX_SCORED_CANDIDATES = 3
private const val MAX_YEAR_DELTA = 2
private const val TMDB_SEARCH_LANGUAGE = "ru"
private const val TMDB_ENGLISH_LANGUAGE = "en-US"
private const val CREW_JOB_DIRECTOR = "Director"

@Single
class TmdbCandidateLookup(
    private val tmdbApi: TmdbApi
) {

    internal suspend fun resolveCandidate(candidate: RawLlmCandidate): VerifiedTmdbCandidate? =
        when (candidate.mediaType) {
            EntityType.TV -> resolveTvCandidate(candidate)
            else -> resolveMovieCandidate(candidate)
        }

    private suspend fun resolveMovieCandidate(candidate: RawLlmCandidate): VerifiedTmdbCandidate? {
        val queries = buildSearchQueries(candidate)
        val searchHitIds = coroutineScope {
            queries.map { q -> async { tmdbApi.searchMovieForAi(q, language = TMDB_SEARCH_LANGUAGE) } }
                .awaitAll()
                .flatten()
                .distinctBy { it.id }
                .filter { isYearMatch(it.releaseDate, candidate.releaseYear, allowUnknown = true) }
                .take(MAX_SEARCH_HITS)
                .map { it.id }
                .take(MAX_SCORED_CANDIDATES)
        }

        val matched = scoreMovieIds(searchHitIds, candidate)
        if (matched != null) return matched

        val directorMovieIds = findDirectorMovieIds(candidate)
        return scoreMovieIds(directorMovieIds, candidate)
    }

    private suspend fun findDirectorMovieIds(candidate: RawLlmCandidate): List<Int> {
        val credits = if (candidate.director.isNotBlank()) {
            tmdbApi.searchPersonForAi(candidate.director)
                .firstOrNull()
                ?.let { tmdbApi.getPersonCombinedCreditsForAi(it.id) }
        } else {
            null
        }
        return credits?.crew
            ?.filter { credit ->
                parseTmdbEntityType(credit.mediaType) == EntityType.MOVIE &&
                    credit.job.equals(CREW_JOB_DIRECTOR, ignoreCase = true) &&
                    isYearMatch(credit.releaseDate, candidate.releaseYear, allowUnknown = false)
            }
            ?.map { it.id }
            ?.distinct()
            ?.take(MAX_SCORED_CANDIDATES)
            .orEmpty()
    }

    private suspend fun scoreMovieIds(ids: List<Int>, candidate: RawLlmCandidate): VerifiedTmdbCandidate? {
        if (ids.isEmpty()) return null
        val details = coroutineScope {
            ids.map { id -> async { tmdbApi.getMovieGroundingDetail(id) } }.awaitAll().filterNotNull()
        }
        val scored = details.map { detail ->
            val altTitles = detail.alternativeTitles?.titles?.mapNotNull { it.title }.orEmpty()
            val profile = CandidateMatchProfile(
                titles = listOfNotNull(detail.title, detail.originalTitle) + altTitles,
                releaseYear = TmdbMatchScorer.parseYear(detail.releaseDate),
                creators = extractDirectors(detail.credits?.crew),
                cast = detail.credits?.cast?.map { it.name }.orEmpty()
            )
            ScoredCandidate(TmdbMatchScorer.computeMatchScore(profile, candidate), detail)
        }
        return TmdbMatchScorer.selectBestMatch(scored)?.let { toVerifiedMovie(it, candidate) }
    }

    private suspend fun resolveTvCandidate(candidate: RawLlmCandidate): VerifiedTmdbCandidate? {
        val queries = buildSearchQueries(candidate)
        val ids = coroutineScope {
            queries.map { q -> async { tmdbApi.searchTvForAi(q, language = TMDB_SEARCH_LANGUAGE) } }
                .awaitAll()
                .flatten()
                .distinctBy { it.id }
                .filter { isYearMatch(it.firstAirDate, candidate.releaseYear, allowUnknown = true) }
                .take(MAX_SEARCH_HITS)
                .map { it.id }
                .take(MAX_SCORED_CANDIDATES)
        }
        if (ids.isEmpty()) return null
        val details = coroutineScope {
            ids.map { id -> async { tmdbApi.getTvGroundingDetail(id) } }.awaitAll().filterNotNull()
        }
        val scored = details.map { detail ->
            val altTitles = detail.alternativeTitles?.results?.mapNotNull { it.title }.orEmpty()
            val creators = detail.createdBy.map { it.name } + extractDirectors(detail.credits?.crew)
            val profile = CandidateMatchProfile(
                titles = listOfNotNull(detail.name, detail.originalName) + altTitles,
                releaseYear = TmdbMatchScorer.parseYear(detail.firstAirDate),
                creators = creators,
                cast = detail.credits?.cast?.map { it.name }.orEmpty()
            )
            ScoredCandidate(TmdbMatchScorer.computeMatchScore(profile, candidate), detail)
        }
        return TmdbMatchScorer.selectBestMatch(scored)?.let { toVerifiedTv(it, candidate) }
    }

    private suspend fun toVerifiedMovie(
        detail: TmdbAiMovieGroundingDetail,
        candidate: RawLlmCandidate
    ): VerifiedTmdbCandidate {
        val overview = detail.overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getMovieGroundingDetail(detail.id, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()
        return VerifiedTmdbCandidate(
            tmdbId = detail.id,
            mediaType = EntityType.MOVIE,
            title = detail.title ?: detail.originalTitle ?: candidate.englishTitle,
            originalTitle = detail.originalTitle ?: detail.title ?: candidate.originalTitle,
            releaseYear = TmdbMatchScorer.parseYear(detail.releaseDate) ?: candidate.releaseYear,
            overview = overview,
            posterPath = detail.posterPath,
            backdropPath = detail.backdropPath,
            voteAverage = detail.voteAverage,
            voteCount = detail.voteCount,
            popularityTier = TmdbMatchScorer.classifyPopularity(detail.voteCount),
            originalLanguage = detail.originalLanguage ?: candidate.originalLanguage,
            originCountries = detail.originCountry,
            genres = detail.genres.map { it.name },
            directors = extractDirectors(detail.credits?.crew),
            collectionId = detail.belongsToCollection?.id,
            status = null,
            numberOfSeasons = null,
            numberOfEpisodes = null,
            structuralMatchHypothesis = candidate.structuralMatchHypothesis,
            howItDivergesFromSurface = candidate.howItDivergesFromSurface
        )
    }

    private suspend fun toVerifiedTv(
        detail: TmdbAiTvGroundingDetail,
        candidate: RawLlmCandidate
    ): VerifiedTmdbCandidate {
        val overview = detail.overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getTvGroundingDetail(detail.id, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()
        return VerifiedTmdbCandidate(
            tmdbId = detail.id,
            mediaType = EntityType.TV,
            title = detail.name ?: detail.originalName ?: candidate.englishTitle,
            originalTitle = detail.originalName ?: detail.name ?: candidate.originalTitle,
            releaseYear = TmdbMatchScorer.parseYear(detail.firstAirDate) ?: candidate.releaseYear,
            overview = overview,
            posterPath = detail.posterPath,
            backdropPath = detail.backdropPath,
            voteAverage = detail.voteAverage,
            voteCount = detail.voteCount,
            popularityTier = TmdbMatchScorer.classifyPopularity(detail.voteCount),
            originalLanguage = detail.originalLanguage ?: candidate.originalLanguage,
            originCountries = detail.originCountry,
            genres = detail.genres.map { it.name },
            directors = detail.createdBy.map { it.name },
            collectionId = null,
            status = detail.status,
            numberOfSeasons = detail.numberOfSeasons,
            numberOfEpisodes = detail.numberOfEpisodes,
            structuralMatchHypothesis = candidate.structuralMatchHypothesis,
            howItDivergesFromSurface = candidate.howItDivergesFromSurface
        )
    }

    private fun buildSearchQueries(candidate: RawLlmCandidate): List<String> =
        listOf(candidate.originalTitle, candidate.englishTitle)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun isYearMatch(date: String?, targetYear: Int, allowUnknown: Boolean): Boolean {
        val year = TmdbMatchScorer.parseYear(date) ?: return allowUnknown
        return abs(year - targetYear) <= MAX_YEAR_DELTA
    }

    private fun extractDirectors(crew: List<TmdbCrewResponse>?): List<String> =
        crew?.filter { it.job.equals(CREW_JOB_DIRECTOR, ignoreCase = true) }
            ?.map { it.name }
            .orEmpty()
}
