package org.ensodai.avalonmediacard.feature.catalog.domain

import java.util.Locale
import org.ensodai.avalonmediacard.contract.classification.AnimeClassificationEngine
import org.ensodai.avalonmediacard.contract.classification.AnimeSubType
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

@JvmInline
value class TmdbMediaId(val value: String)

@JvmInline
value class TmdbLanguageCode(val value: String)

@JvmInline
private value class MappedImageUrl(val value: String)

@JvmInline
private value class MappedDisplayText(val value: String)

@JvmInline
private value class MappedImdbId(val value: String)

sealed interface OptionalLanguage {
    data object Default : OptionalLanguage
    data class Explicit(val code: TmdbLanguageCode) : OptionalLanguage
}

private sealed interface OptionalImageUrl {
    data object Absent : OptionalImageUrl
    data class Present(val url: MappedImageUrl) : OptionalImageUrl
}

private sealed interface OptionalDisplayText {
    data object Absent : OptionalDisplayText
    data class Present(val text: MappedDisplayText) : OptionalDisplayText
}

private sealed interface OptionalImdbId {
    data object Absent : OptionalImdbId
    data class Present(val id: MappedImdbId) : OptionalImdbId
}

@Single
class TmdbMetadataMapper {

    fun mapMediaDetails(
        mediaId: TmdbMediaId,
        movie: TmdbDetails,
        recs: List<TmdbMovieDto>,
        similar: List<TmdbMovieDto>,
        language: OptionalLanguage
    ): MediaMetadata {
        val companiesList = when (movie) {
            is TmdbDetails.Movie -> movie.detail.productionCompanies.toProductionCompanies()
            is TmdbDetails.Show -> movie.detail.productionCompanies.toProductionCompanies()
        }
        val showSpec = movie as? TmdbDetails.Show
        val localizedPostersMap = movie.buildLocalizedPosters()
        val normLang = when (language) {
            OptionalLanguage.Default -> null
            is OptionalLanguage.Explicit ->
                language.code.value.lowercase().substringBefore("-").substringBefore("_").trim()
        }
        val selectedPoster = (normLang?.takeIf { it.isNotBlank() }?.let { localizedPostersMap[it] })
            ?: (movie.posterPath as? DomainOptional.Present)?.value?.value.toProxyImageUrl("w342")

        return assembleMediaMetadata(
            mediaId = mediaId,
            movie = movie,
            recs = recs,
            similar = similar,
            companiesList = companiesList,
            showSpec = showSpec,
            localizedPostersMap = localizedPostersMap,
            selectedPoster = selectedPoster?.let { OptionalImageUrl.Present(MappedImageUrl(it)) }
                ?: OptionalImageUrl.Absent
        )
    }

    @Suppress("LongParameterList")
    private fun assembleMediaMetadata(
        mediaId: TmdbMediaId,
        movie: TmdbDetails,
        recs: List<TmdbMovieDto>,
        similar: List<TmdbMovieDto>,
        companiesList: List<ProductionCompanyMetadata>,
        showSpec: TmdbDetails.Show?,
        localizedPostersMap: Map<String, String>,
        selectedPoster: OptionalImageUrl
    ): MediaMetadata {
        val titleText = when (
            val resolvedTitle = resolveCleanText(
                (movie.title as? DomainOptional.Present)?.value?.value.toOptionalDisplayText(),
                (movie.englishTitle as? DomainOptional.Present)?.value?.value.toOptionalDisplayText()
            )
        ) {
            OptionalDisplayText.Absent -> MappedDisplayText("")
            is OptionalDisplayText.Present -> resolvedTitle.text
        }
        val subtitleText = resolveCleanText(
            (movie.subtitle as? DomainOptional.Present)?.value?.value.toOptionalDisplayText(),
            (movie.englishTitle as? DomainOptional.Present)?.value?.value.toOptionalDisplayText()
        )
        val networkName = showSpec?.detail?.networks?.firstOrNull()?.name.toOptionalDisplayText()
        val animeSubType = classifyAnimeSubType(
            movie = movie,
            companiesList = companiesList,
            networkName = networkName,
            titleText = titleText,
            subtitleText = subtitleText
        )
        return buildMediaMetadata(
            mediaId = mediaId,
            movie = movie,
            recs = recs,
            similar = similar,
            companiesList = companiesList,
            showSpec = showSpec,
            localizedPostersMap = localizedPostersMap,
            selectedPoster = selectedPoster,
            titleText = titleText,
            subtitleText = subtitleText,
            networkName = networkName,
            animeSubType = animeSubType
        )
    }

