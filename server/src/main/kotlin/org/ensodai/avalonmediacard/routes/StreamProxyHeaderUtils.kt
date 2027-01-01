package org.ensodai.avalonmediacard.routes

import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.util.cio.ChannelWriteException
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CancellationException

private const val GZIP_MAGIC_BYTE_0 = 0x1f.toByte()
private const val GZIP_MAGIC_BYTE_1 = 0x8b.toByte()

internal fun decompressIfGzip(rawBytes: ByteArray): ByteArray {
    val isGzip = rawBytes.size >= 2 && rawBytes[0] == GZIP_MAGIC_BYTE_0 && rawBytes[1] == GZIP_MAGIC_BYTE_1
    return if (isGzip) {
        try {
            GZIPInputStream(rawBytes.inputStream()).use { it.readBytes() }
        } catch (_: Exception) {
            rawBytes
        }
    } else {
        rawBytes
    }
}

internal fun copySafeResponseHeaders(
    headers: Headers,
    excludeTypeAndLength: Boolean,
    appendHeader: (String, String) -> Unit
) {
    headers.forEach { name, values ->
        val lowerName = name.lowercase()
        val isExcludedTypeLen = excludeTypeAndLength && (
            lowerName == HttpHeaders.ContentType.lowercase() ||
                lowerName == HttpHeaders.ContentLength.lowercase()
            )
        val isExcluded = isExcludedTypeLen ||
            lowerName == HttpHeaders.TransferEncoding.lowercase() ||
            lowerName == HttpHeaders.Connection.lowercase() ||
            lowerName.startsWith("access-control-")
        if (!isExcluded) {
            values.forEach { appendHeader(name, it) }
        }
    }
}

internal fun isM3u8Response(contentTypeStr: String, requestedSubPath: String?, targetUrl: String): Boolean {
    val notVideo = !contentTypeStr.startsWith("video/")
    return contentTypeStr.contains("mpegurl", ignoreCase = true) ||
        contentTypeStr.contains("x-mpegurl", ignoreCase = true) ||
        requestedSubPath?.endsWith(".m3u8", ignoreCase = true) == true ||
        (targetUrl.substringBefore("?").endsWith(".m3u8", ignoreCase = true) && notVideo) ||
        (targetUrl.contains("m3u8", ignoreCase = true) && notVideo)
}

internal fun isDashResponse(contentTypeStr: String, requestedSubPath: String?, targetUrl: String): Boolean {
    val notVideo = !contentTypeStr.startsWith("video/")
    return contentTypeStr.contains("dash+xml", ignoreCase = true) ||
        contentTypeStr.contains("vnd.mpeg.dash", ignoreCase = true) ||
        requestedSubPath?.endsWith(".mpd", ignoreCase = true) == true ||
        (targetUrl.substringBefore("?").endsWith(".mpd", ignoreCase = true) && notVideo)
}

internal fun isClientDisconnectException(e: Throwable): Boolean {
    if (e is HttpRequestTimeoutException) return false
    val cause = e.cause
    return e is ChannelWriteException ||
        e is CancellationException ||
        cause?.let { it::class.simpleName == "StacklessClosedChannelException" } == true
}
