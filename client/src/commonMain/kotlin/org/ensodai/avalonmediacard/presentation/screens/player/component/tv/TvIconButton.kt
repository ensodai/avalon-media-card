package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

/**
 * Вспомогательная ТВ-кнопка плеера с круглым ховером под D-Pad.
 */
@Composable
fun TvIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = AvalonTheme.colors.textPrimary,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors

    Box(
        modifier = Modifier
            .size(44.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                baseBorder = BorderStroke(1.dp, colors.borderOverlay),
                onClick = onClick
            )
            .clip(CircleShape)
            .background(colors.bgOverlay),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
