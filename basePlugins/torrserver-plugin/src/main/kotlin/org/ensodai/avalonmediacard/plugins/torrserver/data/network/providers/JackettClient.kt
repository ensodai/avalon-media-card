package org.ensodai.avalonmediacard.plugins.torrserver.data.network.providers

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.JackettResponse
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.JackettResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.ConnectionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText

private const val SEARCH_TIMEOUT_MS = 120_000L

class JackettClient(
    private val httpClient: HttpClient,
    private val jackettUrl: String,
    private val apiKey: String,
    private val logger: PluginLogger
) : TorrentSearchProvider {

    private val json = ExternalApiJson

    override suspend fun search(query: String): List<JackettResult> = suspendRunCatching {
        val response = httpClient.get("$jackettUrl/api/v2.0/indexers/all/results") {
            parameter("apikey", apiKey)
            parameter("Query", query)
            accept(ContentType.Application.Json)
            timeout { requestTimeoutMillis = SEARCH_TIMEOUT_MS }
        }
        if (response.status == HttpStatusCode.OK) {
            parseResults(response.body<String>())
        } else {
            logger.error("Ошибка запроса к Jackett: ${response.status}", null)
            emptyList()
        }
    }.getOrElse { e ->
        logger.error("Ошибка сети при поиске в Jackett", e)
        emptyList()
    }

    private suspend fun parseResults(responseBody: String): List<JackettResult> = suspendRunCatching {
        json.decodeFromString<JackettResponse>(responseBody).results
    }.getOrElse { e ->
        logger.error("Ошибка парсинга ответа Jackett: ${e.message.orEmpty()}", e)
        emptyList()
    }

    companion object {
        suspend fun testConnection(
            httpClient: HttpClient,
            url: String,
            apiKey: String
        ): ConnectionResult = suspendRunCatching {
            val response = httpClient.get("${url.trimEnd('/')}/api/v2.0/indexers/all/results") {
                parameter("apikey", apiKey)
                parameter("Query", "test_connection_dummy_123")
            }
            when (response.status) {
                HttpStatusCode.OK -> ConnectionResult.Success
                HttpStatusCode.Forbidden, HttpStatusCode.Unauthorized ->
                    ConnectionResult.AuthError(TorrOptionalText.Present(TorrText("Неверный API ключ")))
                else -> ConnectionResult.NetworkError(TorrOptionalText.Present(TorrText("HTTP ${response.status}")))
            }
        }.getOrElse { e ->
            val msg = e.message?.takeIf { it.isNotBlank() }
                ?.let { TorrOptionalText.Present(TorrText(it)) }
                ?: TorrOptionalText.Absent
            ConnectionResult.NetworkError(msg)
        }
    }
}
