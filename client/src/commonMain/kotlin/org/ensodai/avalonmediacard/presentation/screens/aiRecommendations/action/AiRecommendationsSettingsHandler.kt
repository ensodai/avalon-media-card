package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_test_connection_error
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.domain.repository.AiRecommendationsRepository
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toStatusBanner
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsTab
import org.jetbrains.compose.resources.getString

internal class AiRecommendationsSettingsHandler(
    private val repository: AiRecommendationsRepository,
    private val scope: CoroutineScope,
    private val readState: () -> AiRecommendationsUiState,
    private val updateState: ((AiRecommendationsUiState) -> AiRecommendationsUiState) -> Unit
) {
    fun openSettings() {
        updateState { state ->
            val base = state.settingsState?.let { buildEditorFromSettings(it, isOpen = true) }
                ?: state.settingsEditor.copy(isOpen = true)
            state.copy(settingsEditor = base)
        }
    }

    fun closeSettings() {
        updateState { it.copy(settingsEditor = it.settingsEditor.copy(isOpen = false)) }
    }

    fun selectTab(tab: AiSettingsTab) {
        updateState { state ->
            state.copy(
                settingsEditor = state.settingsEditor.copy(
                    activeTab = tab,
                    testResultMessage = null,
                    testSuccess = null
                )
            )
        }
    }

    fun changeProvider(provider: AiProviderType) {
        updateState { state ->
            val editor = state.settingsEditor
            val defaults = defaultModelsFor(provider)
            val updated = if (editor.activeTab == AiSettingsTab.ADMIN) {
                editor.copy(adminProvider = provider, adminModels = defaults)
            } else {
                editor.copy(personalProvider = provider, personalModels = defaults)
            }
            state.copy(settingsEditor = updated.copy(testResultMessage = null, testSuccess = null))
        }
    }

    fun setApiKey(value: String, clear: Boolean) {
        updateState { state ->
            val editor = state.settingsEditor
            val updated = if (editor.activeTab == AiSettingsTab.ADMIN) {
                editor.copy(adminApiKeyInput = value, adminClearKey = clear)
            } else {
                editor.copy(personalApiKeyInput = value, personalClearKey = clear)
            }
            state.copy(settingsEditor = updated)
        }
    }

    fun changeVertexLocation(location: String) {
        updateState { state ->
            val editor = state.settingsEditor
            val updated = if (editor.activeTab == AiSettingsTab.ADMIN) {
                editor.copy(adminVertexLocation = location)
            } else {
                editor.copy(personalVertexLocation = location)
            }
            state.copy(settingsEditor = updated)
        }
    }

    fun changeModels(models: AiModelRoutingDto) {
        updateState { state ->
            val editor = state.settingsEditor
            val updated = if (editor.activeTab == AiSettingsTab.ADMIN) {
                editor.copy(adminModels = models)
            } else {
                editor.copy(personalModels = models)
            }
            state.copy(settingsEditor = updated)
        }
    }

    fun resetDefaultModels() {
        val editor = readState().settingsEditor
        val provider = if (editor.activeTab == AiSettingsTab.ADMIN) editor.adminProvider else editor.personalProvider
        changeModels(defaultModelsFor(provider))
    }

    fun saveSettings() {
        val editor = readState().settingsEditor
        if (editor.isSaving || editor.isTesting) return
        scope.launch {
            updateState {
                it.copy(
                    settingsEditor = it.settingsEditor.copy(
                        isSaving = true,
                        testResultMessage = null,
                        testSuccess = null
                    )
                )
            }
            saveEditorSettings(repository, editor, updateState)
        }
    }

    fun testConnection() {
        val editor = readState().settingsEditor
        if (editor.isTesting || editor.isSaving) return
        scope.launch {
            updateState { state ->
                state.copy(
                    settingsEditor = state.settingsEditor.copy(
                        isTesting = true,
                        testResultMessage = null,
                        testSuccess = null
                    )
                )
            }
            val fallbackError = getString(Res.string.ai_recommendations_test_connection_error)
            suspendRunCatching { repository.testAiConnection(buildTestRequest(editor)) }
                .onSuccess { res ->
                    val (success, message) = res.toStatusBanner()
                    applyTestStatus(updateState, success, message)
                }
                .onFailure { e -> applyTestStatus(updateState, false, e.message ?: fallbackError) }
        }
    }
}
