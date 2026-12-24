package org.ensodai.avalonmediacard.presentation.screens.admin.action

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_msg_connection_error
import avalonmediacard.client.generated.resources.admin_msg_jackett_success
import avalonmediacard.client.generated.resources.admin_msg_jackett_test_failed
import avalonmediacard.client.generated.resources.admin_msg_prowlarr_success
import avalonmediacard.client.generated.resources.admin_msg_prowlarr_test_failed
import avalonmediacard.client.generated.resources.admin_msg_specify_jackett_url
import avalonmediacard.client.generated.resources.admin_msg_specify_prowlarr_url
import org.ensodai.avalonmediacard.contract.admin.UpdateJackettSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateProwlarrSettingsRequest
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.domain.model.ApiKey
import org.ensodai.avalonmediacard.domain.model.ServiceUrl
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestJackettConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestProwlarrConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateJackettSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateProwlarrSettingsUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel

fun AdminViewModel.onProwlarrUrlChanged(url: String) {
    updateViewState { it.copy(prowlarrUrlInput = url, prowlarrTestResult = null, prowlarrTestSuccess = null) }
}

fun AdminViewModel.onProwlarrApiKeyChanged(key: String) {
    updateViewState { it.copy(prowlarrApiKeyInput = key, prowlarrTestResult = null, prowlarrTestSuccess = null) }
}

fun AdminViewModel.onProwlarrShareChanged(share: Boolean) {
    updateViewState { it.copy(prowlarrShareWithUsers = share) }
}

fun AdminViewModel.onJackettUrlChanged(url: String) {
    updateViewState { it.copy(jackettUrlInput = url, jackettTestResult = null, jackettTestSuccess = null) }
}

fun AdminViewModel.onJackettApiKeyChanged(key: String) {
    updateViewState { it.copy(jackettApiKeyInput = key, jackettTestResult = null, jackettTestSuccess = null) }
}

fun AdminViewModel.onJackettShareChanged(share: Boolean) {
    updateViewState { it.copy(jackettShareWithUsers = share) }
}

fun AdminViewModel.saveProwlarrSettings(
    updateProwlarrSettingsUseCase: UpdateProwlarrSettingsUseCase,
    appSettingsStorage: AppSettingsStorage
) {
    val state = viewState.value
    saveIntegrationSection(
        setSaving = { current -> current.copy(isProwlarrSaving = true, error = null, successMessage = null) },
        onDone = { current, successMsg, errorMsg ->
            current.copy(isProwlarrSaving = false, successMessage = successMsg, error = errorMsg)
        },
        onAfterSave = { appSettingsStorage.notifySettingsChanged() }
    ) {
        updateProwlarrSettingsUseCase(
            UpdateProwlarrSettingsRequest(
                url = state.prowlarrUrlInput,
                apiKey = state.prowlarrApiKeyInput,
                shareWithUsers = state.prowlarrShareWithUsers
            )
        )
    }
}

fun AdminViewModel.saveJackettSettings(
    updateJackettSettingsUseCase: UpdateJackettSettingsUseCase,
    appSettingsStorage: AppSettingsStorage
) {
    val state = viewState.value
    saveIntegrationSection(
        setSaving = { current -> current.copy(isJackettSaving = true, error = null, successMessage = null) },
        onDone = { current, successMsg, errorMsg ->
            current.copy(isJackettSaving = false, successMessage = successMsg, error = errorMsg)
        },
        onAfterSave = { appSettingsStorage.notifySettingsChanged() }
    ) {
        updateJackettSettingsUseCase(
            UpdateJackettSettingsRequest(
                url = state.jackettUrlInput,
                apiKey = state.jackettApiKeyInput,
                shareWithUsers = state.jackettShareWithUsers
            )
        )
    }
}

fun AdminViewModel.testProwlarrConnection(
    testProwlarrConnectionUseCase: TestProwlarrConnectionUseCase
) {
    val state = viewState.value
    testIntegrationConnection(
        isValid = state.prowlarrUrlInput.isNotBlank(),
        missingInputRes = Res.string.admin_msg_specify_prowlarr_url,
        successRes = Res.string.admin_msg_prowlarr_success,
        responseErrorFallbackRes = Res.string.admin_msg_connection_error,
        failureFallbackRes = Res.string.admin_msg_prowlarr_test_failed,
        setTesting = { current ->
            current.copy(isProwlarrTesting = true, prowlarrTestResult = null, prowlarrTestSuccess = null)
        },
        applyResult = { current, success, message ->
            current.copy(isProwlarrTesting = false, prowlarrTestSuccess = success, prowlarrTestResult = message)
        }
    ) {
        testProwlarrConnectionUseCase(ServiceUrl(state.prowlarrUrlInput), ApiKey(state.prowlarrApiKeyInput))
    }
}

fun AdminViewModel.testJackettConnection(
    testJackettConnectionUseCase: TestJackettConnectionUseCase
) {
    val state = viewState.value
    testIntegrationConnection(
        isValid = state.jackettUrlInput.isNotBlank(),
        missingInputRes = Res.string.admin_msg_specify_jackett_url,
        successRes = Res.string.admin_msg_jackett_success,
        responseErrorFallbackRes = Res.string.admin_msg_connection_error,
        failureFallbackRes = Res.string.admin_msg_jackett_test_failed,
        setTesting = { current ->
            current.copy(isJackettTesting = true, jackettTestResult = null, jackettTestSuccess = null)
        },
        applyResult = { current, success, message ->
            current.copy(isJackettTesting = false, jackettTestSuccess = success, jackettTestResult = message)
        }
    ) {
        testJackettConnectionUseCase(ServiceUrl(state.jackettUrlInput), ApiKey(state.jackettApiKeyInput))
    }
}
