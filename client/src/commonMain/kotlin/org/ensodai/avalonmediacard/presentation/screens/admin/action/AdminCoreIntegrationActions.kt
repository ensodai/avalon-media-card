package org.ensodai.avalonmediacard.presentation.screens.admin.action

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_msg_connection_error
import avalonmediacard.client.generated.resources.admin_msg_specify_tmdb_token
import avalonmediacard.client.generated.resources.admin_msg_specify_torrserver_url
import avalonmediacard.client.generated.resources.admin_msg_tmdb_success
import avalonmediacard.client.generated.resources.admin_msg_tmdb_test_failed
import avalonmediacard.client.generated.resources.admin_msg_tmdb_token_error
import avalonmediacard.client.generated.resources.admin_msg_torrserver_success
import avalonmediacard.client.generated.resources.admin_msg_torrserver_test_failed
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTorrServerSettingsRequest
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.model.OptionalPasswordRaw
import org.ensodai.avalonmediacard.domain.model.OptionalServiceLogin
import org.ensodai.avalonmediacard.domain.model.PasswordRaw
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.ensodai.avalonmediacard.domain.model.ServiceLogin
import org.ensodai.avalonmediacard.domain.model.ServiceToken
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTmdbConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTorrServerConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTorrServerSettingsUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel

fun AdminViewModel.onTmdbTokenChanged(token: String) {
    updateViewState { it.copy(tmdbReadTokenInput = token, tmdbTestResult = null, tmdbTestSuccess = null) }
}

fun AdminViewModel.onTmdbShareChanged(share: Boolean) {
    updateViewState { it.copy(tmdbShareWithUsers = share) }
}

fun AdminViewModel.onTorrServerHostChanged(host: String) {
    updateViewState { it.copy(torrServerHostInput = host, torrServerTestResult = null, torrServerTestSuccess = null) }
}

fun AdminViewModel.onTorrServerLoginChanged(login: String) {
    updateViewState { it.copy(torrServerLoginInput = login, torrServerTestResult = null, torrServerTestSuccess = null) }
}

fun AdminViewModel.onTorrServerPasswordChanged(password: String) {
    updateViewState {
        it.copy(torrServerPasswordInput = password, torrServerTestResult = null, torrServerTestSuccess = null)
    }
}

fun AdminViewModel.onTorrServerShareChanged(share: Boolean) {
    updateViewState { it.copy(torrServerShareWithUsers = share) }
}

fun AdminViewModel.onTorrServerUseGstChanged(useGst: Boolean) {
    updateViewState { it.copy(torrServerUseGst = useGst) }
}

fun AdminViewModel.saveTmdbSettings(
    updateTmdbSettingsUseCase: UpdateTmdbSettingsUseCase,
    manifestRepository: GlobalManifestRepository,
    appSettingsStorage: AppSettingsStorage
) {
    val state = viewState.value
    saveIntegrationSection(
        setSaving = { current -> current.copy(isTmdbSaving = true, error = null, successMessage = null) },
        onDone = { current, successMsg, errorMsg ->
            current.copy(isTmdbSaving = false, successMessage = successMsg, error = errorMsg)
        },
        onAfterSave = {
            manifestRepository.refreshManifest()
            appSettingsStorage.notifySettingsChanged()
        }
    ) {
        updateTmdbSettingsUseCase(
            UpdateTmdbSettingsRequest(
                token = state.tmdbReadTokenInput,
                shareWithUsers = state.tmdbShareWithUsers
            )
        )
    }
}

fun AdminViewModel.saveTorrServerSettings(
    updateTorrServerSettingsUseCase: UpdateTorrServerSettingsUseCase,
    appSettingsStorage: AppSettingsStorage
) {
    val state = viewState.value
    saveIntegrationSection(
        setSaving = { current -> current.copy(isTorrServerSaving = true, error = null, successMessage = null) },
        onDone = { current, successMsg, errorMsg ->
            current.copy(isTorrServerSaving = false, successMessage = successMsg, error = errorMsg)
        },
        onAfterSave = { appSettingsStorage.notifySettingsChanged() }
    ) {
        updateTorrServerSettingsUseCase(
            UpdateTorrServerSettingsRequest(
                host = state.torrServerHostInput,
                login = state.torrServerLoginInput,
                password = state.torrServerPasswordInput,
                shareWithUsers = state.torrServerShareWithUsers,
                useGst = state.torrServerUseGst
            )
        )
    }
}

fun AdminViewModel.testTmdbConnection(
    testTmdbConnectionUseCase: TestTmdbConnectionUseCase
) {
    val token = viewState.value.tmdbReadTokenInput
    testIntegrationConnection(
        isValid = token.isNotBlank(),
        missingInputRes = Res.string.admin_msg_specify_tmdb_token,
        successRes = Res.string.admin_msg_tmdb_success,
        responseErrorFallbackRes = Res.string.admin_msg_tmdb_token_error,
        failureFallbackRes = Res.string.admin_msg_tmdb_test_failed,
        setTesting = { current -> current.copy(isTmdbTesting = true, tmdbTestResult = null, tmdbTestSuccess = null) },
        applyResult = { current, success, message ->
            current.copy(isTmdbTesting = false, tmdbTestSuccess = success, tmdbTestResult = message)
        }
    ) {
        testTmdbConnectionUseCase(ServiceToken(token))
    }
}

fun AdminViewModel.testTorrServerConnection(
    testTorrServerConnectionUseCase: TestTorrServerConnectionUseCase
) {
    val state = viewState.value
    testIntegrationConnection(
        isValid = state.torrServerHostInput.isNotBlank(),
        missingInputRes = Res.string.admin_msg_specify_torrserver_url,
        successRes = Res.string.admin_msg_torrserver_success,
        responseErrorFallbackRes = Res.string.admin_msg_connection_error,
        failureFallbackRes = Res.string.admin_msg_torrserver_test_failed,
        setTesting = { current ->
            current.copy(isTorrServerTesting = true, torrServerTestResult = null, torrServerTestSuccess = null)
        },
        applyResult = { current, success, message ->
            current.copy(isTorrServerTesting = false, torrServerTestSuccess = success, torrServerTestResult = message)
        }
    ) {
        testTorrServerConnectionUseCase(
            host = ServerHost(state.torrServerHostInput),
            login = state.torrServerLoginInput.takeIf { it.isNotBlank() }
                ?.let { OptionalServiceLogin.Present(ServiceLogin(it)) } ?: OptionalServiceLogin.Absent,
            password = state.torrServerPasswordInput.takeIf { it.isNotBlank() }
                ?.let { OptionalPasswordRaw.Present(PasswordRaw(it)) } ?: OptionalPasswordRaw.Absent
        )
    }
}
