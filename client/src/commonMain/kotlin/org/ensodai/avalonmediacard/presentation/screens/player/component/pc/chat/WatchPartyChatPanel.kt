package org.ensodai.avalonmediacard.presentation.screens.player.component.pc.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_collapse
import avalonmediacard.client.generated.resources.watch_party_chat_empty
import avalonmediacard.client.generated.resources.watch_party_chat_title
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquare
import org.ensodai.avalonmediacard.designsystem.components.AvalonDivider
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerChatActions
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerChatUiMessage
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.WatchPartyChatViewState
import org.jetbrains.compose.resources.stringResource

private const val CHAT_ACCENT_BLUE = 0xFF64B5F6
private const val UNREAD_BADGE_BG_RED = 0xFFE53935
private const val UNREAD_BADGE_TEXT_RED = 0xFFFF8A80
private const val ICON_CIRCLE_BG_ALPHA = 0.18f
private const val UNREAD_BADGE_BG_ALPHA = 0.30f

/**
 * Внутриплеерная панель чата совместного просмотра (левый оверлей).
 * Имеет единый со списком участников дизайн: сворачивается и разворачивается по клику на шапку.
 */
@Composable
fun WatchPartyChatPanel(
    chatState: WatchPartyChatViewState,
    actions: PlayerChatActions,
    episodeTitle: String?,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val isExpanded = chatState.isVisible

    LaunchedEffect(chatState.messages.size, isExpanded) {
        if (isExpanded && chatState.messages.isNotEmpty()) listState.animateScrollToItem(chatState.messages.size - 1)
    }

    val panelShape = if (isExpanded) RoundedCornerShape(20.dp) else RoundedCornerShape(22.dp)
    val animSpec = spring<androidx.compose.ui.unit.IntSize>(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = Spring.DampingRatioNoBouncy
    )
    Box(
        modifier = modifier
            .widthIn(max = 320.dp)
            .focusProperties { left = FocusRequester.Cancel }
            .animateContentSize(animSpec)
            .clip(panelShape)
            .background(AvalonTheme.colors.bgOverlay)
            .border(AvalonTheme.elevation.borderWidth, AvalonTheme.colors.borderOverlay, panelShape)
    ) {
        Column(modifier = Modifier.widthIn(max = 320.dp)) {
            ChatPanelHeader(isExpanded, chatState.unreadCount, chatState.messages.size) {
                actions.onToggleChatVisibility()
            }
            ChatPanelExpandedBody(isExpanded, chatState, actions, episodeTitle, listState)
        }
    }
}

@Composable
private fun ChatPanelHeader(
    isExpanded: Boolean,
    unreadCount: Int,
    totalCount: Int,
    onToggle: () -> Unit
) {
    val headerShape = if (isExpanded) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    } else {
        RoundedCornerShape(22.dp)
    }
    val activeWidth = if (isExpanded) AvalonTheme.elevation.borderWidth else AvalonTheme.elevation.focusBorderWidth
    val widthMod = if (isExpanded) Modifier.width(320.dp) else Modifier.wrapContentWidth()
    Row(
        modifier = Modifier
            .then(widthMod)
            .focusProperties { left = FocusRequester.Cancel }
            .tvAndWebHoverEffect(
                scaleTarget = if (isExpanded) 1.0f else 1.08f,
                shape = headerShape,
                activeBorderColor = AvalonTheme.colors.borderFocus,
                activeBorderWidth = activeWidth,
                defaultBorderColor = Color.Transparent,
                defaultBorderWidth = 0.dp,
                onClick = onToggle
            )
            .pointerHoverIcon(PointerIcon.Hand, overrideDescendants = true)
            .padding(horizontal = 14.dp, vertical = if (isExpanded) 10.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isExpanded) Arrangement.SpaceBetween else Arrangement.spacedBy(8.dp)
    ) {
        ChatHeaderContent(isExpanded = isExpanded, unreadCount = unreadCount, totalCount = totalCount)
    }
}

@Composable
private fun RowScope.ChatHeaderContent(
    isExpanded: Boolean,
    unreadCount: Int,
    totalCount: Int
) {
    ChatHeaderLeftInfo(
        isExpanded = isExpanded,
        unreadCount = unreadCount,
        totalCount = totalCount,
        modifier = if (isExpanded) Modifier.weight(1f, fill = false) else Modifier
    )
    if (isExpanded) {
        AvalonIcon(
            imageVector = Lucide.ChevronUp,
            contentDescription = stringResource(Res.string.common_collapse),
            tint = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ChatHeaderLeftInfo(
    isExpanded: Boolean,
    unreadCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val accentBlue = Color(CHAT_ACCENT_BLUE)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(accentBlue.copy(alpha = ICON_CIRCLE_BG_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = Lucide.MessageSquare,
                contentDescription = null,
                tint = accentBlue,
                modifier = Modifier.size(13.dp)
            )
        }
        if (isExpanded) {
            AvalonText(
                text = stringResource(Res.string.watch_party_chat_title),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        ChatHeaderCounterBadge(unreadCount = unreadCount, totalCount = totalCount)
    }
}

@Composable
private fun ChatHeaderCounterBadge(unreadCount: Int, totalCount: Int) {
    if (unreadCount > 0) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(UNREAD_BADGE_BG_RED).copy(alpha = UNREAD_BADGE_BG_ALPHA))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            AvalonText(
                text = "+$unreadCount",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(UNREAD_BADGE_TEXT_RED)
            )
        }
    } else if (totalCount > 0) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            AvalonText(
                text = totalCount.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun ChatPanelExpandedBody(
    isExpanded: Boolean,
    chatState: WatchPartyChatViewState,
    actions: PlayerChatActions,
    episodeTitle: String?,
    listState: LazyListState
) {
    val maxListHeight: Dp = 320.dp
    AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(modifier = Modifier.width(320.dp)) {
            AvalonDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)
            if (!episodeTitle.isNullOrBlank()) {
                AvalonText(
                    text = episodeTitle,
                    color = Color.White.copy(alpha = 0.40f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
            ChatMessagesContainer(chatState.messages, listState, maxListHeight, actions.onTimecodeClicked)
            AvalonDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)
            Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                WatchPartyChatInput(
                    text = chatState.inputText,
                    onTextChanged = actions.onInputTextChanged,
                    onInputFocusChanged = actions.onInputFocusChanged,
                    onSendMessage = actions.onSendMessage
                )
            }
        }
    }
}

@Composable
private fun ChatMessagesContainer(
    messages: List<PlayerChatUiMessage>,
    listState: LazyListState,
    maxListHeight: Dp,
    onTimecodeClicked: (Long) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxListHeight)
            .padding(horizontal = 12.dp)
    ) {
        if (messages.isEmpty()) {
            ChatEmptyMessagesPlaceholder()
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = maxListHeight)
            ) {
                items(messages, key = { it.id.toString() }) { message ->
                    WatchPartyChatMessageItem(
                        message = message,
                        onTimecodeClicked = onTimecodeClicked
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatEmptyMessagesPlaceholder() {
    Box(
        modifier = Modifier.fillMaxWidth().height(100.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            AvalonIcon(
                imageVector = Lucide.MessageSquare,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.20f),
                modifier = Modifier.size(28.dp)
            )
            AvalonText(
                text = stringResource(Res.string.watch_party_chat_empty),
                color = Color.White.copy(alpha = 0.40f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
