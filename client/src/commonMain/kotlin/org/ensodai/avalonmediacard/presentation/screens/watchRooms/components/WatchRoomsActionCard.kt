package org.ensodai.avalonmediacard.presentation.screens.watchRooms.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val ACTION_ICON_BG_ALPHA = 0.15f

@Composable
fun WatchRoomsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val elevation = AvalonTheme.elevation

    Box(
        modifier = modifier
            .clip(shapes.container)
            .background(colors.bgElevated)
            .border(elevation.borderWidth, colors.borderSubtle, shapes.container)
            .avalonInteractive(
                role = AvalonInteractiveRole.Card,
                shape = shapes.container,
                onClick = onClick
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionCardIconBadge(icon = icon)
            ActionCardCopy(title = title, subtitle = subtitle)
            Spacer(modifier = Modifier.height(4.dp))
            AvalonButton(
                text = buttonText,
                onClick = onClick,
                variant = AvalonButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ActionCardIconBadge(icon: ImageVector) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(shapes.control)
            .background(colors.accentPrimary.copy(alpha = ACTION_ICON_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun ActionCardCopy(title: String, subtitle: String) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvalonText(
            text = title,
            style = typography.titleMedium,
            color = colors.textPrimary
        )
        AvalonText(
            text = subtitle,
            style = typography.metadata,
            color = colors.textSecondary
        )
    }
}

