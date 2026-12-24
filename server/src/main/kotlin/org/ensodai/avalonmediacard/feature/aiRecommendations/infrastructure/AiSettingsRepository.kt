package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.TestAiConnectionRequest
import org.ensodai.avalonmediacard.contract.model.UpdateAdminAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UpdatePersonalAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.database.UserAiSettingsTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiDefaultModelPresets
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiApiKey
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VertexLocation
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single

private const val KEY_AI_PROVIDER = "ai_rec_provider"
private const val KEY_AI_API_KEY = "ai_rec_api_key"
private const val KEY_AI_SERVICE_ACCOUNT_JSON = "ai_rec_service_account_json"
private const val KEY_AI_VERTEX_LOCATION = "ai_rec_vertex_location"
private const val KEY_AI_SHARE_WITH_USERS = "ai_rec_share_with_users"
private const val KEY_AI_FAST_MODEL = "ai_rec_fast_model"
private const val KEY_AI_BALANCED_MODEL = "ai_rec_balanced_model"
private const val KEY_AI_DEEP_MODEL = "ai_rec_deep_model"
private const val KEY_AI_CRITIC_MODEL = "ai_rec_critic_model"

@Single
class AiSettingsRepository(
    private val systemSettingsRepository: SystemSettingsRepository,
    private val userRepository: UserRepository
) {
    suspend fun getSettingsState(userId: Uuid): AiSettingsStateDto {
        val isAdmin = userRepository.findById(userId)?.role == UserRole.ADMIN
        val personal = getPersonalRecord(userId)
        val admin = getAdminRecord()
        return buildSettingsStateDto(isAdmin = isAdmin, personal = personal, admin = admin)
    }

    suspend fun resolveCredentials(userId: Uuid): ResolvedAiCredentials? {
        val isAdmin = userRepository.findById(userId)?.role == UserRole.ADMIN
        val personal = getPersonalRecord(userId)
        return personal?.let(::toPersonalCredentials) ?: resolveAdminCredentials(isAdmin)
    }

    suspend fun resolveCredentialsForTest(
        userId: Uuid,
        request: TestAiConnectionRequest
    ): ResolvedAiCredentials? {
        val secret = resolveTestSecret(userId, request) ?: return null
        val defaults = AiDefaultModelPresets.forProvider(request.provider)
        val fastModel = request.fastModel.trim().ifEmpty { defaults.fastModel }
        return ResolvedAiCredentials(
            provider = request.provider,
            apiKey = AiApiKey(secret),
            vertexLocation = VertexLocation(request.vertexLocation.trim().ifEmpty { DEFAULT_VERTEX_LOCATION }),
            models = defaults.copy(fastModel = fastModel),
            isAdminShared = request.isAdminScope
        )
    }

    suspend fun updatePersonalSettings(
        userId: Uuid,
        request: UpdatePersonalAiSettingsRequest
    ): AiSettingsStateDto {
        dbQuery<Unit> {
            val existing = UserAiSettingsTable
                .selectAll()
                .where { UserAiSettingsTable.userId eq userId }
                .singleOrNull()
            val secrets = resolveNextPersonalSecrets(request, existing)
            if (existing != null) {
                UserAiSettingsTable.update({ UserAiSettingsTable.userId eq userId }) {
                    applyPersonalSettings(it, request, secrets)
                }
            } else {
                UserAiSettingsTable.insert {
                    it[UserAiSettingsTable.userId] = userId
                    applyPersonalSettings(it, request, secrets)
                }
            }
        }
        return getSettingsState(userId)
    }

    suspend fun updateAdminSettings(
        userId: Uuid,
        request: UpdateAdminAiSettingsRequest
    ): AiSettingsStateDto {
        systemSettingsRepository.saveSetting(KEY_AI_PROVIDER, request.provider.name)
        val rawSecret = request.apiKey
        if (rawSecret != null) {
            val targetKey = if (request.provider == AiProviderType.VERTEX_AI) {
                KEY_AI_SERVICE_ACCOUNT_JSON
            } else {
                KEY_AI_API_KEY
            }
            systemSettingsRepository.saveSetting(targetKey, rawSecret.trim())
        }
        val location = request.vertexLocation.trim().ifEmpty { DEFAULT_VERTEX_LOCATION }
        systemSettingsRepository.saveSetting(KEY_AI_VERTEX_LOCATION, location)
        systemSettingsRepository.saveSetting(KEY_AI_SHARE_WITH_USERS, request.shareWithUsers.toString())
        systemSettingsRepository.saveSetting(KEY_AI_FAST_MODEL, request.models.fastModel.trim())
        systemSettingsRepository.saveSetting(KEY_AI_BALANCED_MODEL, request.models.balancedModel.trim())
        systemSettingsRepository.saveSetting(KEY_AI_DEEP_MODEL, request.models.deepModel.trim())
        systemSettingsRepository.saveSetting(KEY_AI_CRITIC_MODEL, request.models.criticModel.trim())
        return getSettingsState(userId)
    }

    private suspend fun resolveAdminCredentials(isAdmin: Boolean): ResolvedAiCredentials? {
        val admin = getAdminRecord()
        val adminSecret = resolveProviderSecret(admin.provider, admin.apiKey, admin.serviceAccountJson).orBlankNull()
        val allowed = adminSecret != null && (admin.shareWithUsers || isAdmin)
        return if (allowed) {
            ResolvedAiCredentials(
                provider = admin.provider,
                apiKey = AiApiKey(adminSecret),
                vertexLocation = VertexLocation(admin.vertexLocation),
                models = admin.models,
                isAdminShared = true
            )
        } else {
            null
        }
    }

    private suspend fun resolveTestSecret(userId: Uuid, request: TestAiConnectionRequest): String? {
        val provided = request.apiKey?.trim()?.takeIf { it.isNotEmpty() }
        if (provided != null) return provided

        val stored = if (request.isAdminScope) {
            val admin = getAdminRecord()
            resolveProviderSecret(request.provider, admin.apiKey, admin.serviceAccountJson)
        } else {
            getPersonalRecord(userId)?.let {
                resolveProviderSecret(request.provider, it.apiKey, it.serviceAccountJson)
            }
        }
        return stored.orBlankNull()
    }

    private suspend fun getPersonalRecord(userId: Uuid): PersonalRecord? = dbQuery {
        UserAiSettingsTable
            .selectAll()
            .where { UserAiSettingsTable.userId eq userId }
            .singleOrNull()
            ?.toPersonalRecord()
    }

    private suspend fun getAdminRecord(): AdminRecord {
        val providerRaw = systemSettingsRepository.getSetting(KEY_AI_PROVIDER)
        val provider = AiProviderType.entries.firstOrNull { it.name == providerRaw } ?: AiProviderType.GEMINI
        val apiKey = systemSettingsRepository.getSetting(KEY_AI_API_KEY)
        val serviceAccountJson = systemSettingsRepository.getSetting(KEY_AI_SERVICE_ACCOUNT_JSON)
        val vertexLocation = systemSettingsRepository.getSetting(KEY_AI_VERTEX_LOCATION)
            .orFallback(DEFAULT_VERTEX_LOCATION)
        val shareWithUsers = systemSettingsRepository.getSetting(KEY_AI_SHARE_WITH_USERS)
            ?.toBooleanStrictOrNull() ?: true
        val models = resolveModelRouting(
            provider = provider,
            fastModel = systemSettingsRepository.getSetting(KEY_AI_FAST_MODEL),
            balancedModel = systemSettingsRepository.getSetting(KEY_AI_BALANCED_MODEL),
            deepModel = systemSettingsRepository.getSetting(KEY_AI_DEEP_MODEL),
            criticModel = systemSettingsRepository.getSetting(KEY_AI_CRITIC_MODEL)
        )
        return AdminRecord(
            provider = provider,
            apiKey = apiKey,
            serviceAccountJson = serviceAccountJson,
            vertexLocation = vertexLocation,
            shareWithUsers = shareWithUsers,
            models = models
        )
    }
}
