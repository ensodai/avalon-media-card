package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.onboarding_btn_save_continue
import avalonmediacard.client.generated.resources.onboarding_btn_skip
import avalonmediacard.client.generated.resources.onboarding_step_tmdb_desc
import avalonmediacard.client.generated.resources.onboarding_step_tmdb_title
import avalonmediacard.client.generated.resources.onboarding_tmdb_btn_check
import avalonmediacard.client.generated.resources.onboarding_tmdb_btn_checking
import avalonmediacard.client.generated.resources.onboarding_tmdb_err_empty
import avalonmediacard.client.generated.resources.onboarding_tmdb_err_network
import avalonmediacard.client.generated.resources.onboarding_tmdb_err_unauthorized
import avalonmediacard.client.generated.resources.onboarding_tmdb_err_unexpected
import avalonmediacard.client.generated.resources.onboarding_tmdb_err_v3_key
import avalonmediacard.client.generated.resources.onboarding_tmdb_field_token
import avalonmediacard.client.generated.resources.onboarding_tmdb_guide_step1
import avalonmediacard.client.generated.resources.onboarding_tmdb_guide_step2
import avalonmediacard.client.generated.resources.onboarding_tmdb_guide_step3
import avalonmediacard.client.generated.resources.onboarding_tmdb_open_portal
import avalonmediacard.client.generated.resources.onboarding_tmdb_proxy_hint
import avalonmediacard.client.generated.resources.onboarding_tmdb_share_label
import avalonmediacard.client.generated.resources.onboarding_tmdb_status_ok
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionFailureReason
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy.TmdbProxyStatusRow
import org.jetbrains.compose.resources.stringResource

private const val TMDB_API_SETTINGS_URL = "https://www.themoviedb.org/settings/api"
private const val TITLE_GAP_DP = 8
private const val SECTION_GAP_DP = 16
private const val GUIDE_PADDING_DP = 16
private const val GUIDE_ITEM_GAP_DP = 6
private const val ACTION_GAP_DP = 12

@Composable
internal fun OnboardingStepTmdb(
    form: OnboardingTmdbForm,
    onTokenChange: (String) -> Unit,
    onShareChange: (Boolean) -> Unit,
    onCheckConnection: () -> Unit,
    onConfigureProxy: () -> Unit,
    onSkip: () -> Unit,
    onSaveAndContinue: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonText(
        text = stringResource(Res.string.onboarding_step_tmdb_title),
        style = AvalonTheme.typography.sectionTitle,
        fontWeight = FontWeight.Bold,
        color = colors.textPrimary
    )
    Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
    AvalonText(
        text = stringResource(Res.string.onboarding_step_tmdb_desc),
        style = AvalonTheme.typography.bodySynopsis,
        color = colors.textSecondary
    )
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))

    TmdbGuideCard()
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))

    AvalonTextField(
        value = form.tokenInput,
        onValueChange = onTokenChange,
        placeholder = stringResource(Res.string.onboarding_tmdb_field_token),
        enabled = !form.isSaving,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(ACTION_GAP_DP.dp))
    TmdbShareRow(shareWithUsers = form.shareWithUsers, onShareChange = onShareChange)
    Spacer(modifier = Modifier.height(ACTION_GAP_DP.dp))

    TmdbCheckControls(
        form = form,
        onCheckConnection = onCheckConnection,
        onConfigureProxy = onConfigureProxy
    )
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))

    TmdbFooterActions(
        isSaving = form.isSaving,
        hasToken = form.tokenInput.isNotBlank(),
        onSkip = onSkip,
        onSaveAndContinue = onSaveAndContinue
    )
}

