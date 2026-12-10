@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

internal class WasmVideoBufferDelegate(
    private val controller: VideoElementPlaybackController,
    private val isIntentToPlay: () -> Boolean,
    private val onSeekStateChanged: (Boolean) -> Unit,
    private val isSeeking: () -> Boolean
) {
    private val videoElement = controller.videoElement
    private val state = controller.state

    fun dispatchVideoEvent(eventType: String) {
        when (eventType) {
            "progress", "canplay", "canplaythrough" -> if (!isSeeking()) evaluateBufferState()
            "waiting" -> {
                controller.setBuffering(true)
                state.isPlaying = false
            }
            "playing" -> {
                state.isPlaying = true
                controller.setBuffering(false)
            }
            "seeking" -> {
                onSeekStateChanged(true)
                if (!isTimeBufferedWasm(videoElement, videoElement.currentTime)) {
                    controller.setBuffering(true)
                }
                state.isPlaying = false
            }
            "seeked" -> handleSeekedEvent()
            "volumechange" -> {
                state.volume = videoElement.volume
                state.isMuted = videoElement.muted
            }
            "loadedmetadata", "durationchange", "timeupdate" ->
                handleMetadataOrTimeUpdate(eventType)
        }
    }

    fun evaluateBufferState() {
        if (isSeeking()) return
        val bufferAhead = calculateBufferAheadWasm(videoElement)
        state.bufferAheadSeconds = bufferAhead

        when {
            state.isBuffering -> if (isReadyAfterSeek(bufferAhead)) {
                controller.setBuffering(false)
                if (isIntentToPlay()) {
                    safePlayWasm(videoElement)
                    state.isPlaying = true
                }
            }
            isIntentToPlay() && videoElement.readyState < READY_STATE_CURRENT_DATA -> {
                controller.setBuffering(true)
                state.isPlaying = false
            }
            isIntentToPlay() -> {
                safePlayWasm(videoElement)
                state.isPlaying = true
            }
        }
    }

    private fun handleSeekedEvent() {
        onSeekStateChanged(false)
        controller.updateTime(videoElement.currentTime)
        val bufferAhead = calculateBufferAheadWasm(videoElement)
        if (!isReadyAfterSeek(bufferAhead)) {
            controller.setBuffering(true)
            return
        }
        controller.setBuffering(false)
        if (isIntentToPlay()) {
            safePlayWasm(videoElement)
            state.isPlaying = true
        } else {
            videoElement.pause()
            state.isPlaying = false
        }
    }

    private fun isReadyAfterSeek(bufferAhead: Double): Boolean {
        val isNearEnd =
            state.duration > 0.0 &&
                (videoElement.currentTime + bufferAhead) >= (state.duration - NEAR_END_TOLERANCE_SEC)
        val hasSufficientBuffer =
            videoElement.readyState >= READY_STATE_FUTURE_DATA ||
                bufferAhead >= VideoElementPlaybackController.MIN_BUFFER_TO_PLAY ||
                isNearEnd
        val hasCurrentFrame = videoElement.readyState >= READY_STATE_CURRENT_DATA
        return if (isIntentToPlay()) hasCurrentFrame && hasSufficientBuffer else hasCurrentFrame
    }

    private fun handleMetadataOrTimeUpdate(eventType: String) {
        val d = videoElement.duration
        val shouldUpdateDuration =
            !d.isNaN() && d.isFinite() && d > 0.0 &&
                (d > (videoElement.currentTime + DURATION_THRESHOLD_SEC) || state.duration <= 0.0)
        if (shouldUpdateDuration) {
            state.duration = d
        }
        if (eventType == "timeupdate" && !isSeeking()) {
            controller.updateTime(videoElement.currentTime)
            evaluateBufferState()
        }
    }

    private companion object {
        const val NEAR_END_TOLERANCE_SEC = 0.5
        const val DURATION_THRESHOLD_SEC = 1.0
        const val READY_STATE_CURRENT_DATA = 2
        const val READY_STATE_FUTURE_DATA = 3
    }
}
