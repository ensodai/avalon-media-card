package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.slf4j.LoggerFactory


/**
 * Исполняет команды воспроизведения TrueSync и предстартового лобби под блокировкой сессии.
 */
internal class TrueSyncCommandHandler(
    private val roomId: Uuid,
    private val mode: RoomMode,
    private val state: TrueSyncState,
    private val buffering: TrueSyncBufferingCoordinator,
    private val chatStore: WatchRoomChatStore
) {
    private val logger = LoggerFactory.getLogger(TrueSyncCommandHandler::class.java)

    suspend fun triggerStartPlaybackLocked(userId: Uuid, controlMode: WatchRoomControlMode): Boolean {
        if (mode != RoomMode.PARTY) return true
        val participant = state.roster.get(userId)
        val authorized = participant != null &&
            (participant.role == WatchRoomParticipantRole.HOST || controlMode != WatchRoomControlMode.HOST_ONLY)

        if (authorized) {
            startPreparationPhaseLocked(userId)
        } else if (participant != null) {
            logger.warn("Non-host {} tried to trigger start playback in room {}", userId, roomId)
        }
        return authorized
    }

    private suspend fun startPreparationPhaseLocked(causedByUserId: Uuid) {
        state.cancelTrueSyncTimersLocked()
        state.phase = RoomPhase.PREPARING
        if (state.anchorPositionMs < 0L) {
            state.anchorPositionMs = 0L
        }
        state.anchorServerTime = Clock.System.now()
        state.bufferingParticipants.clear()
        state.roster.applyPlaybackStateLocked(
            playbackState = WatchRoomPlaybackState.BUFFERING,
            clearDesyncFlag = true,
            recordBufferingInto = state.bufferingParticipants
        )

        state.eventBus.emitLobbyEvent(
            LobbyEvent.TransitionToPlayer(
                playAtServerTime = Clock.System.now(),
                season = state.currentSeason,
                episode = state.currentEpisode,
                startPositionSeconds = state.anchorPositionMs / MILLIS_PER_SECOND
            )
        )
        state.emitCurrentSyncState(causedByUserId)
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice(
                "Подготовка к совместному просмотру... Ожидание загрузки видео всеми участниками."
            )
        )

        buffering.startPreparationTimeoutLocked()
        state.persistProgressLocked()
    }

    suspend fun handleCommandLocked(
        userId: Uuid,
        controlMode: WatchRoomControlMode,
        command: RoomPlaybackCommand
    ): Boolean {
        if (mode == RoomMode.SOLO) {
            logger.debug("[Solo] Handled command {} from user {} in room {}", command, userId, roomId)
            return true
        }

        val participant = state.roster.get(userId)
        val authorized = participant != null && isCommandAuthorized(participant, controlMode, command)
        return if (authorized) {
            dispatchAuthorizedCommandLocked(participant, command)
        } else {
            if (participant != null) {
                logger.warn("User {} tried to issue command {} in HOST_ONLY room {}", userId, command, roomId)
            }
            false
        }
    }

    private suspend fun dispatchAuthorizedCommandLocked(
        participant: ActiveParticipant,
        command: RoomPlaybackCommand
    ): Boolean = when (command) {
        is RoomPlaybackCommand.Play -> handlePlayLocked(participant, command)
        is RoomPlaybackCommand.Pause -> handlePauseLocked(participant, command)
        is RoomPlaybackCommand.Seek -> handleSeekLocked(participant, command)
        is RoomPlaybackCommand.ChangeEpisode -> handleChangeEpisodeLocked(participant.userId, command)
        is RoomPlaybackCommand.ReportBuffer -> {
            buffering.handleBufferReportLocked(participant, command.isBuffering)
            true
        }
        is RoomPlaybackCommand.ReportMediaReady -> {
            buffering.handleMediaReadyReportLocked(participant, command.positionMs)
            true
        }
        is RoomPlaybackCommand.SetLobbyStatus -> {
            participant.intent = command.intent
            participant.isReady = command.isReady
            state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
            true
        }
        is RoomPlaybackCommand.ReturnToLobby -> handleReturnToLobbyLocked(participant.userId)
    }

    private suspend fun handlePlayLocked(
        participant: ActiveParticipant,
        command: RoomPlaybackCommand.Play
    ): Boolean {
        state.bufferingParticipants.clear()
        val now = Clock.System.now()
        val leadTimeMs = if (state.phase == RoomPhase.LOBBY || state.phase == RoomPhase.PREPARING) {
            WatchRoomSession.START_LEAD_TIME_MS
        } else {
            WatchRoomSession.RESUME_LEAD_TIME_MS
        }
        val targetStart = now + leadTimeMs.milliseconds
        logger.info(
            "[TrueSync:Server] Room {}: Received PLAY from user {} at pos {} ms. ServerNow={}, targetStart={} (+{}ms)",
            roomId,
            participant.userId,
            command.positionMs,
            now,
            targetStart,
            leadTimeMs
        )

        participant.playbackState = WatchRoomPlaybackState.PLAYING
        participant.isDesynced = false
        buffering.schedulePrerollTransitionLocked(targetStart, command.positionMs, participant.userId)
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
        state.persistProgressLocked(command.positionMs / MILLIS_PER_SECOND)
        return true
    }

    private suspend fun handlePauseLocked(
        participant: ActiveParticipant,
        command: RoomPlaybackCommand.Pause
    ): Boolean {
        state.cancelTrueSyncTimersLocked()
        val now = Clock.System.now()
        val pausePos = if (state.phase == RoomPhase.PLAYING_IN_SYNC) {
            state.currentPositionMs
        } else {
            command.positionMs
        }
        state.phase = RoomPhase.FORCE_PAUSED
        state.anchorPositionMs = pausePos
        state.anchorServerTime = now

        logger.info(
            "[TrueSync:Server] Room {}: Received PAUSE from user {} at pos {} ms (savedPos={} ms). ServerNow={}",
            roomId,
            participant.userId,
            command.positionMs,
            pausePos,
            now
        )

        participant.playbackState = WatchRoomPlaybackState.PAUSED
        participant.isDesynced = false
        state.emitCurrentSyncState(participant.userId)
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
        state.persistProgressLocked()
        return true
    }

    private suspend fun handleSeekLocked(
        participant: ActiveParticipant,
        command: RoomPlaybackCommand.Seek
    ): Boolean {
        participant.isDesynced = false
        val now = Clock.System.now()
        if (state.isPlaying) {
            val targetStart = now + WatchRoomSession.SEEK_LEAD_TIME_MS.milliseconds
            logger.info(
                "[TrueSync:Server] Room {}: Received SEEK while playing from user {} to {} ms. " +
                    "Scheduled preroll targetStart={}",
                roomId,
                participant.userId,
                command.targetPositionMs,
                targetStart
            )
            state.bufferingParticipants.clear()
            state.roster.applyPlaybackStateLocked(
                playbackState = WatchRoomPlaybackState.BUFFERING,
                includeDesynced = false,
                recordBufferingInto = state.bufferingParticipants
            )
            state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
            buffering.schedulePrerollTransitionLocked(targetStart, command.targetPositionMs, participant.userId)
        } else {
            state.cancelTrueSyncTimersLocked()
            state.anchorPositionMs = command.targetPositionMs
            state.anchorServerTime = now
            logger.info(
                "[TrueSync:Server] Room {}: Received SEEK while paused from user {} to {} ms.",
                roomId,
                participant.userId,
                command.targetPositionMs
            )
            state.emitCurrentSyncState(participant.userId)
            state.eventBus.notifyRoomStateChanged()
        }
        state.persistProgressLocked(command.targetPositionMs / MILLIS_PER_SECOND)
        return true
    }

    private suspend fun handleChangeEpisodeLocked(
        userId: Uuid,
        command: RoomPlaybackCommand.ChangeEpisode
    ): Boolean {
        state.cancelTrueSyncTimersLocked()
        state.bufferingParticipants.clear()
        state.currentSeason = command.season
        state.currentEpisode = command.episode
        state.anchorPositionMs = 0L
        state.phase = RoomPhase.PREPARING
        state.anchorServerTime = Clock.System.now()
        state.roster.applyPlaybackStateLocked(
            playbackState = WatchRoomPlaybackState.BUFFERING,
            clearDesyncFlag = true,
            recordBufferingInto = state.bufferingParticipants
        )

        logger.info(
            "[TrueSync:Server] Room {}: Received ChangeEpisode S{}E{} from user {}. Entering PREPARING.",
            roomId,
            command.season,
            command.episode,
            userId
        )

        state.emitCurrentSyncState(userId)
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.ChatHistorySnapshot(
                season = command.season,
                episode = command.episode,
                messages = chatStore.getHistory(command.season, command.episode)
            )
        )
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice(
                "Смена серии (S${command.season}E${command.episode}). Загрузка видео всеми участниками..."
            )
        )
        buffering.startPreparationTimeoutLocked()
        state.persistProgressLocked(0L)
        return true
    }

    private suspend fun handleReturnToLobbyLocked(userId: Uuid): Boolean {
        state.cancelTrueSyncTimersLocked()
        state.bufferingParticipants.clear()

        val currentPos = if (state.phase == RoomPhase.PLAYING_IN_SYNC) {
            state.currentPositionMs
        } else {
            state.anchorPositionMs
        }
        state.phase = RoomPhase.LOBBY
        state.anchorPositionMs = currentPos
        state.anchorServerTime = Clock.System.now()

        logger.info(
            "[TrueSync:Server] Room {}: Received ReturnToLobby from user {}. Conserved pos={} ms.",
            roomId,
            userId,
            currentPos
        )

        state.roster.applyPlaybackStateLocked(WatchRoomPlaybackState.READY)
        state.eventBus.emitRoomEvent(WatchRoomEvent.ReturnedToLobby)
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
        state.eventBus.emitLobbyEvent(LobbyEvent.InitialSnapshot(WatchRoomStatus.ACTIVE, state.roster.participantDtos))
        state.persistProgressLocked()
        return true
    }

    private fun isCommandAuthorized(
        participant: ActiveParticipant,
        controlMode: WatchRoomControlMode,
        command: RoomPlaybackCommand
    ): Boolean {
        val isGuestCommand = command is RoomPlaybackCommand.ReportBuffer ||
            command is RoomPlaybackCommand.ReportMediaReady ||
            command is RoomPlaybackCommand.SetLobbyStatus
        return controlMode != WatchRoomControlMode.HOST_ONLY ||
            participant.role == WatchRoomParticipantRole.HOST ||
            isGuestCommand
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
    }
}
