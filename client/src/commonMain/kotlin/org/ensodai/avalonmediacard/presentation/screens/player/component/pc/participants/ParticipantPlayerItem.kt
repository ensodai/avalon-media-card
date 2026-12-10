package org.ensodai.avalonmediacard.presentation.screens.player.component.pc.participants

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_participant_offline
import avalonmediacard.client.generated.resources.watch_party_status_buffering
import avalonmediacard.client.generated.resources.watch_party_status_paused
import avalonmediacard.client.generated.resources.watch_party_status_playing
import avalonmediacard.client.generated.resources.watch_party_status_ready
import avalonmediacard.client.generated.resources.watch_party_you
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.toLabelRes
import org.jetbrains.compose.resources.stringResource

private const val PARTICIPANT_BLUE = 0xFF64B5F6
private const val STATUS_GREEN = 0xFF4CAF50
private const val STATUS_AMBER = 0xFFFFB74D
private const val STATUS_LIGHT_BLUE = 0xFF90CAF9
private const val STATUS_LIGHT_GREEN = 0xFF81C784
private const val OFFLINE_ALPHA = 0.4f
private const val HOST_AVATAR_ALPHA = 0.25f

/**
 * Элемент списка участников совместного просмотра с аватаром, статусом онлайн и состоянием воспроизведения.
 */
@Composable
fun ParticipantPlayerItem(
    participant: WatchRoomParticipantDto,
    isCurrentUser: Boolean,
    isLocalBuffering: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isHost = participant.role == WatchRoomParticipantRole.HOST
    val isOnline = participant.isOnline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvAndWebHoverEffect(
                scaleTarget = 1.02f,
                shape = RoundedCornerShape(14.dp),
                activeBorderColor = AvalonTheme.colors.primary.copy(alpha = 0.6f),
                activeBorderWidth = 1.5.dp,
                defaultBorderColor = Color.Transparent,
                defaultBorderWidth = 0.dp,
                onClick = {}
            )
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = if (isOnline) 0.05f else 0.02f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ParticipantAvatar(username = participant.username, isHost = isHost, isOnline = isOnline)
        ParticipantInfoColumn(
            participant = participant,
            isCurrentUser = isCurrentUser,
            isLocalBuffering = isLocalBuffering,
            isHost = isHost
        )
    }
}

@Composable
private fun ParticipantAvatar(
    username: String,
    isHost: Boolean,
    isOnline: Boolean
) {
    val alpha = if (isOnline) 1f else OFFLINE_ALPHA
    val avatarBg = when {
        !isOnline -> Color.White.copy(alpha = 0.08f)
        isHost -> Color(PARTICIPANT_BLUE).copy(alpha = HOST_AVATAR_ALPHA)
        else -> Color.White.copy(alpha = 0.15f)
    }
    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            AvalonText(
                text = username.take(1).uppercase(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = alpha)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(9.dp)
                .clip(CircleShape)
                .background(if (isOnline) Color(STATUS_GREEN) else Color.White.copy(alpha = 0.3f))
                .border(1.5.dp, Color.Black, CircleShape)
        )
    }
}

@Composable
private fun RowScope.ParticipantInfoColumn(
    participant: WatchRoomParticipantDto,
    isCurrentUser: Boolean,
    isLocalBuffering: Boolean,
    isHost: Boolean
) {
    val isOnline = participant.isOnline
    val effectiveState = if (isCurrentUser && isLocalBuffering && isOnline) {
        WatchRoomPlaybackState.BUFFERING
    } else {
        participant.playbackState
    }

    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ParticipantNameRow(participant.username, isOnline, isCurrentUser, isHost)
        ParticipantPlaybackStatusRow(state = effectiveState, isOnline = isOnline)
        if (participant.intent != WatchParticipantIntent.WATCHING_ATTENTIVELY) {
            AvalonText(
                text = stringResource(participant.intent.toLabelRes()),
                fontSize = 10.sp,
                color = Color.White.copy(alpha = if (isOnline) 0.5f else 0.25f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ParticipantNameRow(
    username: String,
    isOnline: Boolean,
    isCurrentUser: Boolean,
    isHost: Boolean
) {
    val alpha = if (isOnline) 1f else OFFLINE_ALPHA
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        AvalonText(
            text = username,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isCurrentUser) {
            AvalonText(
                text = "(${stringResource(Res.string.watch_party_you)})",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(PARTICIPANT_BLUE)
            )
        }
        if (isHost) AvalonText(text = "👑", fontSize = 11.sp)
    }
}

@Composable
fun ParticipantPlaybackStatusRow(
    state: WatchRoomPlaybackState,
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isOnline || state == WatchRoomPlaybackState.OFFLINE) {
        AvalonText(
            text = stringResource(Res.string.watch_party_participant_offline),
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.35f),
            modifier = modifier
        )
        return
    }
    when (state) {
        WatchRoomPlaybackState.BUFFERING -> ParticipantBufferingRow(modifier = modifier)
        WatchRoomPlaybackState.PLAYING -> ParticipantIconStatusRow(
            icon = Lucide.Play,
            label = stringResource(Res.string.watch_party_status_playing),
            tint = Color(STATUS_GREEN),
            modifier = modifier
        )
        WatchRoomPlaybackState.PAUSED -> ParticipantIconStatusRow(
            icon = Lucide.Pause,
            label = stringResource(Res.string.watch_party_status_paused),
            tint = Color(STATUS_LIGHT_BLUE),
            modifier = modifier
        )
        WatchRoomPlaybackState.READY -> ParticipantIconStatusRow(
            icon = Lucide.Check,
            label = stringResource(Res.string.watch_party_status_ready),
            tint = Color(STATUS_LIGHT_GREEN),
            modifier = modifier
        )
        WatchRoomPlaybackState.OFFLINE -> Unit
    }
}

@Composable
private fun ParticipantBufferingRow(modifier: Modifier = Modifier) {
    val amberColor = Color(STATUS_AMBER)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        AvalonCircularProgressIndicator(
            modifier = Modifier.size(11.dp),
            strokeWidth = 1.5.dp,
            color = amberColor
        )
        AvalonText(
            text = stringResource(Res.string.watch_party_status_buffering),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = amberColor
        )
    }
}

@Composable
private fun ParticipantIconStatusRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        AvalonText(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}
