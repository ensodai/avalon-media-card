package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmStructuredRequest
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val OPENROUTER_PROVIDER_LABEL = "OpenRouter"
private const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1"
private const val CHAT_COMPLETIONS_PATH = "/chat/completions"
private const val BEARER_PREFIX = "Bearer "
private const val HEADER_HTTP_REFERER = "HTTP-Referer"
private const val HEADER_X_TITLE = "X-Title"
private const val AVALON_REFERER_URL = "https://avalon-media-card.local"
private const val AVALON_APP_TITLE = "Avalon Media Card"
private const val DEFAULT_NETWORK_ERROR_MESSAGE = "Network error"

private const val OPENROUTER_REQUEST_TIMEOUT_SECONDS = 120
private const val OPENROUTER_CONNECT_TIMEOUT_SECONDS = 20
private const val OPENROUTER_MAX_RETRIES = 2
private const val OPENROUTER_BASE_RETRY_DELAY_MS = 1_500
private const val OPENROUTER_MAX_RETRY_DELAY_MS = 5_000

private val OPENROUTER_TIMEOUTS = LlmHttpTimeouts(
    request = OPENROUTER_REQUEST_TIMEOUT_SECONDS.seconds,
    connect = OPENROUTER_CONNECT_TIMEOUT_SECONDS.seconds,
    socket = OPENROUTER_REQUEST_TIMEOUT_SECONDS.seconds
)

private val OPENROUTER_RETRY_POLICY = LlmRetryPolicy(
    maxRetries = OPENROUTER_MAX_RETRIES,
    baseDelay = OPENROUTER_BASE_RETRY_DELAY_MS.milliseconds,
    maxDelay = OPENROUTER_MAX_RETRY_DELAY_MS.milliseconds
)

@Single
class OpenRouterLlmClient(
    private val httpClient: HttpClient
) {
    private val logger = LoggerFactory.getLogger(OpenRouterLlmClient::class.java)

    suspend fun generateStructuredJson(request: LlmStructuredRequest): LlmCallResult {
        val model = request.credentials.modelFor(request.tier).value
        val serializedBody = encodeOpenRouterChatRequest(request, model)
        return executeLlmWithRetries(
            providerLabel = OPENROUTER_PROVIDER_LABEL,
            policy = OPENROUTER_RETRY_POLICY,
            logger = logger
        ) {
            executeAttempt(
                apiKey = request.credentials.apiKey.value,
                model = model,
                serializedBody = serializedBody
            )
        }
    }

    suspend fun testConnection(apiKey: String, fastModel: String): AiConnectionTestResultDto {
        val pingPayload = encodeOpenRouterPingRequest(fastModel)
        val result = executeAttempt(apiKey = apiKey, model = fastModel, serializedBody = pingPayload)
        return result.toConnectionTestResult()
    }

    private suspend fun executeAttempt(
        apiKey: String,
        model: String,
        serializedBody: String
    ): LlmCallResult =
        try {
            val response = postChatCompletion(apiKey, serializedBody)
            val body = response.bodyAsText()
            if (!response.status.isSuccess()) {
                parseOpenRouterErrorResponse(response.status, body, logger)
            } else {
                parseOpenRouterSuccessResponse(model, body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("OpenRouter network/parse error for model {}", model, e)
            LlmErrorCode.NETWORK_ERROR.toFailure(e.message ?: DEFAULT_NETWORK_ERROR_MESSAGE)
        }

    private suspend fun postChatCompletion(apiKey: String, serializedBody: String): HttpResponse =
        httpClient.post("$OPENROUTER_BASE_URL$CHAT_COMPLETIONS_PATH") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "$BEARER_PREFIX$apiKey")
            header(HEADER_HTTP_REFERER, AVALON_REFERER_URL)
            header(HEADER_X_TITLE, AVALON_APP_TITLE)
            timeout {
                requestTimeoutMillis = OPENROUTER_TIMEOUTS.request.inWholeMilliseconds
                connectTimeoutMillis = OPENROUTER_TIMEOUTS.connect.inWholeMilliseconds
                socketTimeoutMillis = OPENROUTER_TIMEOUTS.socket.inWholeMilliseconds
            }
            setBody(serializedBody)
        }
}
