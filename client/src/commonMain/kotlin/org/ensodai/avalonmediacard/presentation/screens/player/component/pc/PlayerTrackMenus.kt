package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_audio_empty
import avalonmediacard.client.generated.resources.player_audio_loading
import avalonmediacard.client.generated.resources.player_audio_tracks
import avalonmediacard.client.generated.resources.player_subtitles
import avalonmediacard.client.generated.resources.player_subtitles_empty
import avalonmediacard.client.generated.resources.player_subtitles_off
import avalonmediacard.client.generated.resources.player_subtitles_searching
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.VolumeX
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.components.AvalonDropdownMenu
import org.ensodai.avalonmediacard.designsystem.components.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerTrackLabelFormatter
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AudioTrackSelectorButton(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    onMenuOpenChanged: (Boolean) -> Unit = {}
) {
    val colors = AvalonTheme.colors
    var showAudioMenu by remember { mutableStateOf(false) }
    val audioTracks = controller.audioTracks.ifEmpty { state.audioTracks }
    val isLoadingTracks = controller.state.isBuffering || state.currentStreamUrl.isNullOrBlank()
    val setMenuOpen: (Boolean) -> Unit = { open ->
        showAudioMenu = open
        onMenuOpenChanged(open)
    }

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        BottomBarCircleIcon(
            icon = Lucide.Languages,
            contentDescription = stringResource(Res.string.player_audio_tracks),
            tint = if (controller.selectedAudioTrack != null) colors.statusLive else colors.textPrimary,
            onClick = { setMenuOpen(true) }
        )
        if (showAudioMenu) {
            AudioTrackDropdownMenu(
                audioTracks = audioTracks,
                isLoadingTracks = isLoadingTracks,
                selectedTrack = controller.selectedAudioTrack,
                selectedTrackIndex = state.selectedAudioTrackIndex,
                onDismiss = { setMenuOpen(false) },
                onSelect = { track ->
                    setMenuOpen(false)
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
    isLoadingTracks: Boolean,
    selectedTrack: AudioTrack?,
    selectedTrackIndex: Int?,
    onDismiss: () -> Unit,
    onSelect: (AudioTrack) -> Unit
) {
    val formattedTracks = remember(audioTracks) { PlayerTrackLabelFormatter.formatAudioTracks(audioTracks) }
    AvalonDropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss
    ) {
        if (formattedTracks.isEmpty()) {
            val emptyRes = if (isLoadingTracks) Res.string.player_audio_loading else Res.string.player_audio_empty
            AvalonDropdownMenuItem(
                text = stringResource(emptyRes),
                icon = Lucide.Volume2,
                onClick = onDismiss
            )
        } else {
            formattedTracks.forEach { (track, label) ->
                val isSelected = isAudioTrackSelected(track, selectedTrack, selectedTrackIndex)
                AudioTrackMenuItem(
                    label = label,
                    track = track,
                    isSelected = isSelected,
                    onDismiss = onDismiss,
                    onSelect = onSelect
                )
            }
        }
    }
}

@Composable
private fun AudioTrackMenuItem(
    label: String,
    track: AudioTrack,
    isSelected: Boolean,
    onDismiss: () -> Unit,
    onSelect: (AudioTrack) -> Unit
) {
    val suffix = if (isSelected) "  ✓" else ""
    val action = if (isSelected) onDismiss else ({ onSelect(track) })
    AvalonDropdownMenuItem(text = label + suffix, icon = Lucide.Volume2, onClick = action)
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
    controller: PlaybackController,
    onMenuOpenChanged: (Boolean) -> Unit = {}
) {
    val colors = AvalonTheme.colors
    var showSubMenu by remember { mutableStateOf(false) }
    val selectedSub = controller.selectedSubtitleTrack ?: state.selectedSubtitleTrack
    val setMenuOpen: (Boolean) -> Unit = { open ->
        showSubMenu = open
        onMenuOpenChanged(open)
    }

    Box(modifier = Modifier.wrapContentSize(Alignment.BottomEnd)) {
        BottomBarCircleIcon(
            icon = Lucide.Captions,
            contentDescription = stringResource(Res.string.player_subtitles),
            tint = if (selectedSub != null) colors.statusLive else colors.textPrimary,
            onClick = { setMenuOpen(true) }
        )
        if (showSubMenu) {
            SubtitleTrackDropdownMenu(
                state = state,
                controller = controller,
                actions = actions,
                onDismiss = { setMenuOpen(false) }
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
    val subtitleTracks = controller.subtitleTracks.ifEmpty { state.subtitleTracks }
    val formattedTracks = remember(subtitleTracks) { PlayerTrackLabelFormatter.formatSubtitleTracks(subtitleTracks) }
    val selectedSub = controller.selectedSubtitleTrack ?: state.selectedSubtitleTrack
    val isSearching = controller.state.isBuffering || state.currentStreamUrl.isNullOrBlank()

    AvalonDropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss
    ) {
        SubtitleOffMenuItem(
            isSelected = selectedSub == null,
            onDismiss = onDismiss,
            onDisable = {
                controller.selectSubtitleTrack(null)
                actions.onSubtitleTrackSelected(null)
            }
        )
        if (formattedTracks.isEmpty()) {
            val emptyRes = if (isSearching) {
                Res.string.player_subtitles_searching
            } else {
                Res.string.player_subtitles_empty
            }
            AvalonDropdownMenuItem(text = stringResource(emptyRes), icon = Lucide.Captions, onClick = onDismiss)
        } else {
            formattedTracks.forEach { (track, label) ->
                SubtitleTrackMenuItem(
                    label = label,
                    isSelected = selectedSub?.id == track.id,
                    onDismiss = onDismiss,
                    onSelect = {
                        controller.selectSubtitleTrack(track)
                        actions.onSubtitleTrackSelected(track)
                    }
                )
            }
        }
    }
}

@Composable
private fun SubtitleOffMenuItem(
    isSelected: Boolean,
    onDismiss: () -> Unit,
    onDisable: () -> Unit
) {
    val suffix = if (isSelected) "  ✓" else ""
    AvalonDropdownMenuItem(
        text = stringResource(Res.string.player_subtitles_off) + suffix,
        icon = Lucide.VolumeX,
        onClick = {
            onDismiss()
            if (!isSelected) onDisable()
        }
    )
}

@Composable
private fun SubtitleTrackMenuItem(
    label: String,
    isSelected: Boolean,
    onDismiss: () -> Unit,
    onSelect: () -> Unit
) {
    val suffix = if (isSelected) "  ✓" else ""
    AvalonDropdownMenuItem(
        text = label + suffix,
        icon = Lucide.Captions,
        onClick = {
            onDismiss()
            if (!isSelected) onSelect()
        }
    )
}
