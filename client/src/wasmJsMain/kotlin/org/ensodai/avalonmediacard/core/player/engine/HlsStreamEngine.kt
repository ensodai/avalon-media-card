@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.Hls
import org.ensodai.avalonmediacard.core.VideoElementPlaybackController
import org.ensodai.avalonmediacard.core.createHlsConfig
import org.ensodai.avalonmediacard.core.safePlayWasm
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event
import kotlin.js.JsAny
import kotlin.math.abs

class HlsStreamEngine(
    private val videoElement: HTMLVideoElement,
    private val controller: VideoElementPlaybackController,
    private val lastKnownTimeProvider: () -> Double
) : WasmStreamEngine {

    private var hlsInstance: Hls? = null
    private var pendingRestoreTime: Double? = null
    private var networkErrorRetries = 0
    private var fragmentErrorSkips = 0
    private var isInitialLoad = true
    private var lastFragRecoveryPosSec: Double? = null
    private var stoppedAtTailEos = false
    private var seekingListener: ((Event) -> Unit)? = null

    override fun load(url: String, startPosition: Double, audioTrackIndex: Int?) {
        seekingListener?.let { videoElement.removeEventListener("seeking", it) }
        val hls = Hls(createHlsConfig())
        hlsInstance = hls
        pendingRestoreTime = if (startPosition > 0) startPosition else null
        networkErrorRetries = 0
        fragmentErrorSkips = 0
        isInitialLoad = true
        lastFragRecoveryPosSec = null
        stoppedAtTailEos = false

        val onSeeking: (Event) -> Unit = {
            if (stoppedAtTailEos) {
                stoppedAtTailEos = false
                hlsStartLoadAtWasm(hls, videoElement.currentTime)
            }
        }
        seekingListener = onSeeking
        videoElement.addEventListener("seeking", onSeeking)

        hls.attachMedia(videoElement)
        attachCoreHandlers(hls, url)
        attachTrackHandlers(hls, audioTrackIndex)
    }

    private fun attachCoreHandlers(hls: Hls, url: String) {
        hls.on("hlsMediaAttached") {
            if (isInitialLoad) {
                isInitialLoad = false
                hls.loadSource(url)
            }
        }
        hls.on("hlsManifestParsed") {
            println("[HlsStreamEngine] hlsManifestParsed")
            val restoreTime = pendingRestoreTime
            if (restoreTime != null && restoreTime > 0) {
                videoElement.currentTime = restoreTime
                pendingRestoreTime = null
            }
            safePlayWasm(videoElement)
        }
        onHlsEventWasm(hls, "hlsFragLoaded") {
            fragmentErrorSkips = 0
            networkErrorRetries = 0
        }
        onHlsEventWasm(hls, "hlsError") { data ->
            handleHlsError(hls, url, data)
        }
    }

    private fun attachTrackHandlers(hls: Hls, audioTrackIndex: Int?) {
        onHlsEventWasm(hls, "hlsAudioTracksUpdated") { data ->
            val ktTracks = parseAudioTracks(getHlsAudioTracksWasm(data), audioTrackIndex)
            if (ktTracks.isNotEmpty() && ktTracks.size >= controller.audioTracks.size) {
                controller.setTracks(ktTracks, controller.subtitleTracks)
            }
        }
        onHlsEventWasm(hls, "hlsSubtitleTracksUpdated") { data ->
            val ktTracks = parseSubtitleTracks(getHlsSubtitleTracksWasm(data), controller.subtitleTracks)
            if (ktTracks.isNotEmpty()) {
                controller.setTracks(controller.audioTracks, ktTracks)
            }
        }
    }

    private fun handleHlsError(hls: Hls, url: String, data: JsAny) {
        val fatal = isHlsErrorFatalWasm(data)
        val errorType = getHlsErrorTypeWasm(data)
        val details = getHlsErrorDetailsWasm(data)
        val httpCode = getHlsHttpResponseCodeWasm(data)
        val errorUrl = getHlsErrorUrlWasm(data)

        consoleWarnWasm(
            "[HlsStreamEngine] hlsError: fatal=$fatal, type=$errorType, " +
                "details=$details, httpCode=$httpCode, url=$errorUrl"
        )
        val isTailEosError = details.startsWith("frag", ignoreCase = true) &&
            httpCode in SESSION_RECOVERY_HTTP_CODES &&
            isGstTailEndOfStreamFragment(hls, data, videoElement)
        if (isTailEosError) {
            stoppedAtTailEos = true
            consoleWarnWasm(
                "[HlsStreamEngine] Reached VOD tail EOS ($httpCode). " +
                    "Keeping buffer and stopping further fragment loads."
            )
            hlsStopLoadWasm(hls)
            return
        }
        if (!fatal) return

        when (errorType) {
            "networkError" -> handleFatalNetworkError(hls, url, details, httpCode)
            "mediaError" -> hlsRecoverMediaErrorWasm(hls)
            else -> failHlsPlayback(
                controller = controller,
                hls = hls,
                message = "Failed to load video stream ($details). " +
                    "Please choose another source or open in external player."
            )
        }
    }

    private fun handleFatalNetworkError(hls: Hls, url: String, details: String, httpCode: Int) {
        val isFragError = details.startsWith("frag", ignoreCase = true)
        val isManifestError =
            details.startsWith("manifest", ignoreCase = true) ||
                details.startsWith("level", ignoreCase = true)

        when {
            isFragError && httpCode in SESSION_RECOVERY_HTTP_CODES ->
                recoverOrStopFragSession(hls, url, details, httpCode)
            isFragError -> handleFragmentError(hls, details, httpCode)
            isManifestError && httpCode in TRANSIENT_UPSTREAM_HTTP_CODES -> {
                consoleWarnWasm(
                    "[HlsStreamEngine] Fatal manifest/level error with transient code $httpCode ($details). " +
                        "Retrying manifest load."
                )
                retryNetworkLoad(hls, url, details)
            }
            isManifestError && httpCode in HTTP_ERROR_MIN..HTTP_ERROR_MAX -> failHlsPlayback(
                controller = controller,
                hls = hls,
                message = "Источник недоступен (ошибка $httpCode). " +
                    "Пожалуйста, выберите другой источник."
            )
            else -> retryNetworkLoad(hls, url, details)
        }
    }

    private fun recoverOrStopFragSession(hls: Hls, url: String, details: String, httpCode: Int) {
        val currentPos = videoElement.currentTime
        val prevRecoveryPos = lastFragRecoveryPosSec
        val isRepeatedAtSamePos = prevRecoveryPos != null &&
            abs(currentPos - prevRecoveryPos) < SAME_POS_RECOVERY_EPSILON_SEC
        if (isRepeatedAtSamePos) {
            consoleWarnWasm(
                "[HlsStreamEngine] Repeated fatal frag error ($httpCode) near $currentPos s. " +
                    "Stopping further fragment loads to play remaining buffer."
            )
            stoppedAtTailEos = true
            hlsStopLoadWasm(hls)
            return
        }
        lastFragRecoveryPosSec = currentPos
        consoleWarnWasm(
            "[HlsStreamEngine] Fatal frag error with upstream/session code $httpCode ($details). " +
                "Reloading manifest to recover session."
        )
        retryNetworkLoad(hls, url, details)
    }

    private fun handleFragmentError(hls: Hls, details: String, httpCode: Int) {
        fragmentErrorSkips++
        consoleWarnWasm(
            "[HlsStreamEngine] Fatal fragLoadError ($details, code $httpCode). " +
                "Skip attempt $fragmentErrorSkips/$MAX_FRAG_SKIP_ATTEMPTS"
        )
        if (fragmentErrorSkips <= MAX_FRAG_SKIP_ATTEMPTS) {
            val current = videoElement.currentTime
            val skipTo = current + FRAG_SKIP_OFFSET_SEC
            consoleWarnWasm("[HlsStreamEngine] Skipping broken fragment: $current -> $skipTo")
            videoElement.currentTime = skipTo
            hlsStartLoadAtWasm(hls, skipTo)
            safePlayWasm(videoElement)
        } else {
            failHlsPlayback(
                controller = controller,
                hls = hls,
                message = "Не удалось загрузить видеопоток (ошибка фрагментов $httpCode). " +
                    "Пожалуйста, выберите другой источник."
            )
        }
    }

    private fun retryNetworkLoad(hls: Hls, url: String, details: String) {
        networkErrorRetries++
        if (networkErrorRetries > MAX_NETWORK_RETRIES) {
            failHlsPlayback(
                controller = controller,
                hls = hls,
                message = "Failed to load video stream from server ($details). " +
                    "Format or torrent stream is not supported in web version."
            )
            return
        }
        val currentTime = videoElement.currentTime
        pendingRestoreTime = if (currentTime > 0) currentTime else lastKnownTimeProvider()
        hlsLoadSourceWasm(hls, url)
        hlsStartLoadWasm(hls)
    }

    override fun selectAudioTrack(trackId: Int) {
        val hls = hlsInstance ?: return
        setHlsAudioTrackWasm(hls, trackId)
    }

    override fun selectSubtitleTrack(trackId: Int) {
        val hls = hlsInstance ?: return
        setHlsSubtitleTrackWasm(hls, trackId)
    }

    override fun onVisibilityChanged(isVisible: Boolean) {
        val hls = hlsInstance ?: return
        if (isVisible && !videoElement.paused && videoElement.readyState < READY_STATE_FUTURE_DATA) {
            hlsStartLoadWasm(hls)
            safePlayWasm(videoElement)
        }
    }

    override fun destroy() {
        seekingListener?.let { videoElement.removeEventListener("seeking", it) }
        seekingListener = null
        stoppedAtTailEos = false
        hlsInstance?.destroy()
        hlsInstance = null
    }

    private companion object {
        const val MAX_FRAG_SKIP_ATTEMPTS = 5
        const val FRAG_SKIP_OFFSET_SEC = 3.5
        const val HTTP_ERROR_MIN = 400
        const val HTTP_ERROR_MAX = 599
        const val MAX_NETWORK_RETRIES = 3
        const val READY_STATE_FUTURE_DATA = 3
        const val SAME_POS_RECOVERY_EPSILON_SEC = 10.0
        val SESSION_RECOVERY_HTTP_CODES = setOf(404, 502, 503, 504)
        val TRANSIENT_UPSTREAM_HTTP_CODES = setOf(502, 503, 504)
    }
}

