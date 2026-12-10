@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.core.EngineLoadOptions
import org.ensodai.avalonmediacard.core.PlaysVideoEngine
import org.ensodai.avalonmediacard.core.VideoElementPlaybackController
import org.ensodai.avalonmediacard.core.safePlayWasm
import org.w3c.dom.HTMLVideoElement
import kotlin.js.JsAny
import kotlin.js.toJsNumber

class PlaysVideoStreamEngine(
    private val videoElement: HTMLVideoElement,
    private val controller: VideoElementPlaybackController
) : WasmStreamEngine {

    private var playsVideoEngine: PlaysVideoEngine? = null
    private var currentUrl: String? = null
    private var currentAudioTrackIndex: Int? = null
    private var pendingRestoreTime: Double? = null

    override fun load(url: String, startPosition: Double, audioTrackIndex: Int?) {
        currentUrl = url
        currentAudioTrackIndex = audioTrackIndex
        pendingRestoreTime = if (startPosition > 0.0) startPosition else null

        val engine = PlaysVideoEngine(videoElement)
        playsVideoEngine = engine

        engine.addEventListener("error") {
            controller.state.playbackError = UNSUPPORTED_FORMAT_ERROR
        }

        engine.addEventListener("ready") { event ->
            handleReadyEvent(event)
        }

        val options = createEmptyLoadOptionsWasm() as EngineLoadOptions
        if (audioTrackIndex != null) {
            options.audioTrackIndex = audioTrackIndex.toJsNumber()
        }
        engine.loadUrl(url, options)
    }

    private fun handleReadyEvent(event: JsAny) {
        val ktTracks = buildAudioTracks(event)
        if (ktTracks.isNotEmpty()) {
            controller.setTracks(ktTracks, controller.subtitleTracks)
            val targetId = (currentAudioTrackIndex ?: 0).toString()
            val activeTrack = ktTracks.find { it.id == targetId } ?: ktTracks.firstOrNull()
            if (activeTrack != null) {
                controller.selectAudioTrack(activeTrack)
            }
        }
        controller.state.audioUnsupported = getAudioUnsupportedWasm(event)

        val durationSec = extractDurationFromEventWasm(event)
        if (durationSec > 0.0) {
            controller.state.duration = durationSec
        }

        val currentTime = videoElement.currentTime
        val targetTime = pendingRestoreTime ?: if (currentTime > 0.0) currentTime else null
        if (targetTime != null && targetTime > 0.0) {
            videoElement.currentTime = targetTime
            pendingRestoreTime = null
        }
        safePlayWasm(videoElement)
    }

    private fun buildAudioTracks(event: JsAny): List<AudioTrack> {
        val jsTracks = extractAudioTracksFromEventWasm(event)
        val count = getArrayLengthWasm(jsTracks)
        return List(count) { index ->
            val trackObj = getArrayElementWasm(jsTracks, index)
            val codec = getTrackCodecWasm(trackObj)
            val language = getTrackLanguageWasm(trackObj)
            val trackName = getTrackNameWasm(trackObj) ?: "Track ${index + 1}"
            val finalName = if (codec != null) "$trackName [$codec]" else trackName
            val channels = getTrackChannelsWasm(trackObj).takeIf { it > 0 }
            AudioTrack(
                id = index.toString(),
                name = finalName,
                language = language,
                channels = channels,
                isDefault = (currentAudioTrackIndex ?: 0) == index
            )
        }
    }

    override fun selectAudioTrack(trackId: Int) {
        val engine = playsVideoEngine
        val url = currentUrl
        if (engine == null || url == null || currentAudioTrackIndex == trackId) return

        val currentTime = videoElement.currentTime
        pendingRestoreTime = if (currentTime > 0.0) currentTime else null
        currentAudioTrackIndex = trackId

        val options = createEmptyLoadOptionsWasm() as EngineLoadOptions
        options.audioTrackIndex = trackId.toJsNumber()
        engine.loadUrl(url, options)

        val track = controller.audioTracks.find { it.id == trackId.toString() }
        if (track != null) {
            controller.selectAudioTrack(track)
        }
    }

    override fun selectSubtitleTrack(trackId: Int) {
        // Subtitle handling
    }

    override fun destroy() {
        playsVideoEngine?.destroy()
        playsVideoEngine = null
    }

    private companion object {
        const val UNSUPPORTED_FORMAT_ERROR =
            "This video format is not supported in the browser. " +
                "Please open in external player or Android app."
    }
}

@JsFun(
    "(event) => (event && event.detail && event.detail.audioTracks) " +
        "? event.detail.audioTracks : []"
)
private external fun extractAudioTracksFromEventWasm(event: JsAny): JsAny

@JsFun("(obj) => obj.codec || null")
private external fun getTrackCodecWasm(obj: JsAny): String?

@JsFun("(event) => { return event && event.detail && event.detail.audioUnsupported === true; }")
private external fun getAudioUnsupportedWasm(event: JsAny): Boolean

@JsFun(
    "(event) => { const d = event?.detail?.durationSec; " +
        "return (typeof d === 'number' && !isNaN(d) && isFinite(d)) ? d : 0.0; }"
)
private external fun extractDurationFromEventWasm(event: JsAny): Double

@JsFun("() => { return {}; }")
private external fun createEmptyLoadOptionsWasm(): JsAny
