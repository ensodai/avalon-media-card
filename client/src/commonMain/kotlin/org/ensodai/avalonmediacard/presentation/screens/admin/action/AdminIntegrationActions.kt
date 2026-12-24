package org.ensodai.avalonmediacard.presentation.screens.admin.action

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_msg_error_load_settings
import avalonmediacard.client.generated.resources.admin_msg_error_save_settings
import avalonmediacard.client.generated.resources.admin_msg_settings_saved
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.UpdateGlobalIntegrationSettingsRequest
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetGlobalIntegrationSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateGlobalIntegrationSettingsUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

fun AdminViewModel.loadGlobalIntegrations(
    getGlobalIntegrationSettingsUseCase: GetGlobalIntegrationSettingsUseCase
) {
    updateViewState { it.copy(isIntegrationsLoading = true, error = null) }
    viewModelScope.launch {
        getGlobalIntegrationSettingsUseCase().fold(
            onSuccess = { settings ->
                updateViewState {
                    it.copy(
                        isIntegrationsLoading = false,
                        tmdbReadTokenInput = settings.tmdbReadToken.orEmpty(),
                        tmdbShareWithUsers = settings.tmdbShareWithUsers,
                        torrServerHostInput = settings.torrServerHost.orEmpty(),
                        torrServerLoginInput = settings.torrServerLogin.orEmpty(),
                        torrServerPasswordInput = settings.torrServerPassword.orEmpty(),
                        torrServerShareWithUsers = settings.torrServerShareWithUsers,
                        torrServerUseGst = settings.torrServerUseGst,
                        prowlarrUrlInput = settings.prowlarrUrl.orEmpty(),
                        prowlarrApiKeyInput = settings.prowlarrApiKey.orEmpty(),
                        prowlarrShareWithUsers = settings.prowlarrShareWithUsers,
                        jackettUrlInput = settings.jackettUrl.orEmpty(),
                        jackettApiKeyInput = settings.jackettApiKey.orEmpty(),
                        jackettShareWithUsers = settings.jackettShareWithUsers
                    )
                }
            },
            onFailure = { exception ->
                val fallback = getString(Res.string.admin_msg_error_load_settings)
                updateViewState {
                    it.copy(
                        isIntegrationsLoading = false,
                        error = exception.message ?: fallback
                    )
                }
            }
        )
    }
}

fun AdminViewModel.saveGlobalIntegrations(
    updateGlobalIntegrationSettingsUseCase: UpdateGlobalIntegrationSettingsUseCase,
    manifestRepository: GlobalManifestRepository,
    appSettingsStorage: AppSettingsStorage
) {
    val state = viewState.value
    saveIntegrationSection(
        setSaving = { current -> current.copy(isIntegrationsLoading = true, error = null, successMessage = null) },
        onDone = { current, successMsg, errorMsg ->
            current.copy(isIntegrationsLoading = false, successMessage = successMsg, error = errorMsg)
        },
        onAfterSave = {
            manifestRepository.refreshManifest()
            appSettingsStorage.notifySettingsChanged()
        }
    ) {
        updateGlobalIntegrationSettingsUseCase(
            UpdateGlobalIntegrationSettingsRequest(
                tmdbReadToken = state.tmdbReadTokenInput,
                tmdbShareWithUsers = state.tmdbShareWithUsers,
                torrServerHost = state.torrServerHostInput,
                torrServerLogin = state.torrServerLoginInput,
                torrServerPassword = state.torrServerPasswordInput,
                torrServerShareWithUsers = state.torrServerShareWithUsers,
                torrServerUseGst = state.torrServerUseGst,
                prowlarrUrl = state.prowlarrUrlInput,
                prowlarrApiKey = state.prowlarrApiKeyInput,
                prowlarrShareWithUsers = state.prowlarrShareWithUsers,
                jackettUrl = state.jackettUrlInput,
                jackettApiKey = state.jackettApiKeyInput,
                jackettShareWithUsers = state.jackettShareWithUsers
            )
        )
    }
}

internal fun AdminViewModel.saveIntegrationSection(
    setSaving: (AdminViewState) -> AdminViewState,
    onDone: (AdminViewState, String?, String?) -> AdminViewState,
    onAfterSave: suspend () -> Unit,
    saveCall: suspend () -> Result<Unit>
) {
    updateViewState(setSaving)
    viewModelScope.launch {
        saveCall().fold(
            onSuccess = {
                onAfterSave()
                val msg = getString(Res.string.admin_msg_settings_saved)
                updateViewState { current -> onDone(current, msg, null) }
            },
            onFailure = { exception ->
                val fallback = getString(Res.string.admin_msg_error_save_settings)
                updateViewState { current -> onDone(current, null, exception.message ?: fallback) }
            }
        )
    }
}

internal fun AdminViewModel.testIntegrationConnection(
    isValid: Boolean,
    missingInputRes: StringResource,
    successRes: StringResource,
    responseErrorFallbackRes: StringResource,
    failureFallbackRes: StringResource,
    setTesting: (AdminViewState) -> AdminViewState,
    applyResult: (AdminViewState, Boolean, String) -> AdminViewState,
    testCall: suspend () -> Result<AdminActionResponse>
) {
    if (!isValid) {
        viewModelScope.launch {
            val msg = getString(missingInputRes)
            updateViewState { current -> applyResult(current, false, msg) }
        }
        return
    }

    updateViewState(setTesting)
    viewModelScope.launch {
        testCall().fold(
            onSuccess = { response ->
                val successMsg = getString(successRes)
                val errorFallback = getString(responseErrorFallbackRes)
                val msg = if (response.success) successMsg else (response.error ?: errorFallback)
                updateViewState { current -> applyResult(current, response.success, msg) }
            },
            onFailure = { exception ->
                val fallback = getString(failureFallbackRes)
                updateViewState { current -> applyResult(current, false, exception.message ?: fallback) }
            }
        )
    }
}
