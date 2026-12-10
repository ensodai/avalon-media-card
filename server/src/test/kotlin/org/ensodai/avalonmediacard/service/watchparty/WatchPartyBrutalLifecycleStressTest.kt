package org.ensodai.avalonmediacard.service.watchparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.feature.watchparty.application.RoomPhase
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.application.getCurrentSyncState
import org.ensodai.avalonmediacard.feature.watchparty.application.getOnlineCount
import org.ensodai.avalonmediacard.feature.watchparty.application.sendPlaybackCommand
import org.ensodai.avalonmediacard.feature.watchparty.application.streamEvents
import org.ensodai.avalonmediacard.feature.watchparty.application.streamLobbyState
import org.ensodai.avalonmediacard.feature.watchparty.application.streamUserRooms
import org.ensodai.avalonmediacard.feature.watchparty.application.triggerStartPlayback

@OptIn(ExperimentalCoroutinesApi::class)
class WatchPartyBrutalLifecycleStressTest {

    private fun twoParticipantList(
        host: org.ensodai.avalonmediacard.contract.auth.AuthState.Authorized,
        guest: org.ensodai.avalonmediacard.contract.auth.AuthState.Authorized
    ): List<WatchRoomParticipantDto> = listOf(
        WatchRoomParticipantDto(host.userId, host.username, WatchRoomParticipantRole.HOST, isOnline = false),
        WatchRoomParticipantDto(guest.userId, guest.username, WatchRoomParticipantRole.MEMBER, isOnline = false)
    )

    private suspend fun TestScope.runPlaybackTo150Sec(
        manager: WatchRoomSessionManager,
        roomId: Uuid,
        hostId: Uuid,
        guest: org.ensodai.avalonmediacard.contract.auth.AuthState.Authorized,
        host: org.ensodai.avalonmediacard.contract.auth.AuthState.Authorized
    ): Pair<Job, Job> {
        manager.triggerStartPlayback(roomId, hostId)
        runCurrent()
        val hostPlayerJob = launch { manager.streamEvents(roomId, host)!!.collect {} }
        val guestPlayerJob = launch { manager.streamEvents(roomId, guest)!!.collect {} }
        runCurrent()
        manager.sendPlaybackCommand(roomId, hostId, RoomPlaybackCommand.ReportMediaReady(0L))
        manager.sendPlaybackCommand(roomId, guest.userId.value, RoomPlaybackCommand.ReportMediaReady(0L))
        runCurrent()
        advanceTimeBy(1600.milliseconds)
        runCurrent()
        assertEquals(RoomPhase.PLAYING_IN_SYNC, manager.getActiveSession(roomId)!!.phase)
        manager.sendPlaybackCommand(roomId, hostId, RoomPlaybackCommand.Seek(150_000L))
        advanceTimeBy(2100.milliseconds)
        runCurrent()
        return hostPlayerJob to guestPlayerJob
    }

    @Test
    fun test_zombie_lobby_leak_and_clean_exit_auto_conserve() = runTest {
        val roomId = Uuid.random()
        val host = createTestAuthUser("HostUser")
        val guest = createTestAuthUser("GuestUser")
        val summary = createTestRoomSummary(
            roomId = roomId,
            title = "Lioness Party",
            mediaId = "lioness_s1",
            mediaType = MediaType.TV,
            participants = twoParticipantList(host, guest)
        )
        val repo = TestFakeWatchRoomRepository(mutableListOf(summary))
        val manager = createTestSessionManager(repo, backgroundScope)
        val roomSummaries = mutableListOf<List<WatchRoomSummaryDto>>()
        val summaryJob = launch { manager.streamUserRooms(host.userId.value).collect { roomSummaries.add(it) } }
        runCurrent()

        val hostLobbyJob = launch { manager.streamLobbyState(roomId, host)!!.collect {} }
        val guestLobbyJob = launch { manager.streamLobbyState(roomId, guest)!!.collect {} }
        advanceTimeBy(150.milliseconds)
        runCurrent()
        val session = manager.getActiveSession(roomId)!!
        assertEquals(2, session.getOnlineCount())

        val (hostPlayerJob, guestPlayerJob) = runPlaybackTo150Sec(manager, roomId, host.userId.value, guest, host)
        assertEquals(150_000L, session.anchorPositionMs)

        hostPlayerJob.cancelAndJoin()
        guestPlayerJob.cancelAndJoin()
        hostLobbyJob.cancelAndJoin()
        guestLobbyJob.cancelAndJoin()
        advanceTimeBy(150.milliseconds)
        runCurrent()

        assertEquals(0, session.getOnlineCount())
        assertEquals(RoomPhase.LOBBY, session.phase)
        assertEquals(150_000L, session.anchorPositionMs)
        assertEquals(150L, repo.lastSavedPositionSec)
        assertEquals(WatchRoomPhase.LOBBY, roomSummaries.last().first().phase)
        assertEquals(150L, roomSummaries.last().first().lastPositionSeconds)
        summaryJob.cancel()
    }

    @Test
    fun test_reopen_room_preserves_position_even_if_client_reports_zero() = runTest {
        val roomId = Uuid.random()
        val host = createTestAuthUser("HostUser")
        val guest = createTestAuthUser("GuestUser")
        val initialPosition = 300L
        val summary = createTestRoomSummary(
            roomId = roomId,
            title = "Lioness Party",
            mediaId = "lioness_s1",
            mediaType = MediaType.TV,
            currentEpisode = 2,
            lastPositionSeconds = initialPosition,
            participants = twoParticipantList(host, guest),
            status = WatchRoomStatus.PAUSED
        )
        val manager = createTestSessionManager(TestFakeWatchRoomRepository(mutableListOf(summary)), backgroundScope)
        val session = manager.getOrCreateSession(roomId)!!
        assertEquals(initialPosition * 1000L, session.anchorPositionMs)

        val guestJob = launch { manager.streamEvents(roomId, guest)!!.collect {} }
        val hostJob = launch { manager.streamEvents(roomId, host)!!.collect {} }
        runCurrent()
        assertEquals(initialPosition * 1000L, session.getCurrentSyncState().anchorPositionMs)

        manager.sendPlaybackCommand(roomId, host.userId.value, RoomPlaybackCommand.ReportMediaReady(positionMs = 0L))
        runCurrent()
        assertEquals(initialPosition * 1000L, session.anchorPositionMs)

        guestJob.cancelAndJoin()
        hostJob.cancelAndJoin()
        advanceTimeBy(150.milliseconds)
        runCurrent()
        assertEquals(0, session.getOnlineCount())
        assertEquals(RoomPhase.LOBBY, session.phase)
    }
}
