package org.ensodai.avalonmediacard.service.watchparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.feature.watchparty.application.RoomPhase
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSession
import org.ensodai.avalonmediacard.feature.watchparty.application.getCurrentSyncState
import org.ensodai.avalonmediacard.feature.watchparty.application.getOnlineCount
import org.ensodai.avalonmediacard.feature.watchparty.application.handleCommand
import org.ensodai.avalonmediacard.feature.watchparty.application.isActivelyPlaying
import org.ensodai.avalonmediacard.feature.watchparty.application.triggerStartPlayback

@OptIn(ExperimentalCoroutinesApi::class)
class WatchRoomSessionPlaybackTest {

    private fun createSession(
        testScope: CoroutineScope,
        onProgressChanged: (Int?, Int?, Long) -> Unit = { _, _, _ -> }
    ): Triple<WatchRoomSession, Uuid, Uuid> {
        val roomId = Uuid.random()
        val hostId = Uuid.random()
        val guestId = Uuid.random()
        val actualScope = (testScope as? TestScope)?.backgroundScope ?: testScope
        val session = WatchRoomSession(
            roomId = roomId,
            mediaId = "test_media_123",
            title = "Test Party",
            hostUserId = hostId,
            controlMode = WatchRoomControlMode.HOST_ONLY,
            initialSeason = 1,
            initialEpisode = 1,
            initialPositionSeconds = 0L,
            scope = actualScope,
            onProgressChanged = onProgressChanged,
            onHostMigrated = { _ -> }
        )
        return Triple(session, hostId, guestId)
    }

    @Test
    fun test_preroll_buffering_does_not_pause_room_and_starts_playing_if_ready() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 10_000L))
        runCurrent()
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)
        assertTrue(session.isPlaying)

        session.handleCommand(guestId, RoomPlaybackCommand.ReportBuffer(isBuffering = true))
        runCurrent()
        advanceTimeBy(500.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)
        assertTrue(session.isPlaying)

        session.handleCommand(guestId, RoomPlaybackCommand.ReportBuffer(isBuffering = false))
        runCurrent()
        advanceTimeBy(1100.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)
        assertTrue(session.isPlaying)
    }

    @Test
    fun test_preroll_participant_still_buffering_at_t_start_triggers_partial_buffering_pause() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 10_000L))
        runCurrent()
        session.handleCommand(guestId, RoomPlaybackCommand.ReportBuffer(isBuffering = true))
        runCurrent()

        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PARTIAL_BUFFERING, session.phase)
        assertFalse(session.isPlaying)
        assertEquals(10_000L, session.anchorPositionMs)

        session.handleCommand(guestId, RoomPlaybackCommand.ReportBuffer(isBuffering = false))
        runCurrent()
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)
        advanceTimeBy(600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)
    }

    @Test
    fun test_live_buffering_in_playing_in_sync_pauses_room_into_partial_buffering() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 10_000L))
        runCurrent()
        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)

        session.handleCommand(guestId, RoomPlaybackCommand.ReportBuffer(isBuffering = true))
        runCurrent()
        assertEquals(RoomPhase.PARTIAL_BUFFERING, session.phase)
        assertFalse(session.isPlaying)

        session.handleCommand(guestId, RoomPlaybackCommand.ReportBuffer(isBuffering = false))
        runCurrent()
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)
        advanceTimeBy(600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)
    }

    @Test
    fun test_seek_while_playing_sets_2000ms_lead_time() = runTest {
        val (session, hostId, _) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)

        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 10_000L))
        runCurrent()
        assertTrue(session.isPlaying)

        val beforeSeek = Clock.System.now()
        session.handleCommand(hostId, RoomPlaybackCommand.Seek(targetPositionMs = 45_000L))
        runCurrent()

        val syncState = session.getCurrentSyncState()
        assertEquals(45_000L, syncState.anchorPositionMs)
        val leadTimeMs = (syncState.anchorServerTime - beforeSeek).inWholeMilliseconds
        assertTrue(leadTimeMs in 1800..2500)
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)

        val host = session.getParticipantList().find { it.userId.value == hostId }
        assertEquals(WatchRoomPlaybackState.BUFFERING, host?.playbackState)

        session.handleCommand(hostId, RoomPlaybackCommand.ReportBuffer(isBuffering = false))
        runCurrent()
        assertEquals(
            WatchRoomPlaybackState.READY,
            session.getParticipantList().find { it.userId.value == hostId }?.playbackState
        )

        advanceTimeBy(2100.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)
        assertEquals(
            WatchRoomPlaybackState.PLAYING,
            session.getParticipantList().find { it.userId.value == hostId }?.playbackState
        )
    }

    @Test
    fun test_triggerStartPlayback_enters_preparing_and_waits_for_all_participants() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        session.triggerStartPlayback(hostId)
        runCurrent()
        assertEquals(RoomPhase.PREPARING, session.phase)
        assertFalse(session.isPlaying)

        advanceTimeBy(5.seconds)
        runCurrent()
        session.handleCommand(hostId, RoomPlaybackCommand.ReportMediaReady(positionMs = 0L))
        runCurrent()
        assertEquals(RoomPhase.PREPARING, session.phase)

        advanceTimeBy(10.seconds)
        runCurrent()
        assertEquals(RoomPhase.PREPARING, session.phase)

        session.handleCommand(guestId, RoomPlaybackCommand.ReportMediaReady(positionMs = 0L))
        runCurrent()
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)

        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)
        assertTrue(session.isPlaying)
    }

    @Test
    fun test_preparation_timeout_marks_unresponsive_participant_desynced() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        session.triggerStartPlayback(hostId)
        runCurrent()
        session.handleCommand(hostId, RoomPlaybackCommand.ReportMediaReady(positionMs = 0L))
        runCurrent()

        advanceTimeBy(121.seconds)
        runCurrent()
        assertNotNull(session.getParticipantList().find { it.userId.value == guestId })
        assertEquals(RoomPhase.STARTING_SCHEDULED, session.phase)

        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)
    }

    @Test
    fun test_all_participants_disconnect_auto_pauses_and_resets_to_lobby() = runTest {
        var savedProgressSec = -1L
        val (session, hostId, _) = createSession(this) { _, _, posSec -> savedProgressSec = posSec }
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 5000L))
        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)

        session.handleClientDisconnected(hostId)
        runCurrent()
        assertEquals(RoomPhase.LOBBY, session.phase)
        assertFalse(session.isActivelyPlaying())
        assertEquals(0, session.getOnlineCount())
        assertEquals(5L, savedProgressSec)
    }
}
