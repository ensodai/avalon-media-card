package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Platform
import com.sun.jna.Pointer
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import java.io.File
import java.io.IOException
import java.net.JarURLConnection

private val mpvLogger = AppLogging.logger("DesktopMpvResources")

internal object DesktopMpvResources {

    private const val MPV_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private const val BASE_HTTP_LAVF_OPTIONS =
        "reconnect=1,reconnect_streamed=1,reconnect_delay_max=5," +
                "reconnect_on_network_error=1,reconnect_on_http_error=5xx," +
                "seekable=1,tcp_nodelay=1"
    private const val HLS_LAVF_OPTIONS =
        "http_multiple=0,http_seekable=0,http_persistent=0,seg_max_retry=3,tcp_nodelay=1"
    private const val DEFAULT_CACHE_SECS = "300.0"
    private const val DEFAULT_DEMUXER_MAX_BYTES = "536870912"
    private const val DEFAULT_DEMUXER_MAX_BACK_BYTES = "268435456"
    private const val HLS_CACHE_SECS = "120.0"
    private const val HLS_DEMUXER_MAX_BYTES = "125829120"
    private const val HLS_DEMUXER_MAX_BACK_BYTES = "94371840"
    private const val DEFAULT_LAVF_PROBESIZE = "32768000"
    private const val DEFAULT_LAVF_ANALYZE_DURATION = "5.0"
    private const val HLS_LAVF_PROBESIZE = "1048576"
    private const val HLS_LAVF_ANALYZE_DURATION = "1.0"
    private const val DEFAULT_NETWORK_TIMEOUT = "30"
    private const val GST_NETWORK_TIMEOUT = "120"

    private data class StreamDemuxerProfile(
        val cacheSecs: String,
        val maxBytes: String,
        val maxBackBytes: String,
        val probeSize: String,
        val analyzeDuration: String,
        val networkTimeout: String
    )

    private val defaultDemuxerProfile = StreamDemuxerProfile(
        cacheSecs = DEFAULT_CACHE_SECS,
        maxBytes = DEFAULT_DEMUXER_MAX_BYTES,
        maxBackBytes = DEFAULT_DEMUXER_MAX_BACK_BYTES,
        probeSize = DEFAULT_LAVF_PROBESIZE,
        analyzeDuration = DEFAULT_LAVF_ANALYZE_DURATION,
        networkTimeout = DEFAULT_NETWORK_TIMEOUT
    )

    private val hlsDemuxerProfile = StreamDemuxerProfile(
        cacheSecs = HLS_CACHE_SECS,
        maxBytes = HLS_DEMUXER_MAX_BYTES,
        maxBackBytes = HLS_DEMUXER_MAX_BACK_BYTES,
        probeSize = HLS_LAVF_PROBESIZE,
        analyzeDuration = HLS_LAVF_ANALYZE_DURATION,
        networkTimeout = GST_NETWORK_TIMEOUT
    )

    fun applyStreamDemuxerOptions(mpv: MpvNative, handle: Pointer, url: String) {
        val isHlsOrGst = StreamUrlResolver.isGstStream(url) || url.contains(".m3u8", ignoreCase = true)
        val profile = if (isHlsOrGst) hlsDemuxerProfile else defaultDemuxerProfile
        val lavfOpts = resolveLavfOptions(url, isHlsOrGst)

        val _ = mpv.mpv_set_option_string(handle, "cache-secs", profile.cacheSecs)
        val _ = mpv.mpv_set_option_string(handle, "demuxer-max-bytes", profile.maxBytes)
        val _ = mpv.mpv_set_option_string(handle, "demuxer-max-back-bytes", profile.maxBackBytes)
        val _ = mpv.mpv_set_option_string(handle, "demuxer-lavf-o", lavfOpts)
        val _ = mpv.mpv_set_option_string(handle, "demuxer-lavf-probesize", profile.probeSize)
        val _ = mpv.mpv_set_option_string(handle, "demuxer-lavf-analyzeduration", profile.analyzeDuration)
        val _ = mpv.mpv_set_option_string(handle, "network-timeout", profile.networkTimeout)
    }

