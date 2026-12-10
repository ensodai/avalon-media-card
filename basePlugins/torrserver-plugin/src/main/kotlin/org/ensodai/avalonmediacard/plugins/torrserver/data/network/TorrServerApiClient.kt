package org.ensodai.avalonmediacard.plugins.torrserver.data.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerAction
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerFilesResponse
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerGstProbeInfo
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerResponse
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.Base64
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

private const val DEFAULT_TORRSERVER_URL = "http://127.0.0.1:8090"
private const val TEST_TIMEOUT_MS = 5_000L
private const val PROBE_TIMEOUT_MS = 15_000L
private const val FILES_TIMEOUT_MS = 60_000L
private const val MAX_FILE_POLL_ATTEMPTS = 20
private const val POLL_RETRY_DELAY_MS = 1_000L

class TorrServerApiClient(
    private val context: PluginContext,
    private val httpClient: HttpClient,
    private val logger: PluginLogger
) {
    private val json = ExternalApiJson

    private suspend fun getTorrserverUrl(userId: Uuid?): String {
        val resolved = context.integrationManager.getTorrServerHost(userId)
        return if (resolved != null && resolved.value.isNotBlank()) {
            resolved.value
        } else {
            System.getenv("TORRSERVER_HOST")?.takeIf { it.isNotBlank() } ?: DEFAULT_TORRSERVER_URL
        }
    }

    private suspend fun getAuthHeader(userId: Uuid?): String? =
        context.integrationManager.getTorrServerAuth(userId)?.takeIf { it.isNotBlank() }

    suspend fun testConnection(host: String, login: String?, pass: String?): String {
        val url = normalizeHostUrl(host)
        val auth = buildBasicAuthHeader(login, pass)
        return suspendRunCatching {
            val response = httpClient.post("$url/settings") {
                contentType(ContentType.Application.Json)
                setBody(TorrServerAction(action = "get"))
                if (auth != null) header(HttpHeaders.Authorization, auth)
                timeout { requestTimeoutMillis = TEST_TIMEOUT_MS }
            }
            mapAuthStatus(response.status, includeNotFound = false)
        }.getOrElse { e ->
            logger.warn("TorrServer testConnection error: ${e.message}")
            "ERROR"
        }
    }

    suspend fun testGstConnection(host: String, login: String?, pass: String?): String {
        val url = normalizeHostUrl(host)
        val auth = buildBasicAuthHeader(login, pass)
        return suspendRunCatching {
            val response = httpClient.get("$url/gst/settings") {
                if (auth != null) header(HttpHeaders.Authorization, auth)
                timeout { requestTimeoutMillis = TEST_TIMEOUT_MS }
            }
            mapAuthStatus(response.status, includeNotFound = true)
        }.getOrElse { e ->
            logger.warn("TorrServer testGstConnection error: ${e.message}")
            "ERROR"
        }
    }

    suspend fun addTorrent(urlOrMagnet: String, fileBytes: ByteArray? = null, userId: Uuid?): String? {
        val torrserverUrl = getTorrserverUrl(userId)
        val auth = getAuthHeader(userId)
        return try {
            val addResponse = if (fileBytes != null && fileBytes.isNotEmpty()) {
                uploadTorrentBytes(httpClient, logger, torrserverUrl, auth, fileBytes)
            } else {
                postTorrentLink(httpClient, logger, torrserverUrl, auth, urlOrMagnet)
            }
            parseAddedTorrentHash(json, logger, torrserverUrl, addResponse)
        } catch (e: SocketTimeoutException) {
            logger.error("Таймаут TorrServer ($torrserverUrl) (слишком долгий поиск пиров)", e)
            null
        } catch (e: Exception) {
            logger.error("Ошибка при добавлении торрента в TorrServer ($torrserverUrl)", e)
            null
        }
    }

    suspend fun getFiles(hash: String, userId: Uuid?): List<TorrServerFile>? {
        for (i in 1..MAX_FILE_POLL_ATTEMPTS) {
            val files = fetchFilesAttempt(hash, userId, i)
            if (!files.isNullOrEmpty()) return files
            delay(POLL_RETRY_DELAY_MS.milliseconds)
        }
        logger.error("Не удалось получить файлы торрента после $MAX_FILE_POLL_ATTEMPTS попыток (hash: $hash)", null)
        return null
    }

    private suspend fun fetchFilesAttempt(hash: String, userId: Uuid?, attempt: Int): List<TorrServerFile>? =
        suspendRunCatching {
            val torrserverUrl = getTorrserverUrl(userId)
            val auth = getAuthHeader(userId)
            val getResponse = httpClient.get("$torrserverUrl/stream/video.mp4?link=$hash&stat") {
                if (auth != null) header(HttpHeaders.Authorization, auth)
                accept(ContentType.Application.Json)
                timeout { requestTimeoutMillis = FILES_TIMEOUT_MS }
            }
            if (getResponse.status == HttpStatusCode.OK) {
                json.decodeFromString<TorrServerFilesResponse>(getResponse.body<String>()).fileStats
            } else {
                emptyList()
            }
        }.getOrElse { e ->
            logger.warn("Таймаут или ошибка при получении файлов торрента (попытка $attempt): ${e.message}")
            null
        }

    suspend fun dropTorrent(hash: String, userId: Uuid?) {
        val torrserverUrl = getTorrserverUrl(userId)
        val auth = getAuthHeader(userId)
        suspendRunCatching {
            httpClient.post("$torrserverUrl/torrents") {
                if (auth != null) header(HttpHeaders.Authorization, auth)
                contentType(ContentType.Application.Json)
                setBody(TorrServerAction(action = "rem", hash = hash, link = null))
            }
        }.onFailure { e ->
            logger.error("Ошибка при удалении торрента из TorrServer ($torrserverUrl)", e)
        }
    }

    suspend fun buildStreamUrl(
        hash: String,
        fileIndex: Int?,
        filePath: String,
        userId: Uuid?,
        useGst: Boolean = false,
        audioTrackIndex: Int? = null
    ): String {
        val externalProxyUrl = context.settings.getString("server_url")?.takeIf { it.isNotBlank() }.orEmpty()
        val host = getTorrserverUrl(userId)
        val auth = getAuthHeader(userId)
        val ext = filePath.substringAfterLast('.', "mp4")
        val format = if (useGst) "m3u8" else ext
        val rawUrl = buildRawStreamUrl(host, hash, ext, fileIndex, useGst, audioTrackIndex)
        val encodedUrl = Base64.getUrlEncoder().withoutPadding().encodeToString(rawUrl.toByteArray())

        return buildProxyUrl(externalProxyUrl, "video.$format", encodedUrl, auth, format)
    }

    suspend fun buildSubtitleUrl(
        hash: String,
        fileIndex: Int?,
        trackIndex: Int,
        userId: Uuid?
    ): String {
        val externalProxyUrl = context.settings.getString("server_url")?.takeIf { it.isNotBlank() }.orEmpty()
        val host = getTorrserverUrl(userId)
        val auth = getAuthHeader(userId)
        val indexParam = if (fileIndex != null) "?index=$fileIndex" else ""
        val rawUrl = "$host/gst/$hash/subs/$trackIndex.m3u8$indexParam"
        val encodedUrl = Base64.getUrlEncoder().withoutPadding().encodeToString(rawUrl.toByteArray())

        return buildProxyUrl(externalProxyUrl, "subs.m3u8", encodedUrl, auth, "m3u8")
    }

    suspend fun getGstProbe(hash: String, fileIndex: Int?, userId: Uuid?): TorrServerGstProbeInfo? =
        suspendRunCatching {
            val torrserverUrl = getTorrserverUrl(userId)
            val auth = getAuthHeader(userId)
            val indexStr = if (fileIndex != null) "?index=$fileIndex" else ""
            val response = httpClient.get("$torrserverUrl/gst/$hash/probe$indexStr") {
                if (auth != null) header(HttpHeaders.Authorization, auth)
                accept(ContentType.Application.Json)
                timeout { requestTimeoutMillis = PROBE_TIMEOUT_MS }
            }
            if (response.status == HttpStatusCode.OK) {
                json.decodeFromString<TorrServerGstProbeInfo>(response.body<String>())
            } else {
                null
            }
        }.getOrElse { e ->
            logger.warn("Не удалось получить информацию о треках (probe) от TorrServer: ${e.message}")
            null
        }
}

