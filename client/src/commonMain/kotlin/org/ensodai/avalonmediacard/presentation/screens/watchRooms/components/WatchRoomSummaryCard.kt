package org.ensodai.avalonmediacard.presentation.screens.watchRooms.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_paused_at
import avalonmediacard.client.generated.resources.watch_party_status_buffering
import avalonmediacard.client.generated.resources.watch_party_status_paused
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

private const val CARD_HEIGHT_DP = 210
private const val CARD_HOVER_SCALE = 1.02f
private const val TICK_INTERVAL_MS = 1000
private const val GRADIENT_TOP_ALPHA = 0.35f
private const val GRADIENT_STOP_1 = 0.22f
private const val GRADIENT_STOP_2 = 0.45f
private const val GRADIENT_STOP_3 = 0.72f
private const val GRADIENT_MID_ALPHA = 0.65f
private const val GRADIENT_BOTTOM_ALPHA = 0.94f

@Composable
fun WatchRoomSummaryCard(
    room: WatchRoomSummaryDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = room.phase.isLivePhase()
    val currentPositionSeconds = rememberLivePositionSeconds(room, isLive)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CARD_HEIGHT_DP.dp)
            .tvAndWebHoverEffect(
                scaleTarget = CARD_HOVER_SCALE,
                webHoverScale = 1.0f,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = AvalonTheme.colors.borderSubtle,
                webHoverBorderWidth = 1.dp,
                webHoverBorderColor = AvalonTheme.colors.borderStrong,
                activeBorderWidth = 2.dp,
                activeBorderColor = AvalonTheme.colors.accentPrimary,
                shape = AvalonTheme.shapes.media,
                tiltEnabled = false,
                onClick = onClick
            )
            .background(AvalonTheme.colors.bgElevated)
    ) {
        WatchRoomCardBackdrop(backdropUrl = room.backdropUrl)
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            WatchRoomCardTopRow(room = room, currentPositionSeconds = currentPositionSeconds)
            WatchRoomCardBottomInfo(room = room, isLive = isLive)
        }
    }
}

@Composable
private fun rememberLivePositionSeconds(room: WatchRoomSummaryDto, isLive: Boolean): Long {
    val position by produceState(
        initialValue = room.lastPositionSeconds,
        key1 = room.id,
        key2 = room.lastPositionSeconds,
        key3 = isLive
    ) {
        value = room.lastPositionSeconds
        if (isLive) {
            val startLocalTime = Clock.System.now()
            val baseSeconds = room.lastPositionSeconds
            while (true) {
                delay(TICK_INTERVAL_MS.milliseconds)
                val elapsed = (Clock.System.now() - startLocalTime).inWholeSeconds
                value = baseSeconds + elapsed
            }
        }
    }
    return position
}

@Composable
private fun WatchRoomCardBackdrop(backdropUrl: String?) {
    if (!backdropUrl.isNullOrBlank()) {
        ShimmerImage(
            model = backdropUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            shape = AvalonTheme.shapes.media,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = GRADIENT_TOP_ALPHA),
                        GRADIENT_STOP_1 to Color.Transparent,
                        GRADIENT_STOP_2 to Color.Transparent,
                        GRADIENT_STOP_3 to Color.Black.copy(alpha = GRADIENT_MID_ALPHA),
                        1.0f to Color.Black.copy(alpha = GRADIENT_BOTTOM_ALPHA)
                    )
                )
            )
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(AvalonTheme.colors.bgElevated, AvalonTheme.colors.bgSurface))
            )
        )
    }
}

@Composable
private fun WatchRoomCardTopRow(room: WatchRoomSummaryDto, currentPositionSeconds: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            room.phase.isLivePhase() -> WatchRoomLiveBadge(currentPositionSeconds)
            room.phase == WatchRoomPhase.FORCE_PAUSED -> {
                val label = if (currentPositionSeconds > 0L) {
                    stringResource(Res.string.watch_party_paused_at, formatTimeSeconds(currentPositionSeconds))
                } else {
                    stringResource(Res.string.watch_party_status_paused)
                }
                WatchRoomWarnBadge(label)
            }
            room.phase.isBufferingPhase() -> {
                WatchRoomWarnBadge(stringResource(Res.string.watch_party_status_buffering))
            }
            else -> Spacer(modifier = Modifier.width(1.dp))
        }
        if (room.isHost) {
            WatchRoomHostBadge()
        }
    }
}

@Composable
private fun WatchRoomCardBottomInfo(room: WatchRoomSummaryDto, isLive: Boolean) {
    val (displayHeadline, subtitleText) = resolveRoomHeadlineAndSubtitle(room)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvalonText(
            text = displayHeadline,
            style = AvalonTheme.typography.cardTitle,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = AvalonTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitleText.isNotBlank()) {
            AvalonText(
                text = subtitleText,
                style = AvalonTheme.typography.metadata,
                fontSize = 13.sp,
                color = AvalonTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (room.participants.isNotEmpty()) {
                ParticipantAvatarsCluster(participants = room.participants)
            }
            ParticipantsStatusText(room = room, isLive = isLive)
        }
    }
}

private fun WatchRoomPhase.isLivePhase(): Boolean =
    this == WatchRoomPhase.PLAYING_IN_SYNC || this == WatchRoomPhase.STARTING_SCHEDULED

private fun WatchRoomPhase.isBufferingPhase(): Boolean =
    this == WatchRoomPhase.PREPARING || this == WatchRoomPhase.PARTIAL_BUFFERING