    private fun resolveLavfOptions(url: String, isHlsOrGst: Boolean): String {
        if (isHlsOrGst) return HLS_LAVF_OPTIONS
        val isAvi = url.contains(".avi", ignoreCase = true) || url.contains("format=avi", ignoreCase = true)
        val isHttp = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
        return when {
            isAvi && isHttp -> "$BASE_HTTP_LAVF_OPTIONS,fflags=+ignidx+genpts"
            isAvi -> "fflags=+ignidx+genpts"
            isHttp -> "$BASE_HTTP_LAVF_OPTIONS,fflags=+discardcorrupt+genpts"
            else -> ""
        }
    }

    fun applyDefaultOptions(mpv: MpvNative, handle: Pointer): File {
        cacheAndDemuxerOptions(mpv, handle)
        videoAudioAndSubtitleOptions(mpv, handle)
        val mpvConfigDir = extractMpvResourcesIfNeeded()
        if (mpvConfigDir.exists()) {
            val _ = mpv.mpv_set_option_string(handle, "config-dir", mpvConfigDir.absolutePath)
            val inputConfFile = File(mpvConfigDir, "input.conf")
            if (inputConfFile.exists()) {
                mpvLogger.d { "[MPV] Using input-conf: ${inputConfFile.absolutePath}" }
                val _ = mpv.mpv_set_option_string(handle, "input-conf", inputConfFile.absolutePath)
            }
            val _ = mpv.mpv_set_option_string(handle, "load-scripts", "yes")
        }
        return mpvConfigDir
    }

    private fun cacheAndDemuxerOptions(mpv: MpvNative, handle: Pointer) {
        listOf(
            "cache" to "yes",
            "cache-secs" to DEFAULT_CACHE_SECS,
            "demuxer-max-bytes" to DEFAULT_DEMUXER_MAX_BYTES,
            "demuxer-max-back-bytes" to DEFAULT_DEMUXER_MAX_BACK_BYTES,
            "demuxer-seekable-cache" to "yes",
            "demuxer-readahead-secs" to "30.0",
            "stream-buffer-size" to "4194304",
            "demuxer-mkv-subtitle-preroll" to "no",
            "demuxer-mkv-subtitle-preroll-secs" to "0.0",
            "demuxer-lavf-buffersize" to "4194304",
            "demuxer-lavf-probesize" to DEFAULT_LAVF_PROBESIZE,
            "demuxer-lavf-analyzeduration" to DEFAULT_LAVF_ANALYZE_DURATION,
            "demuxer-lavf-linearize-timestamps" to "no",
            "demuxer-mkv-probe-start-time" to "no",
            "demuxer-lavf-o" to BASE_HTTP_LAVF_OPTIONS,
            "vd-lavc-o" to "err_detect=ignore_err",
            "ad-lavc-o" to "err_detect=ignore_err",
            "hr-seek" to "no",
            "hr-seek-framedrop" to "yes"
        ).forEach { (k, v) -> val _ = mpv.mpv_set_option_string(handle, k, v) }
    }

    private fun videoAudioAndSubtitleOptions(mpv: MpvNative, handle: Pointer) {
        listOf(
            "hwdec" to "auto-copy-safe",
            "hwdec-software-fallback" to "1",
            "hwdec-extra-frames" to "8",
            "vd-lavc-threads" to "0",
            "vd-lavc-dr" to "yes",
            "sws-scaler" to "fast-bilinear",
            "sws-fast" to "yes",
            "sws-allow-zimg" to "yes",
            "vo" to "libmpv",
            "video-sync" to "audio",
            "framedrop" to "vo",
            "autosync" to "30",
            "audio-client-name" to "AvalonMediaCard",
            "ao" to "pipewire,pulse,alsa,wasapi,auto",
            "audio-stream-silence" to "yes",
            "audio-buffer" to "0.5",
            "audio-pitch-correction" to "yes",
            "sub-font-provider" to "auto",
            "embeddedfonts" to "yes",
            "sub-ass-shaper" to "simple",
            "sub-ass-scale-with-window" to "yes",
            "user-agent" to MPV_USER_AGENT,
            "network-timeout" to DEFAULT_NETWORK_TIMEOUT,
            "keep-open" to "yes",
            "idle" to "yes",
            "ytdl" to "no",
            "terminal" to "no"
        ).forEach { (k, v) -> val _ = mpv.mpv_set_option_string(handle, k, v) }
        if (Platform.isLinux()) {
            val _ = mpv.mpv_set_option_string(handle, "pulse-buffer", "200")
            val _ = mpv.mpv_set_option_string(handle, "pulse-latency-hacks", "no")
        }
    }

