package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMediaId
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomQueryDefaults
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode

private const val ROOM_UPDATES_DEBOUNCE_MS = 100L
private const val SOLO_GRACE_PERIOD_MS = 45_000L

suspend fun WatchRoomSessionManager.getUserRooms(userId: Uuid): List<WatchRoomSummaryDto> {
    val dbRooms = watchRoomRepository.getRoomsForUser(
        userId = userId,
        limit = WatchRoomQueryDefaults.DEFAULT_LIMIT,
        offset = WatchRoomQueryDefaults.DEFAULT_OFFSET
    )
    return enrichRoomsWithLiveSessionState(dbRooms)
}

suspend fun WatchRoomSessionManager.getSavedRoomsForMedia(
    mediaId: String,
    currentUserId: Uuid
): List<WatchRoomSummaryDto> {
    val dbRooms = watchRoomRepository.getRoomsForMedia(
        mediaId = RoomMediaId(mediaId),
        currentUserId = currentUserId,
        limit = WatchRoomQueryDefaults.DEFAULT_LIMIT,
        offset = WatchRoomQueryDefaults.DEFAULT_OFFSET
    )
    return enrichRoomsWithLiveSessionState(dbRooms)
}

fun WatchRoomSessionManager.enrichRoomsWithLiveSessionState(
    rooms: List<WatchRoomSummaryDto>
): List<WatchRoomSummaryDto> {
    return rooms.map { room ->
        val session = sessions[room.id.value]?.takeIf { it.mode == RoomMode.PARTY }
        if (session == null) {
            room.copy(phase = WatchRoomPhase.LOBBY)
        } else {
            val sessionPhase = session.phase
            room.copy(
                phase = sessionPhase,
                participants = session.getParticipantList(),
                lastPositionSeconds = session.getCurrentPositionSeconds(),
                sourceType = session.sourceType ?: room.sourceType,
                sourceId = session.sourceId ?: room.sourceId,
                currentSeason = session.currentSeason ?: room.currentSeason,
                currentEpisode = session.currentEpisode ?: room.currentEpisode,
                status = if (sessionPhase == WatchRoomPhase.PLAYING_IN_SYNC) {
                    WatchRoomStatus.ACTIVE
                } else {
                    WatchRoomStatus.PAUSED
                }
            )
        }
    }
}

@OptIn(FlowPreview::class)
fun WatchRoomSessionManager.streamUserRooms(userId: Uuid): Flow<List<WatchRoomSummaryDto>> = flow {
    emit(getUserRooms(userId))
    roomUpdatesFlow
        .debounce(ROOM_UPDATES_DEBOUNCE_MS.milliseconds)
        .collect {
            emit(getUserRooms(userId))
        }
}

@OptIn(FlowPreview::class)
fun WatchRoomSessionManager.streamSavedRoomsForMedia(
    mediaId: String,
    currentUserId: Uuid
): Flow<List<WatchRoomSummaryDto>> = flow {
    emit(getSavedRoomsForMedia(mediaId, currentUserId))
    roomUpdatesFlow
        .debounce(ROOM_UPDATES_DEBOUNCE_MS.milliseconds)
        .collect {
            emit(getSavedRoomsForMedia(mediaId, currentUserId))
        }
}

suspend fun WatchRoomSessionManager.streamEvents(
    roomId: Uuid,
    user: AuthState.Authorized
): Flow<WatchRoomEvent>? {
    val session = sessions[roomId] ?: getOrCreateSession(roomId) ?: return null
    val role = if (session.hostUserId == user.userId.value) {
        WatchRoomParticipantRole.HOST
    } else {
        WatchRoomParticipantRole.MEMBER
    }
    val connectionId = Uuid.random()
    val _ = session.handleClientConnected(user.userId.value, user.username, role, connectionId)
    if (session.mode == RoomMode.SOLO) {
        soloCleanupJobs.remove(roomId)?.cancel()
    }

    return session.createEventsFlow(user, connectionId).onCompletion { cause ->
        withContext(NonCancellable) {
            logger.info(
                "[streamEvents] Client disconnected: room={}, user={}, cause={}",
                roomId,
                user.username,
                cause?.message ?: "Normal completion"
            )
            session.handleClientDisconnected(user.userId.value, connectionId)
            scheduleSoloGraceCleanupIfNeeded(roomId, session)
        }
    }
}

private fun WatchRoomSessionManager.scheduleSoloGraceCleanupIfNeeded(
    roomId: Uuid,
    session: WatchRoomSession
) {
    if (session.mode != RoomMode.SOLO || session.getOnlineCount() != 0) return
    soloCleanupJobs[roomId]?.cancel()
    soloCleanupJobs[roomId] = scope.launch {
        delay(SOLO_GRACE_PERIOD_MS)
        val active = sessions[roomId]
        if (active != null && active.mode == RoomMode.SOLO && active.getOnlineCount() == 0) {
            logger.info(
                "[SoloSession] 45s grace period expired. Cleaning up solo session {} for mediaId={}",
                roomId,
                active.mediaId
            )
            sessions.remove(roomId)
            active.close()
        }
        soloCleanupJobs.remove(roomId)
    }
}

suspend fun WatchRoomSessionManager.streamLobbyState(
    roomId: Uuid,
    user: AuthState.Authorized
): Flow<LobbyEvent>? {
    val session = getOrCreateSession(roomId) ?: return null
    val role = if (session.hostUserId == user.userId.value) {
        WatchRoomParticipantRole.HOST
    } else {
        WatchRoomParticipantRole.MEMBER
    }
    val connectionId = Uuid.random()
    val _ = session.handleClientConnected(user.userId.value, user.username, role, connectionId)

    return session.subscribeLobby().onCompletion {
        withContext(NonCancellable) {
            session.handleClientDisconnected(user.userId.value, connectionId)
        }
    }
}
