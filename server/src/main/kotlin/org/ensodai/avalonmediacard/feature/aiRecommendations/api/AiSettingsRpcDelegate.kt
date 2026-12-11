package org.ensodai.avalonmediacard.feature.aiRecommendations.api

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.TestAiConnectionRequest
import org.ensodai.avalonmediacard.contract.model.UpdateAdminAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UpdatePersonalAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.AiSettingsRepository
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.llm.LlmGateway
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.koin.core.annotation.Single

internal fun requireAuthorized(session: RpcSessionContext): AuthState.Authorized =
    session.state.value as? AuthState.Authorized
        ?: throw SecurityException("Unauthorized")

@Single
class AiSettingsRpcDelegate(
    private val aiSettingsRepository: AiSettingsRepository,
    private val userRepository: UserRepository,
    private val llmGateway: LlmGateway
) {
    suspend fun getSettings(userId: Uuid): AiSettingsStateDto =
        aiSettingsRepository.getSettingsState(userId)

    suspend fun updatePersonalSettings(
        userId: Uuid,
        request: UpdatePersonalAiSettingsRequest
    ): AiSettingsStateDto =
        aiSettingsRepository.updatePersonalSettings(userId, request)

    suspend fun updateAdminSettings(
        userId: Uuid,
        request: UpdateAdminAiSettingsRequest
    ): AiSettingsStateDto {
        requireAdmin(userId)
        return aiSettingsRepository.updateAdminSettings(userId, request)
    }

    suspend fun testConnection(
        userId: Uuid,
        request: TestAiConnectionRequest
    ): AiConnectionTestResultDto {
        if (request.isAdminScope) {
            requireAdmin(userId)
        }
        val credentials = aiSettingsRepository.resolveCredentialsForTest(userId, request)
        return if (credentials == null) {
            AiConnectionTestResultDto.MissingCredentials
        } else {
            llmGateway.testConnection(credentials)
        }
    }

    private suspend fun requireAdmin(userId: Uuid) {
        val user = userRepository.findById(userId)
            ?: throw SecurityException("User not found")
        if (user.role != UserRole.ADMIN) {
            throw SecurityException("Admin privileges required")
        }
    }
}
