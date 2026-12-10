package org.ensodai.avalonmediacard.service.watchparty

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.feature.watchparty.application.RoomPhase
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.application.closeRoom
import org.ensodai.avalonmediacard.feature.watchparty.application.getOnlineCount
import org.ensodai.avalonmediacard.feature.watchparty.application.joinRoom
import org.ensodai.avalonmediacard.feature.watchparty.application.sendPlaybackCommand
import org.ensodai.avalonmediacard.feature.watchparty.application.streamEvents
import org.ensodai.avalonmediacard.feature.watchparty.application.streamLobbyState
import org.ensodai.avalonmediacard.feature.watchparty.application.streamSavedRoomsForMedia
import org.ensodai.avalonmediacard.feature.watchparty.application.triggerStartPlayback

@OptIn(ExperimentalCoroutinesApi::class)
class WatchPartyBrutalChaosTest {

    private suspend fun TestScope.runChaosWaves(
        manager: WatchRoomSessionManager,
        roomId: Uuid,
        host: AuthState.Authorized,
        guests: List<AuthState.Authorized>,
        activeJobs: MutableList<Job>
    ) {
        val random = Random(42)
        for (wave in 1..10) {
            val newSeekSec = random.nextLong(100L, 1000L)
            manager.sendPlaybackCommand(roomId, host.userId.value, RoomPlaybackCommand.Seek(newSeekSec * 1000L))
            guests.shuffled(random).take(5).forEach { g ->
                manager.sendPlaybackCommand(
                    roomId,
                    g.userId.value,
                    RoomPlaybackCommand.ReportBuffer(isBuffering = true)
                )
            }
            advanceTimeBy(200.milliseconds)
            runCurrent()
            val toCancel = activeJobs.shuffled(random).take(random.nextInt(3, 8))
            toCancel.forEach {
                it.cancel()
                activeJobs.remove(it)
            }
            advanceTimeBy(300.milliseconds)
            runCurrent()
        }
    }

    private fun buildStampedeSummary(
        roomId: Uuid,
        host: AuthState.Authorized,
        allUsers: List<AuthState.Authorized>
    ): WatchRoomSummaryDto = createTestRoomSummary(
        roomId = roomId,
        title = "Stampede Room",
        mediaId = "chaos_media",
        mediaType = MediaType.MOVIE,
        lastPositionSeconds = 50L,
        participants = allUsers.map {
            val role = if (it.userId == host.userId) WatchRoomParticipantRole.HOST else WatchRoomParticipantRole.MEMBER
            WatchRoomParticipantDto(it.userId, it.username, role, isOnline = false)
        }
    )

    private suspend fun TestScope.connectChaosUsers(
        manager: WatchRoomSessionManager,
        roomId: Uuid,
        host: AuthState.Authorized,
        allUsers: List<AuthState.Authorized>
    ): MutableList<Job> {
        val activeJobs = mutableListOf<Job>()
        allUsers.forEach { user -> activeJobs += launch { manager.streamLobbyState(roomId, user)?.collect {} } }
        advanceTimeBy(150.milliseconds)
        runCurrent()
        manager.triggerStartPlayback(roomId, host.userId.value)
        runCurrent()
        allUsers.forEach { user -> activeJobs += launch { manager.streamEvents(roomId, user)?.collect {} } }
        runCurrent()
        allUsers.forEach { user ->
            manager.sendPlaybackCommand(roomId, user.userId.value, RoomPlaybackCommand.ReportMediaReady(50_000L))
        }
        advanceTimeBy(1600.milliseconds)
        runCurrent()
        return activeJobs
    }

    @Test
    fun test_brutal_stampede_chaos_rapid_flapping() = runTest {
        val roomId = Uuid.random()
        val host = createTestAuthUser("HostUser")
        val guests = (1..14).map { createTestAuthUser("Guest_$it") }
        val allUsers = listOf(host) + guests
        val repo = TestFakeWatchRoomRepository(mutableListOf(buildStampedeSummary(roomId, host, allUsers)))
        val manager = createTestSessionManager(repo, backgroundScope)
        val session = manager.getOrCreateSession(roomId)!!

        val activeJobs = connectChaosUsers(manager, roomId, host, allUsers)
        assertEquals(RoomPhase.PLAYING_IN_SYNC, session.phase)

        runChaosWaves(manager, roomId, host, guests, activeJobs)
        activeJobs.forEach { it.cancelAndJoin() }
        advanceTimeBy(500.milliseconds)
        runCurrent()

        assertEquals(0, session.getOnlineCount())
        assertEquals(RoomPhase.LOBBY, session.phase)
        assertTrue(session.anchorPositionMs > 0L)
        assertTrue(repo.lastSavedPositionSec > 0L)
    }

    private fun buildSampleRoomDto(
        roomId: Uuid,
        mediaId: String,
        hostUser: AuthState.Authorized
    ): WatchRoomDto = WatchRoomDto(
        id = WatchRoomId(roomId),
        title = "Матрица вместе",
        mediaId = mediaId,
        mediaType = MediaType.MOVIE,
        currentSeason = null,
        currentEpisode = null,
        lastPositionSeconds = 0L,
        hostUserId = hostUser.userId,
        controlMode = WatchRoomControlMode.HOST_ONLY,
        status = WatchRoomStatus.ACTIVE,
        joinPin = "112233",
        participants = listOf(
            WatchRoomParticipantDto(hostUser.userId, hostUser.username, WatchRoomParticipantRole.HOST, isOnline = false)
        )
    )

    @Test
    fun test_streamSavedRoomsForMedia_reactive_updates() = runTest {
        val repo = TestFakeWatchRoomRepository()
        val manager = createTestSessionManager(repo, backgroundScope)
        val targetMediaId = "movie-matrix"
        val observerUser = createTestAuthUser("Observer")
        val hostUser = createTestAuthUser("Host")
        val guestUser = createTestAuthUser("Guest")

        val receivedLists = mutableListOf<List<WatchRoomSummaryDto>>()
        val collectJob = launch {
            manager.streamSavedRoomsForMedia(targetMediaId, observerUser.userId.value).collect { receivedLists.add(it) }
        }
        runCurrent()
        assertEquals(1, receivedLists.size)

        val roomId = Uuid.random()
        val roomDto = buildSampleRoomDto(roomId, targetMediaId, hostUser)
        repo.rooms += createTestRoomSummary(
            roomId = roomId,
            title = roomDto.title,
            mediaId = roomDto.mediaId,
            mediaType = roomDto.mediaType,
            currentSeason = null,
            currentEpisode = null,
            participants = roomDto.participants,
            isHost = false
        )
        manager.registerNewRoom(roomDto, hostUser)
        advanceTimeBy(150.milliseconds)
        runCurrent()
        assertEquals("Матрица вместе", receivedLists.last().first().title)

        manager.joinRoom(roomId, guestUser)
        advanceTimeBy(150.milliseconds)
        runCurrent()
        assertEquals(2, receivedLists.last().first().participants.size)

        manager.closeRoom(roomId, hostUser.userId.value)
        advanceTimeBy(150.milliseconds)
        runCurrent()
        assertTrue(receivedLists.last().isEmpty())
        collectJob.cancelAndJoin()
    }
}
