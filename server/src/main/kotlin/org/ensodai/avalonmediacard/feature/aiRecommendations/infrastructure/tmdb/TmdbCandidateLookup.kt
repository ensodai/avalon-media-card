package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import kotlin.math.abs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.CountryCode
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ImagePath
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LanguageCode
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaOverviewText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaStatusText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaTagText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.MediaTitleText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalImagePath
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalInt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalStatus
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PersonNameText
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.RawLlmCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalTmdbMediaType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbEntityTypeLookup
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbMediaTypeRaw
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
            EntityType.MOVIE,
            EntityType.PERSON,
            EntityType.CUSTOM -> resolveMovieCandidate(candidate)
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
        val credits = if (candidate.director.value.isNotBlank()) {
            tmdbApi.searchPersonForAi(candidate.director.value)
                .firstOrNull()
                ?.let { tmdbApi.getPersonCombinedCreditsForAi(it.id) }
        } else {
            null
        }
        return credits?.crew
            ?.filter { credit ->
                val typeInput = credit.mediaType?.let { OptionalTmdbMediaType.Present(TmdbMediaTypeRaw(it)) }
                    ?: OptionalTmdbMediaType.Absent
                (parseTmdbEntityType(typeInput) as? TmdbEntityTypeLookup.Supported)?.type == EntityType.MOVIE &&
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
        val overview = resolveMovieOverview(detail.id, detail.overview)
        val title = firstNonNull(detail.title, detail.originalTitle, candidate.englishTitle.value)
        val originalTitle = firstNonNull(detail.originalTitle, detail.title, candidate.originalTitle.value)
        return VerifiedTmdbCandidate(
            tmdbId = detail.id,
            mediaType = EntityType.MOVIE,
            title = MediaTitleText(title),
            originalTitle = MediaTitleText(originalTitle),
            releaseYear = TmdbMatchScorer.parseYear(detail.releaseDate) ?: candidate.releaseYear,
            overview = MediaOverviewText(overview),
            posterPath = detail.posterPath.toOptionalImagePath(),
            backdropPath = detail.backdropPath.toOptionalImagePath(),
            voteAverage = detail.voteAverage,
            voteCount = detail.voteCount,
            popularityTier = TmdbMatchScorer.classifyPopularity(detail.voteCount),
            originalLanguage = detail.originalLanguage?.let(::LanguageCode) ?: candidate.originalLanguage,
            originCountries = detail.originCountry.map(::CountryCode),
            genres = detail.genres.map { MediaTagText(it.name) },
            directors = extractDirectors(detail.credits?.crew).map(::PersonNameText),
            collectionId = detail.belongsToCollection?.id.toOptionalInt(),
            status = OptionalStatus.Absent,
            numberOfSeasons = OptionalInt.Absent,
            numberOfEpisodes = OptionalInt.Absent,
            structuralMatchHypothesis = candidate.structuralMatchHypothesis,
            howItDivergesFromSurface = candidate.howItDivergesFromSurface
        )
    }

    private suspend fun toVerifiedTv(
        detail: TmdbAiTvGroundingDetail,
        candidate: RawLlmCandidate
    ): VerifiedTmdbCandidate {
        val overview = resolveTvOverview(detail.id, detail.overview)
        val title = firstNonNull(detail.name, detail.originalName, candidate.englishTitle.value)
        val originalTitle = firstNonNull(detail.originalName, detail.name, candidate.originalTitle.value)
        return VerifiedTmdbCandidate(
            tmdbId = detail.id,
            mediaType = EntityType.TV,
            title = MediaTitleText(title),
            originalTitle = MediaTitleText(originalTitle),
            releaseYear = TmdbMatchScorer.parseYear(detail.firstAirDate) ?: candidate.releaseYear,
            overview = MediaOverviewText(overview),
            posterPath = detail.posterPath.toOptionalImagePath(),
            backdropPath = detail.backdropPath.toOptionalImagePath(),
            voteAverage = detail.voteAverage,
            voteCount = detail.voteCount,
            popularityTier = TmdbMatchScorer.classifyPopularity(detail.voteCount),
            originalLanguage = detail.originalLanguage?.let(::LanguageCode) ?: candidate.originalLanguage,
            originCountries = detail.originCountry.map(::CountryCode),
            genres = detail.genres.map { MediaTagText(it.name) },
            directors = detail.createdBy.map { PersonNameText(it.name) },
            collectionId = OptionalInt.Absent,
            status = detail.status.toOptionalStatus(),
            numberOfSeasons = detail.numberOfSeasons.toOptionalInt(),
            numberOfEpisodes = detail.numberOfEpisodes.toOptionalInt(),
            structuralMatchHypothesis = candidate.structuralMatchHypothesis,
            howItDivergesFromSurface = candidate.howItDivergesFromSurface
        )
    }

    private suspend fun resolveMovieOverview(id: Int, overview: String?): String =
        overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getMovieGroundingDetail(id, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()

    private suspend fun resolveTvOverview(id: Int, overview: String?): String =
        overview?.takeIf { it.isNotBlank() }
            ?: tmdbApi.getTvGroundingDetail(id, language = TMDB_ENGLISH_LANGUAGE)?.overview.orEmpty()

    private fun buildSearchQueries(candidate: RawLlmCandidate): List<String> =
        listOf(candidate.originalTitle.value, candidate.englishTitle.value)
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

private fun firstNonNull(primary: String?, secondary: String?, fallback: String): String =
    primary ?: secondary ?: fallback

private fun String?.toOptionalImagePath(): OptionalImagePath =
    if (this != null) OptionalImagePath.Present(ImagePath(this)) else OptionalImagePath.Absent

private fun String?.toOptionalStatus(): OptionalStatus =
    if (this != null) OptionalStatus.Present(MediaStatusText(this)) else OptionalStatus.Absent

private fun Int?.toOptionalInt(): OptionalInt =
    if (this != null) OptionalInt.Present(this) else OptionalInt.Absent