private const val GST_EOS_TAIL_WINDOW_SEC = 45.0
private const val GST_EOS_TAIL_MAX_RATIO = 0.25

private fun isGstTailEndOfStreamFragment(
    hls: Hls,
    data: JsAny,
    videoElement: HTMLVideoElement
): Boolean {
    val fragStart = getHlsErrorFragStartWasm(data)
    if (fragStart <= 0.0) return false
    val playlistDuration = getHlsVodTotalDurationWasm(hls)
    val duration = if (playlistDuration > 0.0) {
        playlistDuration
    } else {
        videoElement.duration.takeIf { it > 0.0 && it.isFinite() } ?: return false
    }
    val tailWindowSec = minOf(GST_EOS_TAIL_WINDOW_SEC, duration * GST_EOS_TAIL_MAX_RATIO)
    return (duration - fragStart) <= tailWindowSec
}

private fun failHlsPlayback(
    controller: VideoElementPlaybackController,
    hls: Hls,
    message: String
) {
    controller.state.playbackError = message
    controller.state.isBuffering = false
    hlsStopLoadWasm(hls)
}

private fun parseAudioTracks(jsTracks: JsAny, preferredTrackIndex: Int?): List<AudioTrack> {
    val count = getArrayLengthWasm(jsTracks)
    return List(count) { index ->
        val trackObj = getArrayElementWasm(jsTracks, index)
        val id = getHlsTrackIdWasm(trackObj)
        val channels = getTrackChannelsWasm(trackObj)
        AudioTrack(
            id = id.toString(),
            name = getTrackNameWasm(trackObj) ?: "Track ${index + 1}",
            language = getTrackLanguageWasm(trackObj),
            channels = if (channels > 0) channels else null,
            isDefault = getHlsTrackDefaultWasm(trackObj) ||
                (preferredTrackIndex != null && id == preferredTrackIndex)
        )
    }
}

private fun parseSubtitleTracks(
    jsTracks: JsAny,
    existingTracks: List<SubtitleTrack>
): List<SubtitleTrack> {
    val count = getArrayLengthWasm(jsTracks)
    return List(count) { index ->
        val trackObj = getArrayElementWasm(jsTracks, index)
        val id = getHlsTrackIdWasm(trackObj)
        val existing = existingTracks.find { it.id == id.toString() }
        val resolvedName = existing?.name?.takeIf { it.isNotBlank() }
            ?: getTrackNameWasm(trackObj)
            ?: "Subtitle ${index + 1}"
        val resolvedUrl = existing?.url?.takeIf { it.isNotBlank() }
            ?: getHlsTrackUrlWasm(trackObj)
        SubtitleTrack(
            id = id.toString(),
            name = resolvedName,
            language = getTrackLanguageWasm(trackObj) ?: existing?.language,
            isExternal = false,
            url = resolvedUrl
        )
    }
}
