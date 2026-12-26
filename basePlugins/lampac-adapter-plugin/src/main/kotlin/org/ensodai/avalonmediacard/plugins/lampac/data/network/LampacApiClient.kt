package org.ensodai.avalonmediacard.plugins.lampac.data.network

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.parsers.HlsPlaylistParser
import org.ensodai.avalonmediacard.contract.parsers.HlsResolved
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.JacRedTorrentDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacBalancerDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacResponseDto

data class LampacRequestIds(
    val tmdbId: Long? = null,
    val imdbId: String? = null,
    val kinopoiskId: Long? = null,
    val externalId: String? = null
)

data class LampacRequestMedia(
    val title: String? = null,
    val originalTitle: String? = null,
    val year: Int? = null,
    val ids: LampacRequestIds = LampacRequestIds(),
    val isSerial: Boolean = false
)

data class LampacBalancerListRequest(
    val media: LampacRequestMedia,
    val isAnime: Boolean = false,
    val originalLanguage: String? = null
)

data class LampacBalancerFetchRequest(
    val balancer: String,
    val media: LampacRequestMedia,
    val season: Int? = null,
    val episode: Int? = null,
    val translationId: String? = null
)

/**
 * **Lampac Gateway REST Client**
 *
 * Communicates with the local or remote Lampac NextGen instance over HTTP.
 */
