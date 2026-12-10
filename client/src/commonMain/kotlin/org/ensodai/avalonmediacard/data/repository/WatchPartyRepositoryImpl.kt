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
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.domain.repository.WatchPartyRepository
import org.koin.core.annotation.Single
import kotlin.uuid.Uuid

private const val STOP_TIMEOUT_MS = 5000L

@Single
class WatchPartyRepositoryImpl(
    private val rpcService: WatchPartyRpcService
) : WatchPartyRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val userRoomsFlow: StateFlow<List<WatchRoomSummaryDto>> = flow {
        emitAll(rpcService.streamUserRooms())
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    override suspend fun refreshUserRooms(): List<WatchRoomSummaryDto> =
        rpcService.getUserRooms()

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
}
