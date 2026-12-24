package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.contract.model.WatchRoomChatMessageDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode

private const val MAX_CHAT_MESSAGE_LENGTH = 1000

fun WatchRoomSession.createEventsFlow(
    user: AuthState.Authorized,
    @Suppress("UNUSED_PARAMETER") connectionId: Uuid
): Flow<WatchRoomEvent> = eventBus.createEventsFlow(
    user = user,
    syncStateProvider = ::getCurrentSyncState,
    participantsProvider = ::getParticipantList,
    chatSnapshotProvider = {
        WatchRoomEvent.ChatHistorySnapshot(
            season = currentSeason,
            episode = currentEpisode,
            messages = getChatHistory(currentSeason, currentEpisode)
        )
    }
)

fun WatchRoomSession.subscribeLobby(): Flow<LobbyEvent> = eventBus.subscribeLobby(
    snapshotProvider = {
        LobbyEvent.InitialSnapshot(
            roomStatus = WatchRoomStatus.ACTIVE,
            participants = getParticipantList(),
            sourceType = sourceType,
            sourceId = sourceId,
            season = currentSeason,
            episode = currentEpisode
        )
    },
    transitionProvider = {
        if (phase == RoomPhase.PLAYING_IN_SYNC || phase == RoomPhase.STARTING_SCHEDULED) {
            LobbyEvent.TransitionToPlayer(
                playAtServerTime = Clock.System.now(),
                season = currentSeason,
                episode = currentEpisode,
                startPositionSeconds = getCurrentPositionSeconds()
            )
        } else {
            null
        }
    }
)

suspend fun WatchRoomSession.setLobbyStatus(
    userId: Uuid,
    intent: WatchParticipantIntent,
    isReady: Boolean
): Boolean = mutex.withLock {
    if (mode != RoomMode.PARTY) return@withLock true
    val participant = roster.get(userId) ?: return@withLock false
    participant.intent = intent
    participant.isReady = isReady

    eventBus.emitLobbyEvent(LobbyEvent.ParticipantUpdated(participant.toDto()))
    eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
    true
}

suspend fun WatchRoomSession.triggerStartPlayback(userId: Uuid): Boolean = mutex.withLock {
    commandHandler.triggerStartPlaybackLocked(userId, controlMode)
}

suspend fun WatchRoomSession.handleCommand(userId: Uuid, command: RoomPlaybackCommand): Boolean = mutex.withLock {
    commandHandler.handleCommandLocked(userId, controlMode, command)
}

suspend fun WatchRoomSession.sendReaction(userId: Uuid, emoji: String): Boolean {
    val participant = if (mode == RoomMode.PARTY) roster.get(userId) else null
    if (mode == RoomMode.PARTY && participant != null) {
        eventBus.emitRoomEvent(
            WatchRoomEvent.ReactionTriggered(
                userId = UserId(userId),
                username = participant.username,
                emoji = emoji
            )
        )
    }
    return mode != RoomMode.PARTY || participant != null
}

suspend fun WatchRoomSession.sendChatMessage(
    userId: Uuid,
    text: String,
    playbackPositionMs: Long
): Boolean = mutex.withLock {
    val participant = if (mode == RoomMode.PARTY) roster.get(userId) else null
    val cleanText = text.trim()
    val validText = cleanText.isNotBlank() && cleanText.length <= MAX_CHAT_MESSAGE_LENGTH
    if (participant != null && validText) {
        val message = chatStore.addMessage(
            NewChatMessage(
                roomId = roomId,
                senderUserId = userId,
                senderUsername = participant.username,
                senderAvatarUrl = null,
                text = cleanText,
                playbackPositionMs = playbackPositionMs,
                episodeKey = EpisodeChatKey(currentSeason, currentEpisode)
            )
        )
        eventBus.emitRoomEvent(WatchRoomEvent.ChatMessageReceived(message))
        true
    } else {
        false
    }
}

fun WatchRoomSession.getChatHistory(season: Int?, episode: Int?): List<WatchRoomChatMessageDto> =
    chatStore.getHistory(season, episode)
