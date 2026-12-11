package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import org.ensodai.avalonmediacard.contract.model.EntityType

private const val TMDB_MEDIA_TYPE_MOVIE = "movie"
private const val TMDB_MEDIA_TYPE_TV = "tv"

/**
 * Единственная точка, где сырое поле `media_type` ответа TMDB превращается в [EntityType].
 * Всё остальное в фиче `aiRecommendations` работает уже с типом, а не со строкой.
 * Возвращает `null` для значений, которые фича не поддерживает (например `person`).
 */
internal fun parseTmdbEntityType(rawMediaType: String?): EntityType? = when (rawMediaType) {
    TMDB_MEDIA_TYPE_MOVIE -> EntityType.MOVIE
    TMDB_MEDIA_TYPE_TV -> EntityType.TV
    else -> null
}
