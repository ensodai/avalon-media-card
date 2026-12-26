package org.ensodai.avalonmediacard.feature.watchparty.application

import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.coroutines.ServerDispatchers
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserEpisodeRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomLookup
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomRepository
import org.ensodai.avalonmediacard.service.TorrServerKeepAlivePinger
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val ROOM_UPDATES_BUFFER_CAPACITY = 64

/**
 * Синглтон-сервис управления активными сессиями комнат совместного (PARTY)
 * и одиночного (SOLO) просмотра в памяти сервера.
 */
@Single
class WatchRoomSessionManager(
    internal val watchRoomRepository: WatchRoomRepository,
    internal val userMovieRepository: UserMovieRepository,
    internal val userEpisodeRepository: UserEpisodeRepository,
    internal val torrServerPinger: TorrServerKeepAlivePinger? = null,
    internal val scope: CoroutineScope = CoroutineScope(SupervisorJob() + ServerDispatchers.default)
) {
    internal val logger = LoggerFactory.getLogger(WatchRoomSessionManager::class.java)

    internal val sessions = ConcurrentHashMap<Uuid, WatchRoomSession>()
    internal val soloCleanupJobs = ConcurrentHashMap<Uuid, Job>()

    private val _roomUpdatesFlow = MutableSharedFlow<Uuid>(
        extraBufferCapacity = ROOM_UPDATES_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val roomUpdatesFlow: Flow<Uuid> = _roomUpdatesFlow.asSharedFlow()

    fun notifyRoomUpdated(roomId: Uuid) {
        _roomUpdatesFlow.tryEmit(roomId)
    }

    /**
     * Параметры создания или обновления одиночной сессии просмотра (SOLO).
     */
    data class SoloSessionParams(
        val mediaId: String,
        val title: String,
        val sourceType: String?,
        val sourceId: String?,
        val season: Int?,
        val episode: Int?,
        val startPositionSeconds: Long = 0L
    )

    /**
     * Создает или возвращает существующую сессию одиночного просмотра (SOLO).
     */
    fun getOrCreateSoloSession(
        userId: Uuid,
        params: SoloSessionParams
    ): WatchRoomSession {
        val existing = sessions.values.firstOrNull { it.mode == RoomMode.SOLO && it.hostUserId == userId }
        if (existing != null) {
            soloCleanupJobs.remove(existing.roomId)?.cancel()
            scope.launch {
                existing.updateSource(
                    newSourceType = params.sourceType.orEmpty(),
                    newSourceId = params.sourceId.orEmpty(),
                    newSeason = params.season,
                    newEpisode = params.episode
                )
            }
            return existing
        }

        val soloRoomId = Uuid.random()
        val soloSession = WatchRoomSession(
            roomId = soloRoomId,
            mediaId = params.mediaId,
            title = params.title,
            hostUserId = userId,
            controlMode = WatchRoomControlMode.HOST_ONLY,
            initialSeason = params.season,
            initialEpisode = params.episode,
            initialPositionSeconds = params.startPositionSeconds,
            initialSourceType = params.sourceType,
            initialSourceId = params.sourceId,
            scope = scope,
            mode = RoomMode.SOLO,
            torrServerPinger = torrServerPinger
        )
        sessions[soloRoomId] = soloSession
        logger.info(
            "[SoloSession] Created solo session {} for user {}, mediaId={}, sourceId={}",
            soloRoomId,
            userId,
            params.mediaId,
            params.sourceId
        )
        return soloSession
    }

    /**
     * Сброс прогресса всех активных комнат совместного просмотра в БД при выключении сервера.
     */
    suspend fun flushAllSessions() {
        soloCleanupJobs.values.forEach { it.cancel() }
        soloCleanupJobs.clear()
        sessions.values.forEach { session ->
            if (session.mode == RoomMode.PARTY) {
                try {
                    session.flushProgress()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.warn("Failed to flush session {}: {}", session.roomId, e.message)
                }
            }
        }
    }

    /**
     * Получение существующей или восстановление сессии комнаты из БД.
     */
    suspend fun getOrCreateSession(roomId: Uuid): WatchRoomSession? {
        val existing = sessions[roomId]
        if (existing != null) return existing

        val roomDto = (watchRoomRepository.findRoomById(roomId) as? WatchRoomLookup.Found)
            ?.room
            ?.takeIf { it.status != WatchRoomStatus.ARCHIVED }
        if (roomDto != null) {
            val newSession = createPartySession(roomDto, roomDto.hostUserId.value)
            roomDto.participants.forEach { p ->
                val _ = newSession.addOrUpdateParticipant(
                    userId = p.userId.value,
                    username = p.username,
                    role = p.role,
                    isOnline = false
                )
            }
            sessions.putIfAbsent(roomId, newSession)
        }
        return sessions[roomId]
    }

    /**
     * Регистрация только что созданной комнаты совместного просмотра.
     */
    suspend fun registerNewRoom(roomDto: WatchRoomDto, hostUser: AuthState.Authorized): WatchRoomSession {
        val session = createPartySession(roomDto, hostUser.userId.value)
        val _ = session.addOrUpdateParticipant(
            userId = hostUser.userId.value,
            username = hostUser.username,
            role = WatchRoomParticipantRole.HOST,
            isOnline = false
        )
        sessions[roomDto.id.value] = session
        notifyRoomUpdated(roomDto.id.value)
        return session
    }

    fun getActiveSession(roomId: Uuid): WatchRoomSession? = sessions[roomId]
}
