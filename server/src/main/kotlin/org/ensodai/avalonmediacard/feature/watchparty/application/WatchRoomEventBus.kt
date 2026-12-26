package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.uuid.Uuid
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.slf4j.LoggerFactory


/**
 * Реактивная шина событий комнаты [WatchRoomSession] для плеера (TrueSync)
 * и предстартового лобби, а также уведомлений об изменении состояния комнаты.
 */
internal class WatchRoomEventBus(
    private val roomId: Uuid,
    private val mode: RoomMode,
    private val onRoomStateChanged: (roomId: Uuid) -> Unit
) {
    private val logger = LoggerFactory.getLogger(WatchRoomEventBus::class.java)

    private val _events = MutableSharedFlow<WatchRoomEvent>(
        replay = 1,
        extraBufferCapacity = EVENT_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: Flow<WatchRoomEvent> = _events.asSharedFlow()

    private val _lobbyEvents = MutableSharedFlow<LobbyEvent>(
        extraBufferCapacity = EVENT_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val lobbyEvents: Flow<LobbyEvent> = _lobbyEvents.asSharedFlow()

    fun notifyRoomStateChanged() {
        if (mode != RoomMode.PARTY) return
        try {
            onRoomStateChanged(roomId)
        } catch (e: IllegalStateException) {
            logger.warn("Error invoking onRoomStateChanged for room $roomId", e)
        }
    }

    fun tryEmitSyncState(state: WatchRoomEvent.SyncState, triggeredByUserId: Uuid?) {
        logger.info(
            "[TrueSync:Server] Room {}: Emitting SyncState: isPlaying={}, anchorPositionMs={} ms, " +
                "anchorServerTime={}, triggeredBy={}",
            roomId,
            state.isPlaying,
            state.anchorPositionMs,
            state.anchorServerTime,
            triggeredByUserId
        )
        _events.tryEmit(state)
    }

    suspend fun emitRoomEvent(event: WatchRoomEvent) {
        _events.emit(event)
    }

    suspend fun emitLobbyEvent(event: LobbyEvent) {
        _lobbyEvents.emit(event)
    }

    suspend fun emitClosedNotices() {
        if (mode == RoomMode.PARTY) {
            _events.emit(WatchRoomEvent.SystemNotice(ROOM_CLOSED_NOTICE))
            _lobbyEvents.emit(LobbyEvent.SystemNotice(ROOM_CLOSED_NOTICE))
        }
    }

    fun createEventsFlow(
        user: AuthState.Authorized,
        syncStateProvider: () -> WatchRoomEvent.SyncState,
        participantsProvider: () -> List<WatchRoomParticipantDto>,
        chatSnapshotProvider: () -> WatchRoomEvent.ChatHistorySnapshot
    ): Flow<WatchRoomEvent> {
        if (mode == RoomMode.SOLO) {
            return flow {
                logger.debug("[SoloRoom] Event stream opened for user {} in solo room {}", user.username, roomId)
                emit(WatchRoomEvent.SystemNotice("Solo session active"))
                val heartbeats = flow {
                    while (currentCoroutineContext().isActive) {
                        delay(SOLO_HEARTBEAT_INTERVAL_MS)
                        emit(WatchRoomEvent.SystemNotice("keepalive"))
                    }
                }
                emitAll(merge(events, heartbeats))
            }
        }
        return flow {
            emit(syncStateProvider())
            emit(WatchRoomEvent.ParticipantsUpdated(participantsProvider()))
            emit(chatSnapshotProvider())
            emitAll(events)
        }
    }

    fun subscribeLobby(
        snapshotProvider: () -> LobbyEvent.InitialSnapshot,
        transitionProvider: () -> LobbyEvent.TransitionToPlayer?
    ): Flow<LobbyEvent> = flow {
        emit(snapshotProvider())
        transitionProvider()?.let { emit(it) }
        emitAll(lobbyEvents)
    }

    private companion object {
        const val EVENT_BUFFER_CAPACITY = 64
        const val SOLO_HEARTBEAT_INTERVAL_MS = 20_000L
        const val ROOM_CLOSED_NOTICE = "Комната была закрыта хостом."
    }
}
