package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiModelTier
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineException
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiThinkingLevel
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiSchemaName
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiSystemPrompt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiUserPrompt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmStructuredRequest
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm.JsonSchemaGenerator
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm.LlmErrorCode
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm.LlmGateway
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val PARSE_ATTEMPTS = 2
private const val RETRY_TOKEN_MULTIPLIER = 2
private const val MAX_RETRY_OUTPUT_TOKENS = 32_768

data class StageSpec(
    val name: String,
    val tier: AiModelTier,
    val thinkingLevel: AiThinkingLevel,
    val maxOutputTokens: Int
)

private sealed interface StageDecodeResult<out T> {
    data class Decoded<T>(val value: T) : StageDecodeResult<T>
    data class InvalidJson(val error: SerializationException) : StageDecodeResult<Nothing>
}

/**
 * Runs one structured LLM stage: builds the schema from the output serializer, calls the provider,
 * parses the JSON, and retries once if the model returned unparsable or truncated output.
 */
@Single
class AiStageRunner(
    private val llmGateway: LlmGateway
) {
    private val logger = LoggerFactory.getLogger(AiStageRunner::class.java)

    suspend fun <T> run(
        credentials: ResolvedAiCredentials,
        spec: StageSpec,
        serializer: KSerializer<T>,
        systemPrompt: String,
        userPrompt: String
    ): T {
        val baseRequest = buildRequest(credentials, spec, serializer, systemPrompt, userPrompt)
        var currentMaxTokens = spec.maxOutputTokens
        var lastParseError: Throwable? = null

        repeat(PARSE_ATTEMPTS) { attempt ->
            val attemptRequest = baseRequest.copy(maxOutputTokens = currentMaxTokens)
            when (val result = llmGateway.generateStructuredJson(attemptRequest)) {
                is LlmCallResult.Failure ->
                    currentMaxTokens = nextMaxTokensOrThrow(spec, result, attempt, currentMaxTokens)
                is LlmCallResult.Success -> when (val decoded = tryDecodeSuccess(spec, serializer, result, attempt)) {
                    is StageDecodeResult.Decoded -> return decoded.value
                    is StageDecodeResult.InvalidJson -> lastParseError = decoded.error
                }
            }
        }
        val failure = AiRecommendationFailure.RuntimeError.InvalidModelJson(stageName = spec.name)
        val parseError = lastParseError
        throw if (parseError != null) {
            AiPipelineException(
                failure = failure,
                message = parseError.message ?: failure.stageName,
                cause = parseError
            )
        } else {
            AiPipelineException(failure = failure)
        }
    }

    private fun <T> buildRequest(
        credentials: ResolvedAiCredentials,
        spec: StageSpec,
        serializer: KSerializer<T>,
        systemPrompt: String,
        userPrompt: String
    ): LlmStructuredRequest = LlmStructuredRequest(
        credentials = credentials,
        tier = spec.tier,
        systemPrompt = AiSystemPrompt(systemPrompt),
        userPrompt = AiUserPrompt(userPrompt),
        schemaName = AiSchemaName(spec.name),
        jsonSchema = JsonSchemaGenerator.fromDescriptor(serializer.descriptor),
        thinkingLevel = spec.thinkingLevel,
        maxOutputTokens = spec.maxOutputTokens
    )

    private fun nextMaxTokensOrThrow(
        spec: StageSpec,
        failure: LlmCallResult.Failure,
        attempt: Int,
        currentMaxTokens: Int
    ): Int {
        if (failure.errorCode.value == LlmErrorCode.OUTPUT_TRUNCATED.code && attempt + 1 < PARSE_ATTEMPTS) {
            val expanded = (currentMaxTokens * RETRY_TOKEN_MULTIPLIER).coerceAtMost(MAX_RETRY_OUTPUT_TOKENS)
            logger.warn(
                "AI stage {} truncated, retrying with maxOutputTokens={}",
                spec.name,
                expanded
            )
            return expanded
        }
        val mappedFailure = if (failure.errorCode.value == LlmErrorCode.OUTPUT_TRUNCATED.code) {
            AiRecommendationFailure.RuntimeError.OutputTruncated(
                stageName = spec.name,
                detail = failure.message.value
            )
        } else {
            AiRecommendationFailure.RuntimeError.ProviderError(
                errorCode = failure.errorCode.value,
                stageName = spec.name,
                detail = failure.message.value
            )
        }
        throw AiPipelineException(mappedFailure)
    }

    private fun <T> tryDecodeSuccess(
        spec: StageSpec,
        serializer: KSerializer<T>,
        result: LlmCallResult.Success,
        attempt: Int
    ): StageDecodeResult<T> = try {
        logger.info(
            "AI stage {} ok via {} (in={}, out={})",
            spec.name,
            result.modelUsed.value,
            result.promptTokens,
            result.outputTokens
        )
        StageDecodeResult.Decoded(ContractJson.decodeFromString(serializer, stripCodeFence(result.rawJson.value)))
    } catch (e: CancellationException) {
        throw e
    } catch (e: SerializationException) {
        logger.warn("AI stage {} returned invalid JSON (attempt {})", spec.name, attempt + 1)
        StageDecodeResult.InvalidJson(e)
    }

    private fun stripCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
