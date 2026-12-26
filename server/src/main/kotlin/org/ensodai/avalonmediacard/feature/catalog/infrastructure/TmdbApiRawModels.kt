package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbAuthException
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbException
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbNetworkException
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbTimeoutException
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbGenreResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbMovieResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbShowResponse
import org.slf4j.Logger

internal const val TMDB_BASE_URL = "https://api.themoviedb.org/3"
internal const val TMDB_REQUEST_TIMEOUT_MS = 15_000L
internal const val TMDB_CONNECT_TIMEOUT_MS = 5_000L
internal const val TMDB_SOCKET_TIMEOUT_MS = 15_000L
internal const val HTTP_OK_STATUS = 200
internal const val HTTP_UNAUTHORIZED_STATUS = 401
internal const val HTTP_FORBIDDEN_STATUS = 403
internal const val HTTP_NOT_FOUND_STATUS = 404

class TmdbNotFoundException(message: String) : TmdbException(message)

internal fun extractTmdbNumericId(id: String): Int? = id.substringAfterLast(":").toIntOrNull()

internal fun isTmdbTvId(mediaId: String): Boolean =
    mediaId.startsWith("tv:") || mediaId.contains("tv")

internal suspend fun verifyTmdbResponseStatus(url: String, response: HttpResponse, logger: Logger) {
    val statusCode = response.status.value
    if (statusCode == HTTP_OK_STATUS) return
    val failure: TmdbException = when (statusCode) {
        HTTP_UNAUTHORIZED_STATUS, HTTP_FORBIDDEN_STATUS ->
            TmdbAuthException("Ошибка авторизации TMDB (неверный токен)")
        HTTP_NOT_FOUND_STATUS -> {
            val errorBody = response.bodyAsText()
            logger.debug("TMDB resource not found (404): $url. Body: $errorBody")
            TmdbNotFoundException("Ресурс TMDB не найден (404)")
        }
        else -> {
            val errorBody = response.bodyAsText()
            logger.warn("TMDB request failed: $url with status ${response.status}. Body: $errorBody")
            TmdbNetworkException("Ошибка TMDB: $statusCode")
        }
    }
    throw failure
}

internal fun mapTmdbRequestException(e: Exception): Throwable = when (e) {
    is CancellationException, is TmdbException -> e
    is SocketTimeoutException, is HttpRequestTimeoutException ->
        TmdbTimeoutException("Превышено время ожидания ответа от TMDB", e)
    else -> TmdbNetworkException("Ошибка сети при запросе к TMDB: ${e.message.orEmpty()}", e)
}

@Serializable
internal data class TmdbDiscoverItemRaw(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val overview: String? = null
) {
    fun toMovieDto() = TmdbMovieDto(
        id = id,
        title = title,
        name = null,
        originalTitle = originalTitle,
        originalName = null,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        voteAverage = voteAverage ?: 0.0,
        overview = overview
    )

    fun toShowDto() = TmdbMovieDto(
        id = id,
        title = null,
        name = name,
        originalTitle = null,
        originalName = originalName,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = firstAirDate,
        voteAverage = voteAverage ?: 0.0,
        overview = overview
    )
}

@Serializable
internal data class TmdbMultiSearchItemRaw(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val overview: String? = null
) {
    fun toDto(): TmdbMultiSearchDto? {
        if (mediaType != "movie" && mediaType != "tv" && mediaType != "person") return null
        return TmdbMultiSearchDto(
            id = id,
            mediaType = mediaType,
            title = title,
            name = name,
            originalTitle = originalTitle,
            originalName = originalName,
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = releaseDate,
            firstAirDate = firstAirDate,
            voteAverage = voteAverage,
            overview = overview
        )
    }
}

@Serializable
internal data class TmdbDiscoverResponseRaw(
    val results: List<TmdbDiscoverItemRaw>? = null
)

@Serializable
internal data class TmdbKeywordRawDto(val id: Int, val name: String)

@Serializable
internal data class TmdbKeywordsResponseRaw(
    val keywords: List<TmdbKeywordRawDto>? = null,
    val results: List<TmdbKeywordRawDto>? = null
)

@Serializable
internal data class TmdbGenresResponseRaw(
    val genres: List<TmdbGenreResponse>? = null
)

internal fun TmdbMovieResponse.toDto(): TmdbMovieDto = TmdbMovieDto(
    id = id,
    title = title,
    name = null,
    originalTitle = originalTitle,
    originalName = null,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate,
    voteAverage = voteAverage ?: 0.0,
    overview = overview
)

internal fun TmdbShowResponse.toDto(): TmdbMovieDto = TmdbMovieDto(
    id = id,
    title = null,
    name = name,
    originalTitle = null,
    originalName = originalName,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = firstAirDate,
    voteAverage = voteAverage ?: 0.0,
    overview = overview
)
