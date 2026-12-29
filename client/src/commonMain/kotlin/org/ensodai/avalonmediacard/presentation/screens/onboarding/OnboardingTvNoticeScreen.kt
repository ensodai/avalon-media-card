package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.onboarding_tv_btn_recheck
import avalonmediacard.client.generated.resources.onboarding_tv_desc
import avalonmediacard.client.generated.resources.onboarding_tv_title
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.login.LoginScreenContainer
import org.jetbrains.compose.resources.stringResource

private const val TV_CARD_MAX_WIDTH_DP = 640
private const val TV_CARD_PADDING_DP = 32
private const val TITLE_GAP_DP = 12
private const val SECTION_GAP_DP = 24
private const val ADDRESS_PADDING_DP = 20

@Composable
fun OnboardingTvNoticeScreen(
    serverUrl: String,
    isChecking: Boolean,
    onRecheck: () -> Unit
) {
    val recheckFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        recheckFocus.safeRequestFocus().let { }
    }

    LoginScreenContainer {
        AvalonCard(
            modifier = Modifier.widthIn(max = TV_CARD_MAX_WIDTH_DP.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AvalonTheme.colors.surface)
        ) {
            TvNoticeCardBody(
                serverUrl = serverUrl,
                isChecking = isChecking,
                recheckFocus = recheckFocus,
                onRecheck = onRecheck
            )
        }
    }
}

@Composable
private fun TvNoticeCardBody(
    serverUrl: String,
    isChecking: Boolean,
    recheckFocus: FocusRequester,
    onRecheck: () -> Unit
) {
    val colors = AvalonTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(TV_CARD_PADDING_DP.dp)) {
        AvalonText(
            text = stringResource(Res.string.onboarding_tv_title),
            style = AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
        AvalonText(
            text = stringResource(Res.string.onboarding_tv_desc),
            style = AvalonTheme.typography.bodySynopsis,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))
        OnboardingAddressBox(
            serverUrl = serverUrl,
            textStyle = AvalonTheme.typography.kpiTile,
            fontWeight = FontWeight.Bold,
            padding = ADDRESS_PADDING_DP.dp
        )
        Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))
        AvalonButton(
            text = stringResource(Res.string.onboarding_tv_btn_recheck),
            onClick = onRecheck,
            variant = AvalonButtonVariant.Primary,
            enabled = !isChecking,
            isLoading = isChecking,
            modifier = Modifier.fillMaxWidth().focusRequester(recheckFocus)
        )
    }
}
