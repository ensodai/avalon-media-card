package org.ensodai.avalonmediacard.presentation.screens.watchRooms.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_host_badge
import avalonmediacard.client.generated.resources.watch_party_live_badge
import avalonmediacard.client.generated.resources.watch_party_online_watching
import avalonmediacard.client.generated.resources.watch_party_participants_count
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val BADGE_BG_ALPHA = 0.16f
private const val BADGE_BORDER_ALPHA = 0.40f
private const val HOST_BADGE_BG_ALPHA = 0.80f
private const val MAX_AVATARS_SHOWN = 4
private const val AVATAR_OVERLAP_DP = -6

@Composable
internal fun WatchRoomLiveBadge(currentPositionSeconds: Long) {
    val badgeShape = AvalonTheme.shapes.micro
    val liveColor = AvalonTheme.colors.statusLive
    val timeStr = if (currentPositionSeconds > 0L) " · ${formatTimeSeconds(currentPositionSeconds)}" else ""
    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(liveColor.copy(alpha = BADGE_BG_ALPHA))
            .border(1.dp, liveColor.copy(alpha = BADGE_BORDER_ALPHA), badgeShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(liveColor))
            AvalonText(
                text = "${stringResource(Res.string.watch_party_live_badge)}$timeStr",
                style = AvalonTheme.typography.microCaption,
                fontWeight = FontWeight.SemiBold,
                color = liveColor
            )
        }
    }
}

@Composable
internal fun WatchRoomWarnBadge(label: String) {
    val badgeShape = AvalonTheme.shapes.micro
    val warnColor = AvalonTheme.colors.statusWarn
    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(warnColor.copy(alpha = BADGE_BG_ALPHA))
            .border(1.dp, warnColor.copy(alpha = BADGE_BORDER_ALPHA), badgeShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        AvalonText(
            text = label,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold,
            color = warnColor
        )
    }
}

@Composable
internal fun WatchRoomHostBadge() {
    val badgeShape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(AvalonTheme.colors.bgOverlay.copy(alpha = HOST_BADGE_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.borderOverlay, badgeShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_host_badge),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
internal fun ParticipantAvatarsCluster(participants: List<WatchRoomParticipantDto>) {
    val displayed = participants.take(MAX_AVATARS_SHOWN)
    val remaining = participants.size - displayed.size
    Row(
        horizontalArrangement = Arrangement.spacedBy(AVATAR_OVERLAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        displayed.forEach { participant ->
            ParticipantMiniAvatar(participant = participant)
        }
        if (remaining > 0) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.bgElevated)
                    .border(1.dp, AvalonTheme.colors.borderSubtle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AvalonText(
                    text = "+$remaining",
                    style = AvalonTheme.typography.microCaption,
                    fontWeight = FontWeight.SemiBold,
                    color = AvalonTheme.colors.textMuted
                )
            }
        }
    }
}

@Composable
internal fun ParticipantMiniAvatar(
    participant: WatchRoomParticipantDto,
    modifier: Modifier = Modifier
) {
    val isOnline = participant.isOnline
    Box(modifier = modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(AvalonTheme.colors.bgElevated)
                .border(1.dp, AvalonTheme.colors.borderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AvalonText(
                text = participant.username.take(1).uppercase(),
                style = AvalonTheme.typography.microCaption,
                fontWeight = FontWeight.SemiBold,
                color = if (isOnline) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textMuted
            )
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.statusLive)
                    .border(1.dp, AvalonTheme.colors.bgCanvas, CircleShape)
            )
        }
    }
}

@Composable
internal fun ParticipantsStatusText(room: WatchRoomSummaryDto, isLive: Boolean) {
    val hasOnline = room.onlineParticipantsCount > 0
    val (participantsLabel, labelColor) = when {
        isLive && hasOnline -> {
            val text = stringResource(Res.string.watch_party_online_watching, room.onlineParticipantsCount)
            text to AvalonTheme.colors.statusLive
        }
        hasOnline -> {
            val text = stringResource(Res.string.watch_party_participants_count, room.onlineParticipantsCount)
            text to AvalonTheme.colors.textPrimary
        }
        else -> formatParticipantsCount(room.participantsCount) to AvalonTheme.colors.textSecondary
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasOnline) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.statusLive)
            )
        }
        AvalonText(
            text = participantsLabel,
            style = AvalonTheme.typography.microCaption,
            fontWeight = if (hasOnline) FontWeight.Medium else FontWeight.Normal,
            color = labelColor
        )
    }
}
