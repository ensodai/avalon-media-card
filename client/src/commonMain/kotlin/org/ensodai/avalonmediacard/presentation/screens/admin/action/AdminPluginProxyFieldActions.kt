package org.ensodai.avalonmediacard.presentation.screens.admin.action

import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel

private const val MAX_PORT_DIGITS = 5

fun AdminViewModel.onEditProxyEnabledChanged(enabled: Boolean) {
    updateViewState { it.copy(editProxyEnabled = enabled) }
}

fun AdminViewModel.onEditProxyTypeChanged(type: ProxyType) {
    updateViewState { it.copy(editProxyType = type) }
}

fun AdminViewModel.onEditProxyHostChanged(host: String) {
    updateViewState { it.copy(editProxyHost = host, pluginProxyTestResult = null, pluginProxyTestSuccess = null) }
}

fun AdminViewModel.onEditProxyPortChanged(port: String) {
    val sanitized = port.filter { it.isDigit() }.take(MAX_PORT_DIGITS)
    updateViewState { it.copy(editProxyPort = sanitized, pluginProxyTestResult = null, pluginProxyTestSuccess = null) }
}

fun AdminViewModel.onEditProxyUsernameChanged(username: String) {
    updateViewState { it.copy(editProxyUsername = username) }
}

fun AdminViewModel.onEditProxyPasswordChanged(password: String) {
    updateViewState { it.copy(editProxyPassword = password) }
}
