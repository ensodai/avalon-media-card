package org.ensodai.avalonmediacard.feature.catalog.domain

import java.util.Locale
import org.ensodai.avalonmediacard.contract.classification.AnimeClassificationEngine
import org.ensodai.avalonmediacard.contract.model.GenreMetadata
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.PersonMetadata
import org.ensodai.avalonmediacard.contract.model.ProductionCompanyMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPersonDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbSeasonDetailResponse
import org.koin.core.annotation.Single

private val ALLOWED_GLYPH_PUNCTUATION = setOf('–', '—', '-', ':', ',', '.', '?', '!', '&', '(', ')')
private val ALLOWED_UNICODE_BLOCKS = setOf(
    Character.UnicodeBlock.BASIC_LATIN,
    Character.UnicodeBlock.CYRILLIC,
    Character.UnicodeBlock.CYRILLIC_SUPPLEMENTARY,
    Character.UnicodeBlock.LATIN_1_SUPPLEMENT
)

@Single
class TmdbMetadataMapper {

    fun mapMediaDetails(
        mediaId: String,
        movie: TmdbDetails,
        recs: List<TmdbMovieDto> = emptyList(),
        similar: List<TmdbMovieDto> = emptyList(),
        language: String? = null
    ): MediaMetadata {
        val companiesList = when (movie) {
            is TmdbDetails.Movie -> movie.detail.productionCompanies.toProductionCompanies()
            is TmdbDetails.Show -> movie.detail.productionCompanies.toProductionCompanies()
        }
        val showSpec = movie as? TmdbDetails.Show
        val localizedPostersMap = movie.buildLocalizedPosters()
        val normLang = language?.lowercase()?.substringBefore("-")?.substringBefore("_")?.trim()
        val selectedPoster = (normLang?.takeIf { it.isNotBlank() }?.let { localizedPostersMap[it] })
            ?: movie.posterPath.toProxyImageUrl("w342")

        return assembleMediaMetadata(
            mediaId = mediaId,
            movie = movie,
            recs = recs,
            similar = similar,
            companiesList = companiesList,
            showSpec = showSpec,
            localizedPostersMap = localizedPostersMap,
            selectedPoster = selectedPoster
        )
    }

    @Suppress("LongParameterList")
    private fun assembleMediaMetadata(
        mediaId: String,
        movie: TmdbDetails,
        recs: List<TmdbMovieDto>,
        similar: List<TmdbMovieDto>,
        companiesList: List<ProductionCompanyMetadata>,
        showSpec: TmdbDetails.Show?,
        localizedPostersMap: Map<String, String>,
        selectedPoster: String?
    ): MediaMetadata {
        val prefix = if (mediaId.startsWith("tv:")) "tv:" else ""
        val directorCrew = movie.extractDirector()
        val titleText = resolveCleanText(movie.title, movie.englishTitle) ?: ""
        val subtitleText = resolveCleanText(movie.subtitle, movie.englishTitle)
        val networkName = showSpec?.detail?.networks?.firstOrNull()?.name
        val animeSubType = classifyAnimeSubType(movie, companiesList, networkName, titleText, subtitleText)

        return MediaMetadata(
            title = titleText,
            originalTitle = subtitleText,
            imdbId = resolveImdbId(movie),
            subtitle = subtitleText,
            description = movie.overview,
            posterUrl = selectedPoster,
            backgroundUrl = movie.backdropPath.toProxyImageUrl("w1280"),
            rating = movie.voteAverage?.let { String.format(Locale.US, "%.1f", it) },
            runtime = (movie as? TmdbDetails.Movie)?.detail?.runtime,
            genres = movie.genres.map { GenreMetadata(id = it.id, name = it.name) },
            keywords = emptyList(),
            productionCompanies = companiesList,
            productionCountries = movie.originCountry,
            releaseDate = movie.releaseDate,
            tagline = movie.tagline,
            director = directorCrew?.name,
            directorImageUrl = directorCrew?.profilePath.toProxyImageUrl("w185"),
            directorId = directorCrew?.id?.toString(),
            cast = movie.extractCast(),
            trailers = movie.extractTrailers(),
            recommendations = recs.toRelatedMedia(prefix),
            similar = similar.toRelatedMedia(prefix),
            numberOfSeasons = showSpec?.detail?.numberOfSeasons,
            numberOfEpisodes = showSpec?.detail?.numberOfEpisodes,
            status = showSpec?.detail?.status,
            network = networkName,
            seasons = showSpec?.extractSeasons() ?: emptyList(),
            localizedPosters = localizedPostersMap,
            localizedOverviews = movie.buildLocalizedOverviews(),
            animeSubType = animeSubType
        )
    }

    private fun classifyAnimeSubType(
        movie: TmdbDetails,
        companiesList: List<ProductionCompanyMetadata>,
        networkName: String?,
        titleText: String,
        subtitleText: String?
    ) = AnimeClassificationEngine.analyze(
        genres = movie.genres.map { it.id },
        keywords = emptyList(),
        productionCompanies = companiesList.map { it.name },
        productionCountries = movie.originCountry,
        originalLanguage = movie.originalLanguage,
        networks = listOfNotNull(networkName),
        originalTitle = subtitleText,
        title = titleText
    ).subType

    private fun resolveCleanText(primary: String?, englishFallback: String?): String? =
        if (primary?.hasUnsupportedGlyphs() == true) englishFallback ?: primary else primary

    private fun resolveImdbId(movie: TmdbDetails): String? = when (movie) {
        is TmdbDetails.Movie -> movie.detail.imdbId
        is TmdbDetails.Show -> movie.detail.externalIds?.imdbId
    }

    fun mapPersonDetails(person: TmdbPersonDetailResponse): PersonMetadata {
        val creditsList = person.combinedCredits?.toFilmographyCredits() ?: emptyList()
        return PersonMetadata(
            name = person.name ?: "",
            biography = person.biography,
            birthday = person.birthday,
            deathday = person.deathday,
            placeOfBirth = person.placeOfBirth,
            profileUrl = person.profilePath.toProxyImageUrl("w342"),
            knownForDepartment = person.knownForDepartment,
            externalIds = emptyMap(),
            images = emptyList(),
            filmography = creditsList
        )
    }

    fun mapSeasonDetails(season: TmdbSeasonDetailResponse): List<EpisodeItem> =
        season.episodes.map { ep ->
            EpisodeItem(
                id = ep.id.toString(),
                episodeNumber = ep.episodeNumber,
                name = ep.name ?: "Episode ${ep.episodeNumber}",
                overview = ep.overview,
                stillUrl = ep.stillPath.toProxyImageUrl("w342"),
                airDate = ep.airDate,
                voteAverage = ep.voteAverage,
                runtime = ep.runtime
            )
        }
}

private fun String.hasUnsupportedGlyphs(): Boolean = any { char ->
    !char.isWhitespace() &&
        !char.isDigit() &&
        char !in ALLOWED_GLYPH_PUNCTUATION &&
        Character.UnicodeBlock.of(char) !in ALLOWED_UNICODE_BLOCKS
}
