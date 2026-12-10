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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_audio_loading
import avalonmediacard.client.generated.resources.player_audio_tracks
import avalonmediacard.client.generated.resources.player_btn_select_other_source
import avalonmediacard.client.generated.resources.player_settings_title
import avalonmediacard.client.generated.resources.player_subtitles
import avalonmediacard.client.generated.resources.player_subtitles_off
import avalonmediacard.client.generated.resources.player_subtitles_searching
import avalonmediacard.client.generated.resources.watch_party_btn_return_to_lobby
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCcw
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Users
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.VolumeX
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.components.AvalonDropdownMenu
import org.ensodai.avalonmediacard.designsystem.components.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.jetbrains.compose.resources.stringResource

private const val MENU_OFFSET_Y_DP = -48
private const val QUALITY_BUTTON_HOVER_SCALE = 1.15f

@Composable
internal fun AudioTrackSelectorButton(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController
) {
    val colors = AvalonTheme.colors
    var showAudioMenu by remember { mutableStateOf(false) }
    val audioTracks = controller.audioTracks.ifEmpty { state.audioTracks }

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        BottomBarCircleIcon(
            icon = Lucide.Languages,
            contentDescription = stringResource(Res.string.player_audio_tracks),
            tint = if (controller.selectedAudioTrack != null) colors.statusLive else colors.textPrimary,
            onClick = { showAudioMenu = true }
        )
        if (showAudioMenu) {
            AudioTrackDropdownMenu(
                audioTracks = audioTracks,
                selectedTrack = controller.selectedAudioTrack,
                selectedTrackIndex = state.selectedAudioTrackIndex,
                onDismiss = { showAudioMenu = false },
                onSelect = { track ->
                    showAudioMenu = false
                    controller.selectAudioTrack(track)
                    actions.onAudioTrackSelected(track)
                }
            )
        }
    }
}

@Composable
private fun AudioTrackDropdownMenu(
    audioTracks: List<AudioTrack>,
    selectedTrack: AudioTrack?,
    selectedTrackIndex: Int?,
    onDismiss: () -> Unit,
    onSelect: (AudioTrack) -> Unit
) {
    val density = LocalDensity.current
    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, with(density) { MENU_OFFSET_Y_DP.dp.roundToPx() }),
        onDismissRequest = onDismiss
    ) {
        if (audioTracks.isEmpty()) {
            AvalonDropdownMenuItem(
                text = stringResource(Res.string.player_audio_loading),
                icon = Lucide.Volume2,
                onClick = onDismiss
            )
        } else {
            audioTracks.forEach { track ->
                val isSelected = isAudioTrackSelected(track, selectedTrack, selectedTrackIndex)
                AvalonDropdownMenuItem(
                    text = track.name + if (isSelected) "  ✓" else "",
                    icon = Lucide.Volume2,
                    onClick = { if (!isSelected) onSelect(track) else onDismiss() }
                )
            }
        }
    }
}

private fun isAudioTrackSelected(
    track: AudioTrack,
    selectedTrack: AudioTrack?,
    selectedTrackIndex: Int?
): Boolean = when {
    selectedTrack != null -> track.id == selectedTrack.id
    selectedTrackIndex != null -> track.id == selectedTrackIndex.toString()
    else -> track.isDefault
}

@Composable
internal fun SubtitleTrackSelectorButton(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController
) {
    val colors = AvalonTheme.colors
    var showSubMenu by remember { mutableStateOf(false) }
    val selectedSub = controller.selectedSubtitleTrack ?: state.selectedSubtitleTrack

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        BottomBarCircleIcon(
            icon = Lucide.Captions,
            contentDescription = stringResource(Res.string.player_subtitles),
            tint = if (selectedSub != null) colors.statusLive else colors.textPrimary,
            onClick = { showSubMenu = true }
        )
        if (showSubMenu) {
            SubtitleTrackDropdownMenu(
                state = state,
                controller = controller,
                actions = actions,
                onDismiss = { showSubMenu = false }
            )
        }
    }
}

