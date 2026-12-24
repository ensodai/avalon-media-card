package org.ensodai.avalonmediacard.presentation.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.login_btn_have_account
import avalonmediacard.client.generated.resources.login_btn_no_account
import avalonmediacard.client.generated.resources.login_btn_sign_in
import avalonmediacard.client.generated.resources.login_btn_sign_up
import avalonmediacard.client.generated.resources.login_error_connection
import avalonmediacard.client.generated.resources.login_error_fill_all_fields
import avalonmediacard.client.generated.resources.login_error_generic
import avalonmediacard.client.generated.resources.login_error_server_not_found
import avalonmediacard.client.generated.resources.login_error_ssl
import avalonmediacard.client.generated.resources.login_error_timeout
import avalonmediacard.client.generated.resources.login_field_password
import avalonmediacard.client.generated.resources.login_field_server_url
import avalonmediacard.client.generated.resources.login_field_username
import avalonmediacard.client.generated.resources.login_title_sign_in
import avalonmediacard.client.generated.resources.login_title_sign_up
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.auth.AuthResponse
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private val CONNECTION_KEYWORDS = listOf("ConnectException", "Connection refused", "ECONNREFUSED")
private val HOST_KEYWORDS = listOf("UnknownHostException", "UnresolvedAddressException")
private val TIMEOUT_KEYWORDS = listOf("SocketTimeout", "Timeout")
private val SSL_KEYWORDS = listOf("SSLHandshakeException", "CertPathValidatorException", "Trust anchor")

internal data class AuthErrorStrings(
    val fillFields: String,
    val generic: String,
    val connection: String,
    val serverNotFound: String,
    val timeout: String,
    val ssl: String
)

internal data class LoginFieldValues(
    val username: String,
    val password: String,
    val serverUrl: String
)

internal data class LoginFormCallbacks(
    val onUsernameChange: (String) -> Unit,
    val onPasswordChange: (String) -> Unit,
    val onServerUrlChange: (String) -> Unit,
    val onSubmit: () -> Unit,
    val onToggleMode: () -> Unit
)

@Composable
internal fun rememberAuthErrorStrings(): AuthErrorStrings = AuthErrorStrings(
    fillFields = stringResource(Res.string.login_error_fill_all_fields),
    generic = stringResource(Res.string.login_error_generic),
    connection = stringResource(Res.string.login_error_connection),
    serverNotFound = stringResource(Res.string.login_error_server_not_found),
    timeout = stringResource(Res.string.login_error_timeout),
    ssl = stringResource(Res.string.login_error_ssl)
)

internal fun formatAuthError(throwable: Throwable, strings: AuthErrorStrings): String {
    val message = throwable.message.orEmpty()
    val className = throwable::class.simpleName.orEmpty()
    return when {
        matchesAny(message, className, CONNECTION_KEYWORDS) -> strings.connection
        matchesAny(message, className, HOST_KEYWORDS) -> strings.serverNotFound
        matchesAny(message, className, TIMEOUT_KEYWORDS) -> strings.timeout
        matchesAny(message, className, SSL_KEYWORDS) -> strings.ssl
        message.isNotBlank() -> message
        else -> strings.generic
    }
}

private fun matchesAny(text: String, className: String, keywords: List<String>): Boolean =
    keywords.any { text.contains(it, ignoreCase = true) || className.contains(it, ignoreCase = true) }

internal fun handleAuthResult(
    result: Result<AuthResponse>,
    errorStrings: AuthErrorStrings,
    onLoginSuccess: (AuthResponse) -> Unit,
    onError: (String) -> Unit
) {
    result.fold(
        onSuccess = { authResponse ->
            if (authResponse.success && !authResponse.token.isNullOrBlank()) {
                onLoginSuccess(authResponse)
            } else {
                onError(authResponse.error ?: errorStrings.generic)
            }
        },
        onFailure = { throwable ->
            onError(formatAuthError(throwable, errorStrings))
        }
    )
}

@Composable
internal fun LoginScreenContainer(content: @Composable BoxScope.() -> Unit) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = maxHeight)
                .verticalScroll(scrollState)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
