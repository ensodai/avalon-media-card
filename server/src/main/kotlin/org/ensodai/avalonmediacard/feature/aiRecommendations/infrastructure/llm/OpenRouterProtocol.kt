package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiModelName
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiThinkingLevel
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmRawJson
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmStructuredRequest

private const val RESPONSE_FORMAT_JSON_SCHEMA = "json_schema"
private const val PLUGIN_RESPONSE_HEALING = "response-healing"
private const val FINISH_REASON_LENGTH = "length"
private const val REASONING_KEY = "reasoning"
private const val REASONING_EFFORT_LOW = "low"
private const val REASONING_EFFORT_MEDIUM = "medium"
private const val REASONING_EFFORT_HIGH = "high"

internal fun encodeOpenRouterChatRequest(request: LlmStructuredRequest, model: String): String {
    val payload = OpenRouterChatRequest(
        model = model,
        messages = listOf(
            OpenRouterMessage(role = LlmRoles.SYSTEM, content = request.systemPrompt.value),
            OpenRouterMessage(role = LlmRoles.USER, content = request.userPrompt.value)
        ),
        maxTokens = request.maxOutputTokens,
        responseFormat = OpenRouterResponseFormat(
            type = RESPONSE_FORMAT_JSON_SCHEMA,
            jsonSchema = OpenRouterJsonSchema(
                name = request.schemaName.value,
                strict = true,
                schema = request.jsonSchema
            )
        ),
        provider = OpenRouterProviderPreferences(requireParameters = true),
        plugins = listOf(OpenRouterPlugin(id = PLUGIN_RESPONSE_HEALING))
    )
    val baseJson = ContractJson.encodeToJsonElement(OpenRouterChatRequest.serializer(), payload).jsonObject
    val reasoning = mapReasoningEffort(request.thinkingLevel)
    val finalJson = if (reasoning == null) {
        baseJson
    } else {
        val reasoningElement = ContractJson.encodeToJsonElement(OpenRouterReasoning.serializer(), reasoning)
        JsonObject(baseJson + (REASONING_KEY to reasoningElement))
    }
    return ContractJson.encodeToString(JsonObject.serializer(), finalJson)
}

internal fun encodeOpenRouterPingRequest(fastModel: String): String =
    ContractJson.encodeToString(
        OpenRouterPingRequest.serializer(),
        OpenRouterPingRequest(
            model = fastModel,
            messages = listOf(OpenRouterMessage(role = LlmRoles.USER, content = LlmPingDefaults.PROMPT)),
            maxTokens = LlmPingDefaults.OPENROUTER_MAX_TOKENS
        )
    )

internal fun parseOpenRouterSuccessResponse(model: String, body: String): LlmCallResult {
    val parsed = ContractJson.decodeFromString(OpenRouterChatResponse.serializer(), body)
    val choice = parsed.choices.orEmpty().firstOrNull()
    val content = choice?.message?.content?.takeIf { it.isNotBlank() }
    return when {
        choice?.finishReason == FINISH_REASON_LENGTH ->
            LlmErrorCode.OUTPUT_TRUNCATED.toFailure("OpenRouter response truncated due to max_tokens limit")
        content == null ->
            LlmErrorCode.EMPTY_RESPONSE.toFailure("OpenRouter returned empty content")
        else -> LlmCallResult.Success(
            rawJson = LlmRawJson(content),
            modelUsed = AiModelName(parsed.model ?: model),
            promptTokens = parsed.usage?.promptTokens ?: 0L,
            outputTokens = parsed.usage?.completionTokens ?: 0L
        )
    }
}

private fun mapReasoningEffort(level: AiThinkingLevel): OpenRouterReasoning? = when (level) {
    AiThinkingLevel.NONE -> null
    AiThinkingLevel.LOW -> OpenRouterReasoning(effort = REASONING_EFFORT_LOW)
    AiThinkingLevel.MEDIUM -> OpenRouterReasoning(effort = REASONING_EFFORT_MEDIUM)
    AiThinkingLevel.HIGH -> OpenRouterReasoning(effort = REASONING_EFFORT_HIGH)
}
