@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import org.ensodai.avalonmediacard.core.*
import org.w3c.dom.HTMLVideoElement

class MpegTsStreamEngine(
    private val videoElement: HTMLVideoElement,
    private val controller: VideoElementPlaybackController
) : WasmStreamEngine {

    private var mpegtsPlayer: MpegtsPlayer? = null

    override fun load(url: String, startPosition: Double, audioTrackIndex: Int?) {
        destroy()
        val dataSource = createMpegtsDataSource("mse", false, url)
        val player = Mpegts.createPlayer(dataSource, createMpegtsConfig())
        mpegtsPlayer = player
        player.attachMediaElement(videoElement)
        player.load()
        safePlayWasm(player)
    }

    override fun selectAudioTrack(trackId: Int) {
        // MPEG-TS track switching via TS demuxer if supported
    }

    override fun selectSubtitleTrack(trackId: Int) {
        // Subtitle track selection
    }

    override fun destroy() {
        mpegtsPlayer?.destroy()
        mpegtsPlayer = null
    }
}
