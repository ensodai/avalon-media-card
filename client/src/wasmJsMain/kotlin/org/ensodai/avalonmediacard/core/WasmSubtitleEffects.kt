@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.core.player.engine.WasmStreamEngine
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.w3c.dom.HTMLVideoElement
import kotlin.time.Duration.Companion.milliseconds

private const val LOOKAHEAD_WINDOW_SEC = 30.0
private const val LOOKBEHIND_WINDOW_SEC = 10.0
private const val MAX_CHUNK_RETRIES = 4
private const val PAST_CHUNK_PENALTY_SEC = 1000.0
private const val MAX_CONCURRENT_CHUNK_FETCHES = 2
internal const val SUBTITLE_POLL_INTERVAL_MS = 100L
private const val CUE_MATCH_WINDOW_SEC = 4.0

@Composable
internal fun WasmAudioSelectionEffect(
    url: String?,
    state: PlayerViewState,
    controller: VideoElementPlaybackController,
    videoElement: HTMLVideoElement,
    activeEngine: WasmStreamEngine?,
    loadedResolvedUrl: MutableState<String?>,
    lastKnownTime: MutableState<Double>
) {
    LaunchedEffect(url, state.selectedAudioTrackIndex, activeEngine) {
        val selectedIdx = state.selectedAudioTrackIndex ?: return@LaunchedEffect
        val engine = activeEngine ?: return@LaunchedEffect
        if (StreamUrlResolver.isGstStream(url)) {
            val currentSec = videoElement.currentTime.takeIf { it > 0.0 } ?: lastKnownTime.value
            val resolved = StreamUrlResolver.resolve(url, null, "", selectedIdx)
            if (resolved != null && resolved != loadedResolvedUrl.value) {
                loadedResolvedUrl.value = resolved
                lastKnownTime.value = currentSec
                engine.load(resolved, currentSec, selectedIdx)
            }
        } else {
            engine.selectAudioTrack(selectedIdx)
        }
        val track = controller.audioTracks.find { it.id == selectedIdx.toString() }
        if (track != null && controller.selectedAudioTrack?.id != track.id) {
            controller.selectAudioTrack(track)
        }
    }
}

@Composable
internal fun WasmTracksMergeEffect(
    state: PlayerViewState,
    controller: VideoElementPlaybackController
) {
    LaunchedEffect(state.audioTracks, state.subtitleTracks, controller) {
        val effectiveAudio = controller.audioTracks.ifEmpty { state.audioTracks }
        val currentSubs = controller.subtitleTracks
        val effectiveSubs = if (state.subtitleTracks.isNotEmpty()) {
            state.subtitleTracks.map { st ->
                val matching = currentSubs.find { it.id == st.id }
                st.copy(
                    name = matching?.name?.takeIf { it.isNotBlank() } ?: st.name,
                    url = st.url?.takeIf { it.isNotBlank() } ?: matching?.url
                )
            }
        } else {
            currentSubs
        }
        if (effectiveAudio != controller.audioTracks || effectiveSubs != currentSubs) {
            controller.setTracks(effectiveAudio, effectiveSubs)
        }
    }
}

@Composable
internal fun WasmSubtitleSetupEffect(
    url: String?,
    state: PlayerViewState,
    controller: VideoElementPlaybackController,
    subtitleSessionCache: SubtitleSessionCache,
    onCacheResolved: (TrackCache?) -> Unit
) {
    LaunchedEffect(controller.selectedSubtitleTrack, state.selectedSubtitleTrack, url) {
        val track = controller.selectedSubtitleTrack ?: state.selectedSubtitleTrack
        val subUrl = track?.url
        if (track == null || subUrl.isNullOrBlank()) {
            onCacheResolved(null)
            controller.state.currentSubtitleText = ""
            return@LaunchedEffect
        }
        if (controller.selectedSubtitleTrack?.id != track.id) {
            controller.selectSubtitleTrack(track)
        }
        val trackKey = track.id.takeIf { it.isNotBlank() } ?: subUrl
        val resolvedSubUrl = StreamUrlResolver.resolveAbsoluteUrl(subUrl, url.orEmpty())
        val isSegmented = resolvedSubUrl.contains(".m3u8") || resolvedSubUrl.contains("/subs/")
        val cached = subtitleSessionCache.getTrack(trackKey)?.takeIf {
            it.resolvedUrl == resolvedSubUrl
        } ?: TrackCache(trackKey, resolvedSubUrl, isSegmented).also {
            subtitleSessionCache.putTrack(trackKey, it)
        }
        if (!cached.isInitialized) {
            initializeTrackCache(cached, resolvedSubUrl, isSegmented)
        }
        onCacheResolved(cached.takeIf { it.isInitialized })
    }
}

