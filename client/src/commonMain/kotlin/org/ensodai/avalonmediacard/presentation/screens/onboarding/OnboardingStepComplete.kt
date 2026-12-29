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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.onboarding_btn_open_catalog
import avalonmediacard.client.generated.resources.onboarding_step_done_desc
import avalonmediacard.client.generated.resources.onboarding_step_done_title
import avalonmediacard.client.generated.resources.onboarding_summary_admin
import avalonmediacard.client.generated.resources.onboarding_summary_configured
import avalonmediacard.client.generated.resources.onboarding_summary_skipped
import avalonmediacard.client.generated.resources.onboarding_summary_tmdb
import avalonmediacard.client.generated.resources.onboarding_summary_torrserver
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val TITLE_GAP_DP = 8
private const val SECTION_GAP_DP = 18
private const val BOX_PADDING_DP = 16
private const val ROW_GAP_DP = 10

@Composable
internal fun OnboardingStepComplete(
    serverUrl: String,
    tmdbStatus: SectionCompletionStatus,
    torrServerStatus: SectionCompletionStatus,
    onOpenCatalog: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonText(
        text = stringResource(Res.string.onboarding_step_done_title),
        style = AvalonTheme.typography.sectionTitle,
        fontWeight = FontWeight.Bold,
        color = colors.textPrimary
    )
    Spacer(modifier = Modifier.height(TITLE_GAP_DP.dp))
    AvalonText(
        text = stringResource(Res.string.onboarding_step_done_desc),
        style = AvalonTheme.typography.bodySynopsis,
        color = colors.textSecondary
    )
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))

    OnboardingAddressBox(
        serverUrl = serverUrl,
        textStyle = AvalonTheme.typography.uiLabel,
        fontWeight = FontWeight.SemiBold,
        padding = BOX_PADDING_DP.dp
    )
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))
    CompletionSummaryList(tmdbStatus = tmdbStatus, torrServerStatus = torrServerStatus)
    Spacer(modifier = Modifier.height(SECTION_GAP_DP.dp))
    AvalonButton(
        text = stringResource(Res.string.onboarding_btn_open_catalog),
        onClick = onOpenCatalog,
        variant = AvalonButtonVariant.Primary,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CompletionSummaryList(
    tmdbStatus: SectionCompletionStatus,
    torrServerStatus: SectionCompletionStatus
) {
    Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp)) {
        SummaryStatusRow(
            label = stringResource(Res.string.onboarding_summary_admin),
            status = SectionCompletionStatus.CONFIGURED
        )
        SummaryStatusRow(
            label = stringResource(Res.string.onboarding_summary_tmdb),
            status = tmdbStatus
        )
        SummaryStatusRow(
            label = stringResource(Res.string.onboarding_summary_torrserver),
            status = torrServerStatus
        )
    }
}

@Composable
private fun SummaryStatusRow(label: String, status: SectionCompletionStatus) {
    val colors = AvalonTheme.colors
    val (statusText, statusColor) = when (status) {
        SectionCompletionStatus.CONFIGURED ->
            stringResource(Res.string.onboarding_summary_configured) to colors.statusLive
        SectionCompletionStatus.SKIPPED ->
            stringResource(Res.string.onboarding_summary_skipped) to colors.textSecondary
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(text = label, style = AvalonTheme.typography.uiLabel, color = colors.textPrimary)
        AvalonText(text = statusText, style = AvalonTheme.typography.microCaption, color = statusColor)
    }
}
