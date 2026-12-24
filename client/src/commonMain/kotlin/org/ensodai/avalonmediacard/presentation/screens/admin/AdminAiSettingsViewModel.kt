package org.ensodai.avalonmediacard.presentation.screens.admin

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_save_settings_error
import avalonmediacard.client.generated.resources.ai_recommendations_test_connection_error
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.TestAiConnectionRequest
import org.ensodai.avalonmediacard.contract.model.UpdateAdminAiSettingsRequest
import org.ensodai.avalonmediacard.domain.repository.AiRecommendationsRepository
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.defaultModelsFor
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toStatusBanner
import org.jetbrains.compose.resources.getString
import org.koin.core.annotation.Factory

private const val DEFAULT_VERTEX_LOCATION = "global"

@Immutable
data class AdminAiFormState(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val keyInput: String = "",
    val clearKey: Boolean = false,
    val hasExistingKey: Boolean = false,
    val vertexLocation: String = DEFAULT_VERTEX_LOCATION,
    val shareWithUsers: Boolean = true,
    val models: AiModelRoutingDto = defaultModelsFor(AiProviderType.GEMINI),
    val isTesting: Boolean = false,
    val isSaving: Boolean = false,
    val testResult: String? = null,
    val testSuccess: Boolean? = null
)

@Factory
class AdminAiSettingsViewModel(
    private val repository: AiRecommendationsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AdminAiFormState())
    val state: StateFlow<AdminAiFormState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            suspendRunCatching { repository.getAiSettings() }
                .onSuccess { settings -> _state.value = settings.toAdminAiFormState() }
        }
    }

    fun update(transform: (AdminAiFormState) -> AdminAiFormState) {
        _state.update(transform)
    }

    fun testConnection() {
        val snapshot = _state.value
        if (snapshot.isTesting || snapshot.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isTesting = true, testResult = null, testSuccess = null) }
            val fallback = getString(Res.string.ai_recommendations_test_connection_error)
            val req = TestAiConnectionRequest(
                provider = snapshot.provider,
                apiKey = resolveKeyPayload(snapshot.clearKey, snapshot.keyInput),
                vertexLocation = snapshot.vertexLocation,
                fastModel = snapshot.models.fastModel,
                isAdminScope = true
            )
            suspendRunCatching { repository.testAiConnection(req) }
                .onSuccess { res ->
                    val (ok, msg) = res.toStatusBanner()
                    _state.update { it.copy(isTesting = false, testSuccess = ok, testResult = msg) }
                }
                .onFailure { e ->
                    val message = e.message ?: fallback
                    _state.update { it.copy(isTesting = false, testSuccess = false, testResult = message) }
                }
        }
    }

    fun saveSettings() {
        val snapshot = _state.value
        if (snapshot.isSaving || snapshot.isTesting) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, testResult = null, testSuccess = null) }
            val fallback = getString(Res.string.ai_recommendations_save_settings_error)
            val req = UpdateAdminAiSettingsRequest(
                provider = snapshot.provider,
                apiKey = resolveKeyPayload(snapshot.clearKey, snapshot.keyInput),
                shareWithUsers = snapshot.shareWithUsers,
                vertexLocation = snapshot.vertexLocation,
                models = snapshot.models
            )
            suspendRunCatching { repository.updateAdminAiSettings(req) }
                .onSuccess { updated -> _state.value = updated.toAdminAiFormState() }
                .onFailure { e ->
                    val message = e.message ?: fallback
                    _state.update { it.copy(isSaving = false, testSuccess = false, testResult = message) }
                }
        }
    }

    private fun AiSettingsStateDto.toAdminAiFormState(): AdminAiFormState = AdminAiFormState(
        provider = adminProvider,
        hasExistingKey = hasAdminKey,
        vertexLocation = adminVertexLocation,
        shareWithUsers = adminShareWithUsers,
        models = adminModels
    )

    private fun resolveKeyPayload(clearKey: Boolean, input: String): String? = when {
        clearKey -> ""
        input.isNotBlank() -> input.trim()
        else -> null
    }
}
