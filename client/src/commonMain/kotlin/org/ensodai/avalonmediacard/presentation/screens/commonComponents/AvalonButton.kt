package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val DEFAULT_HEIGHT_DP = 56
private const val DEFAULT_CORNER_DP = 24
private const val COMPACT_HEIGHT_THRESHOLD_DP = 50
private const val COMPACT_PADDING_H_DP = 16
private const val STANDARD_PADDING_H_DP = 24
private const val COMPACT_LOADER_SIZE_DP = 18
private const val STANDARD_LOADER_SIZE_DP = 24
private const val DISABLED_ALPHA = 0.5f
private const val BORDER_WIDTH_DP = 2

@Suppress("LongParameterList")
@Composable
fun AvalonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    containerColor: Color = AvalonTheme.colors.primary,
    contentColor: Color = AvalonTheme.colors.onPrimary,
    height: Dp = DEFAULT_HEIGHT_DP.dp,
    fontSize: TextUnit = TextUnit.Unspecified,
    shape: Shape = RoundedCornerShape(DEFAULT_CORNER_DP.dp)
) {
    val isCompact = height < COMPACT_HEIGHT_THRESHOLD_DP.dp
    Box(
        modifier = modifier
            .height(height)
            .avalonInteractive(
                role = AvalonInteractiveRole.PrimaryCta,
                shape = shape,
                enabled = enabled && !isLoading,
                onClick = onClick
            )
            .clip(shape)
            .background(if (enabled) containerColor else containerColor.copy(alpha = DISABLED_ALPHA))
            .padding(horizontal = if (isCompact) COMPACT_PADDING_H_DP.dp else STANDARD_PADDING_H_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            AvalonCircularProgressIndicator(
                color = contentColor,
                modifier = Modifier.size(if (isCompact) COMPACT_LOADER_SIZE_DP.dp else STANDARD_LOADER_SIZE_DP.dp),
                strokeWidth = BORDER_WIDTH_DP.dp
            )
        } else {
            val baseStyle = AvalonTheme.typography.sectionTitle
            AvalonText(
                text = text,
                color = if (enabled) contentColor else contentColor.copy(alpha = DISABLED_ALPHA),
                style = if (fontSize != TextUnit.Unspecified) baseStyle.copy(fontSize = fontSize) else baseStyle,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
