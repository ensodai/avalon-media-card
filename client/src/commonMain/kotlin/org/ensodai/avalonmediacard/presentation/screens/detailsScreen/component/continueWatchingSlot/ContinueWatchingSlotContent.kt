package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.continueWatchingSlot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_continue_watching
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_PROGRESS_RATIO = 0.5f
private const val PERCENT_SCALE = 100

@Composable
fun ContinueWatchingSlotContent(
    data: SlotData.ContinueWatching,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 40.dp)) {
        AvalonText(
            text = stringResource(Res.string.details_continue_watching),
            color = if (isLoading) Color.Transparent else Color.White,
            style = AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                onClick = { data.playAction?.let { onAction(it) } },
                enabled = !isLoading
            )
        ) {
            AvalonText(
                text = data.title,
                color = if (isLoading) Color.Transparent else Color.White,
                modifier = Modifier.shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
            )
            val prog = data.progressPercent
            if (prog != null || isLoading) {
                ContinueWatchingProgressText(progressPercent = prog, isLoading = isLoading)
            }
        }
    }
}

@Composable
private fun ContinueWatchingProgressText(progressPercent: Float?, isLoading: Boolean) {
    val displayPercent = (progressPercent ?: (DEFAULT_PROGRESS_RATIO * PERCENT_SCALE)).toInt()
    val textColor = if (isLoading) Color.Transparent else Color.Gray
    AvalonText(
        text = " - $displayPercent%",
        color = textColor,
        modifier = Modifier.shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
    )
}
