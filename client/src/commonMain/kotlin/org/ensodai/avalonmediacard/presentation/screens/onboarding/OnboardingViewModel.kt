package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTorrServerSettingsRequest
import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupOutcome
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.model.OptionalPasswordRaw
import org.ensodai.avalonmediacard.domain.model.OptionalServiceLogin
import org.ensodai.avalonmediacard.domain.model.PasswordRaw
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.ensodai.avalonmediacard.domain.model.ServiceLogin
import org.ensodai.avalonmediacard.domain.model.ServiceToken
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTmdbProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTorrServerConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTorrServerSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.onboarding.CreateInitialAdminUseCase
import org.ensodai.avalonmediacard.domain.useCases.onboarding.DiagnoseTmdbConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.onboarding.ResolveInitialServerUrlUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyActions
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class OnboardingViewModel(
    resolveInitialServerUrlUseCase: ResolveInitialServerUrlUseCase,
    private val createInitialAdminUseCase: CreateInitialAdminUseCase,
    private val diagnoseTmdbConnectionUseCase: DiagnoseTmdbConnectionUseCase,
    private val updateTmdbSettingsUseCase: UpdateTmdbSettingsUseCase,
    private val testTorrServerConnectionUseCase: TestTorrServerConnectionUseCase,
    private val updateTorrServerSettingsUseCase: UpdateTorrServerSettingsUseCase,
    private val getTmdbProxySettingUseCase: GetTmdbProxySettingUseCase,
    testTmdbProxyUseCase: TestTmdbProxyUseCase,
    updateTmdbProxySettingUseCase: UpdateTmdbProxySettingUseCase,
    private val manifestRepository: GlobalManifestRepository,
    private val appSettingsStorage: AppSettingsStorage
) : ViewModel() {

    private val _state = MutableStateFlow(
        OnboardingViewState(
            adminForm = OnboardingAdminForm(
                serverUrl = resolveInitialServerUrlUseCase().value
            )
        )
    )
    val state: StateFlow<OnboardingViewState> = _state.asStateFlow()

    private val proxyDelegate = OnboardingProxyDelegate(
        scope = viewModelScope,
        getTmdbProxySettingUseCase = getTmdbProxySettingUseCase,
        testTmdbProxyUseCase = testTmdbProxyUseCase,
        updateTmdbProxySettingUseCase = updateTmdbProxySettingUseCase,
        currentEditor = { _state.value.tmdbForm.proxyEditor },
        updateEditor = { transform ->
            _state.update { current ->
                current.copy(tmdbForm = current.tmdbForm.copy(proxyEditor = transform(current.tmdbForm.proxyEditor)))
            }
        }
    )

    val tmdbProxyActions: TmdbProxyActions = proxyDelegate.buildActions()

    fun updateAdminField(
        serverUrl: String = _state.value.adminForm.serverUrl,
        username: String = _state.value.adminForm.username,
        password: String = _state.value.adminForm.password,
        confirmPassword: String = _state.value.adminForm.confirmPassword
    ) {
        _state.update { current ->
            current.copy(
                adminForm = current.adminForm.copy(
                    serverUrl = serverUrl,
                    username = username,
                    password = password,
                    confirmPassword = confirmPassword,
                    submitState = AdminSubmitState.Idle
                )
            )
        }
    }

    fun submitInitialAdmin() {
        val form = _state.value.adminForm
        val localError = when {
            form.serverUrl.isBlank() || form.username.isBlank() || form.password.isBlank() ->
                AdminSubmitState.EmptyFields
            form.password != form.confirmPassword -> AdminSubmitState.PasswordsMismatch
            else -> null
        }
        if (localError != null) {
            _state.update { it.copy(adminForm = it.adminForm.copy(submitState = localError)) }
            return
        }
        _state.update { it.copy(adminForm = it.adminForm.copy(submitState = AdminSubmitState.Submitting)) }
        viewModelScope.launch {
            createInitialAdminUseCase(
                host = ServerHost(form.serverUrl),
                login = ServiceLogin(form.username),
                password = PasswordRaw(form.password)
            ).fold(
                onSuccess = { outcome -> handleAdminOutcome(outcome) },
                onFailure = { err ->
                    val netError = AdminSubmitState.NetworkError(err.message.orEmpty())
                    _state.update { it.copy(adminForm = it.adminForm.copy(submitState = netError)) }
                }
            )
        }
    }

    fun updateTmdbForm(
        token: String = _state.value.tmdbForm.tokenInput,
        share: Boolean = _state.value.tmdbForm.shareWithUsers
    ) {
        _state.update { current ->
            current.copy(
                tmdbForm = current.tmdbForm.copy(
                    tokenInput = token,
                    shareWithUsers = share,
                    checkState = TmdbCheckState.Idle
                )
            )
        }
    }

    fun checkTmdbConnection() {
        val token = _state.value.tmdbForm.tokenInput
        _state.update { it.copy(tmdbForm = it.tmdbForm.copy(checkState = TmdbCheckState.Checking)) }
        viewModelScope.launch {
            diagnoseTmdbConnectionUseCase(ServiceToken(token)).fold(
                onSuccess = { outcome ->
                    val nextCheck = when (outcome) {
                        TmdbConnectionOutcome.Connected -> TmdbCheckState.Connected
                        is TmdbConnectionOutcome.Failed -> TmdbCheckState.Failed(outcome.reason)
                    }
                    _state.update { it.copy(tmdbForm = it.tmdbForm.copy(checkState = nextCheck)) }
                },
                onFailure = { err ->
                    val checkErr = TmdbCheckState.TransportError(err.message.orEmpty())
                    _state.update { current ->
                        current.copy(tmdbForm = current.tmdbForm.copy(checkState = checkErr))
                    }
                }
            )
        }
    }

    fun saveTmdbAndContinue() {
        val form = _state.value.tmdbForm
        if (form.tokenInput.isBlank()) {
            skipTmdbStep()
            return
        }
        _state.update { it.copy(tmdbForm = it.tmdbForm.copy(isSaving = true)) }
        viewModelScope.launch {
            val request = UpdateTmdbSettingsRequest(
                token = form.tokenInput.trim(),
                shareWithUsers = form.shareWithUsers
            )
            updateTmdbSettingsUseCase(request).fold(
                onSuccess = {
                    manifestRepository.refreshManifest()
                    appSettingsStorage.notifySettingsChanged()
                    _state.update { current ->
                        current.copy(
                            step = OnboardingStep.ConfigureSources,
                            tmdbForm = current.tmdbForm.copy(isSaving = false),
                            tmdbCompletion = SectionCompletionStatus.CONFIGURED
                        )
                    }
                },
                onFailure = { err ->
                    val checkErr = TmdbCheckState.TransportError(err.message.orEmpty())
                    _state.update { current ->
                        current.copy(tmdbForm = current.tmdbForm.copy(isSaving = false, checkState = checkErr))
                    }
                }
            )
        }
    }

    fun skipTmdbStep() {
        _state.update {
            it.copy(step = OnboardingStep.ConfigureSources, tmdbCompletion = SectionCompletionStatus.SKIPPED)
        }
    }

    fun updateSourcesForm(
        host: String = _state.value.sourcesForm.torrServerHost,
        login: String = _state.value.sourcesForm.torrServerLogin,
        password: String = _state.value.sourcesForm.torrServerPassword
    ) {
        _state.update { current ->
            current.copy(
                sourcesForm = current.sourcesForm.copy(
                    torrServerHost = host,
                    torrServerLogin = login,
                    torrServerPassword = password,
                    checkState = TorrServerCheckState.Idle
                )
            )
        }
    }

    fun testTorrServerConnection() {
        val form = _state.value.sourcesForm
        _state.update { it.copy(sourcesForm = it.sourcesForm.copy(checkState = TorrServerCheckState.Checking)) }
        viewModelScope.launch {
            val login = form.torrServerLogin.trim().takeIf { it.isNotBlank() }
                ?.let { OptionalServiceLogin.Present(ServiceLogin(it)) } ?: OptionalServiceLogin.Absent
            val pass = form.torrServerPassword.takeIf { it.isNotBlank() }
                ?.let { OptionalPasswordRaw.Present(PasswordRaw(it)) } ?: OptionalPasswordRaw.Absent
            testTorrServerConnectionUseCase(ServerHost(form.torrServerHost.trim()), login, pass).fold(
                onSuccess = { response ->
                    val next = if (response.success) {
                        TorrServerCheckState.Connected
                    } else {
                        TorrServerCheckState.Failed(response.error.orEmpty())
                    }
                    _state.update { it.copy(sourcesForm = it.sourcesForm.copy(checkState = next)) }
                },
                onFailure = { err ->
                    val failed = TorrServerCheckState.Failed(err.message.orEmpty())
                    _state.update { current ->
                        current.copy(sourcesForm = current.sourcesForm.copy(checkState = failed))
                    }
                }
            )
        }
    }

    fun saveSourcesAndContinue() {
        val form = _state.value.sourcesForm
        if (form.torrServerHost.isBlank()) {
            skipSourcesStep()
            return
        }
        _state.update { it.copy(sourcesForm = it.sourcesForm.copy(isSaving = true)) }
        viewModelScope.launch {
            val request = UpdateTorrServerSettingsRequest(
                host = form.torrServerHost.trim(),
                login = form.torrServerLogin.trim().ifBlank { null },
                password = form.torrServerPassword.ifBlank { null },
                shareWithUsers = true,
                useGst = false
            )
            updateTorrServerSettingsUseCase(request).fold(
                onSuccess = {
                    appSettingsStorage.notifySettingsChanged()
                    _state.update { current ->
                        current.copy(
                            step = OnboardingStep.Completed,
                            sourcesForm = current.sourcesForm.copy(isSaving = false),
                            torrServerCompletion = SectionCompletionStatus.CONFIGURED
                        )
                    }
                },
                onFailure = { err ->
                    val failed = TorrServerCheckState.Failed(err.message.orEmpty())
                    _state.update { current ->
                        current.copy(sourcesForm = current.sourcesForm.copy(isSaving = false, checkState = failed))
                    }
                }
            )
        }
    }

    fun skipSourcesStep() {
        _state.update {
            it.copy(step = OnboardingStep.Completed, torrServerCompletion = SectionCompletionStatus.SKIPPED)
        }
    }

    private fun handleAdminOutcome(outcome: InitialAdminSetupOutcome) {
        when (outcome) {
            is InitialAdminSetupOutcome.Created -> {
                _state.update {
                    it.copy(
                        step = OnboardingStep.ConfigureTmdb,
                        adminForm = it.adminForm.copy(submitState = AdminSubmitState.Idle)
                    )
                }
                viewModelScope.launch {
                    getTmdbProxySettingUseCase().onSuccess { setting ->
                        _state.update { current ->
                            current.copy(
                                tmdbForm = current.tmdbForm.copy(
                                    proxyEditor = current.tmdbForm.proxyEditor.copy(savedSetting = setting)
                                )
                            )
                        }
                    }
                }
            }
            is InitialAdminSetupOutcome.Rejected -> {
                _state.update {
                    it.copy(adminForm = it.adminForm.copy(submitState = AdminSubmitState.Rejected(outcome.reason)))
                }
            }
        }
    }
}
