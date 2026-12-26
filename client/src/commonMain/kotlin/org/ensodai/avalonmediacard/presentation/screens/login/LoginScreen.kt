package org.ensodai.avalonmediacard.presentation.screens.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.auth.AuthResponse
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching

@Composable
fun LoginScreen(
    initialServerUrl: String,
    onLoginSuccess: (AuthResponse) -> Unit,
    onLoginClick: suspend (String, String, String) -> Result<AuthResponse>,
    onRegisterClick: suspend (String, String, String) -> Result<AuthResponse>
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf(initialServerUrl) }
    var error by remember { mutableStateOf<String?>(null) }
    var isRegisterMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val errorStrings = rememberAuthErrorStrings()
    val fields = LoginFieldValues(username = username, password = password, serverUrl = serverUrl)
    val submitCallbacks = AuthSubmitCallbacks(
        onLoadingChange = { isLoading = it },
        onErrorChange = { error = it },
        onLoginSuccess = onLoginSuccess
    )
    val callbacks = LoginFormCallbacks(
        onUsernameChange = { username = it; error = null },
        onPasswordChange = { password = it; error = null },
        onServerUrlChange = { serverUrl = it; error = null },
        onToggleMode = { isRegisterMode = !isRegisterMode; error = null },
        onSubmit = {
            if (username.isBlank() || password.isBlank() || serverUrl.isBlank()) {
                error = errorStrings.fillFields
            } else {
                val action = if (isRegisterMode) onRegisterClick else onLoginClick
                launchAuthSubmit(scope, fields, action, errorStrings, submitCallbacks)
            }
        }
    )

    LoginScreenContainer {
        LoginFormCard(isRegisterMode, isLoading, error, fields, callbacks)
    }
}

private data class AuthSubmitCallbacks(
    val onLoadingChange: (Boolean) -> Unit,
    val onErrorChange: (String?) -> Unit,
    val onLoginSuccess: (AuthResponse) -> Unit
)

private fun launchAuthSubmit(
    scope: CoroutineScope,
    fields: LoginFieldValues,
    authAction: suspend (String, String, String) -> Result<AuthResponse>,
    errorStrings: AuthErrorStrings,
    callbacks: AuthSubmitCallbacks
) {
    scope.launch {
        callbacks.onLoadingChange(true)
        callbacks.onErrorChange(null)
        try {
            suspendRunCatching {
                val result = authAction(fields.username.trim(), fields.password, fields.serverUrl.trim())
                handleAuthResult(result, errorStrings, callbacks.onLoginSuccess) { err ->
                    callbacks.onErrorChange(err)
                }
            }.onFailure { e ->
                callbacks.onErrorChange(formatAuthError(e, errorStrings))
            }
        } finally {
            callbacks.onLoadingChange(false)
        }
    }
}
