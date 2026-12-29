@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

import kotlinx.coroutines.*
import org.ensodai.avalonmediacard.core.player.CommonPlaybackController
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event
import kotlin.time.Duration.Companion.milliseconds

class VideoElementPlaybackController(
    val videoElement: HTMLVideoElement
) : CommonPlaybackController(Dispatchers.Default) {

    private var intentToPlay = true
    var isSeeking = false
        private set
    private var bufferCheckJob: Job? = null

    private val delegate = WasmVideoBufferDelegate(
        controller = this,
        isIntentToPlay = { intentToPlay },
        onSeekStateChanged = { isSeeking = it },
        isSeeking = { isSeeking }
    )

    override val currentPositionMs: Long
        get() {
            val t = videoElement.currentTime
            return if (t.isNaN() || !t.isFinite()) {
                0L
            } else {
                (t * MILLIS_PER_SECOND).toLong().coerceAtLeast(0L)
            }
        }

    override val bufferEvaluateHandler: (() -> Unit)
        get() = ::evaluateBufferState

    override val stopHandler: (() -> Unit)
        get() = {
            bufferCheckJob?.cancel()
            pause()
            setBuffering(true)
        }

    private val videoEventListener: (Event) -> Unit = { event -> delegate.dispatchVideoEvent(event.type) }

    init {
        VIDEO_EVENT_NAMES.forEach { videoElement.addEventListener(it, videoEventListener) }
        bufferCheckJob = playbackScope.launch {
            while (isActive) {
                delay(BUFFERING_CHECK_INTERVAL.milliseconds)
                evaluateBufferState()
            }
        }
    }

    override fun release() {
        intentToPlay = false
        bufferCheckJob?.cancel()
        bufferCheckJob = null
        VIDEO_EVENT_NAMES.forEach { videoElement.removeEventListener(it, videoEventListener) }
        super.release()
    }

    fun evaluateBufferState() = delegate.evaluateBufferState()

    override fun togglePlayPause() {
        intentToPlay = !intentToPlay
        if (intentToPlay) {
            evaluateBufferState()
        } else {
            videoElement.pause()
            state.isPlaying = false
        }
    }

    override fun play() {
        intentToPlay = true
        evaluateBufferState()
    }

    override fun pause() {
        intentToPlay = false
        videoElement.pause()
        state.isPlaying = false
        if (videoElement.readyState >= READY_STATE_CURRENT_DATA && !isSeeking) {
            setBuffering(false)
        }
    }

    override fun seek(time: Double) {
        if (time.isNaN() || !time.isFinite()) return
        isSeeking = true
        if (!isTimeBufferedWasm(videoElement, time)) {
            setBuffering(true)
        }
        state.isPlaying = false
        videoElement.currentTime = time
        state.currentTime = time
    }

    override fun setMuted(muted: Boolean) {
        videoElement.muted = muted
        state.isMuted = muted
    }

    override fun setVolume(volume: Double) {
        val clamped = volume.coerceIn(0.0, 1.0)
        videoElement.volume = clamped
        state.volume = clamped
    }

    override fun setPlaybackRate(rate: Float) {
        val clamped = rate.coerceIn(MIN_PLAYBACK_RATE, MAX_PLAYBACK_RATE).toDouble()
        videoElement.playbackRate = clamped
    }

    companion object {
        const val BUFFERING_CHECK_INTERVAL = 500
        const val MIN_BUFFER_TO_PLAY = 1.0
        const val CRITICAL_BUFFER_LEVEL = 0.5
        const val REBUFFERING_GOAL = 3.0
        private const val MILLIS_PER_SECOND = 1000L
        private const val READY_STATE_CURRENT_DATA = 2
        private const val MIN_PLAYBACK_RATE = 0.25f
        private const val MAX_PLAYBACK_RATE = 4.0f
        private val VIDEO_EVENT_NAMES = listOf(
            "progress",
            "waiting",
            "playing",
            "timeupdate",
            "volumechange",
            "loadedmetadata",
            "durationchange",
            "seeking",
            "seeked",
            "canplay",
            "canplaythrough"
        )
    }
}
