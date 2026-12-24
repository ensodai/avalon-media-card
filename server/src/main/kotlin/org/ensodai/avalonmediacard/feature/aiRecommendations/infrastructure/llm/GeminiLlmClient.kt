package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import com.google.genai.Client
import com.google.genai.errors.ApiException
import com.google.genai.types.Content
import com.google.genai.types.FinishReason
import com.google.genai.types.GenerateContentConfig
import com.google.genai.types.GenerateContentResponse
import com.google.genai.types.ThinkingConfig
import com.google.genai.types.ThinkingLevel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiModelName
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmRawJson
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmStructuredRequest
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val GEMINI_PROVIDER_LABEL = "Gemini"
private const val GEMINI_MAX_RETRIES = 2
private const val GEMINI_BASE_RETRY_DELAY_MS = 1_500
private const val GEMINI_MAX_RETRY_DELAY_MS = 5_000
private const val THINKING_KEYWORD = "thinking"
private const val UNKNOWN_FINISH_REASON = "UNKNOWN"

private val GEMINI_RETRY_POLICY = LlmRetryPolicy(
    maxRetries = GEMINI_MAX_RETRIES,
    baseDelay = GEMINI_BASE_RETRY_DELAY_MS.milliseconds,
    maxDelay = GEMINI_MAX_RETRY_DELAY_MS.milliseconds
)

@Single
class GeminiLlmClient(
    private val appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(GeminiLlmClient::class.java)
    private val clientRegistry = GeminiClientRegistry()

    suspend fun generateStructuredJson(request: LlmStructuredRequest): LlmCallResult {
        val model = request.credentials.modelFor(request.tier).value
        val client = clientRegistry.getOrCreate(request.credentials)
        val schema = request.jsonSchema.toJavaValue()
        val contents = buildGeminiUserContents(request.userPrompt.value)
        val thinkingConfig = buildGeminiThinkingConfig(request.thinkingLevel)
        val initialConfig = buildGeminiStructuredConfig(request, schema, thinkingConfig)
        val initialResult = runStructuredRetries(client, model, contents, initialConfig)

        return if (thinkingConfig != null && isThinkingRejected(initialResult)) {
            logger.warn("Model {} rejected thinking config, retrying without it", model)
            val fallbackConfig = buildGeminiStructuredConfig(request, schema, thinkingConfig = null)
            runStructuredRetries(client, model, contents, fallbackConfig)
        } else {
            initialResult
        }
    }

    suspend fun testConnection(credentials: ResolvedAiCredentials): AiConnectionTestResultDto {
        val model = credentials.models.fastModel
        return try {
            val client = clientRegistry.getOrCreate(credentials)
            val contents = buildGeminiUserContents(LlmPingDefaults.PROMPT)
            val response = executeTestRequest(client, model, contents)
            mapTestResponse(model, response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = mapGeminiException(e)
            logger.warn(
                "Gemini/Vertex connection test failed [{}]: {}",
                mapped.errorCode.value,
                mapped.message.value
            )
            mapped.toConnectionTestResult()
        }
    }

    private suspend fun runStructuredRetries(
        client: Client,
        model: String,
        contents: List<Content>,
        config: GenerateContentConfig
    ): LlmCallResult = executeLlmWithRetries(
        providerLabel = GEMINI_PROVIDER_LABEL,
        policy = GEMINI_RETRY_POLICY,
        logger = logger
    ) {
        executeAttempt(client, model, contents, config)
    }

    private suspend fun executeAttempt(
        client: Client,
        model: String,
        contents: List<Content>,
        config: GenerateContentConfig
    ): LlmCallResult =
        try {
            val response = withContext(appDispatchers.pluginIo) {
                runInterruptible {
                    client.models.generateContent(model, contents, config)
                }
            }
            extractStructuredResult(model, response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mapGeminiException(e)
        }

    private fun extractStructuredResult(model: String, response: GenerateContentResponse): LlmCallResult {
        val finishReason = extractGeminiFinishReason(response)
        val text = response.text()?.takeIf { it.isNotBlank() }
        return when {
            finishReason == FinishReason(FinishReason.Known.MAX_TOKENS) ->
                LlmErrorCode.OUTPUT_TRUNCATED.toFailure("Gemini response truncated at maxOutputTokens")
            text == null ->
                LlmErrorCode.EMPTY_RESPONSE.toFailure("Gemini returned empty text")
            else -> {
                val usage = response.usageMetadata().orElse(null)
                LlmCallResult.Success(
                    rawJson = LlmRawJson(text),
                    modelUsed = AiModelName(model),
                    promptTokens = usage?.promptTokenCount()?.orElse(0)?.toLong() ?: 0L,
                    outputTokens = usage?.candidatesTokenCount()?.orElse(0)?.toLong() ?: 0L
                )
            }
        }
    }

    private suspend fun executeTestRequest(
        client: Client,
        model: String,
        contents: List<Content>
    ): GenerateContentResponse {
        val thinkingConfig = ThinkingConfig.builder()
            .thinkingLevel(ThinkingLevel.Known.MINIMAL)
            .build()
        val configWithThinking = GenerateContentConfig.builder()
            .maxOutputTokens(LlmPingDefaults.GEMINI_MAX_TOKENS)
            .thinkingConfig(thinkingConfig)
            .build()
        return withContext(appDispatchers.pluginIo) {
            runInterruptible {
                generateWithThinkingFallback(client, model, contents, configWithThinking)
            }
        }
    }

    private fun generateWithThinkingFallback(
        client: Client,
        model: String,
        contents: List<Content>,
        configWithThinking: GenerateContentConfig
    ): GenerateContentResponse =
        try {
            client.models.generateContent(model, contents, configWithThinking)
        } catch (e: ApiException) {
            if (e.message.orEmpty().contains(THINKING_KEYWORD, ignoreCase = true)) {
                val plainConfig = GenerateContentConfig.builder()
                    .maxOutputTokens(LlmPingDefaults.GEMINI_MAX_TOKENS)
                    .build()
                client.models.generateContent(model, contents, plainConfig)
            } else {
                throw e
            }
        }

    private fun mapTestResponse(model: String, response: GenerateContentResponse): AiConnectionTestResultDto {
        val text = response.text()
        return if (!text.isNullOrBlank()) {
            successConnectionTestResult(model)
        } else {
            val reason = extractGeminiFinishReason(response)?.toString() ?: UNKNOWN_FINISH_REASON
            AiConnectionTestResultDto.EmptyResponse(model = model, finishReason = reason)
        }
    }

    private fun isThinkingRejected(result: LlmCallResult): Boolean =
        result is LlmCallResult.Failure &&
            result.errorCode.value == LlmErrorCode.CLIENT_ERROR.code &&
            result.message.value.contains(THINKING_KEYWORD, ignoreCase = true)
}
