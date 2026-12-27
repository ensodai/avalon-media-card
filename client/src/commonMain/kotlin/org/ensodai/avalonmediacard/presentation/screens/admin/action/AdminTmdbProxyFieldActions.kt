package org.ensodai.avalonmediacard.presentation.screens.admin.action

import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyEditorState
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyFormState

data class TmdbProxyFieldActions(
    val onEnabledChanged: (Boolean) -> Unit,
    val onTypeChanged: (ProxyType) -> Unit,
    val onHostChanged: (String) -> Unit,
    val onPortChanged: (String) -> Unit,
    val onUsernameChanged: (String) -> Unit,
    val onPasswordChanged: (String) -> Unit
)

data class TmdbProxyScopeActions(
    val onProxyApiChanged: (Boolean) -> Unit,
    val onProxyImagesChanged: (Boolean) -> Unit
)

fun AdminViewModel.onTmdbProxyEnabledChanged(enabled: Boolean) {
    updateTmdbProxyForm { it.copy(isEnabled = enabled) }
}

fun AdminViewModel.onTmdbProxyTypeChanged(type: ProxyType) {
    updateTmdbProxyForm { it.copy(type = type) }
}

fun AdminViewModel.onTmdbProxyHostChanged(host: String) {
    updateTmdbProxyForm { it.copy(host = host) }
}

fun AdminViewModel.onTmdbProxyPortChanged(port: String) {
    updateTmdbProxyForm { it.copy(port = port.filter { ch -> ch.isDigit() }) }
}

fun AdminViewModel.onTmdbProxyUsernameChanged(username: String) {
    updateTmdbProxyForm { it.copy(username = username) }
}

fun AdminViewModel.onTmdbProxyPasswordChanged(password: String) {
    updateTmdbProxyForm { it.copy(password = password) }
}

fun AdminViewModel.onTmdbProxyApiChanged(enabled: Boolean) {
    updateTmdbProxyEditor {
        it.copy(
            scope = it.scope.copy(proxyApi = enabled),
            status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
        )
    }
}

fun AdminViewModel.onTmdbProxyImagesChanged(enabled: Boolean) {
    updateTmdbProxyEditor {
        it.copy(
            scope = it.scope.copy(proxyImages = enabled),
            status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
        )
    }
}

internal fun AdminViewModel.updateTmdbProxyEditor(
    transform: (TmdbProxyEditorState) -> TmdbProxyEditorState
) {
    updateViewState { it.copy(tmdbProxy = transform(it.tmdbProxy)) }
}

private fun AdminViewModel.updateTmdbProxyForm(
    transform: (TmdbProxyFormState) -> TmdbProxyFormState
) {
    updateTmdbProxyEditor {
        it.copy(
            form = transform(it.form),
            status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
        )
    }
}
