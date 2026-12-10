@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

import org.w3c.dom.HTMLVideoElement
import kotlin.js.JsAny

@JsFun(
    """() => ({
    maxBufferSize: 120 * 1000 * 1000,
    backBufferLength: 90,
    maxBufferLength: 120,
    maxMaxBufferLength: 600,
    manifestLoadingTimeOut: 120000,
    manifestLoadingMaxRetryTimeout: 120000,
    levelLoadingTimeOut: 120000,
    fragLoadingTimeOut: 120000,
    fragLoadingMaxRetry: 3,
    manifestLoadingMaxRetry: 3,
    maxBufferHole: 0.5,
    nudgeMaxRetries: 5,
    highBufferWatchdogPeriod: 2,
    lowBufferWatchdogPeriod: 0.5
})"""
)
external fun createHlsConfig(): JsAny

@JsName("Hls")
external class Hls(config: JsAny? = definedExternally) : JsAny {
    fun loadSource(src: String)
    fun attachMedia(media: HTMLVideoElement)
    fun on(event: String, callback: (JsAny) -> Unit)
    fun destroy()

    companion object {
        fun isSupported(): Boolean
    }
}

@JsFun(
    """(video) => {
    if (!video || !video.buffered) return 0.0;
    const timeRanges = video.buffered;
    const currentTime = video.currentTime;
    let bufferAhead = 0.0;
    const tolerance = 0.5;
    for (let i = 0; i < timeRanges.length; i++) {
        const start = timeRanges.start(i);
        const end = timeRanges.end(i);
        if (currentTime >= (start - tolerance) && currentTime <= end) {
            bufferAhead = end - currentTime;
            break;
        }
    }
    return Math.max(0, bufferAhead);
}"""
)
internal external fun calculateBufferAheadWasm(video: HTMLVideoElement): Double

@JsFun(
    """(video, timeSec) => {
    if (!video || !video.buffered) return false;
    const timeRanges = video.buffered;
    for (let i = 0; i < timeRanges.length; i++) {
        if (timeSec >= timeRanges.start(i) && timeSec <= timeRanges.end(i)) {
            return true;
        }
    }
    return false;
}"""
)
internal external fun isTimeBufferedWasm(video: HTMLVideoElement, timeSec: Double): Boolean

@JsFun(
    "(obj) => { try { const p = obj.play(); " +
        "if (p && p.catch) { p.catch(e => console.warn('safePlayWasm ignored error:', e)); } } " +
        "catch (e) { console.warn('safePlayWasm synchronous error:', e); } }"
)
internal external fun safePlayWasm(obj: JsAny)

@JsFun(
    """() => {
    if (document.fullscreenElement != null || document.webkitFullscreenElement != null) {
        if (document.exitFullscreen) document.exitFullscreen();
        else if (document.webkitExitFullscreen) document.webkitExitFullscreen();
    } else {
        if (document.documentElement.requestFullscreen) document.documentElement.requestFullscreen();
        else if (document.documentElement.webkitRequestFullscreen) {
            document.documentElement.webkitRequestFullscreen();
        }
    }
}"""
)
internal external fun toggleFullscreenJs()

@JsFun(
    "() => document.fullscreenElement != null || document.webkitFullscreenElement != null"
)
internal external fun isFullscreenActiveJs(): Boolean

@JsFun("() => document.visibilityState === 'visible'")
internal external fun isDocumentVisibleWasm(): Boolean

internal fun openExternalPlayerJs(streamUrl: String, title: String) {
    js(
        """ {
    const ua = navigator.userAgent.toLowerCase();
    const encodedUrl = encodeURIComponent(streamUrl);
    if (ua.includes("android")) {
        const intentUrl = streamUrl.replace(/^https?:\/\//, "");
        const scheme = streamUrl.startsWith("https") ? "https" : "http";
        const vlcIntent = "intent://" + intentUrl + "#Intent;scheme=" + scheme +
            ";package=org.videolan.vlc;S.title=" + encodeURIComponent(title) + ";end;";
        window.location.href = vlcIntent;
    } else if (ua.includes("iphone") || ua.includes("ipad") || ua.includes("ipod")) {
        window.location.href = "vlc-x-callback://x-callback-url/stream?url=" + encodedUrl;
    } else if (ua.includes("macintosh") || ua.includes("mac os x")) {
        window.location.href = "iina://weblink?url=" + encodedUrl;
    } else {
        const m3uContent = "#EXTM3U\n#EXTINF:-1," + title + "\n" + streamUrl;
        const blob = new Blob([m3uContent], { type: "text/plain" });
        const blobUrl = window.URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = blobUrl;
        a.download = title.replace(/[^a-zA-Z0-9А-Яа-я]/g, "_") + ".m3u";
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(blobUrl);
    }
} """
    )
}