private fun normalizeHostUrl(host: String): String =
    if (host.startsWith("http://") || host.startsWith("https://")) host else "http://$host"

private fun buildBasicAuthHeader(login: String?, pass: String?): String? =
    if (!login.isNullOrBlank() && !pass.isNullOrBlank()) {
        "Basic " + Base64.getEncoder().encodeToString("$login:$pass".toByteArray())
    } else {
        null
    }

private fun mapAuthStatus(status: HttpStatusCode, includeNotFound: Boolean): String = when {
    status == HttpStatusCode.OK -> "OK"
    status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden -> "AUTH_ERROR"
    includeNotFound && status == HttpStatusCode.NotFound -> "NOT_FOUND"
    else -> "ERROR"
}

private fun buildRawStreamUrl(
    host: String,
    hash: String,
    ext: String,
    fileIndex: Int?,
    useGst: Boolean,
    audioTrackIndex: Int?
): String {
    val indexParam = if (fileIndex != null) {
        if (useGst) "?index=$fileIndex" else "&index=$fileIndex"
    } else {
        ""
    }
    val audioParam = if (useGst && audioTrackIndex != null) {
        if (indexParam.isEmpty()) "?audio=$audioTrackIndex" else "&audio=$audioTrackIndex"
    } else {
        ""
    }
    return if (useGst) {
        "$host/gst/$hash/master.m3u8$indexParam$audioParam"
    } else {
        "$host/stream/video.$ext?link=$hash$indexParam&play"
    }
}

