package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.slf4j.Logger

private const val ERROR_BODY_PREVIEW_CHARS = 300
private const val ERROR_CONTEXT_LENGTH_EXCEEDED = "context_length_exceeded"
private const val ERROR_PROVIDER_ROUTING_FAILED = "provider_routing_failed"
private const val CONTEXT_LENGTH_KEYWORD = "context length"

private val OPENROUTER_STATUS_ERROR_MAP: Map<Int, LlmErrorCode> = mapOf(
    LlmHttpStatus.UNAUTHORIZED to LlmErrorCode.INVALID_API_KEY,
    LlmHttpStatus.PAYMENT_REQUIRED to LlmErrorCode.INSUFFICIENT_CREDITS,
    LlmHttpStatus.FORBIDDEN to LlmErrorCode.CONTENT_MODERATED,
    LlmHttpStatus.NOT_FOUND to LlmErrorCode.MODEL_NOT_FOUND,
    LlmHttpStatus.TOO_MANY_REQUESTS to LlmErrorCode.RATE_LIMIT_EXCEEDED,
    LlmHttpStatus.BAD_REQUEST to LlmErrorCode.BAD_REQUEST
)

internal fun parseOpenRouterErrorResponse(
    status: HttpStatusCode,
    body: String,
    logger: Logger
): LlmCallResult.Failure {
    val details = decodeOpenRouterErrorDetails(body, logger)
    val message = details?.message?.takeIf { it.isNotBlank() }
        ?: "HTTP ${status.value}: ${body.take(ERROR_BODY_PREVIEW_CHARS)}"
    val providerCode = details?.code?.content
    return mapOpenRouterError(status.value, providerCode, message)
}

private fun decodeOpenRouterErrorDetails(body: String, logger: Logger): OpenRouterErrorDetails? =
    try {
        ContractJson.decodeFromString(OpenRouterErrorEnvelope.serializer(), body).error
    } catch (e: SerializationException) {
        logger.debug("OpenRouter error body is not JSON", e)
        null
    }

private fun mapOpenRouterError(
    statusCode: Int,
    providerCode: String?,
    message: String
): LlmCallResult.Failure = when {
    isContextLengthError(providerCode, message) ->
        LlmErrorCode.CONTEXT_LENGTH_EXCEEDED.toFailure(message)
    isProviderUnavailableError(statusCode, providerCode) ->
        LlmErrorCode.PROVIDER_UNAVAILABLE.toFailure(message)
    else -> mapOpenRouterHttpStatus(statusCode, message)
}

private fun mapOpenRouterHttpStatus(statusCode: Int, message: String): LlmCallResult.Failure {
    val mapped = OPENROUTER_STATUS_ERROR_MAP[statusCode]
    return when {
        mapped != null -> mapped.toFailure(message)
        statusCode in LlmHttpStatus.INTERNAL_SERVER_ERROR..LlmHttpStatus.SERVER_ERROR_MAX ->
            LlmErrorCode.SERVER_ERROR.toFailure(message)
        else -> httpStatusFailure(statusCode, message)
    }
}

private fun isContextLengthError(providerCode: String?, message: String): Boolean =
    providerCode == ERROR_CONTEXT_LENGTH_EXCEEDED ||
        message.contains(CONTEXT_LENGTH_KEYWORD, ignoreCase = true)

private fun isProviderUnavailableError(statusCode: Int, providerCode: String?): Boolean =
    providerCode == ERROR_PROVIDER_ROUTING_FAILED ||
        statusCode in LlmHttpStatus.TRANSIENT_GATEWAY_CODES
