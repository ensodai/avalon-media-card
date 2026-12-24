package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.slf4j.LoggerFactory


/**
 * Координирует переходы TrueSync через прероллы, отчёты о буферизации и готовности плеера.
 * Все методы с суффиксом Locked вызываются под [mutex] сессии.
 */
internal class TrueSyncBufferingCoordinator(
    private val roomId: Uuid,
    private val mode: RoomMode,
    private val scope: CoroutineScope,
    private val mutex: Mutex,
    private val state: TrueSyncState
) {
    private val logger = LoggerFactory.getLogger(TrueSyncBufferingCoordinator::class.java)
    private val watchdog = TrueSyncWatchdog(roomId, scope, mutex, state, ::schedulePrerollTransitionLocked)

    fun schedulePrerollTransitionLocked(
        targetStart: Instant,
        targetPosMs: Long,
        causedByUserId: Uuid? = null
    ) {
        state.scheduledStartJob?.cancel()
        state.gracePeriodJob?.cancel()
        state.gracePeriodJob = null

        state.phase = RoomPhase.STARTING_SCHEDULED
        state.anchorPositionMs = targetPosMs
        state.anchorServerTime = targetStart
        state.emitCurrentSyncState(causedByUserId)

        state.scheduledStartJob = scope.launch {
            val waitDuration = targetStart - Clock.System.now()
            if (waitDuration.isPositive()) {
                delay(waitDuration)
            }
            mutex.withLock {
                onScheduledStartReachedLocked(targetStart, targetPosMs)
            }
        }
    }

    private suspend fun onScheduledStartReachedLocked(targetStart: Instant, targetPosMs: Long) {
        if (state.phase != RoomPhase.STARTING_SCHEDULED) return
        val activeBuffering = state.activeBufferingParticipants

        if (activeBuffering.isEmpty()) {
            state.phase = RoomPhase.PLAYING_IN_SYNC
            state.anchorServerTime = targetStart
            state.startPeriodicProgressPersistenceLocked(mode)
            logger.info("[TrueSync:Server] Room {}: STARTING_SCHEDULED -> PLAYING_IN_SYNC at {}", roomId, targetStart)
            state.roster.applyPlaybackStateLocked(WatchRoomPlaybackState.PLAYING, includeDesynced = false)
            state.emitCurrentSyncState(null)
            state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
            return
        }

        state.phase = RoomPhase.PARTIAL_BUFFERING
        val names = state.roster.namesFor(activeBuffering)
        logger.warn(
            "[TrueSync:Server] Room {}: STARTING_SCHEDULED -> PARTIAL_BUFFERING. Participants still buffering: {}",
            roomId,
            names
        )
        state.anchorPositionMs = targetPosMs
        state.anchorServerTime = Clock.System.now()
        state.emitCurrentSyncState(null)
        state.eventBus.emitRoomEvent(WatchRoomEvent.SystemNotice("Зритель $names буферизует видео..."))
        watchdog.startGracePeriodTimerLocked()
    }

    suspend fun handleBufferReportLocked(participant: ActiveParticipant, isBuffering: Boolean) {
        if (isBuffering) {
            participant.playbackState = WatchRoomPlaybackState.BUFFERING
            state.bufferingParticipants.add(participant.userId)
            when (state.phase) {
                RoomPhase.PREPARING -> logger.debug(
                    "[TrueSync:Server] Room {}: Participant {} buffering during PREPARING.",
                    roomId,
                    participant.userId
                )
                RoomPhase.STARTING_SCHEDULED -> logger.debug(
                    "[TrueSync:Server] Room {}: Participant {} buffering during STARTING_SCHEDULED (preroll).",
                    roomId,
                    participant.userId
                )
                RoomPhase.PLAYING_IN_SYNC -> handleStallDuringPlaybackLocked(participant)
                RoomPhase.PARTIAL_BUFFERING,
                RoomPhase.FORCE_PAUSED,
                RoomPhase.LOBBY -> Unit
            }
        } else {
            markParticipantReadyLocked(participant)
        }
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
    }

    private suspend fun handleStallDuringPlaybackLocked(participant: ActiveParticipant) {
        if (participant.isDesynced && participant.role != WatchRoomParticipantRole.HOST) return

        val currentPos = state.currentPositionMs
        val now = Clock.System.now()
        logger.warn(
            "[TrueSync:Server] Room {}: Participant {} stalled during PLAYING_IN_SYNC at {} ms. " +
                "Entering PARTIAL_BUFFERING.",
            roomId,
            participant.userId,
            currentPos
        )

        state.scheduledStartJob?.cancel()
        state.scheduledStartJob = null
        state.phase = RoomPhase.PARTIAL_BUFFERING
        state.anchorPositionMs = currentPos
        state.anchorServerTime = now

        state.emitCurrentSyncState(participant.userId)
        val names = state.roster.namesFor(state.bufferingParticipants)
        state.eventBus.emitRoomEvent(WatchRoomEvent.SystemNotice("Зритель $names буферизует видео..."))
        watchdog.startGracePeriodTimerLocked()
        state.persistProgressAsync()
    }

    suspend fun handleMediaReadyReportLocked(participant: ActiveParticipant, positionMs: Long) {
        markParticipantReadyLocked(participant)
        logger.info(
            "[TrueSync:Server] Room {}: Participant {} reported MEDIA READY at pos {} ms. Phase={}",
            roomId,
            participant.userId,
            positionMs,
            state.phase
        )
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
    }

    private suspend fun markParticipantReadyLocked(participant: ActiveParticipant) {
        participant.playbackState = playbackStateForPhase(state.phase)
        participant.isDesynced = false
        state.bufferingParticipants.remove(participant.userId)
        watchdog.reconcileBufferingAfterChangeLocked()
    }

    suspend fun reconcileBufferingAfterChangeLocked() = watchdog.reconcileBufferingAfterChangeLocked()

    fun startPreparationTimeoutLocked() = watchdog.startPreparationTimeoutLocked()
}

private fun playbackStateForPhase(phase: RoomPhase): WatchRoomPlaybackState = when (phase) {
    RoomPhase.PLAYING_IN_SYNC -> WatchRoomPlaybackState.PLAYING
    RoomPhase.FORCE_PAUSED -> WatchRoomPlaybackState.PAUSED
    RoomPhase.LOBBY,
    RoomPhase.PREPARING,
    RoomPhase.STARTING_SCHEDULED,
    RoomPhase.PARTIAL_BUFFERING -> WatchRoomPlaybackState.READY
}
