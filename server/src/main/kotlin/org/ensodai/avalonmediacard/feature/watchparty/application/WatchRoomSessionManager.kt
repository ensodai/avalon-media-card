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
     * Создает или возвращает существующую сессию одиночного просмотра (SOLO).
     */
    fun getOrCreateSoloSession(
        userId: Uuid,
        mediaId: String,
        title: String,
        sourceType: String?,
        sourceId: String?,
        season: Int?,
        episode: Int?,
        startPositionSeconds: Long = 0L
    ): WatchRoomSession {
        val existing = sessions.values.firstOrNull { it.mode == RoomMode.SOLO && it.hostUserId == userId }
        if (existing != null) {
            soloCleanupJobs.remove(existing.roomId)?.cancel()
            scope.launch {
                existing.updateSource(
                    newSourceType = sourceType ?: "",
                    newSourceId = sourceId ?: "",
                    newSeason = season,
                    newEpisode = episode
                )
            }
            return existing
        }

        val soloRoomId = Uuid.random()
        val soloSession = WatchRoomSession(
            roomId = soloRoomId,
            mediaId = mediaId,
            title = title,
            hostUserId = userId,
            controlMode = WatchRoomControlMode.HOST_ONLY,
            initialSeason = season,
            initialEpisode = episode,
            initialPositionSeconds = startPositionSeconds,
            initialSourceType = sourceType,
            initialSourceId = sourceId,
            scope = scope,
            mode = RoomMode.SOLO,
            torrServerPinger = torrServerPinger
        )
        sessions[soloRoomId] = soloSession
        logger.info(
            "[SoloSession] Created solo session {} for user {}, mediaId={}, sourceId={}",
            soloRoomId,
            userId,
            mediaId,
            sourceId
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

        val roomDto = watchRoomRepository.findRoomById(roomId)
            ?.takeIf { it.status != WatchRoomStatus.ARCHIVED }
        if (roomDto != null) {
            val newSession = createPartySession(roomDto, roomDto.hostUserId.value)
            roomDto.participants.forEach { p ->
                newSession.addOrUpdateParticipant(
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
        session.addOrUpdateParticipant(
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
