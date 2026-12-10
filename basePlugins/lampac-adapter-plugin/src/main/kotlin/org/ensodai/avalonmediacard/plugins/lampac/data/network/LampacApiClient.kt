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

/**
 * **Lampac Gateway REST Client**
 *
 * Communicates with the local or remote Lampac NextGen instance over HTTP.
 *
 * @property httpClient The host platform Ktor HTTP client.
 * @property logger The plugin-isolated logger.
 * @property baseUrl The root API hostname (from env `LAMPAC_HOST`, default `http://localhost:9118`).
 * @property accsdb Accsdb identity query params (`LAMPAC_UID` / `LAMPAC_TOKEN` / `LAMPAC_ACCOUNT_EMAIL`).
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
        logger.warn("Lampac: Gateway ping failed at $baseUrl: ${error.message}")
    }.getOrDefault(false)

    suspend fun getAvailableBalancers(
        title: String,
        originalTitle: String? = null,
        year: Int? = null,
        tmdbId: Long? = null,
        imdbId: String? = null,
        kinopoiskId: Long? = null,
        isSerial: Boolean = false,
        isAnime: Boolean = false,
        originalLanguage: String? = null
    ): List<LampacBalancerDto> {
        logger.info("Lampac >> [GET /lite/events] Query: title='$title', year=$year, tmdbId=$tmdbId")
        return suspendRunCatching {
            val response = httpClient.get("$baseUrl/lite/events") {
                appendMediaParams(title, originalTitle, year, tmdbId, imdbId, kinopoiskId, isSerial)
                if (tmdbId != null) parameter("id", tmdbId)
                if (isAnime) parameter("anime", 1)
                if (!originalLanguage.isNullOrBlank()) parameter("original_language", originalLanguage)
                parameter("source", "tmdb")
                parameter("rchtype", "cors")
                applyAccsdb()
                header(HttpHeaders.Accept, "application/json")
            }
            val body = response.bodyAsText().trim()
            logger.info("Lampac << [GET /lite/events] Status: ${response.status.value}")
            if (response.status.isSuccess() && body.startsWith("[")) {
                json.decodeFromString<List<LampacBalancerDto>>(body)
            } else {
                if (!response.status.isSuccess()) logger.warn("Lampac: /lite/events failed: ${response.status}")
                emptyList()
            }
        }.onFailure { error ->
            logger.warn("Lampac: /lite/events unavailable at $baseUrl: ${error.message}")
        }.getOrDefault(emptyList())
    }

    suspend fun fetchFromBalancer(
        balancer: String,
        title: String? = null,
        originalTitle: String? = null,
        externalId: String? = null,
        year: Int? = null,
        tmdbId: Long? = null,
        imdbId: String? = null,
        kinopoiskId: Long? = null,
        season: Int? = null,
        episode: Int? = null,
        translationId: String? = null,
        isSerial: Boolean = false
    ): List<LampacResponseDto> {
        val cleanBalancer = balancer.removePrefix("lite/").removePrefix("/")
        logger.info("Lampac >> [GET /lite/$cleanBalancer] Query: title='$title', s=$season, e=$episode")
        return suspendRunCatching {
            val response = httpClient.get("$baseUrl/lite/$cleanBalancer") {
                appendMediaParams(title, originalTitle, year, tmdbId, imdbId, kinopoiskId, isSerial)
                (externalId ?: tmdbId?.toString())?.let { parameter("id", it) }
                season?.let { parameter("s", it) }
                episode?.let { parameter("e", it) }
                translationId?.let { parameter("t", it) }
                parameter("source", "tmdb")
                parameter("rchtype", "cors")
                parameter("rjson", "true")
                applyAccsdb()
                header(HttpHeaders.Accept, "application/json")
            }
            parseBalancerResponse(response.status.isSuccess(), response.bodyAsText().trim(), balancer)
        }.onFailure { error ->
            logger.warn("Lampac: Balancer $balancer error at $baseUrl: ${error.message}")
        }.getOrDefault(emptyList())
    }

    suspend fun fetchUrl(
        url: String,
        season: Int? = null,
        episode: Int? = null,
        translationId: String? = null
    ): List<LampacResponseDto> {
        val targetUrl = if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "$baseUrl/${url.removePrefix("/")}"
        }
        logger.info("Lampac >> [GET URL] $targetUrl (s=$season, e=$episode, t=$translationId)")
        return suspendRunCatching {
            val response = httpClient.get(targetUrl) {
                if (!targetUrl.contains("rjson=")) parameter("rjson", "true")
                season?.let { if (!targetUrl.contains("s=")) parameter("s", it) }
                episode?.let { if (!targetUrl.contains("e=")) parameter("e", it) }
                translationId?.let { if (!targetUrl.contains("t=")) parameter("t", it) }
                applyAccsdb(targetUrl)
                header(HttpHeaders.Accept, "application/json")
            }
            parseBalancerResponse(response.status.isSuccess(), response.bodyAsText().trim(), targetUrl)
        }.onFailure { error ->
            logger.warn("Lampac: Error fetching URL $targetUrl: ${error.message}")
        }.getOrDefault(emptyList())
    }

    suspend fun searchTorrents(title: String, year: Int? = null): List<JacRedTorrentDto> {
        logger.info("Lampac >> [GET /api/v2/torrents] Query: title='$title', year=$year")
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
            logger.warn("Lampac: Error searching torrents for $title: ${error.message}")
        }.getOrDefault(emptyList())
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

private fun HttpRequestBuilder.appendMediaParams(
    title: String?,
    originalTitle: String?,
    year: Int?,
    tmdbId: Long?,
    imdbId: String?,
    kinopoiskId: Long?,
    isSerial: Boolean
) {
    title?.let { parameter("title", it) }
    if (!originalTitle.isNullOrBlank()) parameter("original_title", originalTitle)
    year?.let { parameter("year", it) }
    tmdbId?.let { parameter("tmdb_id", it) }
    if (!imdbId.isNullOrBlank()) parameter("imdb_id", imdbId)
    kinopoiskId?.let { parameter("kinopoisk_id", it) }
    parameter("serial", if (isSerial) 1 else 0)
}
