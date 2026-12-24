package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure

import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.UpdatePersonalAiSettingsRequest
import org.ensodai.avalonmediacard.database.UserAiSettingsTable
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiDefaultModelPresets
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiApiKey
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VertexLocation
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder

internal const val DEFAULT_VERTEX_LOCATION = "global"

internal data class PersonalSecrets(
    val apiKey: String?,
    val serviceAccountJson: String?
)

internal data class PersonalRecord(
    val provider: AiProviderType,
    val apiKey: String?,
    val serviceAccountJson: String?,
    val vertexLocation: String?,
    val fastModel: String?,
    val balancedModel: String?,
    val deepModel: String?,
    val criticModel: String?
)

internal data class AdminRecord(
    val provider: AiProviderType,
    val apiKey: String?,
    val serviceAccountJson: String?,
    val vertexLocation: String,
    val shareWithUsers: Boolean,
    val models: AiModelRoutingDto
)

internal fun resolveProviderSecret(
    provider: AiProviderType,
    apiKey: String?,
    serviceAccountJson: String?
): String? = if (provider == AiProviderType.VERTEX_AI) serviceAccountJson else apiKey

internal fun buildSettingsStateDto(
    isAdmin: Boolean,
    personal: PersonalRecord?,
    admin: AdminRecord
): AiSettingsStateDto {
    val personalSecret = personal?.let {
        resolveProviderSecret(it.provider, it.apiKey, it.serviceAccountJson)
    }.orBlankNull()
    val adminSecret = resolveProviderSecret(admin.provider, admin.apiKey, admin.serviceAccountJson).orBlankNull()
    val canUseAdminKey = adminSecret != null && (admin.shareWithUsers || isAdmin)
    val personalProvider = personal?.provider ?: AiProviderType.GEMINI
    val personalModels = resolveModelRouting(
        provider = personalProvider,
        fastModel = personal?.fastModel,
        balancedModel = personal?.balancedModel,
        deepModel = personal?.deepModel,
        criticModel = personal?.criticModel
    )
    return AiSettingsStateDto(
        effectiveProvider = resolveEffectiveProvider(personal, personalSecret, admin, canUseAdminKey),
        hasEffectiveKey = personalSecret != null || canUseAdminKey,
        isUsingAdminSharedKey = personalSecret == null && canUseAdminKey,
        isAdmin = isAdmin,
        personalProvider = personalProvider,
        hasPersonalKey = personalSecret != null,
        personalVertexLocation = personal?.vertexLocation.orFallback(DEFAULT_VERTEX_LOCATION),
        personalModels = personalModels,
        adminProvider = admin.provider,
        hasAdminKey = adminSecret != null,
        adminShareWithUsers = admin.shareWithUsers,
        adminVertexLocation = admin.vertexLocation,
        adminModels = admin.models
    )
}

internal fun resolveEffectiveProvider(
    personal: PersonalRecord?,
    personalSecret: String?,
    admin: AdminRecord,
    canUseAdminKey: Boolean
): AiProviderType? = when {
    personal != null && personalSecret != null -> personal.provider
    canUseAdminKey -> admin.provider
    else -> null
}

internal fun toPersonalCredentials(personal: PersonalRecord): ResolvedAiCredentials? {
    val secret = resolveProviderSecret(
        provider = personal.provider,
        apiKey = personal.apiKey,
        serviceAccountJson = personal.serviceAccountJson
    ).orBlankNull() ?: return null
    return ResolvedAiCredentials(
        provider = personal.provider,
        apiKey = AiApiKey(secret),
        vertexLocation = VertexLocation(personal.vertexLocation.orFallback(DEFAULT_VERTEX_LOCATION)),
        models = resolveModelRouting(
            provider = personal.provider,
            fastModel = personal.fastModel,
            balancedModel = personal.balancedModel,
            deepModel = personal.deepModel,
            criticModel = personal.criticModel
        ),
        isAdminShared = false
    )
}

internal fun resolveNextPersonalSecrets(
    request: UpdatePersonalAiSettingsRequest,
    existing: ResultRow?
): PersonalSecrets {
    val trimmedSecret = request.apiKey?.trim()?.takeIf { it.isNotEmpty() }
    val existingApiKey = existing?.get(UserAiSettingsTable.apiKey)
    val existingServiceJson = existing?.get(UserAiSettingsTable.serviceAccountJson)
    val isVertex = request.provider == AiProviderType.VERTEX_AI
    return PersonalSecrets(
        apiKey = if (!isVertex && request.apiKey != null) trimmedSecret else existingApiKey,
        serviceAccountJson = if (isVertex && request.apiKey != null) trimmedSecret else existingServiceJson
    )
}

internal fun applyPersonalSettings(
    statement: UpdateBuilder<*>,
    request: UpdatePersonalAiSettingsRequest,
    secrets: PersonalSecrets
) {
    statement[UserAiSettingsTable.provider] = request.provider
    statement[UserAiSettingsTable.apiKey] = secrets.apiKey
    statement[UserAiSettingsTable.serviceAccountJson] = secrets.serviceAccountJson
    statement[UserAiSettingsTable.vertexLocation] = request.vertexLocation.trim().ifEmpty { DEFAULT_VERTEX_LOCATION }
    statement[UserAiSettingsTable.fastModel] = request.models.fastModel.trim()
    statement[UserAiSettingsTable.balancedModel] = request.models.balancedModel.trim()
    statement[UserAiSettingsTable.deepModel] = request.models.deepModel.trim()
    statement[UserAiSettingsTable.criticModel] = request.models.criticModel.trim()
}

internal fun ResultRow.toPersonalRecord(): PersonalRecord = PersonalRecord(
    provider = this[UserAiSettingsTable.provider],
    apiKey = this[UserAiSettingsTable.apiKey],
    serviceAccountJson = this[UserAiSettingsTable.serviceAccountJson],
    vertexLocation = this[UserAiSettingsTable.vertexLocation],
    fastModel = this[UserAiSettingsTable.fastModel],
    balancedModel = this[UserAiSettingsTable.balancedModel],
    deepModel = this[UserAiSettingsTable.deepModel],
    criticModel = this[UserAiSettingsTable.criticModel]
)

internal fun resolveModelRouting(
    provider: AiProviderType,
    fastModel: String?,
    balancedModel: String?,
    deepModel: String?,
    criticModel: String?
): AiModelRoutingDto {
    val defaults = AiDefaultModelPresets.forProvider(provider)
    return AiModelRoutingDto(
        fastModel = fastModel.orFallback(defaults.fastModel),
        balancedModel = balancedModel.orFallback(defaults.balancedModel),
        deepModel = deepModel.orFallback(defaults.deepModel),
        criticModel = criticModel.orFallback(defaults.criticModel)
    )
}

internal fun String?.orBlankNull(): String? = this?.takeIf { it.isNotBlank() }

internal fun String?.orFallback(fallback: String): String = this.orBlankNull() ?: fallback
