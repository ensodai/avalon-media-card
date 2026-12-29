package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.login_error_fill_all_fields
import avalonmediacard.client.generated.resources.login_field_password
import avalonmediacard.client.generated.resources.login_field_server_url
import avalonmediacard.client.generated.resources.login_field_username
import avalonmediacard.client.generated.resources.onboarding_btn_create_admin
import avalonmediacard.client.generated.resources.onboarding_err_already_initialized
import avalonmediacard.client.generated.resources.onboarding_err_password_short
import avalonmediacard.client.generated.resources.onboarding_err_passwords_mismatch
import avalonmediacard.client.generated.resources.onboarding_err_username_short
import avalonmediacard.client.generated.resources.onboarding_err_username_taken
import avalonmediacard.client.generated.resources.onboarding_step_admin_desc
import avalonmediacard.client.generated.resources.onboarding_step_admin_title
import avalonmediacard.client.generated.resources.onboarding_field_confirm_password
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.auth.InitialAdminRejectionReason
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val TITLE_GAP_DP = 8
private const val SECTION_GAP_DP = 20
private const val FIELD_GAP_DP = 14
private const val ICON_SIZE_DP = 18

@Composable
internal fun OnboardingStepAdmin(
    form: OnboardingAdminForm,
    onServerUrlChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val isBusy = form.submitState is AdminSubmitState.Submitting
    AdminStepHeader()
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))
    AdminStepFields(
        form = form,
        isBusy = isBusy,
        onServerUrlChange = onServerUrlChange,
        onUsernameChange = onUsernameChange,
        onPasswordChange = onPasswordChange,
        onConfirmPasswordChange = onConfirmPasswordChange
    )
    val errorText = resolveAdminErrorText(form.submitState)
    if (errorText != null) {
        Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))
        AvalonText(text = errorText, style = AvalonTheme.typography.uiLabel, color = AvalonTheme.colors.statusDanger)
    }
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))
    AvalonButton(
        text = stringResource(Res.string.onboarding_btn_create_admin),
        onClick = onSubmit,
        variant = AvalonButtonVariant.Primary,
        enabled = !isBusy,
        isLoading = isBusy,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AdminStepHeader() {
    val colors = AvalonTheme.colors
    AvalonText(
        text = stringResource(Res.string.onboarding_step_admin_title),
        style = AvalonTheme.typography.sectionTitle,
        fontWeight = FontWeight.Bold,
        color = colors.textPrimary
    )
    Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
    AvalonText(
        text = stringResource(Res.string.onboarding_step_admin_desc),
        style = AvalonTheme.typography.bodySynopsis,
        color = colors.textSecondary
    )
}

@Composable
private fun AdminStepFields(
    form: OnboardingAdminForm,
    isBusy: Boolean,
    onServerUrlChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit
) {
    AdminIconField(
        value = form.serverUrl,
        onValueChange = onServerUrlChange,
        placeholder = stringResource(Res.string.login_field_server_url),
        icon = Lucide.Globe,
        enabled = !isBusy,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
    )
    Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))
    AdminIconField(
        value = form.username,
        onValueChange = onUsernameChange,
        placeholder = stringResource(Res.string.login_field_username),
        icon = Lucide.User,
        enabled = !isBusy,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
    )
    Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))
    AdminIconField(
        value = form.password,
        onValueChange = onPasswordChange,
        placeholder = stringResource(Res.string.login_field_password),
        icon = Lucide.Lock,
        enabled = !isBusy,
        isPassword = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)
    )
    Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))
    AdminIconField(
        value = form.confirmPassword,
        onValueChange = onConfirmPasswordChange,
        placeholder = stringResource(Res.string.onboarding_field_confirm_password),
        icon = Lucide.Lock,
        enabled = !isBusy,
        isPassword = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
    )
}

@Composable
private fun AdminIconField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    isPassword: Boolean = false
) {
    val iconTint = AvalonTheme.colors.textSecondary
    AvalonTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        enabled = enabled,
        isPassword = isPassword,
        leadingIcon = {
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ICON_SIZE_DP.dp),
                tint = iconTint
            )
        },
        keyboardOptions = keyboardOptions,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun resolveAdminErrorText(state: AdminSubmitState): String? = when (state) {
    AdminSubmitState.Idle, AdminSubmitState.Submitting -> null
    AdminSubmitState.EmptyFields -> stringResource(Res.string.login_error_fill_all_fields)
    AdminSubmitState.PasswordsMismatch -> stringResource(Res.string.onboarding_err_passwords_mismatch)
    is AdminSubmitState.NetworkError ->
        state.message.ifBlank { stringResource(Res.string.onboarding_err_already_initialized) }
    is AdminSubmitState.Rejected -> when (state.reason) {
        InitialAdminRejectionReason.ALREADY_INITIALIZED -> stringResource(Res.string.onboarding_err_already_initialized)
        InitialAdminRejectionReason.USERNAME_TOO_SHORT -> stringResource(Res.string.onboarding_err_username_short)
        InitialAdminRejectionReason.PASSWORD_TOO_SHORT -> stringResource(Res.string.onboarding_err_password_short)
        InitialAdminRejectionReason.USERNAME_TAKEN -> stringResource(Res.string.onboarding_err_username_taken)
    }
}
