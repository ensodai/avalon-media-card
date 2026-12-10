package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_ready_check
import avalonmediacard.client.generated.resources.watch_party_ready_check_hint
import avalonmediacard.client.generated.resources.watch_party_ready_status_not_ready
import avalonmediacard.client.generated.resources.watch_party_ready_status_ready
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val TOGGLE_HOVER_SCALE = 1.02f
private const val READY_BORDER_ALPHA = 0.6f
private const val READY_BG_ALPHA = 0.2f

@Composable
fun WatchPartyReadyToggle(
    isReady: Boolean,
    onToggleReady: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val elevation = AvalonTheme.elevation
    val shape = AvalonTheme.shapes.control
    val borderColor = if (isReady) colors.statusLive.copy(alpha = READY_BORDER_ALPHA) else colors.borderSubtle
    val bgColor = if (isReady) colors.statusLive.copy(alpha = READY_BG_ALPHA) else colors.bgElevated
    val statusRes = if (isReady) {
        Res.string.watch_party_ready_status_ready
    } else {
        Res.string.watch_party_ready_status_not_ready
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .tvAndWebHoverEffect(
                scaleTarget = TOGGLE_HOVER_SCALE,
                shape = shape,
                activeBorderColor = if (isReady) colors.statusLive else colors.borderFocus,
                defaultBorderWidth = elevation.borderWidth,
                defaultBorderColor = borderColor,
                onClick = onToggleReady
            )
            .background(bgColor, shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ReadyToggleIndicator(isReady = isReady)
        AvalonText(
            text = stringResource(statusRes),
            style = AvalonTheme.typography.metadata,
            color = if (isReady) colors.statusLive else colors.textSecondary
        )
    }
}

@Composable
private fun ReadyToggleIndicator(isReady: Boolean) {
    val colors = AvalonTheme.colors
    val labelRes = if (isReady) Res.string.watch_party_ready_check else Res.string.watch_party_ready_check_hint
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(if (isReady) colors.statusLive else colors.textMuted)
        )
        AvalonText(
            text = stringResource(labelRes),
            style = AvalonTheme.typography.uiLabel,
            color = colors.textPrimary
        )
    }
}

