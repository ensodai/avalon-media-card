package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.onboarding_btn_save_continue
import avalonmediacard.client.generated.resources.onboarding_btn_skip
import avalonmediacard.client.generated.resources.onboarding_step_sources_desc
import avalonmediacard.client.generated.resources.onboarding_step_sources_title
import avalonmediacard.client.generated.resources.onboarding_torrserver_btn_check
import avalonmediacard.client.generated.resources.onboarding_torrserver_host_label
import avalonmediacard.client.generated.resources.onboarding_torrserver_login_label
import avalonmediacard.client.generated.resources.onboarding_torrserver_password_label
import avalonmediacard.client.generated.resources.onboarding_torrserver_status_ok
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val TITLE_GAP_DP = 8
private const val FIELD_GAP_DP = 12
private const val SECTION_GAP_DP = 18

@Composable
internal fun OnboardingStepSources(
    form: OnboardingSourcesForm,
    onHostChange: (String) -> Unit,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSkip: () -> Unit,
    onSaveAndContinue: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonText(
        text = stringResource(Res.string.onboarding_step_sources_title),
        style = AvalonTheme.typography.sectionTitle,
        fontWeight = FontWeight.Bold,
        color = colors.textPrimary
    )
    Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
    AvalonText(
        text = stringResource(Res.string.onboarding_step_sources_desc),
        style = AvalonTheme.typography.bodySynopsis,
        color = colors.textSecondary
    )
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))

    TorrServerFields(
        form = form,
        onHostChange = onHostChange,
        onLoginChange = onLoginChange,
        onPasswordChange = onPasswordChange
    )
    Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))

    TorrServerTestSection(form = form, onTestConnection = onTestConnection)
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))

    SourcesFooterActions(
        isSaving = form.isSaving,
        hasHost = form.torrServerHost.isNotBlank(),
        onSkip = onSkip,
        onSaveAndContinue = onSaveAndContinue
    )
}

@Composable
private fun TorrServerFields(
    form: OnboardingSourcesForm,
    onHostChange: (String) -> Unit,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit
) {
    AvalonTextField(
        value = form.torrServerHost,
        onValueChange = onHostChange,
        placeholder = stringResource(Res.string.onboarding_torrserver_host_label),
        enabled = !form.isSaving,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))
    AvalonTextField(
        value = form.torrServerLogin,
        onValueChange = onLoginChange,
        placeholder = stringResource(Res.string.onboarding_torrserver_login_label),
        enabled = !form.isSaving,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(FIELD_GAP_DP.dp))
    AvalonTextField(
        value = form.torrServerPassword,
        onValueChange = onPasswordChange,
        placeholder = stringResource(Res.string.onboarding_torrserver_password_label),
        isPassword = true,
        enabled = !form.isSaving,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TorrServerTestSection(form: OnboardingSourcesForm, onTestConnection: () -> Unit) {
    val isChecking = form.checkState is TorrServerCheckState.Checking
    AvalonButton(
        text = stringResource(Res.string.onboarding_torrserver_btn_check),
        onClick = onTestConnection,
        variant = AvalonButtonVariant.Secondary,
        enabled = !isChecking && !form.isSaving && form.torrServerHost.isNotBlank(),
        isLoading = isChecking,
        modifier = Modifier.fillMaxWidth()
    )
    val colors = AvalonTheme.colors
    when (val check = form.checkState) {
        TorrServerCheckState.Idle, TorrServerCheckState.Checking -> Unit
        TorrServerCheckState.Connected -> {
            Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
            AvalonText(
                text = stringResource(Res.string.onboarding_torrserver_status_ok),
                style = AvalonTheme.typography.uiLabel,
                color = colors.statusLive
            )
        }
        is TorrServerCheckState.Failed -> {
            Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
            AvalonText(
                text = check.message,
                style = AvalonTheme.typography.uiLabel,
                color = colors.statusDanger
            )
        }
    }
}

@Composable
private fun SourcesFooterActions(
    isSaving: Boolean,
    hasHost: Boolean,
    onSkip: () -> Unit,
    onSaveAndContinue: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FIELD_GAP_DP.dp)
    ) {
        AvalonButton(
            text = stringResource(Res.string.onboarding_btn_skip),
            onClick = onSkip,
            variant = AvalonButtonVariant.Ghost,
            enabled = !isSaving,
            modifier = Modifier.weight(1f)
        )
        AvalonButton(
            text = stringResource(Res.string.onboarding_btn_save_continue),
            onClick = onSaveAndContinue,
            variant = AvalonButtonVariant.Primary,
            enabled = !isSaving && hasHost,
            isLoading = isSaving,
            modifier = Modifier.weight(1f)
        )
    }
}
