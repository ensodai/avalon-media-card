package org.ensodai.avalonmediacard.routes

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.copyTo
import java.net.URI
import java.net.URISyntaxException
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.security.StreamTokenService
import org.slf4j.Logger

private const val ERROR_BODY_PREVIEW = 500
private const val MANIFEST_LOG_PREVIEW = 250
private const val REDIRECT_STATUS_MIN = 300
private const val REDIRECT_STATUS_MAX = 308
private const val EXPOSE_HEADERS_BASIC = "Content-Length, Content-Range, Accept-Ranges"
private const val EXPOSE_HEADERS_FULL =
    "Content-Length, Content-Range, Accept-Ranges, Content-Type, ETag, Last-Modified"
private const val GST_PATH_SEGMENT = "/gst/"
private const val MAX_BUFFERED_GST_SEGMENT_BYTES = 33_554_432L
private val BUFFERED_GST_FILENAMES = setOf("segment.m4s", "segment.ts", "meta", "subtitles.vtt")

internal data class ProxyRequestSpec(
    val call: ApplicationCall,
    val baseTargetUrl: String,
    val requestedSubPath: String?,
    val userId: Uuid?,
    val flags: Byte,
    val customHeaders: Map<String, String>,
    val authHeader: String?
)

internal data class UpstreamResponseContext(
    val targetUrl: String,
    val effectiveHeaders: Map<String, String>,
    val isHead: Boolean,
    val proxyResponse: HttpResponse
)

internal suspend fun dispatchProxyResponse(
    spec: ProxyRequestSpec,
    upstream: UpstreamResponseContext,
    tokenService: StreamTokenService,
    logger: Logger
) {
    val proxyResponse = upstream.proxyResponse
    val redirectLocation = if (proxyResponse.status.value in REDIRECT_STATUS_MIN..REDIRECT_STATUS_MAX) {
        proxyResponse.headers[HttpHeaders.Location]
    } else {
        null
    }
    when {
        redirectLocation != null ->
            respondWithTokenizedRedirect(
                spec,
                upstream.targetUrl,
                redirectLocation,
                upstream.effectiveHeaders,
                tokenService
            )
        upstream.isHead -> respondHeadResponse(spec.call, proxyResponse)
        else -> {
            logger.debug(
                "[STREAM_PROXY] Upstream response: status={}, contentType={}, targetUrl={}",
                proxyResponse.status,
                proxyResponse.contentType(),
                upstream.targetUrl
            )
            dispatchBodyResponse(
                spec,
                upstream.targetUrl,
                upstream.effectiveHeaders,
                proxyResponse,
                tokenService,
                logger
            )
        }
    }
}

private suspend fun dispatchBodyResponse(
    spec: ProxyRequestSpec,
    targetUrl: String,
    effectiveHeaders: Map<String, String>,
    proxyResponse: HttpResponse,
    tokenService: StreamTokenService,
    logger: Logger
) {
    val contentTypeStr = proxyResponse.contentType()?.toString().orEmpty()
    when {
        !proxyResponse.status.isSuccess() && proxyResponse.status != HttpStatusCode.PartialContent ->
            respondUpstreamError(spec.call, proxyResponse, logger)
        isM3u8Response(contentTypeStr, spec.requestedSubPath, targetUrl) ->
            respondRewrittenM3u8(spec, targetUrl, effectiveHeaders, proxyResponse, tokenService, logger)
        isDashResponse(contentTypeStr, spec.requestedSubPath, targetUrl) ->
            respondRewrittenM3u8OrMpd(spec, targetUrl, effectiveHeaders, proxyResponse, tokenService)
        isBufferedGstSegment(targetUrl, spec.requestedSubPath, proxyResponse.contentLength()) ->
            respondBufferedGstSegment(spec.call, proxyResponse, logger)
        else -> streamMediaBody(spec.call, proxyResponse, logger)
    }
}

