package org.ensodai.avalonmediacard.feature.watchparty.api

import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.ClockSyncPing
import org.ensodai.avalonmediacard.contract.model.ClockSyncPong
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.JoinRoomResult
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.SetLobbyStatusRequest
import org.ensodai.avalonmediacard.contract.model.UpdateRoomSourceRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomChatMessageDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.application.closeRoom
import org.ensodai.avalonmediacard.feature.watchparty.application.getRoomChatHistory
import org.ensodai.avalonmediacard.feature.watchparty.application.getSavedRoomsForMedia
import org.ensodai.avalonmediacard.feature.watchparty.application.getUserRooms
import org.ensodai.avalonmediacard.feature.watchparty.application.joinRoom
import org.ensodai.avalonmediacard.feature.watchparty.application.leaveRoom
import org.ensodai.avalonmediacard.feature.watchparty.application.sendChatMessage
import org.ensodai.avalonmediacard.feature.watchparty.application.sendPlaybackCommand
import org.ensodai.avalonmediacard.feature.watchparty.application.sendReaction
import org.ensodai.avalonmediacard.feature.watchparty.application.setLobbyStatus
import org.ensodai.avalonmediacard.feature.watchparty.application.streamEvents
import org.ensodai.avalonmediacard.feature.watchparty.application.streamLobbyState
import org.ensodai.avalonmediacard.feature.watchparty.application.streamSavedRoomsForMedia
import org.ensodai.avalonmediacard.feature.watchparty.application.streamUserRooms
import org.ensodai.avalonmediacard.feature.watchparty.application.triggerStartPlayback
import org.ensodai.avalonmediacard.feature.watchparty.application.updateRoomSource
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomPin
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomLookup
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam
import org.slf4j.LoggerFactory

private const val MAX_PIN_RETRIES = 5
private const val ROOM_PIN_MIN = 100_000
private const val ROOM_PIN_MAX = 999_999

/**
 * Серверная реализация RPC сервиса для совместного просмотра (Watch Party).
 */