    @Suppress("LongParameterList")
    private fun buildMediaMetadata(
        mediaId: TmdbMediaId,
        movie: TmdbDetails,
        recs: List<TmdbMovieDto>,
        similar: List<TmdbMovieDto>,
        companiesList: List<ProductionCompanyMetadata>,
        showSpec: TmdbDetails.Show?,
        localizedPostersMap: Map<String, String>,
        selectedPoster: OptionalImageUrl,
        titleText: MappedDisplayText,
        subtitleText: OptionalDisplayText,
        networkName: OptionalDisplayText,
        animeSubType: AnimeSubType
    ): MediaMetadata {
        val prefix = if (mediaId.value.startsWith("tv:")) "tv:" else ""
        val directorCrew = movie.extractDirector()
        val subtitleRaw = (subtitleText as? OptionalDisplayText.Present)?.text?.value
        return MediaMetadata(
            title = titleText.value,
            originalTitle = subtitleRaw,
            imdbId = (resolveImdbId(movie) as? OptionalImdbId.Present)?.id?.value,
            subtitle = subtitleRaw,
            description = (movie.overview as? DomainOptional.Present)?.value?.value,
            posterUrl = (selectedPoster as? OptionalImageUrl.Present)?.url?.value,
            backgroundUrl = (movie.backdropPath as? DomainOptional.Present)?.value?.value.toProxyImageUrl("w1280"),
            rating = (movie.voteAverage as? DomainOptional.Present)?.value
                ?.let { String.format(Locale.US, "%.1f", it) },
            runtime = (movie as? TmdbDetails.Movie)?.detail?.runtime,
            genres = movie.genres.map { GenreMetadata(id = it.id, name = it.name) },
            keywords = emptyList(),
            productionCompanies = companiesList,
            productionCountries = movie.originCountry.map { it.value },
            releaseDate = (movie.releaseDate as? DomainOptional.Present)?.value?.value,
            tagline = (movie.tagline as? DomainOptional.Present)?.value?.value,
            director = directorCrew?.name,
            directorImageUrl = directorCrew?.profilePath.toProxyImageUrl("w185"),
            directorId = directorCrew?.id?.toString(),
            cast = movie.extractCast(),
            trailers = movie.extractTrailers(),
            recommendations = recs.toRelatedMedia(RelatedMediaPrefix(prefix)),
            similar = similar.toRelatedMedia(RelatedMediaPrefix(prefix)),
            numberOfSeasons = showSpec?.detail?.numberOfSeasons,
            numberOfEpisodes = showSpec?.detail?.numberOfEpisodes,
            status = showSpec?.detail?.status,
            network = (networkName as? OptionalDisplayText.Present)?.text?.value,
            seasons = showSpec?.extractSeasons().orEmpty(),
            localizedPosters = localizedPostersMap,
            localizedOverviews = movie.buildLocalizedOverviews(),
            animeSubType = animeSubType
        )
    }

    private fun classifyAnimeSubType(
        movie: TmdbDetails,
        companiesList: List<ProductionCompanyMetadata>,
        networkName: OptionalDisplayText,
        titleText: MappedDisplayText,
        subtitleText: OptionalDisplayText
    ) = AnimeClassificationEngine.analyze(
        genres = movie.genres.map { it.id },
        keywords = emptyList(),
        productionCompanies = companiesList.map { it.name },
        productionCountries = movie.originCountry.map { it.value },
        originalLanguage = (movie.originalLanguage as? DomainOptional.Present)?.value?.value,
        networks = listOfNotNull((networkName as? OptionalDisplayText.Present)?.text?.value),
        originalTitle = (subtitleText as? OptionalDisplayText.Present)?.text?.value,
        title = titleText.value
    ).subType

    private fun resolveCleanText(
        primary: OptionalDisplayText,
        englishFallback: OptionalDisplayText
    ): OptionalDisplayText = when (primary) {
        OptionalDisplayText.Absent -> englishFallback
        is OptionalDisplayText.Present ->
            if (primary.text.value.hasUnsupportedGlyphs()) {
                when (englishFallback) {
                    OptionalDisplayText.Absent -> primary
                    is OptionalDisplayText.Present -> englishFallback
                }
            } else {
                primary
            }
    }

    private fun resolveImdbId(movie: TmdbDetails): OptionalImdbId = when (movie) {
        is TmdbDetails.Movie -> movie.detail.imdbId?.let { OptionalImdbId.Present(MappedImdbId(it)) }
            ?: OptionalImdbId.Absent
        is TmdbDetails.Show -> movie.detail.externalIds?.imdbId?.let { OptionalImdbId.Present(MappedImdbId(it)) }
            ?: OptionalImdbId.Absent
    }

    private fun String?.toOptionalDisplayText(): OptionalDisplayText =
        if (this == null) OptionalDisplayText.Absent else OptionalDisplayText.Present(MappedDisplayText(this))

    fun mapPersonDetails(person: TmdbPersonDetailResponse): PersonMetadata {
        val creditsList = person.combinedCredits?.toFilmographyCredits().orEmpty()
        return PersonMetadata(
            name = person.name.orEmpty(),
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
