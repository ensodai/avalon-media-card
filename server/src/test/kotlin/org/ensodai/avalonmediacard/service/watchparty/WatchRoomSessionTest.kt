package org.ensodai.avalonmediacard.service.watchparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSession
import org.ensodai.avalonmediacard.feature.watchparty.application.getCurrentSyncState
import org.ensodai.avalonmediacard.feature.watchparty.application.handleCommand
import org.ensodai.avalonmediacard.feature.watchparty.application.setLobbyStatus
import org.ensodai.avalonmediacard.feature.watchparty.application.subscribeLobby
import org.ensodai.avalonmediacard.feature.watchparty.application.triggerStartPlayback

@OptIn(ExperimentalCoroutinesApi::class)
class WatchRoomSessionTest {

    private fun createSession(testScope: CoroutineScope): Triple<WatchRoomSession, Uuid, Uuid> {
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
            onProgressChanged = { _, _, _ -> },
            onHostMigrated = { _ -> }
        )
        return Triple(session, hostId, guestId)
    }

    @Test
    fun test_initialSnapshot_on_subscribe() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        val firstEvent = session.subscribeLobby().first()
        assertTrue(firstEvent is LobbyEvent.InitialSnapshot)
        assertEquals(2, firstEvent.participants.size)

        val guestDto = firstEvent.participants.find { it.userId.value == guestId }
        assertNotNull(guestDto)
        assertTrue(guestDto.isOnline)
        assertEquals("GuestUser", guestDto.username)
    }

    @Test
    fun test_setLobbyStatus_emits_participantUpdated() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        val events = mutableListOf<LobbyEvent>()
        val collectJob = launch { session.lobbyEvents.collect { events.add(it) } }
        runCurrent()

        session.setLobbyStatus(guestId, WatchParticipantIntent.BACKGROUND_LISTENING, isReady = true)
        runCurrent()

        val lastEvent = events.lastOrNull()
        assertTrue(lastEvent is LobbyEvent.ParticipantUpdated)
        assertEquals(UserId(guestId), lastEvent.participant.userId)
        assertTrue(lastEvent.participant.isReady)
        assertEquals(WatchParticipantIntent.BACKGROUND_LISTENING, lastEvent.participant.intent)
        collectJob.cancel()
    }

    @Test
    fun test_client_disconnect_marks_offline_and_keeps_in_room() = runTest {
        val (session, hostId, guestId) = createSession(this)
        val connId = Uuid.random()
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, connId)

        val events = mutableListOf<LobbyEvent>()
        val collectJob = launch { session.lobbyEvents.collect { events.add(it) } }
        runCurrent()

        session.handleClientDisconnected(guestId, connId)
        runCurrent()

        val updateEvent = events.lastOrNull()
        assertTrue(updateEvent is LobbyEvent.ParticipantUpdated)
        assertEquals(UserId(guestId), updateEvent.participant.userId)
        assertFalse(updateEvent.participant.isOnline)

        val participantInSession = session.getParticipantList().find { it.userId.value == guestId }
        assertNotNull(participantInSession)
        assertFalse(participantInSession.isOnline)
        collectJob.cancel()
    }

    @Test
    fun test_reconnect_restores_online_status() = runTest {
        val (session, hostId, guestId) = createSession(this)
        val conn1 = Uuid.random()
        val conn2 = Uuid.random()
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, conn1)

        val events = mutableListOf<LobbyEvent>()
        val collectJob = launch { session.lobbyEvents.collect { events.add(it) } }
        runCurrent()

        session.handleClientDisconnected(guestId, conn1)
        runCurrent()
        advanceTimeBy(10.seconds)
        runCurrent()
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, conn2)
        runCurrent()

        val lastEvent = events.lastOrNull()
        assertTrue(lastEvent is LobbyEvent.ParticipantUpdated)
        assertEquals(UserId(guestId), lastEvent.participant.userId)
        assertTrue(lastEvent.participant.isOnline)
        assertTrue(session.getParticipantList().find { it.userId.value == guestId }?.isOnline == true)
        collectJob.cancel()
    }

    @Test
    fun test_disconnected_participant_stays_indefinitely() = runTest {
        val (session, hostId, guestId) = createSession(this)
        val conn1 = Uuid.random()
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, conn1)

        val events = mutableListOf<LobbyEvent>()
        val collectJob = launch { session.lobbyEvents.collect { events.add(it) } }
        runCurrent()

        session.handleClientDisconnected(guestId, conn1)
        runCurrent()
        advanceTimeBy(60.seconds)
        runCurrent()

        assertNull(events.find { it is LobbyEvent.ParticipantRemoved })
        val participantInSession = session.getParticipantList().find { it.userId.value == guestId }
        assertNotNull(participantInSession)
        assertFalse(participantInSession.isOnline)
        collectJob.cancel()
    }

    @Test
    fun test_overlapping_connection_teardown_does_not_mark_user_offline() = runTest {
        val (session, hostId, guestId) = createSession(this)
        val conn1 = Uuid.random()
        val conn2 = Uuid.random()
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, conn1)

        val events = mutableListOf<LobbyEvent>()
        val collectJob = launch { session.lobbyEvents.collect { events.add(it) } }
        runCurrent()

        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, conn2)
        runCurrent()
        session.handleClientDisconnected(guestId, conn1)
        runCurrent()

        val participantInSession = session.getParticipantList().find { it.userId.value == guestId }
        assertNotNull(participantInSession)
        assertTrue(participantInSession.isOnline)
        assertFalse(events.any { it is LobbyEvent.ParticipantUpdated && !it.participant.isOnline })
        collectJob.cancel()
    }

    @Test
    fun test_triggerStartPlayback_permissions_and_transition() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        val events = mutableListOf<LobbyEvent>()
        val collectJob = launch { session.lobbyEvents.collect { events.add(it) } }
        runCurrent()

        assertFalse(session.triggerStartPlayback(guestId))
        assertTrue(session.triggerStartPlayback(hostId))
        runCurrent()

        val transition = events.find { it is LobbyEvent.TransitionToPlayer } as? LobbyEvent.TransitionToPlayer
        assertNotNull(transition)
        assertEquals(1, transition.season)
        assertEquals(1, transition.episode)
        assertTrue(transition.playAtServerTime.toEpochMilliseconds() > 0)
        collectJob.cancel()
    }

    @Test
    fun test_syncState_uses_instant_and_computes_virtual_position() = runTest {
        val (session, hostId, _) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 10_000L))
        runCurrent()

        val syncState = session.getCurrentSyncState()
        assertTrue(syncState.isPlaying)
        assertEquals(10_000L, syncState.anchorPositionMs)
        assertTrue(syncState.anchorServerTime.toEpochMilliseconds() > 0)
    }
}
