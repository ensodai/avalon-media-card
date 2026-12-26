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

private sealed interface OptionalShowDetails {
    data object Absent : OptionalShowDetails
    data class Present(val show: TmdbDetails.Show) : OptionalShowDetails
}

private data class MappingBaseInput(
    val mediaId: TmdbMediaId,
    val movie: TmdbDetails,
    val recs: List<TmdbMovieDto>,
    val similar: List<TmdbMovieDto>,
    val companiesList: List<ProductionCompanyMetadata>
)

private data class MappingPresentationInput(
    val showSpec: OptionalShowDetails,
    val localizedPostersMap: Map<String, String>,
    val selectedPoster: OptionalImageUrl
)

private data class ResolvedMediaLabels(
    val titleText: MappedDisplayText,
    val subtitleText: OptionalDisplayText,
    val networkName: OptionalDisplayText,
    val animeSubType: AnimeSubType
)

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
        val showSpec = when (movie) {
            is TmdbDetails.Show -> OptionalShowDetails.Present(movie)
            is TmdbDetails.Movie -> OptionalShowDetails.Absent
        }
        val localizedPostersMap = movie.buildLocalizedPosters()
        val selectedPoster = resolveSelectedPoster(movie, localizedPostersMap, language)

        return assembleMediaMetadata(
            base = MappingBaseInput(mediaId, movie, recs, similar, companiesList),
            presentation = MappingPresentationInput(
                showSpec = showSpec,
                localizedPostersMap = localizedPostersMap,
                selectedPoster = selectedPoster
            )
        )
    }

    private fun resolveSelectedPoster(
        movie: TmdbDetails,
        localizedPostersMap: Map<String, String>,
        language: OptionalLanguage
    ): OptionalImageUrl {
        val normLang = when (language) {
            OptionalLanguage.Default -> ""
            is OptionalLanguage.Explicit ->
                language.code.value.lowercase().substringBefore("-").substringBefore("_").trim()
        }
        val selected = normLang.takeIf { it.isNotBlank() }?.let { localizedPostersMap[it] }
            ?: (movie.posterPath as? DomainOptional.Present)?.value?.value.toProxyImageUrl("w342")
        return selected?.let { OptionalImageUrl.Present(MappedImageUrl(it)) } ?: OptionalImageUrl.Absent
    }

    private fun assembleMediaMetadata(
        base: MappingBaseInput,
        presentation: MappingPresentationInput
    ): MediaMetadata {
        val titleText = when (
            val resolvedTitle = resolveCleanText(
                (base.movie.title as? DomainOptional.Present)?.value?.value.toOptionalDisplayText(),
                (base.movie.englishTitle as? DomainOptional.Present)?.value?.value.toOptionalDisplayText()
            )
        ) {
            OptionalDisplayText.Absent -> MappedDisplayText("")
            is OptionalDisplayText.Present -> resolvedTitle.text
        }
        val subtitleText = resolveCleanText(
            (base.movie.subtitle as? DomainOptional.Present)?.value?.value.toOptionalDisplayText(),
            (base.movie.englishTitle as? DomainOptional.Present)?.value?.value.toOptionalDisplayText()
        )
        val showDetail = (presentation.showSpec as? OptionalShowDetails.Present)?.show
        val networkName = showDetail?.detail?.networks?.firstOrNull()?.name.toOptionalDisplayText()
        val animeSubType = classifyAnimeSubType(
            movie = base.movie,
            companiesList = base.companiesList,
            networkName = networkName,
            titleText = titleText,
            subtitleText = subtitleText
        )
        return buildMediaMetadata(
            base = base,
            presentation = presentation,
            labels = ResolvedMediaLabels(titleText, subtitleText, networkName, animeSubType)
        )
    }

    private fun buildMediaMetadata(
        base: MappingBaseInput,
        presentation: MappingPresentationInput,
        labels: ResolvedMediaLabels
    ): MediaMetadata {
        val prefix = if (base.mediaId.value.startsWith("tv:")) "tv:" else ""
        val directorCrew = (base.movie.extractDirector() as? OptionalDirectorCrew.Present)?.crew
        val showSpec = (presentation.showSpec as? OptionalShowDetails.Present)?.show
        val subtitleRaw = (labels.subtitleText as? OptionalDisplayText.Present)?.text?.value
        return MediaMetadata(
            title = labels.titleText.value,
            originalTitle = subtitleRaw,
            imdbId = (resolveImdbId(base.movie) as? OptionalImdbId.Present)?.id?.value,
            subtitle = subtitleRaw,
            description = (base.movie.overview as? DomainOptional.Present)?.value?.value,
            posterUrl = (presentation.selectedPoster as? OptionalImageUrl.Present)?.url?.value,
            backgroundUrl = (base.movie.backdropPath as? DomainOptional.Present)?.value?.value.toProxyImageUrl("w1280"),
            rating = (base.movie.voteAverage as? DomainOptional.Present)?.value
                ?.let { String.format(Locale.US, "%.1f", it) },
            runtime = (base.movie as? TmdbDetails.Movie)?.detail?.runtime,
            genres = base.movie.genres.map { GenreMetadata(id = it.id, name = it.name) },
            keywords = emptyList(),
            productionCompanies = base.companiesList,
            productionCountries = base.movie.originCountry.map { it.value },
            releaseDate = (base.movie.releaseDate as? DomainOptional.Present)?.value?.value,
            tagline = (base.movie.tagline as? DomainOptional.Present)?.value?.value,
            director = directorCrew?.name,
            directorImageUrl = directorCrew?.profilePath.toProxyImageUrl("w185"),
            directorId = directorCrew?.id?.toString(),
            cast = base.movie.extractCast(),
            trailers = base.movie.extractTrailers(),
            recommendations = base.recs.toRelatedMedia(RelatedMediaPrefix(prefix)),
            similar = base.similar.toRelatedMedia(RelatedMediaPrefix(prefix)),
            numberOfSeasons = showSpec?.detail?.numberOfSeasons,
            numberOfEpisodes = showSpec?.detail?.numberOfEpisodes,
            status = showSpec?.detail?.status,
            network = (labels.networkName as? OptionalDisplayText.Present)?.text?.value,
            seasons = showSpec?.extractSeasons().orEmpty(),
            localizedPosters = presentation.localizedPostersMap,
            localizedOverviews = base.movie.buildLocalizedOverviews(),
            animeSubType = labels.animeSubType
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