// Реализация внешнего контрактного интерфейса WatchPartyRpcService (18 RPC-методов)
@Suppress("TooManyFunctions")
@Factory
class WatchPartyRpcServiceImpl(
    @InjectedParam private val session: RpcSessionContext,
    private val watchRoomRepository: WatchRoomRepository,
    private val watchRoomSessionManager: WatchRoomSessionManager,
    private val mediaCatalog: MediaCatalog,
    private val supervisor: BackgroundWorkerSupervisor,
    private val appDispatchers: AppDispatchers
) : WatchPartyRpcService {

    private val logger = LoggerFactory.getLogger(WatchPartyRpcServiceImpl::class.java)

    private fun currentAuthorizedUser(): AuthState.Authorized? =
        session.state.value as? AuthState.Authorized

    override suspend fun createRoom(request: CreateRoomRequest): WatchRoomDto {
        val authUser = currentAuthorizedUser()
            ?: throw SecurityException("Пользователь не авторизован")

        suspendRunCatching {
            val entityType = if (request.mediaType == MediaType.MOVIE) EntityType.MOVIE else EntityType.TV
            val _ = mediaCatalog.getMediaDetails(
                key = MediaKey(provider = MediaProvider.Tmdb, type = entityType, id = request.mediaId),
                requireSeasons = false,
                requireVideos = false
            )
        }.onFailure { e ->
            logger.warn("Could not pre-fetch media metadata for room creation: {}", e.message)
        }

        var pin = generateRoomPin()
        var retries = MAX_PIN_RETRIES
        while (retries > 0 && watchRoomRepository.findRoomByPin(RoomPin(pin)) is WatchRoomLookup.Found) {
            pin = generateRoomPin()
            retries--
        }

        val roomDto = watchRoomRepository.createRoom(authUser.userId.value, request, RoomPin(pin))
        val _ = watchRoomSessionManager.registerNewRoom(roomDto, authUser)
        logger.info("Room created by {}: roomId={}, pin={}", authUser.username, roomDto.id, pin)
        return roomDto
    }

    override suspend fun joinRoomByPin(pin: String): JoinRoomResult {
        val authUser = currentAuthorizedUser()
            ?: return JoinRoomResult.Error("Пользователь не авторизован")
        val cleanPin = pin.trim()
        val room = (watchRoomRepository.findRoomByPin(RoomPin(cleanPin)) as? WatchRoomLookup.Found)?.room
        val joinedRoom = room?.let { watchRoomSessionManager.joinRoom(it.id.value, authUser) }

        return when {
            room == null -> JoinRoomResult.Error("Комната с PIN-кодом $cleanPin не найдена")
            joinedRoom == null -> JoinRoomResult.Error("Не удалось войти в комнату")
            else -> {
                logger.info("User {} joined room {} by PIN", authUser.username, room.id)
                JoinRoomResult.Success(joinedRoom)
            }
        }
    }

    override suspend fun joinRoomById(roomId: WatchRoomId): JoinRoomResult {
        val authUser = currentAuthorizedUser()
            ?: return JoinRoomResult.Error("Пользователь не авторизован")
        val joinedRoom = watchRoomSessionManager.joinRoom(roomId.value, authUser)
        return if (joinedRoom != null) {
            logger.info("User {} joined room {} by ID", authUser.username, roomId)
            JoinRoomResult.Success(joinedRoom)
        } else {
            JoinRoomResult.Error("Комната не найдена или недоступна")
        }
    }

    override suspend fun getSavedRoomsForMedia(mediaId: String): List<WatchRoomSummaryDto> {
        val authUser = currentAuthorizedUser() ?: return emptyList()
        return watchRoomSessionManager.getSavedRoomsForMedia(mediaId, authUser.userId.value)
    }

    override fun streamSavedRoomsForMedia(mediaId: String): Flow<List<WatchRoomSummaryDto>> = flow {
        val authUser = currentAuthorizedUser()
        if (authUser == null) {
            emit(emptyList())
        } else {
            emitAll(watchRoomSessionManager.streamSavedRoomsForMedia(mediaId, authUser.userId.value))
        }
    }

    override suspend fun getUserRooms(): List<WatchRoomSummaryDto> {
        val authUser = currentAuthorizedUser() ?: return emptyList()
        val rooms = watchRoomSessionManager.getUserRooms(authUser.userId.value)
        rooms.filter { it.backdropUrl.isNullOrBlank() }.forEach { room ->
            supervisor.scope.launch(appDispatchers.pluginIo) {
                suspendRunCatching {
                    val entityType = if (room.mediaType == MediaType.MOVIE) EntityType.MOVIE else EntityType.TV
                    val key = MediaKey(provider = MediaProvider.Tmdb, type = entityType, id = room.mediaId)
                    val _ = mediaCatalog.getMediaDetails(key, requireSeasons = false, requireVideos = false)
                    watchRoomSessionManager.notifyRoomUpdated(room.id.value)
                }.onFailure { e ->
                    logger.debug("Failed background media enrichment for room {}: {}", room.id, e.message)
                }
            }
        }
        return rooms
    }

    override fun streamUserRooms(): Flow<List<WatchRoomSummaryDto>> = flow {
        val authUser = currentAuthorizedUser()
        if (authUser == null) {
            emit(emptyList())
        } else {
            emitAll(watchRoomSessionManager.streamUserRooms(authUser.userId.value))
        }
    }

    override suspend fun leaveRoom(roomId: WatchRoomId): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        logger.info("User {} left room {}", authUser.username, roomId)
        return watchRoomSessionManager.leaveRoom(roomId.value, authUser.userId.value)
    }

    override suspend fun closeRoom(roomId: WatchRoomId): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        logger.info("User {} requested to close room {}", authUser.username, roomId)
        return watchRoomSessionManager.closeRoom(roomId.value, authUser.userId.value)
    }

    override fun streamLobbyState(roomId: WatchRoomId): Flow<LobbyEvent> = flow {
        val authUser = currentAuthorizedUser()
        val lobbyFlow = authUser?.let { watchRoomSessionManager.streamLobbyState(roomId.value, it) }
        when {
            authUser == null -> emit(LobbyEvent.SystemNotice("Ошибка: вы не авторизованы"))
            lobbyFlow == null -> emit(LobbyEvent.SystemNotice("Комната не найдена или уже закрыта"))
            else -> emitAll(lobbyFlow)
        }
    }

    override suspend fun setLobbyStatus(roomId: WatchRoomId, request: SetLobbyStatusRequest): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.setLobbyStatus(roomId.value, authUser.userId.value, request)
    }

    override suspend fun updateRoomSource(request: UpdateRoomSourceRequest): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.updateRoomSource(
            userId = authUser.userId.value,
            request = request
        )
    }

    override suspend fun triggerStartPlayback(roomId: WatchRoomId): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.triggerStartPlayback(roomId.value, authUser.userId.value)
    }

    override fun streamRoomEvents(roomId: WatchRoomId): Flow<WatchRoomEvent> = flow {
        val authUser = currentAuthorizedUser()
        val eventFlow = authUser?.let { watchRoomSessionManager.streamEvents(roomId.value, it) }
        when {
            authUser == null -> emit(WatchRoomEvent.SystemNotice("Ошибка: вы не авторизованы"))
            eventFlow == null -> emit(WatchRoomEvent.SystemNotice("Комната не найдена или уже закрыта"))
            else -> emitAll(eventFlow)
        }
    }

    override suspend fun sendPlaybackCommand(roomId: WatchRoomId, command: RoomPlaybackCommand): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.sendPlaybackCommand(roomId.value, authUser.userId.value, command)
    }

    override suspend fun sendReaction(roomId: WatchRoomId, emoji: String): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.sendReaction(roomId.value, authUser.userId.value, emoji)
    }

    override suspend fun sendChatMessage(roomId: WatchRoomId, text: String, playbackPositionMs: Long): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.sendChatMessage(roomId.value, authUser.userId.value, text, playbackPositionMs)
    }

    override suspend fun getRoomChatHistory(
        roomId: WatchRoomId,
        season: Int?,
        episode: Int?
    ): List<WatchRoomChatMessageDto> =
        watchRoomSessionManager.getRoomChatHistory(roomId.value, season, episode)

    override suspend fun syncClock(ping: ClockSyncPing): ClockSyncPong {
        val receiveTime = Clock.System.now()
        return ClockSyncPong(
            clientSendTime = ping.clientSendTime,
            serverReceiveTime = receiveTime,
            serverTransmitTime = Clock.System.now()
        )
    }

    private fun generateRoomPin(): String =
        Random.nextInt(ROOM_PIN_MIN, ROOM_PIN_MAX).toString()
}
