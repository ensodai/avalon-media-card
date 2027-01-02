package org.ensodai.avalonmediacard.core.player

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeoutOrNull
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import kotlin.time.Duration.Companion.milliseconds

private val hlsSubLogger = AppLogging.logger("DesktopHlsSubtitleFetcher")

private const val MILLIS_PER_SECOND = 1000L
private const val PLAYLIST_FETCH_TIMEOUT_MS = 7000L
private const val VTT_FETCH_TIMEOUT_MS = 6500L

internal object DesktopHlsSubtitleFetcher {

    suspend fun fetchPlaylistChunks(
        httpClient: HttpClient,
        playlistUrl: String
    ): List<HlsSubtitleChunk> = suspendRunCatching {
        withTimeoutOrNull(PLAYLIST_FETCH_TIMEOUT_MS.milliseconds) {
            val response = httpClient.get(playlistUrl)
            if (!response.status.isSuccess()) {
                hlsSubLogger.w { "[MPV] Failed to fetch subtitle playlist (${response.status}): $playlistUrl" }
                emptyList()
            } else {
                HlsSubtitleCore.parsePlaylistChunks(response.bodyAsText(), playlistUrl)
            }
        }.orEmpty()
    }.getOrElse { e ->
        hlsSubLogger.w { "[MPV] Error fetching subtitle playlist: ${e.message.orEmpty()}" }
        emptyList()
    }

    suspend fun fetchChunkCues(
        httpClient: HttpClient,
        chunk: HlsSubtitleChunk
    ): List<SubtitleCue>? = suspendRunCatching {
        withTimeoutOrNull(VTT_FETCH_TIMEOUT_MS.milliseconds) {
            val response = httpClient.get(chunk.url)
            if (!response.status.isSuccess()) {
                null
            } else {
                val offsetMs = (chunk.startSec * MILLIS_PER_SECOND).toLong()
                UniversalSubtitleParser.parseSubtitle(response.bodyAsText()).map { cue ->
                    cue.copy(
                        startMs = cue.startMs + offsetMs,
                        endMs = cue.endMs + offsetMs
                    )
                }
            }
        }
    }.getOrNull()
}
