package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.util.network.UnresolvedAddressException
import java.io.IOException
import kotlin.coroutines.coroutineContext
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionFailureReason
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.i18n.PluginUserElement
import org.ensodai.avalonmediacard.contract.model.KeywordMetadata
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbAuthException
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbDetails
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbGenreResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbMovieDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPersonDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbSeasonDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbShowDetailResponse
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.service.TmdbProxyService
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val VALIDATE_REQUEST_TIMEOUT_MS = 10_000L
private const val VALIDATE_CONNECT_TIMEOUT_MS = 3_000L
private val TMDB_V3_API_KEY_REGEX = Regex("^[0-9a-fA-F]{32}$")

@Single
class TmdbApi(
    private val tmdbProxyService: TmdbProxyService,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val userSettingsRepository: UserSettingsRepository = UserSettingsRepository(),
    private val userRepository: UserRepository = UserRepository()
) {
    internal val logger = LoggerFactory.getLogger(TmdbApi::class.java)

    internal suspend fun resolveHttpClient(): HttpClient = tmdbProxyService.getApiHttpClient()

    fun resetClient() {
        tmdbProxyService.invalidateClients()
        logger.info("TMDB client reset.")
    }

    suspend fun isTmdbConfiguredForCurrentUser(): Boolean = resolveToken() != null

    internal suspend fun resolveToken(): String? {
        val currentUserId = coroutineContext[PluginUserElement]?.userId
        val personalToken = if (currentUserId != null) {
            userSettingsRepository.getUserSettings(currentUserId).tmdbReadToken?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        if (personalToken != null) return personalToken

        val isShared = systemSettingsRepository.getSetting("tmdb_share_with_users")
            ?.toBooleanStrictOrNull() ?: true
        val globalToken = systemSettingsRepository.getSetting("tmdb_read_token")
            ?: EnvHelper.getEnv("TMDB_READ_TOKEN")
        val canUseGlobal = currentUserId == null ||
            isShared ||
            userRepository.findById(currentUserId)?.role == UserRole.ADMIN
        return globalToken.takeIf { canUseGlobal }
    }

    suspend fun validateToken(token: String): Boolean =
        diagnoseToken(token) is TmdbConnectionOutcome.Connected

    internal suspend inline fun <reified T> getTmdbData(
        url: String,
        params: Map<String, Any> = emptyMap()
    ): T? {
        val token = resolveToken() ?: throw TmdbAuthException("Токен TMDB отсутствует")
        return suspendRunCatching {
            val response = resolveHttpClient().get(url) {
                header("Authorization", "Bearer $token")
                timeout {
                    requestTimeoutMillis = TMDB_REQUEST_TIMEOUT_MS
                    connectTimeoutMillis = TMDB_CONNECT_TIMEOUT_MS
                    socketTimeoutMillis = TMDB_SOCKET_TIMEOUT_MS
                }
                if (!params.containsKey("language")) parameter("language", "ru")
                params.forEach { (k, v) -> parameter(k, v) }
            }
            verifyTmdbResponseStatus(url, response, logger)
            response.body<T>()
        }.getOrElse { e ->
            throw mapTmdbRequestException(e)
        }
    }

    internal suspend inline fun <reified T> getOptionalTmdb(
        url: String,
        crossinline block: HttpRequestBuilder.() -> Unit
    ): T? {
        val token = resolveToken() ?: return null
        return suspendRunCatching {
            val response = resolveHttpClient().get(url) {
                header("Authorization", "Bearer $token")
                timeout {
                    requestTimeoutMillis = TMDB_REQUEST_TIMEOUT_MS
                    connectTimeoutMillis = TMDB_CONNECT_TIMEOUT_MS
                    socketTimeoutMillis = TMDB_SOCKET_TIMEOUT_MS
                }
                block()
            }
            if (response.status.value == HTTP_OK_STATUS) response.body<T>() else null
        }.getOrElse { e ->
            logger.error("Error calling optional TMDB endpoint $url", e)
            null
        }
    }

    suspend fun getMovieDetails(mediaId: String, appendVideos: Boolean = true, language: String = "ru"): TmdbDetails? {
        val isTv = isTmdbTvId(mediaId)
        val cleanId = extractTmdbNumericId(mediaId) ?: return null
        val appendValue = if (appendVideos) {
            "credits,videos,external_ids,images,translations"
        } else {
            "credits,external_ids,images,translations"
        }
        val queryParams = mapOf(
            "append_to_response" to appendValue,
            "include_image_language" to "en,ru,null",
            "language" to language
        )
        return if (isTv) {
            getTmdbData<TmdbShowDetailResponse>("$TMDB_BASE_URL/tv/$cleanId", queryParams)
                ?.let { TmdbDetails.Show(it) }
        } else {
            getTmdbData<TmdbMovieDetailResponse>("$TMDB_BASE_URL/movie/$cleanId", queryParams)
                ?.let { TmdbDetails.Movie(it) }
        }
    }

    suspend fun getPersonDetails(personId: String, language: String = "ru"): TmdbPersonDetailResponse? {
        val cleanId = extractTmdbNumericId(personId) ?: return null
        return getTmdbData<TmdbPersonDetailResponse>(
            "$TMDB_BASE_URL/person/$cleanId",
            mapOf("append_to_response" to "combined_credits", "language" to language)
        )
    }

    suspend fun getSeasonDetails(
        mediaId: String,
        seasonNumber: Int,
        language: String = "ru"
    ): TmdbSeasonDetailResponse? {
        val cleanId = extractTmdbNumericId(mediaId) ?: return null
        return getTmdbData<TmdbSeasonDetailResponse>(
            "$TMDB_BASE_URL/tv/$cleanId/season/$seasonNumber",
            mapOf("language" to language)
        )
    }

    suspend fun getEnglishKeywords(mediaId: String): List<KeywordMetadata> {
        val isTv = isTmdbTvId(mediaId)
        val cleanId = extractTmdbNumericId(mediaId) ?: return emptyList()
        val type = if (isTv) "tv" else "movie"
        val body = getOptionalTmdb<TmdbKeywordsResponseRaw>("$TMDB_BASE_URL/$type/$cleanId/keywords") {
            parameter("language", "en-US")
        }
        val list = body?.keywords ?: body?.results.orEmpty()
        return list.map { KeywordMetadata(id = it.id, name = it.name) }
    }

    internal suspend fun getGenres(isTv: Boolean, language: String): List<TmdbGenreResponse> {
        val type = if (isTv) "tv" else "movie"
        val body = getOptionalTmdb<TmdbGenresResponseRaw>("$TMDB_BASE_URL/genre/$type/list") {
            parameter("language", language)
        }
        return body?.genres.orEmpty()
    }
}

suspend fun TmdbApi.diagnoseToken(token: String): TmdbConnectionOutcome {
    val clean = token.trim()
    if (clean.isBlank()) {
        return TmdbConnectionOutcome.Failed(TmdbConnectionFailureReason.EMPTY_TOKEN)
    }
    if (TMDB_V3_API_KEY_REGEX.matches(clean)) {
        return TmdbConnectionOutcome.Failed(TmdbConnectionFailureReason.LOOKS_LIKE_V3_API_KEY)
    }
    return suspendRunCatching {
        val response = resolveHttpClient().get("$TMDB_BASE_URL/authentication") {
            header("Authorization", "Bearer $clean")
            timeout {
                requestTimeoutMillis = VALIDATE_REQUEST_TIMEOUT_MS
                connectTimeoutMillis = VALIDATE_CONNECT_TIMEOUT_MS
                socketTimeoutMillis = VALIDATE_REQUEST_TIMEOUT_MS
            }
        }
        mapTmdbAuthStatus(response.status.value)
    }.getOrElse { e ->
        logger.error("TMDB token diagnosis failed", e)
        TmdbConnectionOutcome.Failed(classifyTmdbNetworkError(e))
    }
}

private fun mapTmdbAuthStatus(statusCode: Int): TmdbConnectionOutcome = when (statusCode) {
    HTTP_OK_STATUS -> TmdbConnectionOutcome.Connected
    HTTP_UNAUTHORIZED_STATUS, HTTP_FORBIDDEN_STATUS ->
        TmdbConnectionOutcome.Failed(TmdbConnectionFailureReason.UNAUTHORIZED)
    else -> TmdbConnectionOutcome.Failed(TmdbConnectionFailureReason.UNEXPECTED_ERROR)
}

private fun classifyTmdbNetworkError(error: Throwable): TmdbConnectionFailureReason = when (error) {
    is HttpRequestTimeoutException,
    is ConnectTimeoutException,
    is SocketTimeoutException,
    is UnresolvedAddressException,
    is IOException -> TmdbConnectionFailureReason.NETWORK_UNREACHABLE
    else -> TmdbConnectionFailureReason.UNEXPECTED_ERROR
}
