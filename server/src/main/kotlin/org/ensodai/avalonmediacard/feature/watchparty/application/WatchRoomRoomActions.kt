package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.SetLobbyStatusRequest
import org.ensodai.avalonmediacard.contract.model.UpdateRoomSourceRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomChatMessageDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.feature.watchparty.domain.OptionalEpisodeIndex
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomSourceId
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomSourceType
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomLookup

suspend fun WatchRoomSessionManager.joinRoom(roomId: Uuid, user: AuthState.Authorized): WatchRoomDto? {
    val session = getOrCreateSession(roomId)
    val isHost = session?.hostUserId == user.userId.value
    val role = if (isHost) WatchRoomParticipantRole.HOST else WatchRoomParticipantRole.MEMBER

    if (session != null) {
        val _ = session.addOrUpdateParticipant(user.userId.value, user.username, role, isOnline = false)
        val _ = watchRoomRepository.addParticipant(roomId, user.userId.value, role)
        notifyRoomUpdated(roomId)
    }

    val dbRoom = session?.let {
        (watchRoomRepository.findRoomById(roomId) as? WatchRoomLookup.Found)?.room
    }
    return if (session != null && dbRoom != null) {
        dbRoom.copy(
            joinPin = if (isHost) dbRoom.joinPin else null,
            participants = session.getParticipantList(),
            phase = session.phase,
            sourceType = session.sourceType,
            sourceId = session.sourceId,
            currentSeason = session.currentSeason,
            currentEpisode = session.currentEpisode,
            lastPositionSeconds = session.getCurrentPositionSeconds()
        )
    } else {
        null
    }
}

suspend fun WatchRoomSessionManager.leaveRoom(roomId: Uuid, userId: Uuid): Boolean {
    sessions[roomId]?.removeParticipant(userId)
    val _ = watchRoomRepository.removeParticipant(roomId, userId)
    notifyRoomUpdated(roomId)
    return true
}

suspend fun WatchRoomSessionManager.closeRoom(roomId: Uuid, hostUserId: Uuid): Boolean {
    val session = sessions[roomId]
    val canClose = session != null && session.hostUserId == hostUserId
    if (!canClose) {
        if (session != null) {
            logger.warn("User {} tried to close room {} without host privileges", hostUserId, roomId)
        }
        return false
    }
    session.close()
    sessions.remove(roomId)
    watchRoomRepository.updateRoomStatus(roomId, WatchRoomStatus.ARCHIVED)
    notifyRoomUpdated(roomId)
    return true
}

suspend fun WatchRoomSessionManager.updateRoomSource(
    userId: Uuid,
    request: UpdateRoomSourceRequest
): Boolean {
    val roomId = request.roomId.value
    val session = sessions[roomId] ?: getOrCreateSession(roomId)
    val updated = if (session == null || session.hostUserId != userId) {
        if (session != null) {
            logger.warn("User {} tried to update source for room {} without host privileges", userId, roomId)
        }
        false
    } else if (
        !watchRoomRepository.updateRoomSource(
            roomId,
            RoomSourceType(request.sourceType),
            RoomSourceId(request.sourceId),
            request.season?.let(OptionalEpisodeIndex::Value) ?: OptionalEpisodeIndex.Unset,
            request.episode?.let(OptionalEpisodeIndex::Value) ?: OptionalEpisodeIndex.Unset
        )
    ) {
        false
    } else {
        session.updateSource(request.sourceType, request.sourceId, request.sourceName, request.season, request.episode)
        notifyRoomUpdated(roomId)
        true
    }
    return updated
}

suspend fun WatchRoomSessionManager.sendPlaybackCommand(
    roomId: Uuid,
    userId: Uuid,
    command: RoomPlaybackCommand
): Boolean {
    val session = sessions[roomId] ?: getOrCreateSession(roomId) ?: return false
    return session.handleCommand(userId, command)
}

suspend fun WatchRoomSessionManager.sendReaction(
    roomId: Uuid,
    userId: Uuid,
    emoji: String
): Boolean {
    val session = sessions[roomId] ?: return false
    return session.sendReaction(userId, emoji)
}

suspend fun WatchRoomSessionManager.sendChatMessage(
    roomId: Uuid,
    userId: Uuid,
    text: String,
    playbackPositionMs: Long
): Boolean {
    val session = sessions[roomId] ?: return false
    return session.sendChatMessage(userId, text, playbackPositionMs)
}

fun WatchRoomSessionManager.getRoomChatHistory(
    roomId: Uuid,
    season: Int?,
    episode: Int?
): List<WatchRoomChatMessageDto> {
    val session = sessions[roomId] ?: return emptyList()
    return session.getChatHistory(season, episode)
}

suspend fun WatchRoomSessionManager.setLobbyStatus(
    roomId: Uuid,
    userId: Uuid,
    request: SetLobbyStatusRequest
): Boolean {
    val session = sessions[roomId] ?: getOrCreateSession(roomId) ?: return false
    return session.setLobbyStatus(userId, request.intent, request.isReady)
}

suspend fun WatchRoomSessionManager.triggerStartPlayback(
    roomId: Uuid,
    userId: Uuid
): Boolean {
    val session = sessions[roomId] ?: getOrCreateSession(roomId) ?: return false
    return session.triggerStartPlayback(userId)
}
