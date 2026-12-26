package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import org.ensodai.avalonmediacard.contract.model.EntityType

private const val TMDB_MEDIA_TYPE_MOVIE = "movie"
private const val TMDB_MEDIA_TYPE_TV = "tv"

@JvmInline
value class TmdbMediaTypeRaw(val value: String)

sealed interface OptionalTmdbMediaType {
    data object Absent : OptionalTmdbMediaType
    data class Present(val raw: TmdbMediaTypeRaw) : OptionalTmdbMediaType
}

sealed interface TmdbEntityTypeLookup {
    data class Supported(val type: EntityType) : TmdbEntityTypeLookup
    data object Unsupported : TmdbEntityTypeLookup
}

/**
 * Единственная точка, где сырое поле `media_type` ответа TMDB превращается в [EntityType].
 * Всё остальное в фиче `aiRecommendations` работает уже с типом, а не со строкой.
 */
internal fun parseTmdbEntityType(rawMediaType: OptionalTmdbMediaType): TmdbEntityTypeLookup = when (rawMediaType) {
    OptionalTmdbMediaType.Absent -> TmdbEntityTypeLookup.Unsupported
    is OptionalTmdbMediaType.Present -> when (rawMediaType.raw.value) {
        TMDB_MEDIA_TYPE_MOVIE -> TmdbEntityTypeLookup.Supported(EntityType.MOVIE)
        TMDB_MEDIA_TYPE_TV -> TmdbEntityTypeLookup.Supported(EntityType.TV)
        else -> TmdbEntityTypeLookup.Unsupported
    }
}