    private fun extractMpvResourcesIfNeeded(): File {
        val userHome = System.getProperty("user.home")
        val baseDir = if (Platform.isWindows()) {
            val appData = System.getenv("APPDATA") ?: "$userHome/AppData/Roaming"
            File(appData, "AvalonMediaCard/mpv")
        } else {
            File(userHome, ".config/avalon-media-card/mpv")
        }

        try {
            if (!baseDir.exists()) baseDir.mkdirs()
            copyResourceTree("mpv", baseDir)
            patchInputConfPaths(baseDir)
        } catch (e: IOException) {
            mpvLogger.d { "[MPV] Error extracting mpv resources: ${e.message.orEmpty()}" }
        }
        return baseDir
    }

    private fun patchInputConfPaths(baseDir: File) {
        val inputConfFile = File(baseDir, "input.conf")
        val mvtoolsFile = File(baseDir, "vapoursynth/mvtools.vpy")
        if (!inputConfFile.exists() || !mvtoolsFile.exists()) return
        val absoluteMvtools = mvtoolsFile.absolutePath.replace('\\', '/')
        val text = inputConfFile.readText()
        if (text.contains("~~/vapoursynth/mvtools.vpy") ||
            text.contains("~~config/vapoursynth/mvtools.vpy")
        ) {
            val patched = text
                .replace("~~/vapoursynth/mvtools.vpy", absoluteMvtools)
                .replace("~~config/vapoursynth/mvtools.vpy", absoluteMvtools)
            inputConfFile.writeText(patched)
            mpvLogger.d { "[MPV] Updated input.conf with absolute VapourSynth path: $absoluteMvtools" }
        }
    }

    private fun copyResourceTree(resourcePath: String, targetDir: File) {
        val url = DesktopMpvPlaybackController::class.java.classLoader
            .getResource(resourcePath) ?: return
        when (url.protocol) {
            "file" -> copyFileDirectory(url, targetDir)
            "jar" -> copyJarEntries(url, resourcePath, targetDir)
        }
    }

    private fun copyFileDirectory(url: java.net.URL, targetDir: File) {
        try {
            val srcDir = File(url.toURI())
            if (srcDir.exists()) srcDir.copyRecursively(targetDir, overwrite = false)
        } catch (e: IOException) {
            mpvLogger.d { "[MPV] File copy failed: ${e.message.orEmpty()}" }
        } catch (e: java.net.URISyntaxException) {
            mpvLogger.d { "[MPV] Invalid resource URI: ${e.message.orEmpty()}" }
        } catch (e: IllegalArgumentException) {
            mpvLogger.d { "[MPV] Invalid resource path: ${e.message.orEmpty()}" }
        }
    }

    private fun copyJarEntries(url: java.net.URL, resourcePath: String, targetDir: File) {
        try {
            val jarConnection = url.openConnection() as? JarURLConnection ?: return
            val jarFile = jarConnection.jarFile
            val entries = jarFile.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.name.startsWith(resourcePath) && !entry.isDirectory) {
                    extractJarEntry(jarFile, entry, resourcePath, targetDir)
                }
            }
        } catch (e: IOException) {
            mpvLogger.d { "[MPV] Jar copy failed: ${e.message.orEmpty()}" }
        }
    }

    private fun extractJarEntry(
        jarFile: java.util.jar.JarFile,
        entry: java.util.jar.JarEntry,
        resourcePath: String,
        targetDir: File
    ) {
        val relativePath = entry.name.removePrefix(resourcePath).removePrefix("/")
        val destFile = File(targetDir, relativePath)
        if (destFile.exists()) return
        destFile.parentFile?.mkdirs()
        jarFile.getInputStream(entry).use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        }
    }
}
