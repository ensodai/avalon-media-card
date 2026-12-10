package org.ensodai.avalonmediacard.core.player.engine

import org.ensodai.avalonmediacard.core.Hls
import org.ensodai.avalonmediacard.core.Mpegts
import org.ensodai.avalonmediacard.core.VideoElementPlaybackController
import org.w3c.dom.HTMLVideoElement

object WasmStreamEngineFactory {
    fun create(
        url: String,
        videoElement: HTMLVideoElement,
        controller: VideoElementPlaybackController,
        lastKnownTimeProvider: () -> Double
    ): WasmStreamEngine? = when {
        url.contains(".avi", ignoreCase = true) -> null
        isHlsUrl(url) && Hls.isSupported() ->
            HlsStreamEngine(videoElement, controller, lastKnownTimeProvider)
        url.contains(".mpd", ignoreCase = true) && DashStreamEngine.isSupported() ->
            DashStreamEngine(videoElement, controller)
        isMpegTsUrl(url) && Mpegts.isSupported() ->
            MpegTsStreamEngine(videoElement, controller)
        else -> PlaysVideoStreamEngine(videoElement, controller)
    }

    private fun isHlsUrl(url: String): Boolean =
        url.contains(".m3u8", ignoreCase = true) || url.contains("m3u8", ignoreCase = true)

    private fun isMpegTsUrl(url: String): Boolean =
        url.contains(".ts", ignoreCase = true) || url.contains("format=ts", ignoreCase = true)
}