private fun buildProxyUrl(
    externalProxyUrl: String,
    pathSuffix: String,
    encodedUrl: String,
    auth: String?,
    format: String
): String = buildString {
    append(externalProxyUrl)
    append("/api/stream-proxy/$pathSuffix?url=")
    append(encodedUrl)
    if (auth != null) {
        append("&auth=")
        append(URLEncoder.encode(auth, "UTF-8"))
    }
    append("&format=$format")
}

private suspend fun uploadTorrentBytes(
    httpClient: HttpClient,
    logger: PluginLogger,
    torrserverUrl: String,
    auth: String?,
    fileBytes: ByteArray
): HttpResponse {
    logger.info("Отправляем .torrent файл (${fileBytes.size} байт) в TorrServer ($torrserverUrl)")
    return httpClient.post("$torrserverUrl/torrent/upload") {
        if (auth != null) header(HttpHeaders.Authorization, auth)
        setBody(
            MultiPartFormDataContent(
                formData {
                    append("save", "true")
                    append(
                        "file",
                        fileBytes,
                        Headers.build {
                            append(HttpHeaders.ContentDisposition, "filename=\"torrent.torrent\"")
                            append(HttpHeaders.ContentType, "application/x-bittorrent")
                        }
                    )
                }
            )
        )
    }
}

private suspend fun postTorrentLink(
    httpClient: HttpClient,
    logger: PluginLogger,
    torrserverUrl: String,
    auth: String?,
    urlOrMagnet: String
): HttpResponse {
    logger.info("Отправляем ссылку/магнет в TorrServer ($torrserverUrl): $urlOrMagnet")
    return httpClient.post("$torrserverUrl/torrents") {
        if (auth != null) header(HttpHeaders.Authorization, auth)
        contentType(ContentType.Application.Json)
        setBody(TorrServerAction(action = "add", link = urlOrMagnet, saveToDb = true))
    }
}

private suspend fun parseAddedTorrentHash(
    json: kotlinx.serialization.json.Json,
    logger: PluginLogger,
    torrserverUrl: String,
    response: HttpResponse
): String? = if (response.status != HttpStatusCode.OK) {
    logger.error("Не удалось добавить торрент в TorrServer ($torrserverUrl): ${response.status}", null)
    null
} else {
    val bodyStr = response.body<String>()
    if (bodyStr.trim() == "null" || bodyStr.isBlank()) {
        logger.error("TorrServer ($torrserverUrl) вернул null вместо данных торрента", null)
        null
    } else {
        json.decodeFromString<TorrServerResponse>(bodyStr).hash
    }
}
