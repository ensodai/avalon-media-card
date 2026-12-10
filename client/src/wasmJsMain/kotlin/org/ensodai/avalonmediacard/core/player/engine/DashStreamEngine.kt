@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.VideoElementPlaybackController
import org.ensodai.avalonmediacard.core.safePlayWasm
import org.w3c.dom.HTMLVideoElement
import kotlin.js.JsAny

class DashStreamEngine(
    private val videoElement: HTMLVideoElement,
    private val controller: VideoElementPlaybackController
) : WasmStreamEngine {

    private var dashPlayer: JsAny? = null

    override fun load(url: String, startPosition: Double, audioTrackIndex: Int?) {
        val player = createDashPlayerWasm(videoElement, url, true)
        dashPlayer = player
        if (player == null) return

        var pendingRestoreTime: Double? = if (startPosition > 0) startPosition else null

        onDashEventWasm(player, "error") { event ->
            handleDashError(event)
        }

        onDashEventWasm(player, "streamInitialized") { _ ->
            val restoreTime = pendingRestoreTime
            if (restoreTime != null && restoreTime > 0) {
                dashSeekToPresentationTimeWasm(player, restoreTime)
                pendingRestoreTime = null
            }
            safePlayWasm(videoElement)
            applyDashTracks(player, audioTrackIndex)
        }
    }

    private fun handleDashError(event: JsAny) {
        val code = getDashErrorCodeWasm(event)
        val msg = getDashErrorMessageWasm(event)
        val errorMessage = resolveDashErrorMessage(code, msg) ?: return
        controller.state.playbackError = errorMessage
        controller.state.isBuffering = false
    }

    private fun resolveDashErrorMessage(code: Int, message: String): String? = when (code) {
        MANIFEST_LOAD_ERROR_LOW, MANIFEST_LOAD_ERROR_HIGH ->
            "Manifest loading failure: $message (404 or CORS issue)"
        FRAGMENT_RETRY_LOW, FRAGMENT_RETRY_HIGH -> null
        MEDIA_SOURCE_UNSUPPORTED_CODE ->
            "MediaSource unsupported: audio/video codec is not supported by browser."
        in DRM_ERROR_MIN..DRM_ERROR_MAX ->
            "DRM / EME Error: Media key access was rejected."
        else -> if (code > 0) "DASH playback error ($code): $message" else null
    }

    private fun applyDashTracks(player: JsAny, audioTrackIndex: Int?) {
        val ktTracks = extractAudioTracks(player, audioTrackIndex)
        if (ktTracks.isNotEmpty()) {
            controller.setTracks(ktTracks, controller.subtitleTracks)
        }
        val ktSubs = extractSubtitleTracks(player)
        if (ktSubs.isNotEmpty()) {
            controller.setTracks(controller.audioTracks, ktSubs)
        }
    }

    private fun extractAudioTracks(player: JsAny, audioTrackIndex: Int?): List<AudioTrack> {
        val jsTracks = getDashAudioTracksWasm(player)
        val count = getArrayLengthWasm(jsTracks)
        return List(count) { i ->
            val trackObj = getArrayElementWasm(jsTracks, i)
            val lang = getTrackLanguageWasm(trackObj)
            val label = getTrackNameWasm(trackObj) ?: "Audio ${i + 1}"
            AudioTrack(
                id = i.toString(),
                name = if (lang != null) "$label [$lang]" else label,
                language = lang,
                channels = getTrackChannelsWasm(trackObj),
                isDefault = (audioTrackIndex ?: 0) == i
            )
        }
    }

    private fun extractSubtitleTracks(player: JsAny): List<SubtitleTrack> {
        val jsSubs = getDashTextTracksWasm(player)
        val subCount = getArrayLengthWasm(jsSubs)
        return List(subCount) { i ->
            val subObj = getArrayElementWasm(jsSubs, i)
            val lang = getTrackLanguageWasm(subObj)
            val label = getTrackNameWasm(subObj) ?: "Subtitle ${i + 1}"
            SubtitleTrack(
                id = i.toString(),
                name = if (lang != null) "$label [$lang]" else label,
                language = lang,
                isExternal = false,
                url = null
            )
        }
    }

    override fun selectAudioTrack(trackId: Int) {
        val player = dashPlayer ?: return
        setDashAudioTrackByIndexWasm(player, trackId)
    }

    override fun selectSubtitleTrack(trackId: Int) {
        val player = dashPlayer ?: return
        setDashTextTrackWasm(player, trackId)
    }

    override fun destroy() {
        dashPlayer?.let {
            destroyDashPlayerWasm(it)
            dashPlayer = null
        }
    }

    companion object {
        private const val MANIFEST_LOAD_ERROR_LOW = 10
        private const val MANIFEST_LOAD_ERROR_HIGH = 11
        private const val FRAGMENT_RETRY_LOW = 15
        private const val FRAGMENT_RETRY_HIGH = 16
        private const val DRM_ERROR_MIN = 100
        private const val DRM_ERROR_MAX = 199
        private const val MEDIA_SOURCE_UNSUPPORTED_CODE = 200

        fun isSupported(): Boolean = isDashSupportedWasm()
    }
}
