package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_btn_leave
import avalonmediacard.client.generated.resources.watch_party_btn_start_playback
import avalonmediacard.client.generated.resources.watch_party_waiting_host
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun WatchPartyLobbyBottomBar(
    isHost: Boolean,
    isStartingPlayback: Boolean,
    readyCount: Int,
    totalCount: Int,
    onStartPlayback: () -> Unit,
    onLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonButton(
            text = stringResource(Res.string.watch_party_btn_leave),
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Standard,
            onClick = onLeaveRoom
        )
        if (isHost) {
            LobbyHostStartAction(
                isStartingPlayback = isStartingPlayback,
                readyCount = readyCount,
                totalCount = totalCount,
                onStartPlayback = onStartPlayback,
                modifier = Modifier.weight(1f)
            )
        } else {
            LobbyWaitingBanner(readyCount = readyCount, totalCount = totalCount, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LobbyHostStartAction(
    isStartingPlayback: Boolean,
    readyCount: Int,
    totalCount: Int,
    onStartPlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseLabel = stringResource(Res.string.watch_party_btn_start_playback)
    val startText = if (totalCount > 0) "$baseLabel ($readyCount/$totalCount)" else baseLabel
    AvalonButton(
        text = startText,
        variant = AvalonButtonVariant.Primary,
        size = AvalonButtonSize.Standard,
        isLoading = isStartingPlayback,
        modifier = modifier,
        leadingIcon = {
            AvalonIcon(imageVector = Lucide.Play, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        onClick = onStartPlayback
    )
}

@Composable
private fun LobbyWaitingBanner(readyCount: Int, totalCount: Int, modifier: Modifier = Modifier) {
    val baseLabel = stringResource(Res.string.watch_party_waiting_host)
    val waitingText = if (totalCount > 0) "$baseLabel ($readyCount/$totalCount)" else baseLabel
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(AvalonTheme.shapes.control)
            .background(AvalonTheme.colors.bgElevated),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = waitingText,
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

