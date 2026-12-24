package org.ensodai.avalonmediacard.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.JoinRoomResult
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.domain.model.RoomMediaId
import org.ensodai.avalonmediacard.domain.model.WatchRoomPin
import kotlin.uuid.Uuid

interface WatchPartyRepository {
    val userRoomsFlow: StateFlow<List<WatchRoomSummaryDto>>
    suspend fun createRoom(request: CreateRoomRequest): WatchRoomDto
    suspend fun joinRoomByPin(pin: WatchRoomPin): JoinRoomResult
    suspend fun joinRoomById(roomId: Uuid): JoinRoomResult
    suspend fun getSavedRoomsForMedia(mediaId: RoomMediaId): List<WatchRoomSummaryDto>
    fun streamSavedRoomsForMedia(mediaId: RoomMediaId): Flow<List<WatchRoomSummaryDto>>
    suspend fun refreshUserRooms(): List<WatchRoomSummaryDto>
    suspend fun leaveRoom(roomId: Uuid): Boolean
    suspend fun closeRoom(roomId: Uuid): Boolean
}