@Composable
private fun TmdbGuideCard() {
    val colors = AvalonTheme.colors
    val uriHandler = LocalUriHandler.current
    OnboardingElevatedBox(padding = GUIDE_PADDING_DP.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(GUIDE_ITEM_GAP_DP.dp)) {
            AvalonText(
                text = stringResource(Res.string.onboarding_tmdb_guide_step1),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
            AvalonText(
                text = stringResource(Res.string.onboarding_tmdb_guide_step2),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
            AvalonText(
                text = stringResource(Res.string.onboarding_tmdb_guide_step3),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(GUIDE_ITEM_GAP_DP.dp))
            AvalonButton(
                text = stringResource(Res.string.onboarding_tmdb_open_portal),
                onClick = { uriHandler.openUri(TMDB_API_SETTINGS_URL) },
                variant = AvalonButtonVariant.Secondary,
                size = AvalonButtonSize.Compact
            )
        }
    }
}

@Composable
private fun TmdbShareRow(shareWithUsers: Boolean, onShareChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.onboarding_tmdb_share_label),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        AvalonSwitch(checked = shareWithUsers, onCheckedChange = onShareChange)
    }
}

@Composable
private fun TmdbCheckControls(
    form: OnboardingTmdbForm,
    onCheckConnection: () -> Unit,
    onConfigureProxy: () -> Unit
) {
    val isChecking = form.checkState is TmdbCheckState.Checking
    AvalonButton(
        text = stringResource(
            if (isChecking) Res.string.onboarding_tmdb_btn_checking else Res.string.onboarding_tmdb_btn_check
        ),
        onClick = onCheckConnection,
        variant = AvalonButtonVariant.Secondary,
        enabled = !isChecking && !form.isSaving,
        isLoading = isChecking,
        modifier = Modifier.fillMaxWidth()
    )
    TmdbStatusMessage(checkState = form.checkState)

    val highlightProxy = form.checkState is TmdbCheckState.Failed &&
        form.checkState.reason == TmdbConnectionFailureReason.NETWORK_UNREACHABLE
    Spacer(modifier = Modifier.height(ACTION_GAP_DP.dp))
    if (highlightProxy) {
        AvalonText(
            text = stringResource(Res.string.onboarding_tmdb_proxy_hint),
            style = AvalonTheme.typography.microCaption,
            color = AvalonTheme.colors.accentPrimary
        )
        Spacer(modifier = Modifier.height(GUIDE_ITEM_GAP_DP.dp))
    }
    TmdbProxyStatusRow(
        savedSetting = form.proxyEditor.savedSetting,
        onConfigureClick = onConfigureProxy
    )
}

@Composable
private fun TmdbStatusMessage(checkState: TmdbCheckState) {
    val colors = AvalonTheme.colors
    val (text, color) = when (checkState) {
        TmdbCheckState.Idle, TmdbCheckState.Checking -> return
        TmdbCheckState.Connected -> stringResource(Res.string.onboarding_tmdb_status_ok) to colors.statusLive
        is TmdbCheckState.TransportError -> checkState.message to colors.statusDanger
        is TmdbCheckState.Failed -> resolveTmdbFailureText(checkState.reason) to colors.statusDanger
    }
    Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
    AvalonText(text = text, style = AvalonTheme.typography.uiLabel, color = color)
}

@Composable
private fun resolveTmdbFailureText(reason: TmdbConnectionFailureReason): String = when (reason) {
    TmdbConnectionFailureReason.EMPTY_TOKEN -> stringResource(Res.string.onboarding_tmdb_err_empty)
    TmdbConnectionFailureReason.LOOKS_LIKE_V3_API_KEY -> stringResource(Res.string.onboarding_tmdb_err_v3_key)
    TmdbConnectionFailureReason.UNAUTHORIZED -> stringResource(Res.string.onboarding_tmdb_err_unauthorized)
    TmdbConnectionFailureReason.NETWORK_UNREACHABLE -> stringResource(Res.string.onboarding_tmdb_err_network)
    TmdbConnectionFailureReason.UNEXPECTED_ERROR -> stringResource(Res.string.onboarding_tmdb_err_unexpected)
}

@Composable
private fun TmdbFooterActions(
    isSaving: Boolean,
    hasToken: Boolean,
    onSkip: () -> Unit,
    onSaveAndContinue: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ACTION_GAP_DP.dp)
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
            enabled = !isSaving && hasToken,
            isLoading = isSaving,
            modifier = Modifier.weight(1f)
        )
    }
}
