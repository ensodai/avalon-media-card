package org.ensodai.avalonmediacard.service.watchparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.feature.watchparty.application.RoomPhase
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSession
import org.ensodai.avalonmediacard.feature.watchparty.application.getOnlineCount
import org.ensodai.avalonmediacard.feature.watchparty.application.handleCommand
import org.ensodai.avalonmediacard.feature.watchparty.application.subscribeLobby
import org.ensodai.avalonmediacard.feature.watchparty.application.triggerStartPlayback

@OptIn(ExperimentalCoroutinesApi::class)
class WatchRoomSessionLobbyLifecycleTest {

    private fun createSession(
        testScope: CoroutineScope,
        initialPositionSeconds: Long = 0L,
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
            initialPositionSeconds = initialPositionSeconds,
            scope = actualScope,
            onProgressChanged = onProgressChanged,
            onHostMigrated = { _ -> }
        )
        return Triple(session, hostId, guestId)
    }

    @Test
    fun test_subscribe_lobby_does_not_emit_transition_if_in_lobby() = runTest {
        val (session, hostId, _) = createSession(this)
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)

        val events = mutableListOf<LobbyEvent>()
        val job = launch { session.subscribeLobby().collect { events.add(it) } }
        runCurrent()
        assertEquals(1, events.size)
        assertTrue(events[0] is LobbyEvent.InitialSnapshot)

        session.handleCommand(hostId, RoomPlaybackCommand.Play(positionMs = 0L))
        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)

        val secondSubscriberEvents = mutableListOf<LobbyEvent>()
        val job2 = launch { session.subscribeLobby().collect { secondSubscriberEvents.add(it) } }
        runCurrent()
        assertTrue(secondSubscriberEvents.any { it is LobbyEvent.TransitionToPlayer })

        job.cancel()
        job2.cancel()
    }

    @Test
    fun test_restored_participants_from_db_must_be_offline_initially() = runTest {
        val (session, hostId, guestId) = createSession(this)
        session.addOrUpdateParticipant(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.addOrUpdateParticipant(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER)

        assertEquals(
            0,
            session.getOnlineCount(),
            "При инициализации из БД онлайн должен быть 0, пока клиенты не подключились!"
        )
        val participants = session.getParticipantList()
        assertFalse(participants.first { it.userId.value == hostId }.isOnline)
        assertFalse(participants.first { it.userId.value == guestId }.isOnline)
    }

    @Test
    fun test_lobby_live_online_and_offline_updates_when_users_enter_and_leave() = runTest {
        val (session, hostId, guestId) = createSession(this)
        val connHost = Uuid.random()
        val connGuest = Uuid.random()

        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST, connHost)
        val hostEvents = mutableListOf<LobbyEvent>()
        val hostCollectJob = launch { session.subscribeLobby().collect { hostEvents.add(it) } }
        runCurrent()
        val initialOnlineCount = hostEvents
            .filterIsInstance<LobbyEvent.InitialSnapshot>()
            .first()
            .participants
            .count { it.isOnline }
        assertEquals(1, initialOnlineCount)

        session.handleClientConnected(guestId, "GuestUser", WatchRoomParticipantRole.MEMBER, connGuest)
        runCurrent()
        assertEquals(2, session.getOnlineCount())
        val guestJoinedEvent = hostEvents.filterIsInstance<LobbyEvent.ParticipantUpdated>().lastOrNull()
        assertNotNull(guestJoinedEvent)
        assertEquals(UserId(guestId), guestJoinedEvent.participant.userId)
        assertTrue(guestJoinedEvent.participant.isOnline)

        session.handleClientDisconnected(guestId, connGuest)
        runCurrent()
        assertEquals(1, session.getOnlineCount())
        assertFalse(hostEvents.filterIsInstance<LobbyEvent.ParticipantUpdated>().last().participant.isOnline)

        session.handleClientDisconnected(hostId, connHost)
        runCurrent()
        assertEquals(0, session.getOnlineCount())
        hostCollectJob.cancel()
    }

    @Test
    fun test_flushProgress_persists_current_position() = runTest {
        var persistedPos: Long? = null
        val (session, _, _) = createSession(this, initialPositionSeconds = 145L) { _, _, pos ->
            persistedPos = pos
        }
        session.flushProgress()
        assertEquals(145L, persistedPos)
    }

    @Test
    fun test_disconnect_during_preparing_conserves_state_and_flushes_progress() = runTest {
        var persistedPos: Long? = null
        val (session, hostId, _) = createSession(this, initialPositionSeconds = 250L) { _, _, pos ->
            persistedPos = pos
        }
        session.handleClientConnected(hostId, "HostUser", WatchRoomParticipantRole.HOST)
        session.triggerStartPlayback(hostId)
        assertEquals(WatchRoomPhase.PREPARING, session.phase)

        persistedPos = null
        session.handleClientDisconnected(hostId)
        runCurrent()
        assertEquals(WatchRoomPhase.LOBBY, session.phase)
        assertEquals(250L, persistedPos)
    }
}