@Composable
private fun SubtitleTrackDropdownMenu(
    state: PlayerViewState,
    controller: PlaybackController,
    actions: PlayerActions,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val subtitleTracks = controller.subtitleTracks.ifEmpty { state.subtitleTracks }
    val selectedSub = controller.selectedSubtitleTrack ?: state.selectedSubtitleTrack
    val subtitlesOff = stringResource(Res.string.player_subtitles_off)

    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, with(density) { MENU_OFFSET_Y_DP.dp.roundToPx() }),
        onDismissRequest = onDismiss
    ) {
        AvalonDropdownMenuItem(
            text = subtitlesOff + if (selectedSub == null) "  ✓" else "",
            icon = Lucide.VolumeX,
            onClick = { onDismiss(); controller.selectSubtitleTrack(null); actions.onSubtitleTrackSelected(null) }
        )
        if (subtitleTracks.isEmpty()) {
            AvalonDropdownMenuItem(
                text = stringResource(Res.string.player_subtitles_searching),
                icon = Lucide.Captions,
                onClick = onDismiss
            )
        } else {
            subtitleTracks.forEach { track ->
                val isSelected = selectedSub?.id == track.id
                AvalonDropdownMenuItem(
                    text = track.name + if (isSelected) "  ✓" else "",
                    icon = Lucide.Captions,
                    onClick = {
                        onDismiss()
                        controller.selectSubtitleTrack(track)
                        actions.onSubtitleTrackSelected(track)
                    }
                )
            }
        }
    }
}

@Composable
internal fun QualitySelectorButton(
    state: PlayerViewState,
    actions: PlayerActions
) {
    if (state.qualityVariants.isEmpty()) return
    val colors = AvalonTheme.colors
    var showQualityMenu by remember { mutableStateOf(false) }
    val activeQuality = state.selectedQuality
        ?: state.currentQuality
        ?: state.qualityVariants.firstOrNull()?.label
        ?: "HD"

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .tvAndWebHoverEffect(
                    scaleTarget = QUALITY_BUTTON_HOVER_SCALE,
                    shape = CircleShape,
                    activeBorderColor = Color.Transparent,
                    defaultBgColor = Color.Transparent,
                    hoverBgColor = colors.stateLayerHover,
                    onClick = { showQualityMenu = true }
                )
                .clip(CircleShape)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            AvalonText(text = activeQuality, color = colors.statusLive, style = AvalonTheme.typography.labelSmall)
        }
        if (showQualityMenu) {
            QualityDropdownMenu(
                variants = state.qualityVariants,
                activeQuality = activeQuality,
                onDismiss = { showQualityMenu = false },
                onSelect = { variant ->
                    showQualityMenu = false
                    if (variant.label != activeQuality) actions.onQualitySelected(variant)
                }
            )
        }
    }
}

@Composable
private fun QualityDropdownMenu(
    variants: List<org.ensodai.avalonmediacard.contract.plugins.VideoQuality>,
    activeQuality: String,
    onDismiss: () -> Unit,
    onSelect: (org.ensodai.avalonmediacard.contract.plugins.VideoQuality) -> Unit
) {
    val colors = AvalonTheme.colors
    val density = LocalDensity.current
    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.BottomEnd,
        width = 160.dp,
        offset = IntOffset(0, with(density) { MENU_OFFSET_Y_DP.dp.roundToPx() }),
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
    actions: PlayerActions
) {
    val isWatchParty = state.mode == PlayerMode.WATCH_PARTY
    if (isWatchParty && !state.isEffectiveHost) return
    val colors = AvalonTheme.colors
    var showSettings by remember { mutableStateOf(false) }

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        BottomBarCircleIcon(
            icon = Lucide.Settings,
            contentDescription = stringResource(Res.string.player_settings_title),
            tint = colors.textPrimary,
            onClick = { showSettings = true }
        )
        if (showSettings) {
            SettingsDropdownMenu(isWatchParty, actions) { showSettings = false }
        }
    }
}

@Composable
private fun SettingsDropdownMenu(
    isWatchParty: Boolean,
    actions: PlayerActions,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, with(density) { MENU_OFFSET_Y_DP.dp.roundToPx() }),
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    scaleTarget: Float = 1.15f,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .tvAndWebHoverEffect(
                scaleTarget = scaleTarget,
                shape = CircleShape,
                activeBorderColor = Color.Transparent,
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
