package org.ensodai.avalonmediacard.presentation.screens.admin.action

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_error_fmt
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_required
import avalonmediacard.client.generated.resources.admin_plugin_proxy_network_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_save_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_save_success
import avalonmediacard.client.generated.resources.admin_plugin_proxy_test_failed
import avalonmediacard.client.generated.resources.admin_plugin_proxy_test_success
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_load_error
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_required
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.TestTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbProxyRequest
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTmdbProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyEditorState
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyFormState
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyScopeState
import org.jetbrains.compose.resources.getString

private const val DEFAULT_TMDB_PROXY_PORT = 8080

data class TmdbProxyActions(
    val onOpenDialog: () -> Unit,
    val onCloseDialog: () -> Unit,
    val onTest: () -> Unit,
    val onSave: () -> Unit,
    val fields: TmdbProxyFieldActions,
    val scope: TmdbProxyScopeActions
)

fun AdminViewModel.loadTmdbProxySummary(getTmdbProxySettingUseCase: GetTmdbProxySettingUseCase) {
    viewModelScope.launch {
        getTmdbProxySettingUseCase().onSuccess { setting ->
            updateTmdbProxyEditor { it.copy(savedSetting = setting) }
        }
    }
}

fun AdminViewModel.openTmdbProxyDialog(getTmdbProxySettingUseCase: GetTmdbProxySettingUseCase) {
    updateTmdbProxyEditor {
        it.copy(
            isDialogOpen = true,
            isLoading = true,
            status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
        )
    }
    viewModelScope.launch {
        getTmdbProxySettingUseCase().fold(
            onSuccess = { setting ->
                updateTmdbProxyEditor { it.copy(isLoading = false).applyLoadedSetting(setting) }
            },
            onFailure = { err ->
                val errorMsg = getString(Res.string.admin_tmdb_proxy_load_error, err.message.orEmpty())
                updateTmdbProxyEditor { it.copy(isLoading = false, status = it.status.copy(saveResult = errorMsg)) }
            }
        )
    }
}

fun AdminViewModel.closeTmdbProxyDialog() {
    updateTmdbProxyEditor { it.copy(isDialogOpen = false) }
}

fun AdminViewModel.testTmdbProxy(testTmdbProxyUseCase: TestTmdbProxyUseCase) {
    val proxy = viewState.value.tmdbProxy
    val host = proxy.form.host.trim()
    if (host.isBlank() || !proxy.scope.hasSelectedScope) {
        viewModelScope.launch {
            val msgRes = if (host.isBlank()) {
                Res.string.admin_plugin_proxy_host_required
            } else {
                Res.string.admin_tmdb_proxy_scope_required
            }
            val msg = getString(msgRes)
            updateTmdbProxyEditor {
                it.copy(status = it.status.copy(isTesting = false, testSuccess = false, testResult = msg))
            }
        }
        return
    }

    val request = TestTmdbProxyRequest(
        type = proxy.form.type,
        host = host,
        port = proxy.form.port.toIntOrNull() ?: DEFAULT_TMDB_PROXY_PORT,
        username = proxy.form.username.takeIf { it.isNotBlank() },
        password = proxy.form.password.takeIf { it.isNotBlank() },
        proxyApi = proxy.scope.proxyApi,
        proxyImages = proxy.scope.proxyImages
    )
    updateTmdbProxyEditor { it.copy(status = it.status.copy(isTesting = true, testResult = null, testSuccess = null)) }
    viewModelScope.launch {
        testTmdbProxyUseCase(request).fold(
            onSuccess = { res -> applyTmdbProxyTestSuccess(res.success, res.error) },
            onFailure = { err -> applyTmdbProxyTestFailure(err) }
        )
    }
}

fun AdminViewModel.saveTmdbProxy(
    updateTmdbProxySettingUseCase: UpdateTmdbProxySettingUseCase,
    getTmdbProxySettingUseCase: GetTmdbProxySettingUseCase
) {
    val proxy = viewState.value.tmdbProxy
    if (!proxy.canSave) return

    val request = UpdateTmdbProxyRequest(
        isEnabled = proxy.form.isEnabled,
        type = proxy.form.type,
        host = proxy.form.host.trim(),
        port = proxy.form.port.toIntOrNull() ?: DEFAULT_TMDB_PROXY_PORT,
        username = proxy.form.username.takeIf { it.isNotBlank() },
        password = proxy.form.password.takeIf { it.isNotBlank() },
        proxyApi = proxy.scope.proxyApi,
        proxyImages = proxy.scope.proxyImages
    )
    updateTmdbProxyEditor { it.copy(status = it.status.copy(isSaving = true, saveResult = null)) }
    viewModelScope.launch {
        updateTmdbProxySettingUseCase(request).fold(
            onSuccess = { res ->
                val saveMsg = res.error ?: getString(Res.string.admin_plugin_proxy_save_success)
                val refreshed = getTmdbProxySettingUseCase().getOrNull()
                updateTmdbProxyEditor { current ->
                    val updated = current.copy(status = current.status.copy(isSaving = false, saveResult = saveMsg))
                    refreshed?.let { updated.copy(savedSetting = it) } ?: updated
                }
            },
            onFailure = { err ->
                val saveErrMsg = getString(Res.string.admin_plugin_proxy_save_error, err.message.orEmpty())
                updateTmdbProxyEditor {
                    it.copy(status = it.status.copy(isSaving = false, saveResult = saveErrMsg))
                }
            }
        )
    }
}

private suspend fun AdminViewModel.applyTmdbProxyTestSuccess(success: Boolean, error: String?) {
    val defaultMsg = if (success) {
        getString(Res.string.admin_plugin_proxy_test_success)
    } else {
        getString(Res.string.admin_plugin_proxy_test_failed)
    }
    updateTmdbProxyEditor {
        it.copy(status = it.status.copy(isTesting = false, testSuccess = success, testResult = error ?: defaultMsg))
    }
}

private suspend fun AdminViewModel.applyTmdbProxyTestFailure(err: Throwable) {
    val fallback = getString(Res.string.admin_plugin_proxy_network_error)
    val errorMsg = getString(Res.string.admin_plugin_proxy_error_fmt, err.message ?: fallback)
    updateTmdbProxyEditor {
        it.copy(status = it.status.copy(isTesting = false, testSuccess = false, testResult = errorMsg))
    }
}

private fun TmdbProxyEditorState.applyLoadedSetting(setting: TmdbProxySettingDto): TmdbProxyEditorState =
    copy(
        savedSetting = setting,
        form = TmdbProxyFormState(
            isEnabled = setting.isEnabled,
            type = setting.type,
            host = setting.host,
            port = setting.port.toString(),
            username = setting.username.orEmpty(),
            password = setting.password.orEmpty()
        ),
        scope = TmdbProxyScopeState(
            proxyApi = setting.proxyApi,
            proxyImages = setting.proxyImages
        )
    )