class LampacApiClient(
    private val httpClient: HttpClient,
    private val logger: PluginLogger,
    private val baseUrl: String,
    private val accsdb: LampacAccsdbCredentials = LampacAccsdbCredentials.EMPTY
) {
    private val json = ExternalApiJson

    private fun HttpRequestBuilder.applyAccsdb(urlHint: String = "") {
        fun missing(name: String): Boolean = !urlHint.contains("$name=")
        if (!accsdb.uid.isNullOrBlank() && missing("uid")) parameter("uid", accsdb.uid)
        if (!accsdb.token.isNullOrBlank() && missing("token")) parameter("token", accsdb.token)
        if (!accsdb.accountEmail.isNullOrBlank() && missing("account_email")) {
            parameter("account_email", accsdb.accountEmail)
        }
    }

    suspend fun resolveHls(rawHlsUrl: String): HlsResolved =
        HlsPlaylistParser.resolveHlsPlaylist(httpClient, rawHlsUrl)

    suspend fun ping(): Boolean = suspendRunCatching {
        httpClient.get("$baseUrl/reqinfo") { applyAccsdb() }.status.isSuccess()
    }.onFailure { error ->
        logger.warn("Lampac: Gateway ping failed at $baseUrl: ${error.message.orEmpty()}")
    }.getOrDefault(false)

    suspend fun getAvailableBalancers(request: LampacBalancerListRequest): List<LampacBalancerDto> {
        val media = request.media
        val titleLabel = media.title.orEmpty()
        val yearLabel = media.year?.toString().orEmpty()
        val tmdbLabel = media.ids.tmdbId?.toString().orEmpty()
        logger.info("Lampac >> [GET /lite/events] Query: title='$titleLabel', year=$yearLabel, tmdbId=$tmdbLabel")
        return suspendRunCatching {
            val response = httpClient.get("$baseUrl/lite/events") {
                appendMediaParams(media)
                media.ids.tmdbId?.let { parameter("id", it) }
                if (request.isAnime) parameter("anime", 1)
                if (!request.originalLanguage.isNullOrBlank()) {
                    parameter("original_language", request.originalLanguage)
                }
                parameter("source", "tmdb")
                parameter("rchtype", "cors")
                applyAccsdb()
                header(HttpHeaders.Accept, "application/json")
            }
            decodeBalancerList(response.status.isSuccess(), response.status.value, response.bodyAsText().trim())
        }.onFailure { error ->
            logger.warn("Lampac: /lite/events unavailable at $baseUrl: ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())
    }

    suspend fun fetchFromBalancer(request: LampacBalancerFetchRequest): List<LampacResponseDto> {
        val cleanBalancer = request.balancer.removePrefix("lite/").removePrefix("/")
        val media = request.media
        logger.info(
            "Lampac >> [GET /lite/$cleanBalancer] Query: title='${media.title.orEmpty()}', " +
                "s=${request.season?.toString().orEmpty()}, e=${request.episode?.toString().orEmpty()}"
        )
        return suspendRunCatching {
            val response = httpClient.get("$baseUrl/lite/$cleanBalancer") {
                appendMediaParams(media)
                (media.ids.externalId ?: media.ids.tmdbId?.toString())?.let { parameter("id", it) }
                request.season?.let { parameter("s", it) }
                request.episode?.let { parameter("e", it) }
                request.translationId?.let { parameter("t", it) }
                parameter("source", "tmdb")
                parameter("rchtype", "cors")
                parameter("rjson", "true")
                applyAccsdb()
                header(HttpHeaders.Accept, "application/json")
            }
            parseBalancerResponse(response.status.isSuccess(), response.bodyAsText().trim(), request.balancer)
        }.onFailure { error ->
            logger.warn("Lampac: Balancer ${request.balancer} error at $baseUrl: ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())
    }

    suspend fun fetchUrl(
        url: String,
        season: Int? = null,
        episode: Int? = null,
        translationId: String? = null
    ): List<LampacResponseDto> {
        val targetUrl = normalizeTargetUrl(url)
        logger.info(
            "Lampac >> [GET URL] $targetUrl (s=${season?.toString().orEmpty()}, " +
                "e=${episode?.toString().orEmpty()}, t=${translationId.orEmpty()})"
        )
        return suspendRunCatching {
            val response = httpClient.get(targetUrl) {
                appendUrlQueryOverrides(targetUrl, season, episode, translationId)
                applyAccsdb(targetUrl)
                header(HttpHeaders.Accept, "application/json")
            }
            parseBalancerResponse(response.status.isSuccess(), response.bodyAsText().trim(), targetUrl)
        }.onFailure { error ->
            logger.warn("Lampac: Error fetching URL $targetUrl: ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())
    }

    suspend fun searchTorrents(title: String, year: Int? = null): List<JacRedTorrentDto> {
        logger.info("Lampac >> [GET /api/v2/torrents] Query: title='$title', year=${year?.toString().orEmpty()}")
        return suspendRunCatching {
            val response = httpClient.get("$baseUrl/api/v2/torrents") {
                parameter("title", title)
                year?.let { parameter("year", it) }
                applyAccsdb()
                header(HttpHeaders.Accept, "application/json")
            }
            val body = response.bodyAsText().trim()
            if (response.status.isSuccess() && body.startsWith("[")) {
                json.decodeFromString<List<JacRedTorrentDto>>(body)
            } else {
                if (!response.status.isSuccess()) {
                    logger.warn("Lampac: JacRed torrent search failed with status ${response.status}")
                }
                emptyList()
            }
        }.onFailure { error ->
            logger.warn("Lampac: Error searching torrents for $title: ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())
    }

    private fun normalizeTargetUrl(url: String): String =
        if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "$baseUrl/${url.removePrefix("/")}"
        }

    private fun HttpRequestBuilder.appendUrlQueryOverrides(
        targetUrl: String,
        season: Int?,
        episode: Int?,
        translationId: String?
    ) {
        if (!targetUrl.contains("rjson=")) parameter("rjson", "true")
        if (season != null && !targetUrl.contains("s=")) parameter("s", season)
        if (episode != null && !targetUrl.contains("e=")) parameter("e", episode)
        if (translationId != null && !targetUrl.contains("t=")) parameter("t", translationId)
    }

    private fun decodeBalancerList(isSuccess: Boolean, statusCode: Int, body: String): List<LampacBalancerDto> {
        logger.info("Lampac << [GET /lite/events] Status: $statusCode")
        if (isSuccess && body.startsWith("[")) {
            return json.decodeFromString<List<LampacBalancerDto>>(body)
        }
        if (!isSuccess) {
            logger.warn("Lampac: /lite/events failed: $statusCode")
        }
        return emptyList()
    }

    private fun parseBalancerResponse(
        isSuccess: Boolean,
        body: String,
        sourceLabel: String
    ): List<LampacResponseDto> = when {
        !isSuccess -> {
            logger.warn("Lampac: Request $sourceLabel failed")
            emptyList()
        }
        body.startsWith("[") -> json.decodeFromString<List<LampacResponseDto>>(body)
        body.startsWith("{") -> listOf(json.decodeFromString<LampacResponseDto>(body))
        else -> emptyList()
    }
}

private fun HttpRequestBuilder.appendMediaParams(media: LampacRequestMedia) {
    media.title?.let { parameter("title", it) }
    if (!media.originalTitle.isNullOrBlank()) parameter("original_title", media.originalTitle)
    media.year?.let { parameter("year", it) }
    media.ids.tmdbId?.let { parameter("tmdb_id", it) }
    if (!media.ids.imdbId.isNullOrBlank()) parameter("imdb_id", media.ids.imdbId)
    media.ids.kinopoiskId?.let { parameter("kinopoisk_id", it) }
    parameter("serial", if (media.isSerial) 1 else 0)
}
