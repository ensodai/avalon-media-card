package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbDetails
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPersonDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbSeasonDetailResponse
import org.koin.core.annotation.Single

interface TmdbRepository {
    suspend fun getMovieDetails(mediaId: String, appendVideos: Boolean = true, language: String = "ru"): TmdbDetails?
    suspend fun getRecommendations(mediaId: String, page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun getSimilarMovies(mediaId: String, page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun searchMovies(query: String, page: Int, language: String = "ru"): List<TmdbMovieDto>
    suspend fun searchMulti(query: String, page: Int, language: String = "ru"): List<TmdbMultiSearchDto>
    suspend fun getPersonDetails(personId: String, language: String = "ru"): TmdbPersonDetailResponse?
    suspend fun getSeasonDetails(
        mediaId: String,
        seasonNumber: Int,
        language: String = "ru"
    ): TmdbSeasonDetailResponse?

    suspend fun discoverMedia(
        genres: List<Int>,
        keywords: List<Int>,
        page: Int,
        isTv: Boolean,
        language: String = "ru"
    ): List<TmdbMovieDto>

    suspend fun discoverMediaByParams(
        params: Map<String, String>,
        targetType: EntityType,
        page: Int,
        language: String = "ru"
    ): List<TmdbMovieDto>
}

@Single
internal class TmdbRepositoryImpl(
    private val client: TmdbApi
) : TmdbRepository {

    private var lastMovieDetails: Pair<String, TmdbDetails>? = null

    override suspend fun getMovieDetails(mediaId: String, appendVideos: Boolean, language: String): TmdbDetails? {
        val cached = lastMovieDetails
        if (cached != null && cached.first == "${mediaId}_$language") {
            return cached.second
        }
        val details = client.getMovieDetails(mediaId, appendVideos, language)
        if (details != null) {
            lastMovieDetails = "${mediaId}_$language" to details
        }
        return details
    }

    override suspend fun getRecommendations(mediaId: String, page: Int, language: String): List<TmdbMovieDto> =
        client.getRecommendations(mediaId, page, language)

    override suspend fun getSimilarMovies(mediaId: String, page: Int, language: String): List<TmdbMovieDto> =
        client.getSimilarMovies(mediaId, page, language)

    override suspend fun searchMovies(query: String, page: Int, language: String): List<TmdbMovieDto> =
        client.searchMovies(query, page, language)

    override suspend fun searchMulti(query: String, page: Int, language: String): List<TmdbMultiSearchDto> =
        client.searchMulti(query, page, language)

    override suspend fun getPersonDetails(personId: String, language: String): TmdbPersonDetailResponse? =
        client.getPersonDetails(personId, language)

    override suspend fun getSeasonDetails(
        mediaId: String,
        seasonNumber: Int,
        language: String
    ): TmdbSeasonDetailResponse? = client.getSeasonDetails(mediaId, seasonNumber, language)

    override suspend fun discoverMedia(
        genres: List<Int>,
        keywords: List<Int>,
        page: Int,
        isTv: Boolean,
        language: String
    ): List<TmdbMovieDto> = client.discoverMedia(genres, keywords, page, isTv, language)

    override suspend fun discoverMediaByParams(
        params: Map<String, String>,
        targetType: EntityType,
        page: Int,
        language: String
    ): List<TmdbMovieDto> = client.discoverMediaByParams(params, targetType, page, language)
}
