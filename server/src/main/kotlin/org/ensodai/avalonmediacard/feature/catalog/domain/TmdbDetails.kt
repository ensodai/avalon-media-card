package org.ensodai.avalonmediacard.feature.catalog.domain

import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCreditsResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbGenreResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbImagesResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbMovieDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbResultResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbShowDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbTranslationsResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbVideoResponse

sealed interface DomainOptional<out T> {
    data object Absent : DomainOptional<Nothing>
    data class Present<out T>(val value: T) : DomainOptional<T>
}

fun <T> DomainOptional<T>.isPresent(): Boolean = this is DomainOptional.Present

inline fun <T, R> DomainOptional<T>.map(transform: (T) -> R): DomainOptional<R> = when (this) {
    DomainOptional.Absent -> DomainOptional.Absent
    is DomainOptional.Present -> DomainOptional.Present(transform(value))
}

inline fun <T> DomainOptional<T>.ifPresent(block: (T) -> Unit) {
    if (this is DomainOptional.Present) block(value)
}

@JvmInline
value class TmdbTitleText(val value: String)

@JvmInline
value class TmdbImagePath(val value: String)

@JvmInline
value class TmdbOverviewText(val value: String)

@JvmInline
value class TmdbDateText(val value: String)

@JvmInline
value class TmdbLanguageText(val value: String)

@JvmInline
value class TmdbCountryCode(val value: String)

sealed interface TmdbDetails {
    val id: Int
    val title: DomainOptional<TmdbTitleText>
    val subtitle: DomainOptional<TmdbTitleText>
    val englishTitle: DomainOptional<TmdbTitleText>
    val genres: List<TmdbGenreResponse>
    val posterPath: DomainOptional<TmdbImagePath>
    val backdropPath: DomainOptional<TmdbImagePath>
    val voteAverage: DomainOptional<Float>
    val overview: DomainOptional<TmdbOverviewText>
    val tagline: DomainOptional<TmdbOverviewText>
    val releaseDate: DomainOptional<TmdbDateText>
    val credits: DomainOptional<TmdbCreditsResponse>
    val videos: DomainOptional<TmdbResultResponse<TmdbVideoResponse>>
    val translations: DomainOptional<TmdbTranslationsResponse>
    val images: DomainOptional<TmdbImagesResponse>
    val originalLanguage: DomainOptional<TmdbLanguageText>
    val originCountry: List<TmdbCountryCode>

    data class Movie(val detail: TmdbMovieDetailResponse) : TmdbDetails {
        override val id: Int get() = detail.id
        override val title: DomainOptional<TmdbTitleText>
            get() = detail.title?.let { DomainOptional.Present(TmdbTitleText(it)) } ?: DomainOptional.Absent
        override val subtitle: DomainOptional<TmdbTitleText>
            get() = detail.originalTitle?.let { DomainOptional.Present(TmdbTitleText(it)) } ?: DomainOptional.Absent
        override val englishTitle: DomainOptional<TmdbTitleText>
            get() = detail.translations?.translations?.find { it.iso639 == "en" }?.data?.title
                ?.let { DomainOptional.Present(TmdbTitleText(it)) } ?: DomainOptional.Absent
        override val genres: List<TmdbGenreResponse> get() = detail.genres
        override val posterPath: DomainOptional<TmdbImagePath>
            get() = detail.posterPath?.let { DomainOptional.Present(TmdbImagePath(it)) } ?: DomainOptional.Absent
        override val backdropPath: DomainOptional<TmdbImagePath>
            get() = detail.backdropPath?.let { DomainOptional.Present(TmdbImagePath(it)) } ?: DomainOptional.Absent
        override val voteAverage: DomainOptional<Float> get() = DomainOptional.Present(detail.voteAverage)
        override val overview: DomainOptional<TmdbOverviewText>
            get() = detail.overview?.let { DomainOptional.Present(TmdbOverviewText(it)) } ?: DomainOptional.Absent
        override val tagline: DomainOptional<TmdbOverviewText>
            get() = detail.tagline?.let { DomainOptional.Present(TmdbOverviewText(it)) } ?: DomainOptional.Absent
        override val releaseDate: DomainOptional<TmdbDateText>
            get() = detail.releaseDate?.let { DomainOptional.Present(TmdbDateText(it)) } ?: DomainOptional.Absent
        override val credits: DomainOptional<TmdbCreditsResponse>
            get() = detail.credits?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val videos: DomainOptional<TmdbResultResponse<TmdbVideoResponse>>
            get() = detail.videos?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val translations: DomainOptional<TmdbTranslationsResponse>
            get() = detail.translations?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val images: DomainOptional<TmdbImagesResponse>
            get() = detail.images?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val originalLanguage: DomainOptional<TmdbLanguageText>
            get() = detail.originalLanguage
                ?.let { DomainOptional.Present(TmdbLanguageText(it)) } ?: DomainOptional.Absent
        override val originCountry: List<TmdbCountryCode> get() = detail.originCountry.map(::TmdbCountryCode)
    }

    data class Show(val detail: TmdbShowDetailResponse) : TmdbDetails {
        override val id: Int get() = detail.id
        override val title: DomainOptional<TmdbTitleText>
            get() = detail.name?.let { DomainOptional.Present(TmdbTitleText(it)) } ?: DomainOptional.Absent
        override val subtitle: DomainOptional<TmdbTitleText>
            get() = detail.originalName?.let { DomainOptional.Present(TmdbTitleText(it)) } ?: DomainOptional.Absent
        override val englishTitle: DomainOptional<TmdbTitleText>
            get() = detail.translations?.translations?.find { it.iso639 == "en" }?.data?.name
                ?.let { DomainOptional.Present(TmdbTitleText(it)) } ?: DomainOptional.Absent
        override val genres: List<TmdbGenreResponse> get() = detail.genres
        override val posterPath: DomainOptional<TmdbImagePath>
            get() = detail.posterPath?.let { DomainOptional.Present(TmdbImagePath(it)) } ?: DomainOptional.Absent
        override val backdropPath: DomainOptional<TmdbImagePath>
            get() = detail.backdropPath?.let { DomainOptional.Present(TmdbImagePath(it)) } ?: DomainOptional.Absent
        override val voteAverage: DomainOptional<Float> get() = DomainOptional.Present(detail.voteAverage)
        override val overview: DomainOptional<TmdbOverviewText>
            get() = detail.overview?.let { DomainOptional.Present(TmdbOverviewText(it)) } ?: DomainOptional.Absent
        override val tagline: DomainOptional<TmdbOverviewText>
            get() = detail.tagline?.let { DomainOptional.Present(TmdbOverviewText(it)) } ?: DomainOptional.Absent
        override val releaseDate: DomainOptional<TmdbDateText>
            get() = detail.firstAirDate?.let { DomainOptional.Present(TmdbDateText(it)) } ?: DomainOptional.Absent
        override val credits: DomainOptional<TmdbCreditsResponse>
            get() = detail.credits?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val videos: DomainOptional<TmdbResultResponse<TmdbVideoResponse>>
            get() = detail.videos?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val translations: DomainOptional<TmdbTranslationsResponse>
            get() = detail.translations?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val images: DomainOptional<TmdbImagesResponse>
            get() = detail.images?.let { DomainOptional.Present(it) } ?: DomainOptional.Absent
        override val originalLanguage: DomainOptional<TmdbLanguageText>
            get() = detail.originalLanguage
                ?.let { DomainOptional.Present(TmdbLanguageText(it)) } ?: DomainOptional.Absent
        override val originCountry: List<TmdbCountryCode> get() = detail.originCountry.map(::TmdbCountryCode)
    }
}
