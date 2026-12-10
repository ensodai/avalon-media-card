package org.ensodai.avalonmediacard.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.JoinRoomResult
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import kotlin.uuid.Uuid

interface WatchPartyRepository {
    val userRoomsFlow: StateFlow<List<WatchRoomSummaryDto>>
    suspend fun createRoom(request: CreateRoomRequest): WatchRoomDto
    suspend fun joinRoomByPin(pin: String): JoinRoomResult
    suspend fun joinRoomById(roomId: Uuid): JoinRoomResult
    suspend fun getSavedRoomsForMedia(mediaId: String): List<WatchRoomSummaryDto>
    fun streamSavedRoomsForMedia(mediaId: String): Flow<List<WatchRoomSummaryDto>>
    suspend fun refreshUserRooms(): List<WatchRoomSummaryDto>
    suspend fun leaveRoom(roomId: Uuid): Boolean
    suspend fun closeRoom(roomId: Uuid): Boolean
}
