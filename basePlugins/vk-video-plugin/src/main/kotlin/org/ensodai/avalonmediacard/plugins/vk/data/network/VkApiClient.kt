package org.ensodai.avalonmediacard.plugins.vk.data.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import kotlin.time.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkAlbumDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkAnonymTokenResponse
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkMethodAnonymTokenResponse
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkRootResponseDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkVideoDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkVideoGetResponseDto

/**
 * High-performance API client for VK Video search and stream extraction.
 * Handles automatic anonymous token acquisition and search requests.
 */
class VkApiClient(
    private val httpClient: HttpClient,
    private val logger: PluginLogger
) {
    private val json = ExternalApiJson
    private val tokenMutex = Mutex()
    private var cachedToken: String? = null
    private var tokenExpiryEpochMs: Long = 0L

    private companion object {
        const val CLIENT_ID = "52461373"
        const val CLIENT_SECRET = "o557NLIkAErNhakXrQ7A"
        const val APP_ID = "6287487"
        const val API_VERSION = "5.264"
        const val PRIMARY_TOKEN_URL = "https://api.vkvideo.ru/method/auth.getAnonymToken"
        const val FALLBACK_TOKEN_URL = "https://login.vk.com/?act=get_anonym_token"
        const val SEARCH_URL_VKVIDEO = "https://api.vkvideo.ru/method/catalog.getVideoSearchWeb2"
        const val VIDEO_GET_URL = "https://api.vkvideo.ru/method/video.get"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val TOKEN_REQUEST_TIMEOUT_MS = 8_000L
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val CONNECT_TIMEOUT_MS = 5_000L
        const val MS_PER_SECOND = 1000L
        const val SECONDS_PER_HOUR = 3600L
        const val DEFAULT_TOKEN_TTL_HOURS = 10L
    }

    /**
     * Ensures a valid anonymous access token exists, fetching a new one if expired.
     */
    suspend fun getAnonymousToken(): String? {
        val now = Clock.System.now().toEpochMilliseconds()
        if (cachedToken != null && now < tokenExpiryEpochMs) {
            return cachedToken
        }
        return tokenMutex.withLock {
            val currentNow = Clock.System.now().toEpochMilliseconds()
            if (cachedToken != null && currentNow < tokenExpiryEpochMs) {
                cachedToken
            } else {
                refreshAnonymousToken(currentNow)
            }
        }
    }

    private suspend fun refreshAnonymousToken(currentNow: Long): String? {
        val primary = fetchPrimaryToken(currentNow)
        if (!primary.isNullOrBlank()) return primary

        val fallback = fetchFallbackToken(currentNow)
        return if (!fallback.isNullOrBlank()) fallback else cachedToken
    }

    private suspend fun fetchPrimaryToken(currentNow: Long): String? = suspendRunCatching {
        val body = submitVkForm(
            url = "$PRIMARY_TOKEN_URL?v=$API_VERSION&client_id=$CLIENT_ID",
            timeoutMs = TOKEN_REQUEST_TIMEOUT_MS,
            formParameters = Parameters.build {
                append("client_secret", CLIENT_SECRET)
                append("app_id", APP_ID)
            }
        )
        val parsed = json.decodeFromString<VkMethodAnonymTokenResponse>(body)
        val token = parsed.response?.token?.takeIf { it.isNotBlank() } ?: return@suspendRunCatching null
        updateCachedToken(token, parsed.response.expiredAt ?: 0L, currentNow)
        logger.info("VK Video: Anonymous token successfully acquired from api.vkvideo.ru")
        token
    }.onFailure { error ->
        logger.warn("VK Video: Primary token endpoint failed (${error.message.orEmpty()}), trying fallback...")
    }.getOrNull()

    private suspend fun fetchFallbackToken(currentNow: Long): String? = suspendRunCatching {
        val body = submitVkForm(
            url = FALLBACK_TOKEN_URL,
            timeoutMs = TOKEN_REQUEST_TIMEOUT_MS,
            formParameters = Parameters.build {
                append("client_secret", CLIENT_SECRET)
                append("client_id", CLIENT_ID)
                append("scopes", "audio_anonymous,video_anonymous,photos_anonymous,profile_anonymous")
                append("isApiOauthAnonymEnabled", "false")
                append("version", "1")
                append("app_id", APP_ID)
            }
        )
        val tokenResponse = json.decodeFromString<VkAnonymTokenResponse>(body)
        val token = tokenResponse.data?.accessToken?.takeIf { it.isNotBlank() } ?: return@suspendRunCatching null
        val expiresSec = tokenResponse.data.expires ?: tokenResponse.data.expiredAt ?: 0L
        updateCachedToken(token, expiresSec, currentNow)
        logger.info("VK Video: Anonymous token acquired via fallback login.vk.com")
        token
    }.onFailure { error ->
        logger.error("VK Video: Error acquiring anonymous token from fallback: ${error.message.orEmpty()}")
    }.getOrNull()

    private fun updateCachedToken(token: String, expiresSec: Long, currentNow: Long) {
        cachedToken = token
        val safetyMarginMs = SECONDS_PER_HOUR * MS_PER_SECOND
        tokenExpiryEpochMs = if (expiresSec > 0) {
            (expiresSec * MS_PER_SECOND) - safetyMarginMs
        } else {
            currentNow + (DEFAULT_TOKEN_TTL_HOURS * SECONDS_PER_HOUR * MS_PER_SECOND)
        }
    }

    /**
     * Searches VK Video catalog for videos matching the query.
     */
    suspend fun searchVideos(query: String): List<VkVideoDto> {
        val token = getAnonymousToken() ?: return emptyList()
        return suspendRunCatching {
            val body = submitVkForm(
                url = "$SEARCH_URL_VKVIDEO?v=$API_VERSION&client_id=$CLIENT_ID",
                timeoutMs = REQUEST_TIMEOUT_MS,
                formParameters = Parameters.build {
                    append("screen_ref", "search_video_service")
                    append("input_method", "keyboard_search_button")
                    append("q", query)
                    append("access_token", token)
                    append("content_type", "video")
                    append("hd", "1")
                    append("sort", "2")
                    append("extended", "1")
                }
            )
            val root = json.decodeFromString<VkRootResponseDto>(body)
            root.response?.catalogVideos?.mapNotNull { it.video }.orEmpty()
        }.onFailure { error ->
            logger.warn("VK Video search failed for query '$query': ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())
    }

    /**
     * Searches VK Video catalog for playlists/albums matching the query.
     */
    suspend fun searchAlbums(query: String): List<VkAlbumDto> {
        val token = getAnonymousToken() ?: return emptyList()
        return suspendRunCatching {
            val body = submitVkForm(
                url = "$SEARCH_URL_VKVIDEO?v=$API_VERSION&client_id=$CLIENT_ID",
                timeoutMs = REQUEST_TIMEOUT_MS,
                formParameters = Parameters.build {
                    append("screen_ref", "search_video_service")
                    append("input_method", "keyboard_search_button")
                    append("q", query)
                    append("access_token", token)
                    append("extended", "1")
                }
            )
            json.decodeFromString<VkRootResponseDto>(body).response?.albums.orEmpty()
        }.onFailure { error ->
            logger.warn("VK Video album search failed for query '$query': ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches all videos belonging to a specific VK Video album / playlist.
     */
    suspend fun getAlbumVideos(ownerId: Long, albumId: Long): List<VkVideoDto> {
        val token = getAnonymousToken() ?: return emptyList()
        return suspendRunCatching {
            val body = submitVkForm(
                url = "$VIDEO_GET_URL?v=$API_VERSION&client_id=$CLIENT_ID",
                timeoutMs = REQUEST_TIMEOUT_MS,
                formParameters = Parameters.build {
                    append("owner_id", ownerId.toString())
                    append("album_id", albumId.toString())
                    append("count", "100")
                    append("extended", "1")
                    append("access_token", token)
                }
            )
            json.decodeFromString<VkVideoGetResponseDto>(body).response?.items.orEmpty()
        }.onFailure { error ->
            logger.error(
                "VK Video failed to fetch album videos for owner=$ownerId album=$albumId: ${error.message.orEmpty()}"
            )
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches details and direct media streams for a specific VK video.
     */
    suspend fun getVideo(ownerId: Long, videoId: Long): VkVideoDto? {
        val token = getAnonymousToken() ?: return null
        return suspendRunCatching {
            val body = submitVkForm(
                url = "$VIDEO_GET_URL?v=$API_VERSION&client_id=$CLIENT_ID",
                timeoutMs = REQUEST_TIMEOUT_MS,
                formParameters = Parameters.build {
                    append("videos", "${ownerId}_$videoId")
                    append("extended", "1")
                    append("access_token", token)
                }
            )
            json.decodeFromString<VkVideoGetResponseDto>(body).response?.items?.firstOrNull()
        }.onFailure { error ->
            logger.error("VK Video failed to fetch video ${ownerId}_$videoId: ${error.message.orEmpty()}")
        }.getOrNull()
    }

    private suspend fun submitVkForm(url: String, timeoutMs: Long, formParameters: Parameters): String =
        httpClient.submitForm(url = url, formParameters = formParameters) {
            timeout {
                requestTimeoutMillis = timeoutMs
                connectTimeoutMillis = CONNECT_TIMEOUT_MS
            }
            header("User-Agent", USER_AGENT)
            header("Origin", "https://vkvideo.ru")
            header("Referer", "https://vkvideo.ru/")
        }.bodyAsText()
}
