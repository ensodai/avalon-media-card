package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm

import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCallResult
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmStructuredRequest
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.koin.core.annotation.Single

@Single
class LlmGateway(
    private val geminiLlmClient: GeminiLlmClient,
    private val openRouterLlmClient: OpenRouterLlmClient
) {
    suspend fun generateStructuredJson(request: LlmStructuredRequest): LlmCallResult =
        when (request.credentials.provider) {
            AiProviderType.GEMINI,
            AiProviderType.VERTEX_AI -> geminiLlmClient.generateStructuredJson(request)
            AiProviderType.OPENROUTER -> openRouterLlmClient.generateStructuredJson(request)
        }

    suspend fun testConnection(credentials: ResolvedAiCredentials): AiConnectionTestResultDto =
        when (credentials.provider) {
            AiProviderType.GEMINI,
            AiProviderType.VERTEX_AI -> geminiLlmClient.testConnection(credentials)
            AiProviderType.OPENROUTER -> openRouterLlmClient.testConnection(
                apiKey = credentials.apiKey.value,
                fastModel = credentials.models.fastModel
            )
        }
}
