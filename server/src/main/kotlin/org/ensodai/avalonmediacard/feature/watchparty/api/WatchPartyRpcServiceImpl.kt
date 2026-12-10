package org.ensodai.avalonmediacard.feature.watchparty.api

import kotlin.random.Random
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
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
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam
import org.slf4j.LoggerFactory


/**
 * Серверная реализация RPC сервиса для совместного просмотра (Watch Party).
 */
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

    private fun currentAuthorizedUser(): AuthState.Authorized? {
        return session.state.value as? AuthState.Authorized
    }

    override suspend fun createRoom(request: CreateRoomRequest): WatchRoomDto {
        val authUser = currentAuthorizedUser()
            ?: throw IllegalStateException("Пользователь не авторизован")

        try {
            val entityType = if (request.mediaType == MediaType.MOVIE) EntityType.MOVIE else EntityType.TV
            mediaCatalog.getMediaDetails(
                key = MediaKey(provider = MediaProvider.Tmdb, type = entityType, id = request.mediaId),
                requireSeasons = false,
                requireVideos = false
            )
        } catch (e: Exception) {
            logger.warn("Could not pre-fetch media metadata for room creation: {}", e.message)
        }

        var pin = generateRoomPin()
        var retries = 5
        while (retries > 0 && watchRoomRepository.findRoomByPin(pin) != null) {
            pin = generateRoomPin()
            retries--
        }

        val roomDto = watchRoomRepository.createRoom(
            hostUserId = authUser.userId.value,
            request = request,
            pin = pin
        )

        watchRoomSessionManager.registerNewRoom(roomDto, authUser)
        logger.info("Room created by {}: roomId={}, pin={}", authUser.username, roomDto.id, pin)
        return roomDto
    }

    override suspend fun joinRoomByPin(pin: String): JoinRoomResult {
        val authUser = currentAuthorizedUser()
            ?: return JoinRoomResult.Error("Пользователь не авторизован")

        val cleanPin = pin.trim()
        val room = watchRoomRepository.findRoomByPin(cleanPin)
            ?: return JoinRoomResult.Error("Комната с PIN-кодом $cleanPin не найдена")

        val joinedRoom = watchRoomSessionManager.joinRoom(room.id.value, authUser)
            ?: return JoinRoomResult.Error("Не удалось войти в комнату")

        logger.info("User {} joined room {} by PIN", authUser.username, room.id)
        return JoinRoomResult.Success(joinedRoom)
    }

    override suspend fun joinRoomById(roomId: WatchRoomId): JoinRoomResult {
        val authUser = currentAuthorizedUser()
            ?: return JoinRoomResult.Error("Пользователь не авторизован")

        val joinedRoom = watchRoomSessionManager.joinRoom(roomId.value, authUser)
            ?: return JoinRoomResult.Error("Комната не найдена или недоступна")

        logger.info("User {} joined room {} by ID", authUser.username, roomId)
        return JoinRoomResult.Success(joinedRoom)
    }

    override suspend fun getSavedRoomsForMedia(mediaId: String): List<WatchRoomSummaryDto> {
        val authUser = currentAuthorizedUser() ?: return emptyList()
        return watchRoomSessionManager.getSavedRoomsForMedia(mediaId, authUser.userId.value)
    }

    override fun streamSavedRoomsForMedia(mediaId: String): Flow<List<WatchRoomSummaryDto>> = flow {
        val authUser = currentAuthorizedUser()
        if (authUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(watchRoomSessionManager.streamSavedRoomsForMedia(mediaId, authUser.userId.value))
    }

    override suspend fun getUserRooms(): List<WatchRoomSummaryDto> {
        val authUser = currentAuthorizedUser() ?: return emptyList()
        val rooms = watchRoomSessionManager.getUserRooms(authUser.userId.value)
        rooms.filter { it.backdropUrl.isNullOrBlank() }.forEach { room ->
            supervisor.scope.launch(appDispatchers.pluginIo) {
                try {
                    val entityType = if (room.mediaType == MediaType.MOVIE) EntityType.MOVIE else EntityType.TV
                    mediaCatalog.getMediaDetails(MediaKey(provider = MediaProvider.Tmdb, type = entityType, id = room.mediaId), false, false)
                    watchRoomSessionManager.notifyRoomUpdated(room.id.value)
                } catch (e: Exception) {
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
            return@flow
        }
        emitAll(watchRoomSessionManager.streamUserRooms(authUser.userId.value))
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
        if (authUser == null) {
            emit(LobbyEvent.SystemNotice("Ошибка: вы не авторизованы"))
            return@flow
        }

        val lobbyFlow = watchRoomSessionManager.streamLobbyState(roomId.value, authUser)
        if (lobbyFlow == null) {
            emit(LobbyEvent.SystemNotice("Комната не найдена или уже закрыта"))
            return@flow
        }

        emitAll(lobbyFlow)
    }

    override suspend fun setLobbyStatus(roomId: WatchRoomId, request: SetLobbyStatusRequest): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.setLobbyStatus(roomId.value, authUser.userId.value, request)
    }

    override suspend fun updateRoomSource(request: UpdateRoomSourceRequest): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.updateRoomSource(
            roomId = request.roomId.value,
            userId = authUser.userId.value,
            sourceType = request.sourceType,
            sourceId = request.sourceId,
            sourceName = request.sourceName,
            season = request.season,
            episode = request.episode
        )
    }

    override suspend fun triggerStartPlayback(roomId: WatchRoomId): Boolean {
        val authUser = currentAuthorizedUser() ?: return false
        return watchRoomSessionManager.triggerStartPlayback(roomId.value, authUser.userId.value)
    }

    override fun streamRoomEvents(roomId: WatchRoomId): Flow<WatchRoomEvent> = flow {
        val authUser = currentAuthorizedUser()
        if (authUser == null) {
            emit(WatchRoomEvent.SystemNotice("Ошибка: вы не авторизованы"))
            return@flow
        }

        val eventFlow = watchRoomSessionManager.streamEvents(roomId.value, authUser)
        if (eventFlow == null) {
            emit(WatchRoomEvent.SystemNotice("Комната не найдена или уже закрыта"))
            return@flow
        }

        emitAll(eventFlow)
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
    ): List<WatchRoomChatMessageDto> {
        return watchRoomSessionManager.getRoomChatHistory(roomId.value, season, episode)
    }

    override suspend fun syncClock(ping: ClockSyncPing): ClockSyncPong {
        val receiveTime = Clock.System.now()
        return ClockSyncPong(
            clientSendTime = ping.clientSendTime,
            serverReceiveTime = receiveTime,
            serverTransmitTime = Clock.System.now()
        )
    }

    private fun generateRoomPin(): String {
        return Random.nextInt(100000, 999999).toString()
    }
}