internal fun LoginFormCard(
    isRegisterMode: Boolean,
    isLoading: Boolean,
    error: String?,
    fields: LoginFieldValues,
    callbacks: LoginFormCallbacks
) {
    val titleRes = if (isRegisterMode) Res.string.login_title_sign_up else Res.string.login_title_sign_in
    AvalonCard(
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AvalonTheme.colors.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AvalonText(
                text = stringResource(titleRes),
                style = AvalonTheme.typography.pageTitle,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface
            )
            Spacer(modifier = Modifier.height(24.dp))
            LoginFormFields(fields = fields, callbacks = callbacks)
            if (error != null) {
                Spacer(modifier = Modifier.height(16.dp))
                AvalonText(
                    text = error,
                    color = AvalonTheme.colors.error,
                    style = AvalonTheme.typography.uiLabel
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            LoginFormActions(
                isRegisterMode = isRegisterMode,
                isLoading = isLoading,
                onSubmit = callbacks.onSubmit,
                onToggleMode = callbacks.onToggleMode
            )
        }
    }
}

@Composable
private fun LoginFormFields(
    fields: LoginFieldValues,
    callbacks: LoginFormCallbacks
) {
    val usernameRequester = remember { FocusRequester() }
    val passwordRequester = remember { FocusRequester() }
    val serverUrlRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { usernameRequester.safeRequestFocus().let { } }

    LoginInputField(
        value = fields.username,
        onValueChange = callbacks.onUsernameChange,
        placeholder = stringResource(Res.string.login_field_username),
        icon = Lucide.User,
        focusRequester = usernameRequester,
        imeAction = ImeAction.Next,
        keyboardActions = KeyboardActions(onNext = { passwordRequester.safeRequestFocus().let { } })
    )
    Spacer(modifier = Modifier.height(16.dp))
    LoginInputField(
        value = fields.password,
        onValueChange = callbacks.onPasswordChange,
        placeholder = stringResource(Res.string.login_field_password),
        icon = Lucide.Lock,
        isPassword = true,
        focusRequester = passwordRequester,
        imeAction = ImeAction.Next,
        keyboardActions = KeyboardActions(onNext = { serverUrlRequester.safeRequestFocus().let { } })
    )
    Spacer(modifier = Modifier.height(16.dp))
    LoginInputField(
        value = fields.serverUrl,
        onValueChange = callbacks.onServerUrlChange,
        placeholder = stringResource(Res.string.login_field_server_url),
        icon = Lucide.Globe,
        focusRequester = serverUrlRequester,
        imeAction = ImeAction.Done,
        keyboardActions = KeyboardActions(onDone = { callbacks.onSubmit() })
    )
}

@Composable
private fun LoginInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    focusRequester: FocusRequester,
    imeAction: ImeAction,
    keyboardActions: KeyboardActions,
    isPassword: Boolean = false
) {
    val keyboardOptions = if (isPassword) {
        KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction)
    } else {
        KeyboardOptions(imeAction = imeAction)
    }
    AvalonTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        isPassword = isPassword,
        focusRequester = focusRequester,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        leadingIcon = {
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                tint = AvalonTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun LoginFormActions(
    isRegisterMode: Boolean,
    isLoading: Boolean,
    onSubmit: () -> Unit,
    onToggleMode: () -> Unit
) {
    val submitRes = if (isRegisterMode) Res.string.login_btn_sign_up else Res.string.login_btn_sign_in
    val toggleRes = if (isRegisterMode) Res.string.login_btn_have_account else Res.string.login_btn_no_account
    AvalonButton(
        text = stringResource(submitRes),
        onClick = onSubmit,
        variant = AvalonButtonVariant.Primary,
        isLoading = isLoading,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(16.dp))
    AvalonButton(
        text = stringResource(toggleRes),
        onClick = onToggleMode,
        variant = AvalonButtonVariant.Ghost,
        enabled = !isLoading,
        modifier = Modifier.fillMaxWidth()
    )
}
