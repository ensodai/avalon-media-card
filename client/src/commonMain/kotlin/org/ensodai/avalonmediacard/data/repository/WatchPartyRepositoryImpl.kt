package org.ensodai.avalonmediacard.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.JoinRoomResult
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.SetLobbyStatusRequest
import org.ensodai.avalonmediacard.contract.model.UpdateRoomSourceRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.domain.repository.WatchPartyRepository
import org.koin.core.annotation.Single
import kotlin.uuid.Uuid

@Single
class WatchPartyRepositoryImpl(
    private val rpcService: WatchPartyRpcService
) : WatchPartyRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val userRoomsFlow: StateFlow<List<WatchRoomSummaryDto>> = flow {
        emitAll(rpcService.streamUserRooms())
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    override suspend fun refreshUserRooms(): List<WatchRoomSummaryDto> {
        return rpcService.getUserRooms()
    }

    override suspend fun createRoom(request: CreateRoomRequest): WatchRoomDto {
        val room = rpcService.createRoom(request)
        suspendRunCatching { refreshUserRooms() }
        return room
    }

    override suspend fun joinRoomByPin(pin: String): JoinRoomResult =
        rpcService.joinRoomByPin(pin)

    override suspend fun joinRoomById(roomId: Uuid): JoinRoomResult =
        rpcService.joinRoomById(WatchRoomId(roomId))

    override suspend fun getSavedRoomsForMedia(mediaId: String): List<WatchRoomSummaryDto> =
        rpcService.getSavedRoomsForMedia(mediaId)

    override fun streamSavedRoomsForMedia(mediaId: String): Flow<List<WatchRoomSummaryDto>> =
        rpcService.streamSavedRoomsForMedia(mediaId)

    override suspend fun getUserRooms(): List<WatchRoomSummaryDto> =
        refreshUserRooms()

    override suspend fun leaveRoom(roomId: Uuid): Boolean {
        val result = rpcService.leaveRoom(WatchRoomId(roomId))
        if (result) suspendRunCatching { refreshUserRooms() }
        return result
    }

    override suspend fun closeRoom(roomId: Uuid): Boolean {
        val result = rpcService.closeRoom(WatchRoomId(roomId))
        if (result) suspendRunCatching { refreshUserRooms() }
        return result
    }

    override fun streamLobbyState(roomId: Uuid): Flow<LobbyEvent> =
        rpcService.streamLobbyState(WatchRoomId(roomId))

    override suspend fun setLobbyStatus(roomId: Uuid, request: SetLobbyStatusRequest): Boolean =
        rpcService.setLobbyStatus(WatchRoomId(roomId), request)

    override suspend fun updateRoomSource(request: UpdateRoomSourceRequest): Boolean =
        rpcService.updateRoomSource(request)

    override suspend fun triggerStartPlayback(roomId: Uuid): Boolean =
        rpcService.triggerStartPlayback(WatchRoomId(roomId))

    override fun streamRoomEvents(roomId: Uuid): Flow<WatchRoomEvent> =
        rpcService.streamRoomEvents(WatchRoomId(roomId))

    override suspend fun sendPlaybackCommand(roomId: Uuid, command: RoomPlaybackCommand): Boolean =
        rpcService.sendPlaybackCommand(WatchRoomId(roomId), command)

    override suspend fun sendReaction(roomId: Uuid, emoji: String): Boolean =
        rpcService.sendReaction(WatchRoomId(roomId), emoji)
}
