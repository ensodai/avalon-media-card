package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import kotlin.time.Duration
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmFailureCode
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmFailureMessage
import org.slf4j.Logger

internal data class LlmRetryPolicy(
    val maxRetries: Int,
    val baseDelay: Duration,
    val maxDelay: Duration
) {
    init {
        require(maxRetries >= 0) { "maxRetries must be non-negative: $maxRetries" }
        require(!baseDelay.isNegative()) { "baseDelay must be non-negative: $baseDelay" }
        require(maxDelay >= baseDelay) { "maxDelay ($maxDelay) must be >= baseDelay ($baseDelay)" }
    }

    fun delayForAttempt(attemptIndex: Int): Duration =
        (baseDelay * (attemptIndex + 1)).coerceAtMost(maxDelay)
}

internal data class LlmHttpTimeouts(
    val request: Duration,
    val connect: Duration,
    val socket: Duration
) {
    init {
        require(request.isPositive()) { "request timeout must be positive: $request" }
        require(connect.isPositive()) { "connect timeout must be positive: $connect" }
        require(socket.isPositive()) { "socket timeout must be positive: $socket" }
    }
}

internal enum class LlmErrorCode(
    val code: String,
    val retryable: Boolean
) {
    OUTPUT_TRUNCATED("OUTPUT_TRUNCATED", retryable = false),
    EMPTY_RESPONSE("EMPTY_RESPONSE", retryable = true),
    INVALID_API_KEY("INVALID_API_KEY", retryable = false),
    RATE_LIMIT_EXCEEDED("RATE_LIMIT_EXCEEDED", retryable = true),
    MODEL_NOT_FOUND("MODEL_NOT_FOUND", retryable = false),
    PROVIDER_UNAVAILABLE("PROVIDER_UNAVAILABLE", retryable = true),
    CLIENT_ERROR("CLIENT_ERROR", retryable = false),
    UNKNOWN_ERROR("UNKNOWN_ERROR", retryable = false),
    NETWORK_ERROR("NETWORK_ERROR", retryable = true),
    CONTEXT_LENGTH_EXCEEDED("CONTEXT_LENGTH_EXCEEDED", retryable = false),
    INSUFFICIENT_CREDITS("INSUFFICIENT_CREDITS", retryable = false),
    CONTENT_MODERATED("CONTENT_MODERATED", retryable = false),
    BAD_REQUEST("BAD_REQUEST", retryable = false),
    SERVER_ERROR("SERVER_ERROR", retryable = true);

    fun toFailure(message: String): LlmCallResult.Failure = LlmCallResult.Failure(
        errorCode = LlmFailureCode(code),
        message = LlmFailureMessage(message),
        retryable = retryable
    )
}

internal object LlmHttpStatus {
    const val BAD_REQUEST = 400
    const val UNAUTHORIZED = 401
    const val PAYMENT_REQUIRED = 402
    const val FORBIDDEN = 403
    const val NOT_FOUND = 404
    const val REQUEST_TIMEOUT = 408
    const val TOO_MANY_REQUESTS = 429
    const val INTERNAL_SERVER_ERROR = 500
    const val BAD_GATEWAY = 502
    const val SERVICE_UNAVAILABLE = 503
    const val GATEWAY_TIMEOUT = 504
    const val SERVER_ERROR_MAX = 599

    val TRANSIENT_GATEWAY_CODES: Set<Int> = setOf(
        BAD_GATEWAY,
        SERVICE_UNAVAILABLE,
        GATEWAY_TIMEOUT
    )

    val GEMINI_TRANSIENT_CODES: Set<Int> = setOf(
        REQUEST_TIMEOUT,
        INTERNAL_SERVER_ERROR,
        BAD_GATEWAY,
        SERVICE_UNAVAILABLE,
        GATEWAY_TIMEOUT
    )
}

internal object LlmRoles {
    const val SYSTEM = "system"
    const val USER = "user"
}

internal object LlmPingDefaults {
    const val PROMPT = "Reply with OK"
    const val GEMINI_MAX_TOKENS = 1024
    const val OPENROUTER_MAX_TOKENS = 256
}

internal fun httpStatusFailure(statusCode: Int, message: String): LlmCallResult.Failure =
    LlmCallResult.Failure(
        errorCode = LlmFailureCode("HTTP_$statusCode"),
        message = LlmFailureMessage(message),
        retryable = false
    )

internal fun successConnectionTestResult(model: String): AiConnectionTestResultDto =
    AiConnectionTestResultDto.Connected(model = model)

internal fun failureConnectionTestResult(errorCode: String, message: String): AiConnectionTestResultDto =
    AiConnectionTestResultDto.Failed(errorCode = errorCode, detail = message)

internal fun LlmCallResult.toConnectionTestResult(): AiConnectionTestResultDto = when (this) {
    is LlmCallResult.Success -> successConnectionTestResult(modelUsed.value)
    is LlmCallResult.Failure -> failureConnectionTestResult(errorCode.value, message.value)
}

internal fun containsAnyKeyword(message: String, keywords: List<String>): Boolean =
    keywords.any { keyword -> message.contains(keyword, ignoreCase = true) }

internal suspend fun executeLlmWithRetries(
    providerLabel: String,
    policy: LlmRetryPolicy,
    logger: Logger,
    attemptBlock: suspend () -> LlmCallResult
): LlmCallResult {
    var currentResult: LlmCallResult = attemptBlock()
    for (attemptIndex in 0 until policy.maxRetries) {
        val failure = currentResult as? LlmCallResult.Failure
        if (failure == null || !failure.retryable) {
            break
        }
        val delayDuration = policy.delayForAttempt(attemptIndex)
        logger.warn(
            "Transient {} error ({}), retry {}/{} in {}",
            providerLabel,
            failure.errorCode,
            attemptIndex + 1,
            policy.maxRetries,
            delayDuration
        )
        delay(delayDuration)
        currentResult = attemptBlock()
    }
    return currentResult
}
