package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import com.google.auth.oauth2.GoogleCredentials
import com.google.genai.Client
import com.google.genai.types.Content
import com.google.genai.types.FinishReason
import com.google.genai.types.GenerateContentConfig
import com.google.genai.types.GenerateContentResponse
import com.google.genai.types.Part
import com.google.genai.types.ThinkingConfig
import com.google.genai.types.ThinkingLevel
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiThinkingLevel
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmStructuredRequest
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials

private const val CLOUD_PLATFORM_SCOPE = "https://www.googleapis.com/auth/cloud-platform"
private const val RESPONSE_MIME_TYPE_JSON = "application/json"
private const val VERTEX_PROJECT_ID_KEY = "project_id"
private const val CACHE_PREFIX_VERTEX = "vertex"
private const val CACHE_PREFIX_GEMINI = "gemini"

internal class GeminiClientRegistry {
    private val clients = ConcurrentHashMap<String, Client>()

    fun getOrCreate(credentials: ResolvedAiCredentials): Client =
        if (credentials.provider == AiProviderType.VERTEX_AI) {
            val cacheKey =
                "$CACHE_PREFIX_VERTEX:${credentials.apiKey.value.hashCode()}:${credentials.vertexLocation.value}"
            clients.computeIfAbsent(cacheKey) {
                buildVertexClient(credentials.apiKey.value, credentials.vertexLocation.value)
            }
        } else {
            clients.computeIfAbsent("$CACHE_PREFIX_GEMINI:${credentials.apiKey.value}") {
                Client.builder().apiKey(credentials.apiKey.value).build()
            }
        }

    private fun buildVertexClient(serviceAccountJson: String, location: String): Client {
        val root = ContractJson.parseToJsonElement(serviceAccountJson).jsonObject
        val projectId = root[VERTEX_PROJECT_ID_KEY]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Missing $VERTEX_PROJECT_ID_KEY field in Service Account JSON")
        val googleCredentials = GoogleCredentials
            .fromStream(serviceAccountJson.byteInputStream())
            .createScoped(listOf(CLOUD_PLATFORM_SCOPE))
        return Client.builder()
            .vertexAI(true)
            .project(projectId)
            .location(location)
            .credentials(googleCredentials)
            .build()
    }
}

internal fun JsonElement.toJavaValue(): Any? = when (this) {
    is JsonNull -> null
    is JsonObject -> mapValues { (_, value) -> value.toJavaValue() }
    is JsonArray -> map { it.toJavaValue() }
    is JsonPrimitive -> toPrimitiveJavaValue()
}

private fun JsonPrimitive.toPrimitiveJavaValue(): Any =
    if (isString) {
        content
    } else {
        booleanOrNull ?: longOrNull ?: doubleOrNull ?: content
    }

internal fun buildGeminiUserContents(prompt: String): List<Content> = listOf(
    Content.builder()
        .role(LlmRoles.USER)
        .parts(listOf(Part.fromText(prompt)))
        .build()
)

internal fun buildGeminiStructuredConfig(
    request: LlmStructuredRequest,
    schema: Any?,
    thinkingConfig: ThinkingConfig?
): GenerateContentConfig {
    val systemInstruction = Content.builder()
        .parts(listOf(Part.fromText(request.systemPrompt.value)))
        .build()
    val builder = GenerateContentConfig.builder()
        .systemInstruction(systemInstruction)
        .responseMimeType(RESPONSE_MIME_TYPE_JSON)
        .responseJsonSchema(schema)
        .maxOutputTokens(request.maxOutputTokens)
    thinkingConfig?.let { builder.thinkingConfig(it) }
    return builder.build()
}

internal fun buildGeminiThinkingConfig(level: AiThinkingLevel): ThinkingConfig? = when (level) {
    AiThinkingLevel.NONE -> null
    AiThinkingLevel.LOW -> ThinkingConfig.builder().thinkingLevel(ThinkingLevel.Known.LOW).build()
    AiThinkingLevel.MEDIUM -> ThinkingConfig.builder().thinkingLevel(ThinkingLevel.Known.MEDIUM).build()
    AiThinkingLevel.HIGH -> ThinkingConfig.builder().thinkingLevel(ThinkingLevel.Known.HIGH).build()
}

internal fun extractGeminiFinishReason(response: GenerateContentResponse): FinishReason? =
    response.candidates()
        .orElse(emptyList())
        .firstOrNull()
        ?.finishReason()
        ?.orElse(null)
