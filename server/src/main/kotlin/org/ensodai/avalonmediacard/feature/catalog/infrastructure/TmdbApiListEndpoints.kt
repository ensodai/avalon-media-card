package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbMovieResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPageResultResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbShowResponse

private suspend fun TmdbApi.fetchMovieList(
    path: String,
    page: Int,
    language: String
): List<TmdbMovieDto> {
    val response = getTmdbData<TmdbPageResultResponse<TmdbMovieResponse>>(
        "$TMDB_BASE_URL/$path",
        mapOf("page" to page, "language" to language)
    )
    return response?.results?.map { it.toDto() } ?: emptyList()
}

private suspend fun TmdbApi.fetchShowList(
    path: String,
    page: Int,
    language: String
): List<TmdbMovieDto> {
    val response = getTmdbData<TmdbPageResultResponse<TmdbShowResponse>>(
        "$TMDB_BASE_URL/$path",
        mapOf("page" to page, "language" to language)
    )
    return response?.results?.map { it.toDto() } ?: emptyList()
}

suspend fun TmdbApi.getTrendingMovies(page: Int = 1, language: String = "ru"): List<TmdbMovieDto> =
    fetchMovieList("trending/movie/week", page, language)

suspend fun TmdbApi.getTopRatedMovies(page: Int = 1, language: String = "ru"): List<TmdbMovieDto> =
    fetchMovieList("movie/top_rated", page, language)

suspend fun TmdbApi.getUpcomingMovies(page: Int = 1, language: String = "ru"): List<TmdbMovieDto> =
    fetchMovieList("movie/upcoming", page, language)

suspend fun TmdbApi.getTrendingShows(page: Int = 1, language: String = "ru"): List<TmdbMovieDto> =
    fetchShowList("trending/tv/week", page, language)

suspend fun TmdbApi.getPopularShows(page: Int = 1, language: String = "ru"): List<TmdbMovieDto> =
    fetchShowList("tv/popular", page, language)

suspend fun TmdbApi.getTopRatedShows(page: Int = 1, language: String = "ru"): List<TmdbMovieDto> =
    fetchShowList("tv/top_rated", page, language)

suspend fun TmdbApi.searchMovies(query: String, page: Int = 1, language: String = "ru"): List<TmdbMovieDto> {
    val response = getTmdbData<TmdbPageResultResponse<TmdbMovieResponse>>(
        "$TMDB_BASE_URL/search/movie",
        mapOf("query" to query, "page" to page, "include_adult" to false, "language" to language)
    )
    return response?.results?.map { it.toDto() } ?: emptyList()
}

suspend fun TmdbApi.searchMulti(query: String, page: Int = 1, language: String = "ru"): List<TmdbMultiSearchDto> {
    val response = getTmdbData<TmdbPageResultResponse<TmdbMultiSearchItemRaw>>(
        "$TMDB_BASE_URL/search/multi",
        mapOf("query" to query, "page" to page, "include_adult" to false, "language" to language)
    )
    return response?.results?.mapNotNull { it.toDto() } ?: emptyList()
}