private suspend fun initializeTrackCache(
    cached: TrackCache,
    resolvedSubUrl: String,
    isSegmented: Boolean
) {
    if (isSegmented) {
        val chunks = VttSubtitleFetcher.fetchSubtitleChunks(resolvedSubUrl)
        if (chunks.isNotEmpty()) {
            cached.chunks = chunks
            cached.isInitialized = true
        }
    } else {
        val rawCues = VttSubtitleFetcher.fetchAndParseVtt(resolvedSubUrl) ?: return
        cached.isInitialized = true
        cached.chunks = listOf(SubtitleChunk(0, resolvedSubUrl, 0.0, Double.MAX_VALUE))
        cached.loadedCues[0] = rawCues
    }
}

@Composable
internal fun WasmSubtitlePrefetchEffect(
    activeTrackCache: TrackCache?,
    videoElement: HTMLVideoElement,
    fallbackTime: Double
) {
    LaunchedEffect(activeTrackCache) {
        val trackCache = activeTrackCache ?: return@LaunchedEffect
        if (!trackCache.isSegmented || trackCache.chunks.isEmpty()) return@LaunchedEffect
        try {
            while (isActive) {
                val currentTime =
                    if (videoElement.readyState > 0 && !videoElement.currentTime.isNaN()) {
                        videoElement.currentTime
                    } else {
                        fallbackTime
                    }
                scheduleNeededChunks(this, trackCache, currentTime)
                delay(SUBTITLE_POLL_INTERVAL_MS.milliseconds)
            }
        } finally {
            trackCache.inFlight.clear()
        }
    }
}

private fun scheduleNeededChunks(
    scope: CoroutineScope,
    trackCache: TrackCache,
    currentTime: Double
) {
    val needed = trackCache.chunks
        .filter { chunk -> isChunkEligibleForPrefetch(trackCache, chunk, currentTime) }
        .sortedBy { chunk -> chunkPrefetchDistance(chunk, currentTime) }
    val slots = (MAX_CONCURRENT_CHUNK_FETCHES - trackCache.inFlight.size).coerceAtLeast(0)
    for (chunk in needed.take(slots)) {
        trackCache.inFlight.add(chunk.index)
        scope.launch { fetchAndStoreChunk(trackCache, chunk) }
    }
}

private fun isChunkEligibleForPrefetch(
    trackCache: TrackCache,
    chunk: SubtitleChunk,
    currentTime: Double
): Boolean {
    val inWindow =
        chunk.start <= currentTime + LOOKAHEAD_WINDOW_SEC &&
                chunk.end >= currentTime - LOOKBEHIND_WINDOW_SEC
    val notLoaded =
        !trackCache.loadedCues.containsKey(chunk.index) &&
                !trackCache.inFlight.contains(chunk.index)
    val retriesOk = (trackCache.failedAttempts[chunk.index] ?: 0) < MAX_CHUNK_RETRIES
    return inWindow && notLoaded && retriesOk
}

private fun chunkPrefetchDistance(chunk: SubtitleChunk, currentTime: Double): Double = when {
    chunk.start <= currentTime && chunk.end >= currentTime -> 0.0
    chunk.start > currentTime -> chunk.start - currentTime
    else -> PAST_CHUNK_PENALTY_SEC + (currentTime - chunk.end)
}

private suspend fun fetchAndStoreChunk(trackCache: TrackCache, chunk: SubtitleChunk) {
    try {
        val rawCues = VttSubtitleFetcher.fetchAndParseVtt(chunk.url)
        if (rawCues != null) {
            trackCache.loadedCues[chunk.index] = rawCues.map { cue ->
                cue.copy(start = cue.start + chunk.start, end = cue.end + chunk.start)
            }
        } else {
            trackCache.failedAttempts[chunk.index] =
                (trackCache.failedAttempts[chunk.index] ?: 0) + 1
        }
    } finally {
        trackCache.inFlight.remove(chunk.index)
    }
}

internal fun updateActiveSubtitleText(
    pState: PlaybackState,
    activeTrack: TrackCache?,
    curTime: Double
) {
    if (activeTrack == null || activeTrack.chunks.isEmpty()) {
        if (!pState.currentSubtitleText.isNullOrEmpty()) pState.currentSubtitleText = ""
        return
    }
    val newText = activeTrack.chunks
        .filter { chunk ->
            chunk.start <= curTime + CUE_MATCH_WINDOW_SEC &&
                    chunk.end >= curTime - CUE_MATCH_WINDOW_SEC
        }
        .flatMap { chunk -> activeTrack.loadedCues[chunk.index].orEmpty() }
        .filter { cue -> cue.start <= curTime && curTime <= cue.end }
        .map { it.text.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString("\n")
    if (pState.currentSubtitleText != newText) {
        pState.currentSubtitleText = newText
    }
}
