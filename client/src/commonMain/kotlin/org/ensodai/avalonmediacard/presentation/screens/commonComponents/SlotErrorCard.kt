package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_error_something_went_wrong
import avalonmediacard.client.generated.resources.common_retry
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.ButtonDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val BG_ALPHA = 0.12f
private const val BORDER_ALPHA = 0.25f
private const val CARD_PADDING_DP = 16
private const val ICON_SIZE_DP = 24
private const val TITLE_FONT_SP = 15
private const val MESSAGE_FONT_SP = 13
private const val MESSAGE_LINE_HEIGHT_SP = 16
private const val RETRY_PADDING_H_DP = 16
private const val RETRY_PADDING_V_DP = 6

@Composable
fun SlotErrorCard(
    message: String,
    retryAction: Action?,
    onAction: ((Action) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Box(
        modifier = modifier
            .clip(shapes.container)
            .background(colors.statusDanger.copy(alpha = BG_ALPHA))
            .border(
                AvalonTheme.elevation.borderWidth,
                colors.statusDanger.copy(alpha = BORDER_ALPHA),
                shapes.container
            )
            .padding(CARD_PADDING_DP.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CARD_PADDING_DP.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AvalonIcon(
                imageVector = Lucide.Info,
                contentDescription = null,
                tint = colors.statusDanger,
                modifier = Modifier.size(ICON_SIZE_DP.dp)
            )
            SlotErrorTextColumn(message = message)
            if (retryAction != null && onAction != null) {
                SlotErrorRetryButton(onClick = { onAction(retryAction) })
            }
        }
    }
}

@Composable
private fun RowScope.SlotErrorTextColumn(message: String) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
    Column(modifier = Modifier.weight(1f)) {
        AvalonText(
            text = stringResource(Res.string.common_error_something_went_wrong),
            style = typography.titleMedium.copy(fontSize = TITLE_FONT_SP.sp),
            color = colors.statusDanger
        )
        Spacer(modifier = Modifier.height(2.dp))
        AvalonText(
            text = message,
            style = typography.bodyMedium.copy(fontSize = MESSAGE_FONT_SP.sp),
            color = colors.textSecondary,
            lineHeight = MESSAGE_LINE_HEIGHT_SP.sp
        )
    }
}

@Composable
private fun SlotErrorRetryButton(onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonButton(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = colors.statusDanger),
        contentPadding = PaddingValues(horizontal = RETRY_PADDING_H_DP.dp, vertical = RETRY_PADDING_V_DP.dp),
        shape = AvalonTheme.shapes.control
    ) {
        AvalonText(
            text = stringResource(Res.string.common_retry),
            color = colors.textPrimary,
            style = AvalonTheme.typography.labelLarge
        )
    }
}