private suspend fun respondWithTokenizedRedirect(
    spec: ProxyRequestSpec,
    targetUrl: String,
    location: String,
    effectiveHeaders: Map<String, String>,
    tokenService: StreamTokenService
) {
    val absoluteLocation = try {
        URI(targetUrl).resolve(location).toString()
    } catch (_: URISyntaxException) {
        location
    } catch (_: IllegalArgumentException) {
        location
    }
    val ext = if (absoluteLocation.substringBefore("?").endsWith(".mpd", ignoreCase = true)) {
        "manifest.mpd"
    } else {
        "playlist.m3u8"
    }
    val newToken = tokenService.generateToken(
        targetUrl = absoluteLocation,
        userId = spec.userId,
        flags = spec.flags,
        headers = effectiveHeaders,
        authHeader = spec.authHeader
    )
    spec.call.respondRedirect("/api/stream-proxy/$newToken/$ext")
}

private suspend fun respondHeadResponse(call: ApplicationCall, proxyResponse: HttpResponse) {
    val headContent = object : OutgoingContent.NoContent() {
        override val status: HttpStatusCode = proxyResponse.status
        override val contentLength: Long? = proxyResponse.contentLength()
        override val contentType: ContentType? = proxyResponse.contentType()
        override val headers: Headers = Headers.build {
            copySafeResponseHeaders(proxyResponse.headers, excludeTypeAndLength = true) { name, value ->
                append(name, value)
            }
            append(HttpHeaders.AcceptRanges, "bytes")
            append("Access-Control-Expose-Headers", EXPOSE_HEADERS_FULL)
        }
    }
    call.respond(headContent)
}

private suspend fun respondUpstreamError(
    call: ApplicationCall,
    proxyResponse: HttpResponse,
    logger: Logger
) {
    val errorBody = proxyResponse.bodyAsText()
    logger.warn(
        "[STREAM_PROXY] Upstream error (status={}): {}",
        proxyResponse.status,
        errorBody.take(ERROR_BODY_PREVIEW)
    )
    copySafeResponseHeaders(proxyResponse.headers, excludeTypeAndLength = false) { name, value ->
        call.response.headers.append(name, value)
    }
    call.response.headers.append("Access-Control-Expose-Headers", EXPOSE_HEADERS_BASIC)
    call.respond(proxyResponse.status, errorBody)
}

private suspend fun respondRewrittenM3u8(
    spec: ProxyRequestSpec,
    targetUrl: String,
    effectiveHeaders: Map<String, String>,
    proxyResponse: HttpResponse,
    tokenService: StreamTokenService,
    logger: Logger
) {
    val m3u8Text = String(decompressIfGzip(proxyResponse.bodyAsBytes()), Charsets.UTF_8)
    logger.debug(
        "[STREAM_PROXY] Raw M3U8 (length={}, preview={})",
        m3u8Text.length,
        m3u8Text.take(MANIFEST_LOG_PREVIEW).replace("\n", "\\n")
    )
    val rewrittenM3u8 = rewriteM3u8Playlist(
        content = m3u8Text,
        request = ManifestRewriteRequest(
            baseUrlStr = targetUrl,
            userId = spec.userId,
            flags = spec.flags,
            customHeaders = effectiveHeaders,
            authHeader = spec.authHeader
        ),
        tokenService = tokenService
    )
    logger.debug(
        "[STREAM_PROXY] Rewritten M3U8 (length={}, preview={})",
        rewrittenM3u8.length,
        rewrittenM3u8.take(MANIFEST_LOG_PREVIEW).replace("\n", "\\n")
    )
    spec.call.response.headers.append("Access-Control-Expose-Headers", EXPOSE_HEADERS_BASIC)
    spec.call.respondText(rewrittenM3u8, ContentType.parse("application/vnd.apple.mpegurl"), proxyResponse.status)
}

private suspend fun respondRewrittenM3u8OrMpd(
    spec: ProxyRequestSpec,
    targetUrl: String,
    effectiveHeaders: Map<String, String>,
    proxyResponse: HttpResponse,
    tokenService: StreamTokenService
) {
    val mpdText = String(decompressIfGzip(proxyResponse.bodyAsBytes()), Charsets.UTF_8)
    val rewrittenMpd = rewriteMpdManifest(
        content = mpdText,
        request = ManifestRewriteRequest(
            baseUrlStr = targetUrl,
            userId = spec.userId,
            flags = spec.flags,
            customHeaders = effectiveHeaders,
            authHeader = spec.authHeader
        ),
        tokenService = tokenService
    )
    spec.call.response.headers.append("Access-Control-Expose-Headers", EXPOSE_HEADERS_BASIC)
    spec.call.respondText(rewrittenMpd, ContentType.parse("application/dash+xml"), proxyResponse.status)
}

