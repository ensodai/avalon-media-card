package org.ensodai.avalonmediacard.feature.watchparty.application

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.slf4j.LoggerFactory


/**
 * Управляет реестром участников [WatchRoomSession], активными соединениями пользователей
 * и выбором нового хоста при миграции.
 */
internal class WatchRoomRoster(
    private val roomId: Uuid,
    private val mode: RoomMode
) {
    private val logger = LoggerFactory.getLogger(WatchRoomRoster::class.java)

    private val participants = ConcurrentHashMap<Uuid, ActiveParticipant>()
    private val userConnections = ConcurrentHashMap<Uuid, MutableSet<Uuid>>()

    internal data class ConnectOutcome(
        val participant: ActiveParticipant,
        val shouldMarkBuffering: Boolean
    )

    val isAnyOnline: Boolean
        get() = participants.values.any { it.isOnline }

    val onlineCount: Int
        get() = participants.values.count { it.isOnline }

    val activeNotDesyncedCount: Int
        get() = participants.values.count { !it.isDesynced }

    val participantDtos: List<WatchRoomParticipantDto>
        get() = participants.values.map { it.toDto() }

    fun get(userId: Uuid): ActiveParticipant? = participants[userId]

    fun namesFor(userIds: Iterable<Uuid>): String =
        userIds.mapNotNull { participants[it]?.username }.joinToString(", ")

    fun markOnlineConnectedLocked(
        userId: Uuid,
        username: String,
        role: WatchRoomParticipantRole,
        connectionId: Uuid,
        phase: RoomPhase
    ): ConnectOutcome {
        userConnections.computeIfAbsent(userId) { ConcurrentHashMap.newKeySet() }.add(connectionId)
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val markBuffering = mode == RoomMode.PARTY && phase == RoomPhase.PREPARING

        val existing = participants[userId]
        val participant = if (existing != null) {
            existing.isOnline = true
            existing.lastPingAt = nowMs
            if (markBuffering) {
                existing.playbackState = WatchRoomPlaybackState.BUFFERING
            }
            existing
        } else {
            val initialPlaybackState = if (markBuffering) {
                WatchRoomPlaybackState.BUFFERING
            } else {
                WatchRoomPlaybackState.READY
            }
            val isDesynced = mode == RoomMode.PARTY &&
                role != WatchRoomParticipantRole.HOST &&
                (phase == RoomPhase.PLAYING_IN_SYNC || phase == RoomPhase.STARTING_SCHEDULED)

            ActiveParticipant(
                userId = userId,
                username = username,
                role = role,
                isOnline = true,
                playbackState = initialPlaybackState,
                lastPingAt = nowMs,
                isDesynced = isDesynced
            ).also { participants[userId] = it }
        }
        return ConnectOutcome(participant, markBuffering)
    }

    fun disconnectLocked(userId: Uuid, connectionId: Uuid?): ActiveParticipant? {
        val participant = if (releaseConnectionLocked(userId, connectionId)) participants[userId] else null
        if (participant != null) {
            participant.isOnline = false
            participant.playbackState = WatchRoomPlaybackState.OFFLINE
        }
        return participant
    }

    private fun releaseConnectionLocked(userId: Uuid, connectionId: Uuid?): Boolean {
        val connections = if (connectionId == null) null else userConnections[userId]
        val shouldMarkOffline = if (connections == null) {
            userConnections.remove(userId)
            true
        } else {
            connections.remove(connectionId)
            if (connections.isNotEmpty()) {
                logger.info(
                    "Connection {} for user {} closed, but {} other connection(s) still active.",
                    connectionId,
                    userId,
                    connections.size
                )
                false
            } else {
                userConnections.remove(userId)
                true
            }
        }
        return shouldMarkOffline
    }

    fun upsertLocked(
        userId: Uuid,
        username: String,
        role: WatchRoomParticipantRole,
        isOnline: Boolean
    ): ActiveParticipant? {
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val existing = participants[userId]
        if (existing != null) {
            existing.role = role
            val hasActiveConnection = userConnections[userId]?.isNotEmpty() == true
            existing.isOnline = hasActiveConnection || isOnline
            existing.lastPingAt = nowMs
        } else {
            participants[userId] = ActiveParticipant(
                userId = userId,
                username = username,
                role = role,
                isOnline = isOnline,
                playbackState = if (isOnline) WatchRoomPlaybackState.READY else WatchRoomPlaybackState.OFFLINE,
                lastPingAt = nowMs
            )
        }
        return participants[userId]
    }

    fun removeLocked(userId: Uuid) {
        userConnections.remove(userId)
        participants.remove(userId)
    }

    fun tryMigrateHostLocked(currentHostUserId: Uuid): ActiveParticipant? {
        val currentHost = participants[currentHostUserId]
        val isHostStillOnline = currentHost != null && currentHost.isOnline
        val nextHost = if (isHostStillOnline) {
            null
        } else {
            participants.values.firstOrNull { it.isOnline && it.userId != currentHostUserId }
        }
        if (nextHost != null) {
            nextHost.role = WatchRoomParticipantRole.HOST
            currentHost?.role = WatchRoomParticipantRole.MEMBER
            logger.info("Host migrated in room {}: new host is {} ({})", roomId, nextHost.username, nextHost.userId)
        }
        return nextHost
    }

    fun applyPlaybackStateLocked(
        playbackState: WatchRoomPlaybackState,
        includeDesynced: Boolean = true,
        clearDesyncFlag: Boolean = false,
        recordBufferingInto: MutableSet<Uuid>? = null
    ) {
        participants.values.forEach { participant ->
            val eligible = participant.isOnline && (includeDesynced || !participant.isDesynced)
            if (eligible) {
                participant.playbackState = playbackState
                if (clearDesyncFlag) {
                    participant.isDesynced = false
                }
                recordBufferingInto?.add(participant.userId)
            }
        }
    }

    fun clearConnectionsLocked() {
        userConnections.clear()
    }
}
