package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import kotlinx.serialization.json.JsonObject
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType

enum class AiThinkingLevel {
    NONE,
    LOW,
    MEDIUM,
    HIGH
}

enum class AiModelTier {
    FAST,
    BALANCED,
    DEEP,
    CRITIC
}

@JvmInline
value class AiApiKey(val value: String)

@JvmInline
value class VertexLocation(val value: String)

@JvmInline
value class AiModelName(val value: String)

@JvmInline
value class AiUserPrompt(val value: String)

@JvmInline
value class AiSchemaName(val value: String)

@JvmInline
value class LlmRawJson(val value: String)

@JvmInline
value class LlmFailureCode(val value: String)

@JvmInline
value class LlmFailureMessage(val value: String)

data class ResolvedAiCredentials(
    val provider: AiProviderType,
    val apiKey: AiApiKey,
    val vertexLocation: VertexLocation,
    val models: AiModelRoutingDto,
    val isAdminShared: Boolean
) {
    fun modelFor(tier: AiModelTier): AiModelName = AiModelName(
        when (tier) {
            AiModelTier.FAST -> models.fastModel
            AiModelTier.BALANCED -> models.balancedModel
            AiModelTier.DEEP -> models.deepModel
            AiModelTier.CRITIC -> models.criticModel
        }
    )
}

data class LlmStructuredRequest(
    val credentials: ResolvedAiCredentials,
    val tier: AiModelTier,
    val systemPrompt: AiSystemPrompt,
    val userPrompt: AiUserPrompt,
    val schemaName: AiSchemaName,
    val jsonSchema: JsonObject,
    val thinkingLevel: AiThinkingLevel,
    val maxOutputTokens: Int
)

sealed interface LlmCallResult {
    data class Success(
        val rawJson: LlmRawJson,
        val modelUsed: AiModelName,
        val promptTokens: Long,
        val outputTokens: Long
    ) : LlmCallResult

    data class Failure(
        val errorCode: LlmFailureCode,
        val message: LlmFailureMessage,
        val retryable: Boolean
    ) : LlmCallResult
}

object AiDefaultModelPresets {
    val GEMINI_DEFAULTS = AiModelRoutingDto(
        fastModel = "gemini-2.5-flash-lite",
        balancedModel = "gemini-2.5-flash",
        deepModel = "gemini-2.5-pro",
        criticModel = "gemini-2.5-flash"
    )

    val OPENROUTER_DEFAULTS = AiModelRoutingDto(
        fastModel = "google/gemini-2.5-flash-lite",
        balancedModel = "google/gemini-2.5-flash",
        deepModel = "google/gemini-2.5-pro",
        criticModel = "deepseek/deepseek-r1"
    )

    fun forProvider(provider: AiProviderType): AiModelRoutingDto = when (provider) {
        AiProviderType.GEMINI,
        AiProviderType.VERTEX_AI -> GEMINI_DEFAULTS
        AiProviderType.OPENROUTER -> OPENROUTER_DEFAULTS
    }
}
