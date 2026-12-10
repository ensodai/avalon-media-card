package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.watch_party_btn_leave
import avalonmediacard.client.generated.resources.watch_party_btn_start_playback
import avalonmediacard.client.generated.resources.watch_party_pin_label
import avalonmediacard.client.generated.resources.watch_party_ready_check
import avalonmediacard.client.generated.resources.watch_party_ready_status_ready
import avalonmediacard.client.generated.resources.watch_party_waiting_host
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

private const val PIN_GROUP_SIZE = 3
private const val NOTICE_BG_ALPHA = 0.15f
private const val NOTICE_BORDER_ALPHA = 0.35f
private const val READY_BG_ALPHA = 0.25f
private const val PIN_BORDER_ALPHA = 0.5f

private val NoticeWarnColor = Color(0xFFFFB74D)
private val ReadyGreen = Color(0xFF4CAF50)
private val ReadyLightGreen = Color(0xFF81C784)

@Composable
internal fun LobbyTvCloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .tvAndWebHoverEffect(scaleTarget = 1.1f, shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.X,
            contentDescription = stringResource(Res.string.common_close),
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
internal fun LobbyTvPinBadge(joinPin: String) {
    val controlShape = AvalonTheme.shapes.control
    Box(
        modifier = Modifier
            .clip(controlShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(
                AvalonTheme.elevation.borderWidth,
                AvalonTheme.colors.accentPrimary.copy(alpha = PIN_BORDER_ALPHA),
                controlShape
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.watch_party_pin_label).replace(":", "").uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.6f),
                letterSpacing = 1.sp
            )
            AvalonText(
                text = "${joinPin.take(PIN_GROUP_SIZE)} ${joinPin.takeLast(PIN_GROUP_SIZE)}",
                style = AvalonTheme.typography.monoTech,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AvalonTheme.colors.accentPrimary,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
internal fun LobbyTvNoticeBanner(notice: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NoticeWarnColor.copy(alpha = NOTICE_BG_ALPHA))
            .border(1.dp, NoticeWarnColor.copy(alpha = NOTICE_BORDER_ALPHA), shape)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AvalonText(
            text = notice,
            fontSize = 13.sp,
            color = NoticeWarnColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun LobbyTvBottomBar(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    screenPadding: androidx.compose.ui.unit.Dp
) {
    val totalParticipants = state.participants.size
    val readyParticipants = state.participants.count { it.isReady }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = screenPadding, end = screenPadding, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LobbyTvLeaveButton(onClick = actions.onLeaveRoom)
        if (state.isHost) {
            LobbyTvHostStartButton(
                isStartingPlayback = state.isStartingPlayback,
                readyParticipants = readyParticipants,
                totalParticipants = totalParticipants,
                onClick = actions.onStartPlayback,
                modifier = Modifier.weight(1f)
            )
        } else {
            LobbyTvParticipantReadyButton(
                isReady = state.myIsReady,
                onClick = actions.onToggleReady,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LobbyTvLeaveButton(onClick: () -> Unit) {
    val leaveShape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .height(52.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.04f,
                shape = leaveShape,
                activeBorderColor = Color.White.copy(alpha = 0.6f),
                onClick = onClick
            )
            .background(Color.White.copy(alpha = 0.08f), leaveShape)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_btn_leave),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun LobbyTvHostStartButton(
    isStartingPlayback: Boolean,
    readyParticipants: Int,
    totalParticipants: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val startShape = AvalonTheme.shapes.control
    Row(
        modifier = modifier
            .height(52.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.03f,
                shape = startShape,
                activeBorderWidth = AvalonTheme.elevation.focusBorderWidth,
                activeBorderColor = AvalonTheme.colors.borderFocus,
                onClick = onClick
            )
            .background(Color.White, startShape),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isStartingPlayback) {
            AvalonCircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.Black, strokeWidth = 2.5.dp)
        } else {
            AvalonIcon(Lucide.Play, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            val baseLabel = stringResource(Res.string.watch_party_btn_start_playback)
            val label = if (totalParticipants > 0) "$baseLabel ($readyParticipants/$totalParticipants)" else baseLabel
            AvalonText(text = label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        }
    }
}

@Composable
private fun LobbyTvParticipantReadyButton(
    isReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val readyShape = RoundedCornerShape(14.dp)
    val readyBgColor = if (isReady) ReadyGreen.copy(alpha = READY_BG_ALPHA) else Color.White.copy(alpha = 0.10f)
    val readyBorderColor = if (isReady) ReadyGreen else Color.White.copy(alpha = 0.25f)

    Row(
        modifier = modifier
            .height(52.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.03f,
                shape = readyShape,
                activeBorderWidth = 2.dp,
                activeBorderColor = if (isReady) ReadyGreen else Color.White,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = readyBorderColor,
                onClick = onClick
            )
            .background(readyBgColor, readyShape),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        LobbyTvReadyButtonContent(isReady = isReady)
    }
}

@Composable
private fun LobbyTvReadyButtonContent(isReady: Boolean) {
    if (isReady) {
        AvalonIcon(Lucide.Check, contentDescription = null, tint = ReadyGreen, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        val readyText = stringResource(Res.string.watch_party_ready_status_ready)
        val waitingText = stringResource(Res.string.watch_party_waiting_host)
        AvalonText(
            text = "$readyText ($waitingText)",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = ReadyLightGreen
        )
    } else {
        AvalonText(
            text = stringResource(Res.string.watch_party_ready_check),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}
