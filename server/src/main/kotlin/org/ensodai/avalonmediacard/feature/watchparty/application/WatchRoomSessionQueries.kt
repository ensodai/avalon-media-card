package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent

internal fun WatchRoomSession.refreshTorrServerKeepAliveLocked() {
    torrServerTracker.updateLocked(
        sourceType = sourceType,
        sourceId = sourceId,
        hostUserId = hostUserId,
        isAnyoneOnline = roster::isAnyOnline
    )
}

internal suspend fun WatchRoomSession.checkHostMigrationLocked() {
    val nextHost = roster.tryMigrateHostLocked(hostUserId) ?: return
    hostUserId = nextHost.userId
    eventBus.emitRoomEvent(WatchRoomEvent.SystemNotice("${nextHost.username} теперь ведущий комнаты."))
    eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
    onHostMigrated(nextHost.userId)
}

fun WatchRoomSession.getCurrentPositionMs(): Long = syncState.currentPositionMs

fun WatchRoomSession.isActivelyPlaying(): Boolean = syncState.isActivelyPlaying

fun WatchRoomSession.getOnlineCount(): Int = roster.onlineCount

fun WatchRoomSession.getCurrentSyncState(): WatchRoomEvent.SyncState = syncState.getCurrentSyncState()

suspend fun WatchRoomSession.markParticipantOffline(userId: Uuid) = handleClientDisconnected(userId)
