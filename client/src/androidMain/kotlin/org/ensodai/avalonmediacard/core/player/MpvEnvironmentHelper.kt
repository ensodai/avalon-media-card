package org.ensodai.avalonmediacard.core.player

import android.app.ActivityManager
import android.content.Context
import `is`.xyz.mpv.MPV
import java.io.File

internal object MpvEnvironmentHelper {

    private const val LOW_RAM_MB = 192
    private const val MEDIUM_RAM_MB = 384
    private const val BYTES_PER_MIB = 1024L * 1024L
    private const val LOW_BUFFER_MIB = 64L
    private const val MEDIUM_BUFFER_MIB = 128L
    private const val HIGH_BUFFER_MIB = 256L

    fun setupFontsAndCerts(context: Context): String =
        MpvAssetExtractor.setupFontsAndCerts(context)

    fun applyDefaultMpvOptions(mpv: MPV, appContext: Context, resolvedFontFamily: String) {
        applyDecoderOptions(mpv)
        applyCacheOptions(mpv, appContext)
        applySubtitleOptions(mpv, appContext, resolvedFontFamily)
        applyNetworkAndAudioOptions(mpv, appContext)
    }

    private fun applyDecoderOptions(mpv: MPV) {
        listOf(
            "vo" to "gpu",
            "hwdec" to "mediacodec,mediacodec-copy,auto-safe",
            "hwdec-codecs" to "all",
            "hwdec-software-fallback" to "1",
            "hwdec-extra-frames" to "8",
            "vd-lavc-threads" to "0",
            "vd-lavc-dr" to "yes",
            "sws-scaler" to "fast-bilinear",
            "sws-fast" to "yes",
            "sws-allow-zimg" to "yes",
            "video-sync" to "audio"
        ).forEach { (k, v) -> mpv.setOptionString(k, v) }
    }

    private fun applyCacheOptions(mpv: MPV, appContext: Context) {
        val actManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryClass = actManager?.memoryClass ?: LOW_RAM_MB
        val demuxerBufferBytes = when {
            memoryClass <= LOW_RAM_MB -> LOW_BUFFER_MIB * BYTES_PER_MIB
            memoryClass <= MEDIUM_RAM_MB -> MEDIUM_BUFFER_MIB * BYTES_PER_MIB
            else -> HIGH_BUFFER_MIB * BYTES_PER_MIB
        }
        listOf(
            "cache" to "yes",
            "cache-secs" to "120.0",
            "demuxer-max-bytes" to demuxerBufferBytes.toString(),
            "demuxer-max-back-bytes" to (demuxerBufferBytes / 2).toString(),
            "demuxer-seekable-cache" to "yes",
            "demuxer-readahead-secs" to "30.0",
            "stream-buffer-size" to "4194304",
            "demuxer-mkv-subtitle-preroll" to "no",
            "demuxer-mkv-subtitle-preroll-secs" to "0.0",
            "demuxer-lavf-buffersize" to "4194304",
            "demuxer-lavf-probesize" to "32768000",
            "demuxer-lavf-analyzeduration" to "5.0",
            "demuxer-lavf-linearize-timestamps" to "no",
            "demuxer-mkv-probe-start-time" to "no"
        ).forEach { (k, v) -> mpv.setOptionString(k, v) }
    }

    private fun applySubtitleOptions(mpv: MPV, appContext: Context, resolvedFontFamily: String) {
        listOf(
            "sub-fonts-dir" to "${appContext.filesDir.path}/fonts/",
            "sub-font-provider" to "none",
            "sub-font" to resolvedFontFamily,
            "sub-font-size" to "65",
            "sub-color" to "#FFFFFFFF",
            "sub-border-color" to "#FF000000",
            "sub-border-size" to "3",
            "sub-pos" to "100",
            "sub-ass-shaper" to "simple",
            "sub-ass-override" to "force",
            "sub-ass-justify" to "yes",
            "sub-scale-with-window" to "yes"
        ).forEach { (k, v) -> mpv.setOptionString(k, v) }
    }

    private fun applyNetworkAndAudioOptions(mpv: MPV, appContext: Context) {
        val systemUserAgent = System.getProperty("http.agent")
            ?: "Dalvik/2.1.0 (Linux; U; Android ${android.os.Build.VERSION.RELEASE}; " +
                "${android.os.Build.MODEL})"
        val options = mutableListOf(
            "demuxer-lavf-o" to
                "reconnect=1,reconnect_streamed=1,reconnect_delay_max=5," +
                "reconnect_on_network_error=1,reconnect_on_http_error=4xx,5xx," +
                "seekable=1,tcp_nodelay=1",
            "vd-lavc-o" to "err_detect=ignore_err",
            "ad-lavc-o" to "err_detect=ignore_err",
            "hr-seek" to "no",
            "hr-seek-framedrop" to "yes",
            "ao" to "audiotrack,opensles,auto",
            "audio-stream-silence" to "yes",
            "audio-buffer" to "0.5",
            "audio-resample-async" to "1",
            "audio-pitch-correction" to "yes",
            "msg-level" to "all=v",
            "terminal" to "no",
            "keep-open" to "yes",
            "idle" to "yes",
            "force-window" to "no",
            "audio-client-name" to "AvalonMediaCard",
            "vd-lavc-film-grain" to "cpu",
            "user-agent" to systemUserAgent,
            "network-timeout" to "30",
            "ytdl" to "no"
        )
        val certFile = File(appContext.filesDir, "cacert.pem")
        if (certFile.exists()) {
            options.add("tls-verify" to "yes")
            options.add("tls-ca-file" to certFile.path)
        }
        options.forEach { (k, v) -> mpv.setOptionString(k, v) }
    }
}