private suspend fun streamMediaBody(call: ApplicationCall, proxyResponse: HttpResponse, logger: Logger) {
    copySafeResponseHeaders(proxyResponse.headers, excludeTypeAndLength = true) { name, value ->
        call.response.headers.append(name, value)
    }
    call.response.headers.append(HttpHeaders.AcceptRanges, "bytes")
    call.response.headers.append("Access-Control-Expose-Headers", EXPOSE_HEADERS_FULL)

    val length = proxyResponse.contentLength()
    val effectiveStatus = resolveMediaStatus(call, proxyResponse, length)

    call.respondBytesWriter(
        status = effectiveStatus,
        contentType = proxyResponse.contentType(),
        contentLength = length
    ) {
        copyUpstreamToClient(proxyResponse, this, logger)
    }
}

private fun isBufferedGstSegment(
    targetUrl: String,
    requestedSubPath: String?,
    contentLength: Long?
): Boolean {
    if (!targetUrl.contains(GST_PATH_SEGMENT)) return false
    val isKnownSegment = requestedSubPath in BUFFERED_GST_FILENAMES ||
        targetUrl.contains("/seg/") ||
        targetUrl.contains("/subs/")
    val withinLimit = contentLength == null || contentLength <= MAX_BUFFERED_GST_SEGMENT_BYTES
    return isKnownSegment && withinLimit
}

private suspend fun respondBufferedGstSegment(
    call: ApplicationCall,
    proxyResponse: HttpResponse,
    logger: Logger
) {
    val bodyBytes = withContext(NonCancellable) {
        suspendRunCatching { proxyResponse.bodyAsBytes() }.getOrNull()
    }
    if (bodyBytes == null) {
        logger.warn("[STREAM_PROXY] Failed to buffer GST segment response body")
        val _ = suspendRunCatching {
            call.respond(HttpStatusCode.BadGateway, "Stream proxy upstream error")
        }
        return
    }
    copySafeResponseHeaders(proxyResponse.headers, excludeTypeAndLength = true) { name, value ->
        call.response.headers.append(name, value)
    }
    call.response.headers.append(HttpHeaders.AcceptRanges, "bytes")
    call.response.headers.append("Access-Control-Expose-Headers", EXPOSE_HEADERS_FULL)
    val effectiveStatus = resolveMediaStatus(call, proxyResponse, bodyBytes.size.toLong())
    call.respondBytes(
        bytes = bodyBytes,
        contentType = proxyResponse.contentType(),
        status = effectiveStatus
    )
}

private fun resolveMediaStatus(
    call: ApplicationCall,
    proxyResponse: HttpResponse,
    length: Long?
): HttpStatusCode {
    val clientRange = call.request.header(HttpHeaders.Range)
    val shouldUpgradeToPartial = clientRange != null &&
        proxyResponse.status == HttpStatusCode.OK &&
        length != null &&
        length > 0
    return if (shouldUpgradeToPartial) {
        call.response.headers.append(HttpHeaders.ContentRange, "bytes 0-${length - 1}/$length")
        HttpStatusCode.PartialContent
    } else {
        proxyResponse.status
    }
}

private suspend fun copyUpstreamToClient(
    proxyResponse: HttpResponse,
    output: ByteWriteChannel,
    logger: Logger
) {
    val upstreamChannel = proxyResponse.bodyAsChannel()
    var completedNormally = false
    try {
        suspendRunCatching {
            upstreamChannel.copyTo(output)
        }.onSuccess {
            completedNormally = true
        }.onFailure { e ->
            if (!isClientDisconnectException(e)) {
                logger.debug("Stream proxy channel disconnected: {}", e.message)
            }
        }
    } finally {
        if (!completedNormally) {
            upstreamChannel.cancel(CancellationException("Stream proxy aborted"))
            proxyResponse.call.cancel(CancellationException("Stream proxy aborted"))
        }
    }
}
