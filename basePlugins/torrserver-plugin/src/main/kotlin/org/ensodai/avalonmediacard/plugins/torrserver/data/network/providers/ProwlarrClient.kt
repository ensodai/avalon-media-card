package org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.ConnectionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.JackettResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.ProwlarrResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.toJackettResult

private const val PROWLARR_TIMEOUT_MS = 120_000L

class ProwlarrClient(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val apiKey: String,
    private val logger: PluginLogger
) : TorrentSearchProvider {

    private val json = ExternalApiJson

    override suspend fun search(query: String): List<JackettResult> = suspendRunCatching {
        val response = httpClient.get("${baseUrl.trimEnd('/')}/api/v1/search") {
            header("X-Api-Key", apiKey)
            parameter("query", query)
            parameter("type", "search")
            accept(ContentType.Application.Json)
            timeout { requestTimeoutMillis = PROWLARR_TIMEOUT_MS }
        }
        if (response.status == HttpStatusCode.OK) {
            parseResults(response.body<String>())
        } else {
            logger.error("Ошибка запроса к Prowlarr: ${response.status}", null)
            emptyList()
        }
    }.getOrElse { e ->
        logger.error("Ошибка сети при поиске в Prowlarr", e)
        emptyList()
    }

    private fun parseResults(responseBody: String): List<JackettResult> = try {
        json.decodeFromString<List<ProwlarrResult>>(responseBody).map { it.toJackettResult() }
    } catch (e: Exception) {
        logger.error("Ошибка парсинга ответа Prowlarr: ${e.message}", e)
        emptyList()
    }

    companion object {
        suspend fun testConnection(
            httpClient: HttpClient,
            url: String,
            apiKey: String
        ): ConnectionResult = suspendRunCatching {
            val response = httpClient.get("${url.trimEnd('/')}/api/v1/system/status") {
                header("X-Api-Key", apiKey)
            }
            when (response.status) {
                HttpStatusCode.OK -> ConnectionResult.Success
                HttpStatusCode.Unauthorized -> ConnectionResult.AuthError("Неверный API ключ")
                else -> ConnectionResult.NetworkError("HTTP ${response.status}")
            }
        }.getOrElse { e ->
            ConnectionResult.NetworkError(e.message)
        }
    }
}
