package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import io.ktor.client.request.parameter
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPageResultResponse

suspend fun TmdbApi.getRecommendations(
    mediaId: String,
    page: Int = 1,
    language: String = "ru"
): List<TmdbMovieDto> = fetchRelatedMedia(mediaId, "recommendations", page, language)

suspend fun TmdbApi.getSimilarMovies(
    mediaId: String,
    page: Int = 1,
    language: String = "ru"
): List<TmdbMovieDto> = fetchRelatedMedia(mediaId, "similar", page, language)

private suspend fun TmdbApi.fetchRelatedMedia(
    mediaId: String,
    relation: String,
    page: Int,
    language: String
): List<TmdbMovieDto> {
    val isTv = isTmdbTvId(mediaId)
    val cleanId = extractTmdbNumericId(mediaId) ?: return emptyList()
    val type = if (isTv) "tv" else "movie"
    val response = getTmdbData<TmdbPageResultResponse<TmdbDiscoverItemRaw>>(
        "$TMDB_BASE_URL/$type/$cleanId/$relation",
        mapOf("page" to page, "language" to language)
    )
    return response?.results?.map { if (isTv) it.toShowDto() else it.toMovieDto() } ?: emptyList()
}

suspend fun TmdbApi.discoverMedia(
    genres: List<Int>,
    keywords: List<Int>,
    page: Int = 1,
    isTv: Boolean = false,
    language: String = "ru"
): List<TmdbMovieDto> {
    val type = if (isTv) "tv" else "movie"
    val body = getOptionalTmdb<TmdbDiscoverResponseRaw>("$TMDB_BASE_URL/discover/$type") {
        parameter("language", language)
        parameter("page", page)
        parameter("sort_by", "popularity.desc")
        if (genres.isNotEmpty()) parameter("with_genres", genres.joinToString("|"))
        if (keywords.isNotEmpty()) parameter("with_keywords", keywords.joinToString("|"))
    }
    return body?.results?.map { if (isTv) it.toShowDto() else it.toMovieDto() } ?: emptyList()
}

suspend fun TmdbApi.discoverMediaByParams(
    params: Map<String, String>,
    targetType: EntityType,
    page: Int = 1,
    language: String = "ru"
): List<TmdbMovieDto> {
    val isTv = targetType == EntityType.TV
    val type = if (isTv) "tv" else "movie"
    val body = getOptionalTmdb<TmdbDiscoverResponseRaw>("$TMDB_BASE_URL/discover/$type") {
        parameter("language", language)
        parameter("page", page)
        params.forEach { (k, v) -> parameter(k, v) }
    }
    return body?.results?.map { if (isTv) it.toShowDto() else it.toMovieDto() } ?: emptyList()
}
