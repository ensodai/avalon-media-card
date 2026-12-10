package org.ensodai.avalonmediacard.presentation.screens.admin.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.common.PluginId
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetPluginProxySettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestPluginProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdatePluginProxySettingUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel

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
                    it.copy(
                        isPluginProxiesLoading = false,
                        pluginProxySettings = settings,
                        editingPluginId = targetPlugin?.pluginId?.value,
                        editProxyEnabled = targetPlugin?.isEnabled ?: false,
                        editProxyType = targetPlugin?.type ?: ProxyType.HTTP,
                        editProxyHost = targetPlugin?.host ?: "",
                        editProxyPort = (targetPlugin?.port ?: DEFAULT_PROXY_PORT).toString(),
                        editProxyUsername = targetPlugin?.username ?: "",
                        editProxyPassword = targetPlugin?.password ?: ""
                    )
                }
            },
            onFailure = { err ->
                updateViewState {
                    it.copy(
                        isPluginProxiesLoading = false,
                        pluginProxySaveResult = "Ошибка загрузки списка плагинов: ${err.message}"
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
        it.copy(
            editingPluginId = pluginId,
            editProxyEnabled = setting?.isEnabled ?: false,
            editProxyType = setting?.type ?: ProxyType.HTTP,
            editProxyHost = setting?.host ?: "",
            editProxyPort = (setting?.port ?: DEFAULT_PROXY_PORT).toString(),
            editProxyUsername = setting?.username ?: "",
            editProxyPassword = setting?.password ?: "",
            pluginProxyTestResult = null,
            pluginProxyTestSuccess = null,
            pluginProxySaveResult = null
        )
    }
}

fun AdminViewModel.testPluginProxy(testPluginProxyUseCase: TestPluginProxyUseCase) {
    val state = viewState.value
    val host = state.editProxyHost.trim()
    if (host.isBlank()) {
        updateViewState {
            it.copy(
                isPluginProxyTesting = false,
                pluginProxyTestSuccess = false,
                pluginProxyTestResult = "Укажите хост или IP-адрес прокси"
            )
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

private fun AdminViewModel.applyProxyTestSuccess(success: Boolean, error: String?) {
    val defaultMsg = if (success) "Прокси успешно проверен" else "Ошибка подключения"
    updateViewState {
        it.copy(
            isPluginProxyTesting = false,
            pluginProxyTestSuccess = success,
            pluginProxyTestResult = error ?: defaultMsg
        )
    }
}

private fun AdminViewModel.applyProxyTestFailure(err: Throwable) {
    updateViewState {
        it.copy(
            isPluginProxyTesting = false,
            pluginProxyTestSuccess = false,
            pluginProxyTestResult = "Ошибка: ${err.message ?: "Сетевая ошибка"}"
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
                updateViewState {
                    it.copy(
                        isPluginProxySaving = false,
                        pluginProxySaveResult = res.error ?: "Настройки прокси успешно сохранены"
                    )
                }
                getPluginProxySettingsUseCase().getOrNull()?.let { updatedList ->
                    updateViewState { it.copy(pluginProxySettings = updatedList) }
                }
            },
            onFailure = { err ->
                updateViewState {
                    it.copy(
                        isPluginProxySaving = false,
                        pluginProxySaveResult = "Ошибка сохранения: ${err.message}"
                    )
                }
            }
        )
    }
}
