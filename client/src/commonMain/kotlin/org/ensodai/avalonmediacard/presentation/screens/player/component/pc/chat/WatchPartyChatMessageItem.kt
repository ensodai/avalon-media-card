package org.ensodai.avalonmediacard.presentation.screens.player.component.pc.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_chat_sending
import avalonmediacard.client.generated.resources.watch_party_chat_you_fmt
import avalonmediacard.client.generated.resources.watch_party_host_badge
import avalonmediacard.client.generated.resources.watch_party_you
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerChatUiMessage
import org.jetbrains.compose.resources.stringResource

private const val HOST_AVATAR_AMBER = 0xFFD97706
private const val DEFAULT_AVATAR_SLATE = 0xFF374151
private const val HOST_NAME_GOLD = 0xFFFBBF24
private const val HOST_BADGE_TEXT_GOLD = 0xFFFDE68A
private const val HOST_BADGE_BG_ALPHA = 0.35f

/**
 * Элемент сообщения внутриплеерного чата.
 */
@Composable
fun WatchPartyChatMessageItem(
    message: PlayerChatUiMessage,
    onTimecodeClicked: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (message.isFromMe) Color.White.copy(alpha = 0.04f) else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        ChatMessageAvatar(message = message)
        ChatMessageBody(message = message, onTimecodeClicked = onTimecodeClicked)
    }
}

@Composable
private fun ChatMessageAvatar(message: PlayerChatUiMessage) {
    val initial = message.senderUsername.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val avatarBg = when {
        message.isFromMe -> Color.White.copy(alpha = 0.20f)
        message.isHost -> Color(HOST_AVATAR_AMBER)
        else -> Color(DEFAULT_AVATAR_SLATE)
    }
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(avatarBg),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = initial,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RowScope.ChatMessageBody(
    message: PlayerChatUiMessage,
    onTimecodeClicked: (Long) -> Unit
) {
    Column(modifier = Modifier.weight(1f)) {
        ChatMessageHeaderRow(message = message, onTimecodeClicked = onTimecodeClicked)
        Spacer(modifier = Modifier.height(2.dp))
        AvalonText(
            text = message.text,
            color = Color.White.copy(alpha = if (message.isSending) 0.55f else 0.95f),
            fontSize = 13.sp,
            lineHeight = 17.sp
        )
        if (message.isSending) {
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = stringResource(Res.string.watch_party_chat_sending),
                color = Color.White.copy(alpha = 0.40f),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun ChatMessageHeaderRow(
    message: PlayerChatUiMessage,
    onTimecodeClicked: (Long) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            val authorName = resolveChatAuthorName(message)
            AvalonText(
                text = authorName,
                color = if (message.isHost) Color(HOST_NAME_GOLD) else Color.White,
                fontSize = 12.sp,
                fontWeight = if (message.isFromMe || message.isHost) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (message.isHost) {
                ChatHostBadge()
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        ChatTimecodeChip(
            formattedPosition = message.formattedPosition,
            onClick = { onTimecodeClicked(message.rawPositionMs) }
        )
    }
}

@Composable
private fun resolveChatAuthorName(message: PlayerChatUiMessage): String {
    if (!message.isFromMe) return message.senderUsername
    return if (message.senderUsername.isNotBlank()) {
        stringResource(Res.string.watch_party_chat_you_fmt, message.senderUsername)
    } else {
        stringResource(Res.string.watch_party_you)
    }
}

@Composable
private fun ChatHostBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(HOST_AVATAR_AMBER).copy(alpha = HOST_BADGE_BG_ALPHA))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_host_badge),
            color = Color(HOST_BADGE_TEXT_GOLD),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ChatTimecodeChip(
    formattedPosition: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = 1.08f,
                shape = RoundedCornerShape(6.dp),
                activeBorderColor = Color.White.copy(alpha = 0.30f),
                activeBorderWidth = 1.dp,
                onClick = onClick
            )
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = formattedPosition,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
