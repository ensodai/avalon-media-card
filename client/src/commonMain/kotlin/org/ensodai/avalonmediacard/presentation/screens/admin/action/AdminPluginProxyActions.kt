package org.ensodai.avalonmediacard.presentation.screens.admin.action

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_error_fmt
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_required
import avalonmediacard.client.generated.resources.admin_plugin_proxy_load_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_network_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_save_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_save_success
import avalonmediacard.client.generated.resources.admin_plugin_proxy_test_failed
import avalonmediacard.client.generated.resources.admin_plugin_proxy_test_success
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.common.PluginId
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetPluginProxySettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestPluginProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdatePluginProxySettingUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.getString

private const val DEFAULT_PROXY_PORT = 8080

fun AdminViewModel.openPluginProxiesDialog(getPluginProxySettingsUseCase: GetPluginProxySettingsUseCase) {
    updateViewState {
        it.copy(
            isPluginProxiesDialogOpen = true,
            isPluginProxiesLoading = true,
            pluginProxyTestResult = null,
            pluginProxyTestSuccess = null,
            pluginProxySaveResult = null
        )
    }
    viewModelScope.launch {
        getPluginProxySettingsUseCase().fold(
            onSuccess = { settings ->
                val currentEditingId = viewState.value.editingPluginId
                val targetPlugin = settings.find { it.pluginId.value == currentEditingId } ?: settings.firstOrNull()
                updateViewState {
                    it.copy(isPluginProxiesLoading = false, pluginProxySettings = settings)
                        .withProxyFields(targetPlugin, targetPlugin?.pluginId?.value)
                }
            },
            onFailure = { err ->
                val errorMsg = getString(Res.string.admin_plugin_proxy_load_error, err.message.orEmpty())
                updateViewState {
                    it.copy(
                        isPluginProxiesLoading = false,
                        pluginProxySaveResult = errorMsg
                    )
                }
            }
        )
    }
}

fun AdminViewModel.closePluginProxiesDialog() {
    updateViewState { it.copy(isPluginProxiesDialogOpen = false) }
}

fun AdminViewModel.selectPluginForEdit(pluginId: String) {
    val setting = viewState.value.pluginProxySettings.find { it.pluginId.value == pluginId }
    updateViewState {
        it.withProxyFields(setting, pluginId).copy(
            pluginProxyTestResult = null,
            pluginProxyTestSuccess = null,
            pluginProxySaveResult = null
        )
    }
}

private fun AdminViewState.withProxyFields(
    setting: PluginProxySettingDto?,
    selectedPluginId: String?
): AdminViewState = copy(
    editingPluginId = selectedPluginId,
    editProxyEnabled = setting?.isEnabled ?: false,
    editProxyType = setting?.type ?: ProxyType.HTTP,
    editProxyHost = setting?.host.orEmpty(),
    editProxyPort = (setting?.port ?: DEFAULT_PROXY_PORT).toString(),
    editProxyUsername = setting?.username.orEmpty(),
    editProxyPassword = setting?.password.orEmpty()
)

fun AdminViewModel.testPluginProxy(testPluginProxyUseCase: TestPluginProxyUseCase) {
    val state = viewState.value
    val host = state.editProxyHost.trim()
    if (host.isBlank()) {
        viewModelScope.launch {
            val hostRequiredMsg = getString(Res.string.admin_plugin_proxy_host_required)
            updateViewState {
                it.copy(
                    isPluginProxyTesting = false,
                    pluginProxyTestSuccess = false,
                    pluginProxyTestResult = hostRequiredMsg
                )
            }
        }
        return
    }

    val request = TestPluginProxyRequest(
        type = state.editProxyType,
        host = host,
        port = state.editProxyPort.toIntOrNull() ?: DEFAULT_PROXY_PORT,
        username = state.editProxyUsername.takeIf { it.isNotBlank() },
        password = state.editProxyPassword.takeIf { it.isNotBlank() }
    )
    updateViewState {
        it.copy(isPluginProxyTesting = true, pluginProxyTestResult = null, pluginProxyTestSuccess = null)
    }
    viewModelScope.launch {
        testPluginProxyUseCase(request).fold(
            onSuccess = { res -> applyProxyTestSuccess(res.success, res.error) },
            onFailure = { err -> applyProxyTestFailure(err) }
        )
    }
}

private suspend fun AdminViewModel.applyProxyTestSuccess(success: Boolean, error: String?) {
    val defaultMsg = if (success) {
        getString(Res.string.admin_plugin_proxy_test_success)
    } else {
        getString(Res.string.admin_plugin_proxy_test_failed)
    }
    updateViewState {
        it.copy(
            isPluginProxyTesting = false,
            pluginProxyTestSuccess = success,
            pluginProxyTestResult = error ?: defaultMsg
        )
    }
}

private suspend fun AdminViewModel.applyProxyTestFailure(err: Throwable) {
    val fallback = getString(Res.string.admin_plugin_proxy_network_error)
    val errorMsg = getString(Res.string.admin_plugin_proxy_error_fmt, err.message ?: fallback)
    updateViewState {
        it.copy(
            isPluginProxyTesting = false,
            pluginProxyTestSuccess = false,
            pluginProxyTestResult = errorMsg
        )
    }
}

fun AdminViewModel.savePluginProxy(
    updatePluginProxySettingUseCase: UpdatePluginProxySettingUseCase,
    getPluginProxySettingsUseCase: GetPluginProxySettingsUseCase
) {
    val state = viewState.value
    val pluginId = state.editingPluginId ?: return
    val port = state.editProxyPort.toIntOrNull() ?: DEFAULT_PROXY_PORT

    updateViewState { it.copy(isPluginProxySaving = true, pluginProxySaveResult = null) }

    viewModelScope.launch {
        val request = UpdatePluginProxyRequest(
            pluginId = PluginId.of(pluginId),
            isEnabled = state.editProxyEnabled,
            type = state.editProxyType,
            host = state.editProxyHost.trim(),
            port = port,
            username = state.editProxyUsername.takeIf { it.isNotBlank() },
            password = state.editProxyPassword.takeIf { it.isNotBlank() }
        )

        updatePluginProxySettingUseCase(request).fold(
            onSuccess = { res ->
                val saveMsg = res.error ?: getString(Res.string.admin_plugin_proxy_save_success)
                updateViewState {
                    it.copy(
                        isPluginProxySaving = false,
                        pluginProxySaveResult = saveMsg
                    )
                }
                getPluginProxySettingsUseCase().getOrNull()?.let { updatedList ->
                    updateViewState { it.copy(pluginProxySettings = updatedList) }
                }
            },
            onFailure = { err ->
                val saveErrMsg = getString(Res.string.admin_plugin_proxy_save_error, err.message.orEmpty())
                updateViewState {
                    it.copy(
                        isPluginProxySaving = false,
                        pluginProxySaveResult = saveErrMsg
                    )
                }
            }
        )
    }
}
