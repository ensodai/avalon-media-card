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

/**
 * Единственная точка, где сырое поле `media_type` ответа TMDB превращается в [EntityType].
 * Всё остальное в фиче `aiRecommendations` работает уже с типом, а не со строкой.
 * Возвращает `null` для значений, которые фича не поддерживает (например `person`).
 */
internal fun parseTmdbEntityType(rawMediaType: OptionalTmdbMediaType): EntityType? = when (rawMediaType) {
    OptionalTmdbMediaType.Absent -> null
    is OptionalTmdbMediaType.Present -> when (rawMediaType.raw.value) {
        TMDB_MEDIA_TYPE_MOVIE -> EntityType.MOVIE
        TMDB_MEDIA_TYPE_TV -> EntityType.TV
        else -> null
    }
}
