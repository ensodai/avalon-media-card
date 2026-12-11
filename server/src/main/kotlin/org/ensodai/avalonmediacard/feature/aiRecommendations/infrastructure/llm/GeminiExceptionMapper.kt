package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import com.google.genai.errors.ApiException
import com.google.genai.errors.GenAiIOException
import com.google.genai.errors.ServerException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeoutException
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult

private const val DEFAULT_NETWORK_ERROR_MESSAGE = "Gemini network or server error"
private const val DEFAULT_UNEXPECTED_ERROR_MESSAGE = "Unexpected Gemini error"

private val AUTH_ERROR_KEYWORDS = listOf(
    "API key not valid",
    "API_KEY_INVALID",
    "permission denied",
    "suspended"
)

private val RATE_LIMIT_KEYWORDS = listOf(
    "RESOURCE_EXHAUSTED",
    "quota",
    "rate limit"
)

private val NOT_FOUND_KEYWORDS = listOf(
    "NOT_FOUND",
    "is not found"
)

internal fun mapGeminiException(exception: Exception): LlmCallResult.Failure = when {
    isTransientTransportException(exception) -> LlmErrorCode.PROVIDER_UNAVAILABLE.toFailure(
        exception.message ?: DEFAULT_NETWORK_ERROR_MESSAGE
    )
    exception is ApiException -> mapGeminiApiException(exception)
    else -> LlmErrorCode.UNKNOWN_ERROR.toFailure(
        exception.message ?: DEFAULT_UNEXPECTED_ERROR_MESSAGE
    )
}

private fun isTransientTransportException(exception: Exception): Boolean = when (exception) {
    is SocketTimeoutException,
    is TimeoutException,
    is GenAiIOException,
    is ServerException -> true
    else -> false
}

private fun mapGeminiApiException(exception: ApiException): LlmCallResult.Failure {
    val message = exception.message.orEmpty()
    val statusCode = exception.code()
    return when {
        isAuthFailure(statusCode, message) -> LlmErrorCode.INVALID_API_KEY.toFailure(message)
        isRateLimitFailure(statusCode, message) -> LlmErrorCode.RATE_LIMIT_EXCEEDED.toFailure(message)
        isNotFoundFailure(statusCode, message) -> LlmErrorCode.MODEL_NOT_FOUND.toFailure(message)
        statusCode in LlmHttpStatus.GEMINI_TRANSIENT_CODES ->
            LlmErrorCode.PROVIDER_UNAVAILABLE.toFailure(message)
        else -> LlmErrorCode.CLIENT_ERROR.toFailure(message)
    }
}

private fun isAuthFailure(statusCode: Int, message: String): Boolean =
    statusCode == LlmHttpStatus.UNAUTHORIZED ||
        statusCode == LlmHttpStatus.FORBIDDEN ||
        containsAnyKeyword(message, AUTH_ERROR_KEYWORDS)

private fun isRateLimitFailure(statusCode: Int, message: String): Boolean =
    statusCode == LlmHttpStatus.TOO_MANY_REQUESTS ||
        containsAnyKeyword(message, RATE_LIMIT_KEYWORDS)

private fun isNotFoundFailure(statusCode: Int, message: String): Boolean =
    statusCode == LlmHttpStatus.NOT_FOUND ||
        containsAnyKeyword(message, NOT_FOUND_KEYWORDS)
