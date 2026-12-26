package org.ensodai.avalonmediacard.security

import io.ktor.http.HttpHeaders
import io.ktor.http.parseQueryString
import java.util.Base64
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

/**
 * Централизованный сервис нормализации и защиты потоков медиакарты.
 * Гарантирует, что клиенты получают исключительно безопасные прокси-ссылки
 * для основного потока, вариантов качества (VideoQuality) и субтитров (SubtitleTrack).
 */
@Single
class StreamProxyService(
    private val streamTokenService: StreamTokenService
) {
    private val logger = LoggerFactory.getLogger(StreamProxyService::class.java)

    /**
     * Преобразует все медиа-ссылки в объекте [MediaStream] (основной URL, варианты качества, субтитры)
     * в защищенные токенизированные прокси-маршруты (/api/stream-proxy/{token}/{filename}).
     */
    fun sanitizeStream(
        stream: MediaStream,
        userId: Uuid?,
        defaultHeaders: Map<String, String> = emptyMap()
    ): MediaStream {
        val effectiveHeaders = if (stream.headers.isNotEmpty()) stream.headers else defaultHeaders
        val safeUrl = sanitizeUrl(stream.url, userId, stream.type, effectiveHeaders)

        return stream.copy(
            url = safeUrl,
            qualityVariants =
                sanitizeVariants(stream.qualityVariants, stream.url, safeUrl, userId, stream.type, effectiveHeaders),
            audioTracks = sanitizeAudioTracks(stream.audioTracks, userId, stream.type, effectiveHeaders),
            subtitleTracks = sanitizeSubtitles(stream.subtitleTracks, userId, effectiveHeaders)
        )
    }

    private fun sanitizeVariants(
        variants: List<VideoQuality>,
        mainUrl: String,
        safeMainUrl: String,
        userId: Uuid?,
        streamType: StreamType,
        headers: Map<String, String>
    ): List<VideoQuality> = variants.map { variant ->
        val nextUrl = if (variant.url.isNotBlank() && variant.url == mainUrl) {
            safeMainUrl
        } else {
            sanitizeUrl(variant.url, userId, streamType, headers)
        }
        variant.copy(url = nextUrl)
    }

    private fun sanitizeAudioTracks(
        tracks: List<AudioTrack>,
        userId: Uuid?,
        streamType: StreamType,
        headers: Map<String, String>
    ): List<AudioTrack> = tracks.map { track ->
        val trackUrl = track.url
        if (trackUrl.isNullOrBlank()) {
            track
        } else {
            track.copy(url = sanitizeUrl(trackUrl, userId, streamType, headers))
        }
    }

    private fun sanitizeSubtitles(
        subtitles: List<SubtitleTrack>,
        userId: Uuid?,
        headers: Map<String, String>
    ): List<SubtitleTrack> = subtitles.map { sub ->
        val subUrl = sub.url
        if (subUrl.isNullOrBlank()) {
            sub
        } else {
            val isM3u8Sub = subUrl.contains(".m3u8") || subUrl.contains("/subs/")
            val subFilename = if (isM3u8Sub) "subs.m3u8" else "subtitles.vtt"
            sub.copy(
                url = sanitizeUrl(
                    rawUrl = subUrl,
                    userId = userId,
                    streamType = StreamType.DirectUrl,
                    streamHeaders = headers,
                    filename = subFilename
                )
            )
        }
    }

    /**
     * Пакетно нормализует список медиа-потоков (плейлист серий или вариантов).
     */
    fun sanitizePlaylist(
        streams: List<MediaStream>,
        userId: Uuid?,
        defaultHeaders: Map<String, String> = emptyMap()
    ): List<MediaStream> = streams.map { sanitizeStream(it, userId, defaultHeaders) }

    /**
     * Нормализует отдельный URL потока или ресурса.
     */
    fun sanitizeUrl(
        rawUrl: String,
        userId: Uuid?,
        streamType: StreamType? = null,
        streamHeaders: Map<String, String> = emptyMap(),
        filename: String? = null
    ): String {
        val shouldPassthrough = rawUrl.isBlank() ||
            rawUrl.startsWith("/gst/") ||
            (rawUrl.startsWith("/api/stream-proxy/") && !rawUrl.contains("?url="))

        return when {
            shouldPassthrough -> rawUrl
            rawUrl.startsWith("/api/stream-proxy") && rawUrl.contains("?url=") ->
                rewriteLegacyProxyUrl(rawUrl, userId, streamType, streamHeaders, filename)
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") ->
                streamTokenService.wrapUrl(
                    targetUrl = rawUrl,
                    userId = userId,
                    options = StreamTokenService.WrapUrlOptions(
                        filename = filename,
                        streamType = streamType,
                        headers = streamHeaders
                    )
                )
            else -> rawUrl
        }
    }

    private fun rewriteLegacyProxyUrl(
        rawUrl: String,
        userId: Uuid?,
        streamType: StreamType?,
        streamHeaders: Map<String, String>,
        filename: String?
    ): String {
        return try {
            val queryParams = parseQueryString(rawUrl.substringAfter("?"))
            val encodedUrl = queryParams["url"] ?: return rawUrl
            val decodedTarget = String(Base64.getUrlDecoder().decode(encodedUrl), Charsets.UTF_8)
            val customHeaders = streamHeaders.toMutableMap()

            queryParams["referer"]?.let { customHeaders[HttpHeaders.Referrer] = decodeBase64OrOriginal(it) }
            queryParams["origin"]?.let { customHeaders["Origin"] = decodeBase64OrOriginal(it) }
            queryParams["userAgent"]?.let { customHeaders[HttpHeaders.UserAgent] = decodeBase64OrOriginal(it) }
            val authHeader = queryParams["auth"]?.let {
                if (it.startsWith("Basic ")) it else decodeBase64OrOriginal(it)
            }

            streamTokenService.wrapUrl(
                targetUrl = decodedTarget,
                userId = userId,
                options = StreamTokenService.WrapUrlOptions(
                    filename = filename,
                    streamType = streamType,
                    headers = customHeaders,
                    authHeader = authHeader
                )
            )
        } catch (e: IllegalArgumentException) {
            logger.warn("Не удалось преобразовать старый URL стрим-прокси: {}", e.message)
            rawUrl
        } catch (e: IllegalStateException) {
            logger.warn("Не удалось преобразовать старый URL стрим-прокси: {}", e.message)
            rawUrl
        }
    }

    private fun decodeBase64OrOriginal(value: String): String {
        return try {
            String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            value
        }
    }
}
