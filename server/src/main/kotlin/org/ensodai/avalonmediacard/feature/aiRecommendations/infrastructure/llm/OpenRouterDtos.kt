package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
internal data class OpenRouterPingRequest(
    val model: String,
    val messages: List<OpenRouterMessage>,
    @SerialName("max_tokens")
    val maxTokens: Int
)

@Serializable
internal data class OpenRouterChatRequest(
    val model: String,
    val messages: List<OpenRouterMessage>,
    @SerialName("max_tokens")
    val maxTokens: Int,
    @SerialName("response_format")
    val responseFormat: OpenRouterResponseFormat,
    val provider: OpenRouterProviderPreferences,
    val plugins: List<OpenRouterPlugin>
)

@Serializable
internal data class OpenRouterMessage(
    val role: String,
    val content: String
)

@Serializable
internal data class OpenRouterResponseFormat(
    val type: String,
    @SerialName("json_schema")
    val jsonSchema: OpenRouterJsonSchema
)

@Serializable
internal data class OpenRouterJsonSchema(
    val name: String,
    val strict: Boolean,
    val schema: JsonObject
)

@Serializable
internal data class OpenRouterProviderPreferences(
    @SerialName("require_parameters")
    val requireParameters: Boolean
)

@Serializable
internal data class OpenRouterPlugin(
    val id: String
)

@Serializable
internal data class OpenRouterReasoning(
    val effort: String
)

@Serializable
internal data class OpenRouterChatResponse(
    val model: String? = null,
    val choices: List<OpenRouterChoice>? = null,
    val usage: OpenRouterUsage? = null
)

@Serializable
internal data class OpenRouterChoice(
    val message: OpenRouterChoiceMessage? = null,
    @SerialName("finish_reason")
    val finishReason: String? = null
)

@Serializable
internal data class OpenRouterChoiceMessage(
    val content: String? = null
)

@Serializable
internal data class OpenRouterUsage(
    @SerialName("prompt_tokens")
    val promptTokens: Long? = null,
    @SerialName("completion_tokens")
    val completionTokens: Long? = null
)

@Serializable
internal data class OpenRouterErrorEnvelope(
    val error: OpenRouterErrorDetails? = null
)

@Serializable
internal data class OpenRouterErrorDetails(
    val message: String? = null,
    val code: JsonPrimitive? = null
)
