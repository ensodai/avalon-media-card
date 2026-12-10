package org.ensodai.avalonmediacard.service.watchparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.feature.watchparty.application.streamUserRooms

@OptIn(ExperimentalCoroutinesApi::class)
class WatchRoomSessionManagerTest {

    private fun buildInitialSummary(roomId: Uuid, hostUserId: Uuid, guestUserId: Uuid): WatchRoomSummaryDto =
        createTestRoomSummary(
            roomId = roomId,
            title = "Party Room",
            mediaId = "m1",
            mediaType = MediaType.MOVIE,
            participants = listOf(
                WatchRoomParticipantDto(
                    userId = UserId(hostUserId),
                    username = "Host",
                    role = WatchRoomParticipantRole.HOST,
                    isOnline = false
                ),
                WatchRoomParticipantDto(
                    userId = UserId(guestUserId),
                    username = "Guest",
                    role = WatchRoomParticipantRole.MEMBER,
                    isOnline = false
                )
            )
        )

    private fun assertPresenceSnapshot(
        summary: WatchRoomSummaryDto,
        expectedOnlineCount: Int,
        userStates: Map<Uuid, Boolean>
    ) {
        assertEquals(expectedOnlineCount, summary.onlineParticipantsCount)
        userStates.forEach { (userId, expectedOnline) ->
            val actualOnline = summary.participants.first { it.userId.value == userId }.isOnline
            assertEquals(expectedOnline, actualOnline, "Unexpected online state for user $userId")
        }
    }

    @Test
    fun testStreamUserRoomsEmitsInitialAndLiveOnlineUpdates() = runTest {
        val roomId = Uuid.random()
        val hostUserId = Uuid.random()
        val guestUserId = Uuid.random()

        val fakeRepo = TestFakeWatchRoomRepository(
            mutableListOf(buildInitialSummary(roomId, hostUserId, guestUserId))
        )
        val manager = createTestSessionManager(fakeRepo)

        val emittedSnapshots = mutableListOf<List<WatchRoomSummaryDto>>()
        val job = launch { manager.streamUserRooms(hostUserId).collect { emittedSnapshots.add(it) } }
        runCurrent()

        assertEquals(1, emittedSnapshots.size)
        assertPresenceSnapshot(emittedSnapshots.last().first(), 0, mapOf(hostUserId to false, guestUserId to false))

        val session = manager.getOrCreateSession(roomId)!!
        val guestConn = Uuid.random()
        session.handleClientConnected(guestUserId, "Guest", WatchRoomParticipantRole.MEMBER, guestConn)
        advanceTimeBy(150.milliseconds)
        runCurrent()

        assertEquals(2, emittedSnapshots.size)
        assertPresenceSnapshot(emittedSnapshots.last().first(), 1, mapOf(guestUserId to true, hostUserId to false))

        session.handleClientDisconnected(guestUserId, guestConn)
        advanceTimeBy(150.milliseconds)
        runCurrent()

        assertEquals(3, emittedSnapshots.size)
        assertPresenceSnapshot(emittedSnapshots.last().first(), 0, mapOf(guestUserId to false))
        job.cancel()
    }
}
