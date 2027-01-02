package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_btn_select_other_source
import avalonmediacard.client.generated.resources.player_settings_title
import avalonmediacard.client.generated.resources.watch_party_btn_return_to_lobby
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCcw
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.designsystem.components.AvalonDropdownMenu
import org.ensodai.avalonmediacard.designsystem.components.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.jetbrains.compose.resources.stringResource

private const val QUALITY_CHIP_HEIGHT_DP = 36
private const val QUALITY_CHIP_PADDING_DP = 8
private const val QUALITY_MENU_WIDTH_DP = 160
private const val CIRCLE_ICON_SIZE_DP = 36
private const val DEFAULT_ICON_SIZE_DP = 22

@Composable
internal fun QualitySelectorButton(
    state: PlayerViewState,
    actions: PlayerActions,
    onMenuOpenChanged: (Boolean) -> Unit = {}
) {
    if (state.qualityVariants.isEmpty()) return
    var showQualityMenu by remember { mutableStateOf(false) }
    val setMenuOpen: (Boolean) -> Unit = { open ->
        showQualityMenu = open
        onMenuOpenChanged(open)
    }
    val activeQuality = state.selectedQuality
        ?: state.currentQuality
        ?: state.qualityVariants.firstOrNull()?.label
        ?: "HD"

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        QualityTriggerChip(activeQuality = activeQuality, onClick = { setMenuOpen(true) })
        if (showQualityMenu) {
            QualityDropdownMenu(
                variants = state.qualityVariants,
                activeQuality = activeQuality,
                onDismiss = { setMenuOpen(false) },
                onSelect = { variant ->
                    setMenuOpen(false)
                    if (variant.label != activeQuality) actions.onQualitySelected(variant)
                }
            )
        }
    }
}

@Composable
private fun QualityTriggerChip(
    activeQuality: String,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .height(QUALITY_CHIP_HEIGHT_DP.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                surfaceColors = AvalonSurfaceColors(hover = colors.stateLayerHover),
                onClick = onClick
            )
            .clip(CircleShape)
            .padding(horizontal = QUALITY_CHIP_PADDING_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(text = activeQuality, color = colors.statusLive, style = AvalonTheme.typography.labelSmall)
    }
}

@Composable
private fun QualityDropdownMenu(
    variants: List<VideoQuality>,
    activeQuality: String,
    onDismiss: () -> Unit,
    onSelect: (VideoQuality) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonDropdownMenu(
        expanded = true,
        width = QUALITY_MENU_WIDTH_DP.dp,
        onDismissRequest = onDismiss
    ) {
        variants.forEach { variant ->
            val isSelected = variant.label == activeQuality
            AvalonDropdownMenuItem(
                text = variant.label + if (isSelected) "  ✓" else "",
                icon = null,
                textColor = if (isSelected) colors.statusLive else colors.textPrimary,
                onClick = { onSelect(variant) }
            )
        }
    }
}

@Composable
internal fun SettingsMenuButton(
    state: PlayerViewState,
    actions: PlayerActions,
    onMenuOpenChanged: (Boolean) -> Unit = {}
) {
    val isWatchParty = state.mode == PlayerMode.WATCH_PARTY
    if (isWatchParty && !state.isEffectiveHost) return
    val colors = AvalonTheme.colors
    var showSettings by remember { mutableStateOf(false) }
    val setMenuOpen: (Boolean) -> Unit = { open ->
        showSettings = open
        onMenuOpenChanged(open)
    }

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        BottomBarCircleIcon(
            icon = Lucide.Settings,
            contentDescription = stringResource(Res.string.player_settings_title),
            tint = colors.textPrimary,
            onClick = { setMenuOpen(true) }
        )
        if (showSettings) {
            SettingsDropdownMenu(isWatchParty, actions) { setMenuOpen(false) }
        }
    }
}

@Composable
private fun SettingsDropdownMenu(
    isWatchParty: Boolean,
    actions: PlayerActions,
    onDismiss: () -> Unit
) {
    AvalonDropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss
    ) {
        if (isWatchParty) {
            AvalonDropdownMenuItem(
                text = stringResource(Res.string.watch_party_btn_return_to_lobby),
                icon = Lucide.Users,
                onClick = { onDismiss(); actions.onReturnToLobby() }
            )
        } else {
            AvalonDropdownMenuItem(
                text = stringResource(Res.string.player_btn_select_other_source),
                icon = Lucide.RefreshCcw,
                onClick = { onDismiss(); actions.onRequestOtherSource() }
            )
        }
    }
}

@Composable
internal fun BottomBarCircleIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp = DEFAULT_ICON_SIZE_DP.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(CIRCLE_ICON_SIZE_DP.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                onClick = onClick
            )
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
