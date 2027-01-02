package org.ensodai.avalonmediacard.core.player

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerTrackLabelFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HlsSubtitleCoreTest {

    @Test
    fun parsePlaylistChunksResolvesRelativeAndRootPaths() {
        val m3u8 = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXTINF:10.5,
            /api/stream-proxy/tok1/subtitles.vtt
            #EXTINF:4.5,
            seg2.vtt
        """.trimIndent()

        val chunks = HlsSubtitleCore.parsePlaylistChunks(
            m3u8Text = m3u8,
            playlistUrl = "http://localhost:8080/api/stream-proxy/master/subs.m3u8?gst=true"
        )

        assertEquals(2, chunks.size)
        assertEquals("http://localhost:8080/api/stream-proxy/tok1/subtitles.vtt", chunks[0].url)
        assertEquals(0.0, chunks[0].startSec)
        assertEquals(10.5, chunks[0].endSec)
        assertEquals("http://localhost:8080/api/stream-proxy/master/seg2.vtt?gst=true", chunks[1].url)
        assertEquals(10.5, chunks[1].startSec)
        assertEquals(15.0, chunks[1].endSec)
    }

    @Test
    fun selectEligibleChunksPrioritizesCurrentThenAheadThenBehind() {
        val chunks = listOf(
            HlsSubtitleChunk(0, "u0", 0.0, 5.0),
            HlsSubtitleChunk(1, "u1", 5.0, 10.0),
            HlsSubtitleChunk(2, "u2", 10.0, 15.0),
            HlsSubtitleChunk(3, "u3", 15.0, 20.0),
            HlsSubtitleChunk(4, "u4", 90.0, 95.0)
        )

        val eligible = HlsSubtitleCore.selectEligibleChunks(
            chunks = chunks,
            loadedIndices = setOf(0),
            failedAttempts = emptyMap(),
            currentTimeSec = 12.0
        )

        assertEquals(listOf(2, 3, 1), eligible.map { it.index })
    }

    @Test
    fun resolveActiveCueTextDeduplicatesBoundaryLines() {
        val chunks = listOf(
            HlsSubtitleChunk(0, "u0", 0.0, 5.0),
            HlsSubtitleChunk(1, "u1", 5.0, 10.0)
        )
        val cuesByChunk = mapOf(
            0 to listOf(SubtitleCue(1L, 4000L, 5500L, "Hello world")),
            1 to listOf(SubtitleCue(2L, 4800L, 6000L, "Hello world"))
        )

        val text = HlsSubtitleCore.resolveActiveCueText(
            chunks = chunks,
            cuesForChunk = { cuesByChunk[it].orEmpty() },
            currentTimeSec = 5.0
        )
        assertEquals("Hello world", text)
        assertNull(
            HlsSubtitleCore.resolveActiveCueText(
                chunks = chunks,
                cuesForChunk = { cuesByChunk[it].orEmpty() },
                currentTimeSec = 8.0
            )
        )
    }

    @Test
    fun formatAudioTracksAppendsChannelsAndDisambiguatesDuplicates() {
        val tracks = listOf(
            AudioTrack(id = "0", name = "rus", language = "rus", channels = 6),
            AudioTrack(id = "1", name = "rus", language = "rus", channels = 6),
            AudioTrack(id = "2", name = "eng", language = "eng", channels = 2)
        )

        val labels = PlayerTrackLabelFormatter.formatAudioTracks(tracks).map { it.second }
        assertEquals(listOf("rus · 5.1 #1", "rus · 5.1 #2", "eng · 2.0"), labels)
    }
}
