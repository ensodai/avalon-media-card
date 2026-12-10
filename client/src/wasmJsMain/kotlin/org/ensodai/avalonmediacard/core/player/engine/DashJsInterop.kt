@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import org.w3c.dom.HTMLVideoElement
import kotlin.js.JsAny

@JsFun("() => typeof dashjs !== 'undefined'")
internal external fun isDashSupportedWasm(): Boolean

@JsFun(
    """(video, url, autoPlay) => {
    try {
        if (typeof dashjs === 'undefined') return null;
        const player = dashjs.MediaPlayer().create();
        player.updateSettings({
            debug: { logLevel: 0 },
            streaming: {
                buffer: { bufferTimeAtTopQuality: 60, stableBufferTime: 30, bufferToKeep: 60 },
                retryAttempts: { MPD: 3, MediaSegment: 3, InitializationSegment: 3 },
                retryIntervals: { MPD: 1000, MediaSegment: 1000, InitializationSegment: 1000 },
                cmcd: { enabled: true, applyToRequests: ['video', 'audio', 'manifest'] }
            }
        });
        player.initialize(video, url, autoPlay);
        return player;
    } catch(e) {
        console.error('dashjs init error', e);
        return null;
    }
}"""
)
internal external fun createDashPlayerWasm(
    video: HTMLVideoElement,
    url: String,
    autoPlay: Boolean
): JsAny?

@JsFun(
    "(player) => { try { if (player && player.destroy) { player.destroy(); } } " +
        "catch(e) { console.warn('dashjs destroy error', e); } }"
)
internal external fun destroyDashPlayerWasm(player: JsAny)

@JsFun(
    "(player, eventName, callback) => { try { " +
        "if (player && player.on) { player.on(eventName, (e) => callback(e)); } } catch(e) {} }"
)
internal external fun onDashEventWasm(player: JsAny, eventName: String, callback: (JsAny) -> Unit)

@JsFun("(event) => (event && event.error && event.error.code) ? event.error.code : -1")
internal external fun getDashErrorCodeWasm(event: JsAny): Int

@JsFun(
    "(event) => (event && event.error && event.error.message) " +
        "? String(event.error.message) : 'Unknown DASH error'"
)
internal external fun getDashErrorMessageWasm(event: JsAny): String

@JsFun(
    "(player, time) => { try { " +
        "if (player && player.seekToPresentationTime) { player.seekToPresentationTime(time); } } " +
        "catch(e) {} }"
)
internal external fun dashSeekToPresentationTimeWasm(player: JsAny, time: Double)

@JsFun("(player) => { try { return player ? player.getTracksFor('audio') : []; } catch(e) { return []; } }")
internal external fun getDashAudioTracksWasm(player: JsAny): JsAny

@JsFun("(player) => { try { return player ? player.getTracksFor('text') : []; } catch(e) { return []; } }")
internal external fun getDashTextTracksWasm(player: JsAny): JsAny

@JsFun(
    "(player, trackIndex) => { try { if (player) { " +
        "const tracks = player.getTracksFor('audio'); " +
        "if (tracks && tracks[trackIndex]) { player.setCurrentTrack(tracks[trackIndex]); } } } " +
        "catch(e) {} }"
)
internal external fun setDashAudioTrackByIndexWasm(player: JsAny, trackIndex: Int)

@JsFun("(player, trackIndex) => { try { if (player) { player.setTextTrack(trackIndex); } } catch(e) {} }")
internal external fun setDashTextTrackWasm(player: JsAny, trackIndex: Int)
