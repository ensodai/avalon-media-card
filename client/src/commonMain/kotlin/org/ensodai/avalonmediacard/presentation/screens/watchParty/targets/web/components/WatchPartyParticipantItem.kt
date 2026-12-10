package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_host_badge
import avalonmediacard.client.generated.resources.watch_party_intent_attentively
import avalonmediacard.client.generated.resources.watch_party_intent_background
import avalonmediacard.client.generated.resources.watch_party_intent_chilling
import avalonmediacard.client.generated.resources.watch_party_intent_discussion
import avalonmediacard.client.generated.resources.watch_party_intent_silent
import avalonmediacard.client.generated.resources.watch_party_intent_snacks
import avalonmediacard.client.generated.resources.watch_party_participant_offline
import avalonmediacard.client.generated.resources.watch_party_participant_waiting
import avalonmediacard.client.generated.resources.watch_party_ready_status_not_ready
import avalonmediacard.client.generated.resources.watch_party_ready_status_ready
import com.composables.icons.lucide.Crown
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val OFFLINE_ALPHA = 0.5f
private const val READY_BG_ALPHA = 0.15f
private const val ROW_ONLINE_ALPHA = 0.6f
private const val ROW_OFFLINE_ALPHA = 0.3f

fun WatchParticipantIntent.toLabelRes(): StringResource = when (this) {
    WatchParticipantIntent.WATCHING_ATTENTIVELY -> Res.string.watch_party_intent_attentively
    WatchParticipantIntent.BACKGROUND_LISTENING -> Res.string.watch_party_intent_background
    WatchParticipantIntent.AWAY_FOR_SNACKS -> Res.string.watch_party_intent_snacks
    WatchParticipantIntent.SILENT_NO_PAUSES -> Res.string.watch_party_intent_silent
    WatchParticipantIntent.ACTIVE_DISCUSSION -> Res.string.watch_party_intent_discussion
    WatchParticipantIntent.CHILLING -> Res.string.watch_party_intent_chilling
}

fun intentToEmoji(intent: WatchParticipantIntent): String = when (intent) {
    WatchParticipantIntent.WATCHING_ATTENTIVELY -> "🍿"
    WatchParticipantIntent.CHILLING -> "🛋️"
    WatchParticipantIntent.AWAY_FOR_SNACKS -> "☕"
    WatchParticipantIntent.SILENT_NO_PAUSES -> "🤫"
    WatchParticipantIntent.ACTIVE_DISCUSSION -> "💬"
    WatchParticipantIntent.BACKGROUND_LISTENING -> "🎧"
}

private class ParticipantVisualState(
    val rowAlpha: Float,
    val rowBackground: Color,
    val avatarBackground: Color,
    val avatarTextColor: Color,
    val isOnlineIndicatorVisible: Boolean,
    val readyBadgeBackground: Color,
    val readyBadgeTextColor: Color
)

@Composable
private fun rememberParticipantVisualState(
    isOnline: Boolean,
    isHost: Boolean,
    isReady: Boolean
): ParticipantVisualState {
    val colors = AvalonTheme.colors
    return remember(isOnline, isHost, isReady, colors) {
        val rowAlpha = if (isOnline) 1f else OFFLINE_ALPHA
        ParticipantVisualState(
            rowAlpha = rowAlpha,
            rowBackground = colors.bgElevated.copy(alpha = if (isOnline) ROW_ONLINE_ALPHA else ROW_OFFLINE_ALPHA),
            avatarBackground = if (isOnline) colors.bgElevated else colors.bgSurface,
            avatarTextColor = colors.textPrimary.copy(alpha = rowAlpha),
            isOnlineIndicatorVisible = isOnline,
            readyBadgeBackground = if (isReady) colors.statusLive.copy(alpha = READY_BG_ALPHA) else colors.bgElevated,
            readyBadgeTextColor = if (isReady) colors.statusLive else colors.textSecondary
        )
    }
}

@Composable
fun WatchPartyParticipantItem(
    participant: WatchRoomParticipantDto,
    modifier: Modifier = Modifier
) {
    val isHost = participant.role == WatchRoomParticipantRole.HOST
    val visualState = rememberParticipantVisualState(
        isOnline = participant.isOnline,
        isHost = isHost,
        isReady = participant.isReady
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AvalonTheme.shapes.control)
            .background(visualState.rowBackground)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ParticipantAvatar(username = participant.username, visualState = visualState)
            ParticipantTextInfo(participant = participant, isHost = isHost, rowAlpha = visualState.rowAlpha)
        }
        ParticipantReadyBadge(isReady = participant.isReady, visualState = visualState)
    }
}

@Composable
private fun ParticipantAvatar(username: String, visualState: ParticipantVisualState) {
    Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(visualState.avatarBackground),
            contentAlignment = Alignment.Center
        ) {
            AvalonText(
                text = username.take(1).uppercase(),
                style = AvalonTheme.typography.uiLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = visualState.avatarTextColor
            )
        }
        if (visualState.isOnlineIndicatorVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.statusLive)
            )
        }
    }
}

@Composable
private fun ParticipantTextInfo(
    participant: WatchRoomParticipantDto,
    isHost: Boolean,
    rowAlpha: Float
) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
    val intentLabel = stringResource(participant.intent.toLabelRes())
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AvalonText(
                text = participant.username,
                style = typography.uiLabel,
                color = colors.textPrimary.copy(alpha = rowAlpha)
            )
            if (isHost) ParticipantHostBadge()
            if (!participant.isOnline) {
                AvalonText(
                    text = "· " + stringResource(Res.string.watch_party_participant_offline),
                    style = typography.microCaption,
                    color = colors.textMuted
                )
            }
        }
        AvalonText(
            text = if (participant.isReady) intentLabel else stringResource(Res.string.watch_party_participant_waiting),
            style = typography.metadata,
            fontSize = 11.sp,
            color = if (participant.isOnline) colors.textSecondary else colors.textMuted
        )
    }
}

@Composable
private fun ParticipantHostBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Crown,
            contentDescription = null,
            tint = AvalonTheme.colors.textSecondary,
            modifier = Modifier.size(11.dp)
        )
        AvalonText(
            text = stringResource(Res.string.watch_party_host_badge),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
private fun ParticipantReadyBadge(isReady: Boolean, visualState: ParticipantVisualState) {
    val labelRes = if (isReady) {
        Res.string.watch_party_ready_status_ready
    } else {
        Res.string.watch_party_ready_status_not_ready
    }
    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(visualState.readyBadgeBackground)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        AvalonText(
            text = stringResource(labelRes),
            style = AvalonTheme.typography.microCaption,
            color = visualState.readyBadgeTextColor
        )
    }
}

