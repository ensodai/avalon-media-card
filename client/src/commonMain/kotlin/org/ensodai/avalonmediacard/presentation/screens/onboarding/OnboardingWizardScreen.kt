package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.onboarding_step_indicator_fmt
import avalonmediacard.client.generated.resources.onboarding_wizard_title
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy.TmdbProxyDialog
import org.ensodai.avalonmediacard.presentation.screens.login.LoginScreenContainer
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val WIZARD_MAX_WIDTH_DP = 560
private const val CARD_PADDING_DP = 28
private const val STEP_BAR_HEIGHT_DP = 4
private const val STEP_BAR_GAP_DP = 8
private const val HEADER_BOTTOM_SPACE_DP = 24
private const val PROGRESS_TOP_SPACE_DP = 12

@Composable
fun OnboardingWizardScreen(
    onFinishOnboarding: () -> Unit,
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()

    LoginScreenContainer {
        AvalonCard(
            modifier = Modifier.widthIn(max = WIZARD_MAX_WIDTH_DP.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AvalonTheme.colors.surface)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(CARD_PADDING_DP.dp)) {
                WizardHeader(step = state.step)
                Spacer(modifier = Modifier.height(HEADER_BOTTOM_SPACE_DP.dp))
                WizardStepBody(
                    state = state,
                    viewModel = viewModel,
                    onFinishOnboarding = onFinishOnboarding
                )
            }
        }
    }

    TmdbProxyDialog(
        state = state.tmdbForm.proxyEditor,
        actions = viewModel.tmdbProxyActions
    )
}

@Composable
private fun WizardHeader(step: OnboardingStep) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.onboarding_wizard_title),
            style = AvalonTheme.typography.uiLabel,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary
        )
        AvalonText(
            text = stringResource(Res.string.onboarding_step_indicator_fmt, step.index, OnboardingStep.TOTAL_STEPS),
            style = AvalonTheme.typography.microCaption,
            color = colors.accentPrimary
        )
    }
    Spacer(modifier = Modifier.height(PROGRESS_TOP_SPACE_DP.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(STEP_BAR_GAP_DP.dp)
    ) {
        for (idx in 1..OnboardingStep.TOTAL_STEPS) {
            val barColor = if (idx <= step.index) colors.accentPrimary else colors.borderSubtle
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(STEP_BAR_HEIGHT_DP.dp)
                    .clip(AvalonTheme.shapes.media)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun WizardStepBody(
    state: OnboardingViewState,
    viewModel: OnboardingViewModel,
    onFinishOnboarding: () -> Unit
) {
    when (state.step) {
        OnboardingStep.CreateAdmin -> OnboardingStepAdmin(
            form = state.adminForm,
            onServerUrlChange = { viewModel.updateAdminField(serverUrl = it) },
            onUsernameChange = { viewModel.updateAdminField(username = it) },
            onPasswordChange = { viewModel.updateAdminField(password = it) },
            onConfirmPasswordChange = { viewModel.updateAdminField(confirmPassword = it) },
            onSubmit = viewModel::submitInitialAdmin
        )
        OnboardingStep.ConfigureTmdb -> OnboardingStepTmdb(
            form = state.tmdbForm,
            onTokenChange = { viewModel.updateTmdbForm(token = it) },
            onShareChange = { viewModel.updateTmdbForm(share = it) },
            onCheckConnection = viewModel::checkTmdbConnection,
            onConfigureProxy = viewModel.tmdbProxyActions.onOpenDialog,
            onSkip = viewModel::skipTmdbStep,
            onSaveAndContinue = viewModel::saveTmdbAndContinue
        )
        OnboardingStep.ConfigureSources -> OnboardingStepSources(
            form = state.sourcesForm,
            onHostChange = { viewModel.updateSourcesForm(host = it) },
            onLoginChange = { viewModel.updateSourcesForm(login = it) },
            onPasswordChange = { viewModel.updateSourcesForm(password = it) },
            onTestConnection = viewModel::testTorrServerConnection,
            onSkip = viewModel::skipSourcesStep,
            onSaveAndContinue = viewModel::saveSourcesAndContinue
        )
        OnboardingStep.Completed -> OnboardingStepComplete(
            serverUrl = state.adminForm.serverUrl,
            tmdbStatus = state.tmdbCompletion,
            torrServerStatus = state.torrServerCompletion,
            onOpenCatalog = onFinishOnboarding
        )
    }
}
