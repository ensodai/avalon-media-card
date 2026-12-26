package org.ensodai.avalonmediacard.plugins.rutube.data.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.rutube.data.network.dto.RutubePlayOptionsDto
import org.ensodai.avalonmediacard.plugins.rutube.data.network.dto.RutubeSearchResponseDto
import org.ensodai.avalonmediacard.plugins.rutube.data.network.dto.RutubeVideoDto

private const val DEFAULT_SEARCH_LIMIT = 50
private const val DEFAULT_AUTHOR_LIMIT = 100
private const val DEFAULT_AUTHOR_MAX_PAGES = 3
private const val RUTUBE_REFERER = "https://rutube.ru/"
private const val RUTUBE_ORIGIN = "https://rutube.ru"
private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"

/**
 * **Rutube REST API Client**
 *
 * Handles HTTP communication with public Rutube API endpoints using Ktor Client.
 */
class RutubeApiClient(
    private val httpClient: HttpClient,
    private val logger: PluginLogger,
    private val baseUrl: String = RUTUBE_ORIGIN
) {
    private val json = ExternalApiJson

    suspend fun searchVideos(
        query: String,
        duration: String? = null,
        limit: Int = DEFAULT_SEARCH_LIMIT,
        page: Int = 1
    ): List<RutubeVideoDto> = suspendRunCatching {
        val response = httpClient.get("$baseUrl/api/search/video/") {
            parameter("query", query)
            parameter("content_type", "video")
            parameter("limit", limit)
            parameter("page", page)
            if (!duration.isNullOrBlank()) {
                parameter("duration", duration)
            }
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.UserAgent, DEFAULT_USER_AGENT)
        }

        if (response.status.isSuccess()) {
            json.decodeFromString<RutubeSearchResponseDto>(response.bodyAsText()).results
        } else {
            logger.warn("Rutube: Search failed with status: ${response.status} for query: $query")
            emptyList()
        }
    }.getOrElse { e ->
        logger.error("Rutube: Error searching videos for query: $query", e)
        emptyList()
    }

    suspend fun getAuthorVideos(
        authorId: String,
        limit: Int = DEFAULT_AUTHOR_LIMIT,
        maxPages: Int = DEFAULT_AUTHOR_MAX_PAGES
    ): List<RutubeVideoDto> {
        val allVideos = mutableListOf<RutubeVideoDto>()
        var currentPage = 1
        var hasMore = true

        while (hasMore && currentPage <= maxPages) {
            val pageResult = fetchAuthorPage(authorId, limit, currentPage)
            if (pageResult != null) {
                allVideos.addAll(pageResult.results)
                hasMore = pageResult.hasNext && pageResult.results.isNotEmpty()
                currentPage++
            } else {
                hasMore = false
            }
        }
        return allVideos
    }

    private suspend fun fetchAuthorPage(
        authorId: String,
        limit: Int,
        page: Int
    ): RutubeSearchResponseDto? = suspendRunCatching {
        val response = httpClient.get("$baseUrl/api/video/person/$authorId/") {
            parameter("limit", limit)
            parameter("page", page)
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.UserAgent, DEFAULT_USER_AGENT)
        }

        if (response.status.isSuccess()) {
            json.decodeFromString<RutubeSearchResponseDto>(response.bodyAsText())
        } else {
            logger.warn(
                "Rutube: Get author videos failed with status: ${response.status} " +
                    "for authorId: $authorId (page $page)"
            )
            null
        }
    }.getOrElse { e ->
        logger.error("Rutube: Error fetching videos for authorId: $authorId (page $page)", e)
        null
    }

    suspend fun getPlayOptions(videoId: String): RutubePlayOptionsDto? = suspendRunCatching {
        val response = httpClient.get("$baseUrl/api/play/options/$videoId/") {
            parameter("no_404", "true")
            parameter("pver", "v2")
            parameter("client", "wdp")
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.UserAgent, DEFAULT_USER_AGENT)
        }

        if (response.status.isSuccess()) {
            json.decodeFromString<RutubePlayOptionsDto>(response.bodyAsText())
        } else {
            logger.warn("Rutube: Get play options failed with status: ${response.status} for videoId: $videoId")
            null
        }
    }.getOrElse { e ->
        logger.error("Rutube: Error getting play options for videoId: $videoId", e)
        null
    }

    suspend fun fetchMasterPlaylistText(url: String): String? = suspendRunCatching {
        val response = httpClient.get(url) {
            header(HttpHeaders.UserAgent, DEFAULT_USER_AGENT)
            header(HttpHeaders.Referrer, RUTUBE_REFERER)
            header("Origin", RUTUBE_ORIGIN)
        }
        if (response.status.isSuccess()) response.bodyAsText() else null
    }.getOrElse { e ->
        logger.warn("Rutube: Error fetching master playlist from $url: ${e.message.orEmpty()}")
        null
    }
}
