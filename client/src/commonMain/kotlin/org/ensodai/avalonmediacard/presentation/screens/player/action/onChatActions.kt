package org.ensodai.avalonmediacard.presentation.screens.player.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerChatUiMessage
import kotlin.time.Clock
import kotlin.uuid.Uuid

private val logger = AppLogging.logger("PlayerChatActions")
private const val MILLIS_PER_SECOND = 1000.0
private const val MILLIS_PER_SECOND_LONG = 1000L
private const val SECONDS_PER_HOUR = 3600L
private const val SECONDS_PER_MINUTE = 60L
private const val TWO_DIGIT_THRESHOLD = 10L

/**
 * Создание связки действий чата с методами PlayerViewModel.
 */
fun PlayerViewModel.createPlayerChatActions(): PlayerChatActions = PlayerChatActions(
    onToggleChatVisibility = { onToggleChatVisibility() },
    onInputTextChanged = { onChatInputTextChanged(it) },
    onInputFocusChanged = { onChatInputFocusChanged(it) },
    onSendMessage = { onSendChatMessage() },
    onTimecodeClicked = { onChatTimecodeClicked(it) }
)

fun PlayerViewModel.onToggleChatVisibility() {
    updateViewState { state ->
        val newVisible = !state.chatState.isVisible
        val newUnread = if (newVisible) 0 else state.chatState.unreadCount
        state.copy(
            chatState = state.chatState.copy(
                isVisible = newVisible,
                unreadCount = newUnread
            )
        )
    }
}

fun PlayerViewModel.onChatInputTextChanged(newText: String) {
    updateViewState { state ->
        state.copy(
            chatState = state.chatState.copy(inputText = newText)
        )
    }
}

fun PlayerViewModel.onChatInputFocusChanged(isFocused: Boolean) {
    updateViewState { state ->
        val newUnread = if (isFocused) 0 else state.chatState.unreadCount
        state.copy(
            chatState = state.chatState.copy(
                isInputFocused = isFocused,
                unreadCount = newUnread
            )
        )
    }
}

fun PlayerViewModel.onSendChatMessage() {
    val text = viewState.value.chatState.inputText.trim()
    val roomId = viewState.value.watchRoomId
    if (text.isBlank() || roomId == null) return

    val posMs = resolveCurrentChatPositionMs()
    val tempId = Uuid.random()
    val optimisticMessage = buildOptimisticChatMessage(tempId = tempId, text = text, posMs = posMs)

    updateViewState { state ->
        state.copy(
            chatState = state.chatState.copy(
                inputText = "",
                messages = state.chatState.messages + optimisticMessage
            )
        )
    }

    viewModelScope.launch {
        try {
            val success = rpcService.sendChatMessage(
                roomId = WatchRoomId(roomId),
                text = text,
                playbackPositionMs = posMs
            )
            if (!success) {
                removePendingChatMessage(tempId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(e) { "Failed to send watch party chat message" }
            removePendingChatMessage(tempId)
        }
    }
}

private fun PlayerViewModel.resolveCurrentChatPositionMs(): Long {
    val rawSeconds = activeController?.state?.currentTime ?: viewState.value.currentTime
    return (rawSeconds * MILLIS_PER_SECOND).toLong().coerceAtLeast(0L)
}

private fun PlayerViewModel.buildOptimisticChatMessage(
    tempId: Uuid,
    text: String,
    posMs: Long
): PlayerChatUiMessage {
    val state = viewState.value
    val currentUid = state.currentUserId.orEmpty()
    val myUserUuid = Uuid.parseOrNull(currentUid) ?: Uuid.NIL
    val myUsername = state.watchRoomParticipants
        .find { it.userId.toString() == currentUid }
        ?.username
        .orEmpty()
    return PlayerChatUiMessage(
        id = tempId,
        senderUserId = myUserUuid,
        senderUsername = myUsername,
        senderAvatarUrl = null,
        text = text,
        formattedPosition = formatChatTimecode(posMs),
        rawPositionMs = posMs,
        isFromMe = true,
        isHost = state.isEffectiveHost,
        isSending = true,
        createdAt = Clock.System.now()
    )
}

private fun PlayerViewModel.removePendingChatMessage(tempId: Uuid) {
    updateViewState { state ->
        state.copy(
            chatState = state.chatState.copy(
                messages = state.chatState.messages.filter { it.id != tempId }
            )
        )
    }
}

fun PlayerViewModel.onChatTimecodeClicked(rawPositionMs: Long) {
    val targetSeconds = (rawPositionMs / MILLIS_PER_SECOND).coerceAtLeast(0.0)
    onSeek(targetSeconds)
}

fun formatChatTimecode(positionMs: Long): String {
    val totalSeconds = (positionMs / MILLIS_PER_SECOND_LONG).coerceAtLeast(0L)
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = (totalSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    val mStr = if (minutes < TWO_DIGIT_THRESHOLD) "0$minutes" else minutes.toString()
    val sStr = if (seconds < TWO_DIGIT_THRESHOLD) "0$seconds" else seconds.toString()
    return if (hours > 0) "$hours:$mStr:$sStr" else "$mStr:$sStr"
}
