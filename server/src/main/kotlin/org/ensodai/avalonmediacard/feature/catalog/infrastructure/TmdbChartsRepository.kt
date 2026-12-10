package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.koin.core.annotation.Single

interface TmdbChartsRepository {
    suspend fun getTrendingMovies(page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun getTopRatedMovies(page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun getUpcomingMovies(page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun getTrendingShows(page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun getPopularShows(page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun getTopRatedShows(page: Int, language: String = "ru"): List<TmdbMovieDto>
}

@Single
internal class TmdbChartsRepositoryImpl(
    private val client: TmdbApi
) : TmdbChartsRepository {

    override suspend fun getTrendingMovies(page: Int, language: String): List<TmdbMovieDto> =
        client.getTrendingMovies(page, language)

    override suspend fun getTopRatedMovies(page: Int, language: String): List<TmdbMovieDto> =
        client.getTopRatedMovies(page, language)

    override suspend fun getUpcomingMovies(page: Int, language: String): List<TmdbMovieDto> =
        client.getUpcomingMovies(page, language)

    override suspend fun getTrendingShows(page: Int, language: String): List<TmdbMovieDto> =
        client.getTrendingShows(page, language)

    override suspend fun getPopularShows(page: Int, language: String): List<TmdbMovieDto> =
        client.getPopularShows(page, language)

    override suspend fun getTopRatedShows(page: Int, language: String): List<TmdbMovieDto> =
        client.getTopRatedShows(page, language)
}
