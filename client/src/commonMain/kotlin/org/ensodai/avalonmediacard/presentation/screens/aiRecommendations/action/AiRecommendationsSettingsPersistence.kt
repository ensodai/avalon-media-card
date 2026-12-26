package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_save_settings_error
import avalonmediacard.client.generated.resources.ai_recommendations_test_connection_error
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.TestAiConnectionRequest
import org.ensodai.avalonmediacard.contract.model.UpdateAdminAiSettingsRequest
import org.ensodai.avalonmediacard.contract.model.UpdatePersonalAiSettingsRequest
import org.ensodai.avalonmediacard.domain.repository.AiRecommendationsRepository
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toStatusBanner
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsEditorUiState
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsTab
import org.jetbrains.compose.resources.getString

private const val GEMINI_FAST_MODEL = "gemini-2.5-flash-lite"
private const val GEMINI_BALANCED_MODEL = "gemini-2.5-flash"
private const val GEMINI_DEEP_MODEL = "gemini-2.5-pro"
private const val GEMINI_CRITIC_MODEL = "gemini-2.5-flash"

private const val OPENROUTER_FAST_MODEL = "google/gemini-2.5-flash-lite"
private const val OPENROUTER_BALANCED_MODEL = "google/gemini-2.5-flash"
private const val OPENROUTER_DEEP_MODEL = "google/gemini-2.5-pro"
private const val OPENROUTER_CRITIC_MODEL = "deepseek/deepseek-r1"

internal fun buildEditorFromSettings(settings: AiSettingsStateDto, isOpen: Boolean): AiSettingsEditorUiState =
    AiSettingsEditorUiState(
        isOpen = isOpen,
        activeTab = AiSettingsTab.PERSONAL,
        personalProvider = settings.personalProvider,
        personalVertexLocation = settings.personalVertexLocation,
        personalModels = settings.personalModels,
        adminProvider = settings.adminProvider,
        adminShareWithUsers = settings.adminShareWithUsers,
        adminVertexLocation = settings.adminVertexLocation,
        adminModels = settings.adminModels
    )

internal suspend fun saveEditorSettings(
    repository: AiRecommendationsRepository,
    editor: AiSettingsEditorUiState,
    updateState: ((AiRecommendationsUiState) -> AiRecommendationsUiState) -> Unit
) {
    val isClearingKey = if (editor.activeTab == AiSettingsTab.ADMIN) {
        editor.adminClearKey
    } else {
        editor.personalClearKey
    }
    if (!isClearingKey) {
        val pingError = verifyConnectionBeforeSave(repository, editor)
        if (pingError != null) {
            updateState {
                it.copy(
                    settingsEditor = it.settingsEditor.copy(
                        isSaving = false,
                        testSuccess = false,
                        testResultMessage = pingError
                    )
                )
            }
            return
        }
    }
    persistAndFinish(repository, editor, updateState)
}

private suspend fun persistAndFinish(
    repository: AiRecommendationsRepository,
    editor: AiSettingsEditorUiState,
    updateState: ((AiRecommendationsUiState) -> AiRecommendationsUiState) -> Unit
) {
    val fallbackError = getString(Res.string.ai_recommendations_save_settings_error)
    suspendRunCatching { persistAiSettings(repository, editor) }
        .onSuccess { updated ->
            updateState {
                it.copy(
                    settingsState = updated,
                    settingsEditor = buildEditorFromSettings(updated, isOpen = false)
                )
            }
        }
        .onFailure { e ->
            updateState {
                it.copy(
                    settingsEditor = it.settingsEditor.copy(
                        isSaving = false,
                        testSuccess = false,
                        testResultMessage = e.message ?: fallbackError
                    )
                )
            }
        }
}

private suspend fun verifyConnectionBeforeSave(
    repository: AiRecommendationsRepository,
    editor: AiSettingsEditorUiState
): String? {
    val fallbackError = getString(Res.string.ai_recommendations_test_connection_error)
    return suspendRunCatching {
        when (val result = repository.testAiConnection(buildTestRequest(editor))) {
            is AiConnectionTestResultDto.Connected -> null
            AiConnectionTestResultDto.MissingCredentials,
            is AiConnectionTestResultDto.EmptyResponse,
            is AiConnectionTestResultDto.Failed -> result.toStatusBanner().second
        }
    }.getOrElse { e ->
        e.message ?: fallbackError
    }
}

internal fun buildTestRequest(editor: AiSettingsEditorUiState): TestAiConnectionRequest {
    val isAdmin = editor.activeTab == AiSettingsTab.ADMIN
    return if (isAdmin) {
        TestAiConnectionRequest(
            provider = editor.adminProvider,
            apiKey = resolveKeyUpdate(editor.adminClearKey, editor.adminApiKeyInput),
            vertexLocation = editor.adminVertexLocation,
            fastModel = editor.adminModels.fastModel,
            isAdminScope = true
        )
    } else {
        TestAiConnectionRequest(
            provider = editor.personalProvider,
            apiKey = resolveKeyUpdate(editor.personalClearKey, editor.personalApiKeyInput),
            vertexLocation = editor.personalVertexLocation,
            fastModel = editor.personalModels.fastModel,
            isAdminScope = false
        )
    }
}

private suspend fun persistAiSettings(
    repository: AiRecommendationsRepository,
    editor: AiSettingsEditorUiState
): AiSettingsStateDto = if (editor.activeTab == AiSettingsTab.ADMIN) {
    repository.updateAdminAiSettings(
        UpdateAdminAiSettingsRequest(
            provider = editor.adminProvider,
            apiKey = resolveKeyUpdate(editor.adminClearKey, editor.adminApiKeyInput),
            shareWithUsers = editor.adminShareWithUsers,
            vertexLocation = editor.adminVertexLocation,
            models = editor.adminModels
        )
    )
} else {
    repository.updatePersonalAiSettings(
        UpdatePersonalAiSettingsRequest(
            provider = editor.personalProvider,
            apiKey = resolveKeyUpdate(editor.personalClearKey, editor.personalApiKeyInput),
            vertexLocation = editor.personalVertexLocation,
            models = editor.personalModels
        )
    )
}

private fun resolveKeyUpdate(clear: Boolean, input: String): String? = when {
    clear -> ""
    input.isNotBlank() -> input.trim()
    else -> null
}

internal fun applyTestStatus(
    updateState: ((AiRecommendationsUiState) -> AiRecommendationsUiState) -> Unit,
    success: Boolean,
    message: String
) {
    updateState {
        it.copy(
            settingsEditor = it.settingsEditor.copy(
                isTesting = false,
                testSuccess = success,
                testResultMessage = message
            )
        )
    }
}

internal fun defaultModelsFor(provider: AiProviderType): AiModelRoutingDto = when (provider) {
    AiProviderType.GEMINI,
    AiProviderType.VERTEX_AI -> AiModelRoutingDto(
        fastModel = GEMINI_FAST_MODEL,
        balancedModel = GEMINI_BALANCED_MODEL,
        deepModel = GEMINI_DEEP_MODEL,
        criticModel = GEMINI_CRITIC_MODEL
    )
    AiProviderType.OPENROUTER -> AiModelRoutingDto(
        fastModel = OPENROUTER_FAST_MODEL,
        balancedModel = OPENROUTER_BALANCED_MODEL,
        deepModel = OPENROUTER_DEEP_MODEL,
        criticModel = OPENROUTER_CRITIC_MODEL
    )
}
