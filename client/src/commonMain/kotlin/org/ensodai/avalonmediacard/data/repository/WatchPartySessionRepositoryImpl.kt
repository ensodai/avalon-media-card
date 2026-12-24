package org.ensodai.avalonmediacard.data.repository

import kotlinx.coroutines.flow.Flow
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.SetLobbyStatusRequest
import org.ensodai.avalonmediacard.contract.model.UpdateRoomSourceRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.domain.model.ReactionEmoji
import org.ensodai.avalonmediacard.domain.repository.WatchPartySessionRepository
import org.koin.core.annotation.Single
import kotlin.uuid.Uuid

@Single
class WatchPartySessionRepositoryImpl(
    private val rpcService: WatchPartyRpcService
) : WatchPartySessionRepository {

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

    override suspend fun sendReaction(roomId: Uuid, emoji: ReactionEmoji): Boolean =
        rpcService.sendReaction(WatchRoomId(roomId), emoji.value)
}
