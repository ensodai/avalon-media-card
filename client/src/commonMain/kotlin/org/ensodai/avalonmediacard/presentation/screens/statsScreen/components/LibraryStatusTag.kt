package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

@Composable
internal fun StatusTag(
    data: StatusTagData,
    hoveredCategory: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val currentHovered by rememberUpdatedState(hoveredCategory)
    val isHovered = hoveredCategory == data.category
    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .trackPointerHover(data.category, currentHovered, onHoverChange),
        shape = AvalonTheme.shapes.control,
        color = if (isHovered) colors.bgElevated else restingColor,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null
    ) {
        StatusTagRowContent(data = data, isHovered = isHovered, isAnyHovered = hoveredCategory != null)
    }
}

@Composable
private fun StatusTagRowContent(
    data: StatusTagData,
    isHovered: Boolean,
    isAnyHovered: Boolean
) {
    val colors = AvalonTheme.colors
    val dotSize by animateDpAsState(if (isHovered) 8.dp else 6.dp)
    val dimOthers = !isHovered && isAnyHovered
    val textColor by animateColorAsState(
        if (dimOthers) colors.textPrimary.copy(alpha = MUTED_TEXT_ALPHA) else colors.textPrimary
    )
    val dotAlpha by animateFloatAsState(if (dimOthers) MUTED_DOT_ALPHA else 1f)

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusTagLabelSide(data.label, data.dotColor.copy(alpha = dotAlpha), dotSize, isHovered, textColor)
        StatusTagValueSide(data.count, data.percent, isHovered, textColor)
    }
}

@Composable
private fun StatusTagLabelSide(
    label: String,
    dotColor: Color,
    dotSize: Dp,
    isHovered: Boolean,
    textColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(dotSize).clip(CircleShape).background(dotColor))
        Spacer(modifier = Modifier.width(8.dp))
        AvalonText(
            text = label,
            style = AvalonTheme.typography.uiLabel,
            fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor
        )
    }
}

@Composable
private fun StatusTagValueSide(
    count: Int,
    percent: String?,
    isHovered: Boolean,
    textColor: Color
) {
    val pctAlpha = if (isHovered) COMPLETED_SEGMENT_ALPHA else MUTED_TEXT_ALPHA
    val pctColor = AvalonTheme.colors.textSecondary.copy(alpha = pctAlpha)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvalonText(
            text = count.toString(),
            style = AvalonTheme.typography.uiLabel.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
        if (percent != null) {
            Spacer(modifier = Modifier.width(6.dp))
            AvalonText(text = percent, style = AvalonTheme.typography.microCaption, color = pctColor)
        }
    }
}
