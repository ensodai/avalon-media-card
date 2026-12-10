package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.playerSlot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalRootOverlay
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState.PlayerState
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerScreen
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams

private data class PlayerOverlayCallbacks(
    val rootOverlay: MutableState<(@Composable () -> Unit)?>,
    val onClose: () -> Unit,
    val onRequestOtherSource: (() -> Unit)?
)

@Composable
fun PlayerSectionSlot(
    mediaKey: MediaKey,
    seriesTitle: String,
    playerState: PlayerState,
    onClose: () -> Unit,
    onRequestOtherSource: (() -> Unit)? = null,
    onAction: ((Action) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rootOverlay = LocalRootOverlay.current
    val callbacks = PlayerOverlayCallbacks(rootOverlay, onClose, onRequestOtherSource)

    DisposableEffect(playerState, seriesTitle) {
        rootOverlay.value = when (playerState) {
            is PlayerState.Playing -> createPlayingOverlay(
                params = playerState.toInitParams(mediaKey, seriesTitle),
                callbacks = callbacks,
                modifier = modifier
            )
            is PlayerState.Preparing -> createPlayingOverlay(
                params = playerState.toInitParams(mediaKey, seriesTitle),
                callbacks = callbacks,
                modifier = modifier
            )
            is PlayerState.Error -> createErrorOverlay(playerState.message, modifier)
            PlayerState.Idle -> null
        }

        onDispose {
            rootOverlay.value = null
        }
    }
}

private fun PlayerState.Playing.toInitParams(
    mediaKey: MediaKey,
    seriesTitle: String
): PlayerInitParams = PlayerInitParams(
    title = title,
    seriesTitle = seriesTitle,
    mediaKey = mediaKey,
    streamUrl = streamUrl,
    streamId = streamId,
    durationSeconds = duration,
    startPositionSeconds = startPositionSeconds,
    playlist = playlist,
    audioTracks = audioTracks,
    subtitleTracks = subtitleTracks,
    audioTrackIndex = audioTrackIndex
)

private fun PlayerState.Preparing.toInitParams(
    mediaKey: MediaKey,
    seriesTitle: String
): PlayerInitParams = PlayerInitParams(
    title = title,
    seriesTitle = seriesTitle,
    mediaKey = mediaKey,
    streamUrl = null,
    streamId = null,
    targetSeason = targetSeason,
    targetEpisode = targetEpisode,
    sourceType = sourceType,
    sourceId = sourceId,
    durationSeconds = null,
    startPositionSeconds = null,
    playlist = emptyList(),
    audioTracks = emptyList(),
    subtitleTracks = emptyList()
)

private fun createPlayingOverlay(
    params: PlayerInitParams,
    callbacks: PlayerOverlayCallbacks,
    modifier: Modifier
): @Composable () -> Unit = {
    PlayerScreen(
        params = params,
        onRequestOtherSource = {
            callbacks.rootOverlay.value = null
            callbacks.onClose()
            callbacks.onRequestOtherSource?.invoke()
        },
        onClose = {
            callbacks.rootOverlay.value = null
            callbacks.onClose()
        },
        modifier = modifier
    )
}

private fun createErrorOverlay(
    message: String,
    modifier: Modifier
): @Composable () -> Unit = {
    Box(
        modifier = modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(message, color = Color.Red, style = AvalonTheme.typography.sectionTitle)
    }
}
