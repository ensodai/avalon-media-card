package org.ensodai.avalonmediacard.routes

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareRequest
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.utils.io.discard
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.security.StreamTokenService
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("StreamProxyRoute")

private const val SOCKET_TIMEOUT_MS = 60_000L
private const val CONNECT_TIMEOUT_MS = 15_000L
private const val TOKEN_LOG_PREVIEW = 20
private const val GST_PATH_MARKER = "/gst/"
private const val GST_MAX_RETRY_ATTEMPTS = 3
private const val GST_RETRY_DELAY_MS = 1_200L
private const val GST_RETRY_LOG_PREVIEW = 200
private const val GST_SEEK_RESET_OFFSET = 2
private val GST_SEGMENT_URL_REGEX = Regex("""(/gst/[^/]+/seg/)(\d+)(\.m4s(?:\?.*)?$)""")
private const val CHROME_FALLBACK_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private val STATIC_PROXY_FILENAMES = setOf(
    "playlist.m3u8", "manifest.mpd", "video.mp4", "subs.m3u8",
    "subtitles.vtt", "meta", "segment.ts", "segment.m4s"
)
private val STRIPPED_REQUEST_HEADERS = setOf(
    "host", "authorization", "if-none-match", "if-modified-since",
    "connection", "range", "if-range", "referer", "origin", "accept-encoding"
)
private val IGNORED_PROXY_QUERY_PARAMS = setOf("token", "filename", "gst")
private val RETRYABLE_GST_STATUSES = setOf(
    HttpStatusCode.BadGateway,
    HttpStatusCode.ServiceUnavailable,
    HttpStatusCode.GatewayTimeout
)

private data class UpstreamTarget(
    val targetUrl: String,
    val effectiveTargetUrl: String,
    val effectiveHeaders: Map<String, String>,
    val isHead: Boolean
)

fun Route.streamProxyRoutes(
    tokenService: StreamTokenService,
    proxyHttpClient: HttpClient
) {
    route("/api/stream-proxy/{token}/{filename...}") {
        handle {
            val token = call.parameters["token"]
                ?: return@handle call.respond(HttpStatusCode.BadRequest, "Missing token")
            val payload = tokenService.decryptAndValidate(token)
            val requestedPath = call.parameters.getAll("filename")?.joinToString("/")?.takeIf { it.isNotBlank() }

            logger.debug(
                "[STREAM_PROXY] Incoming request: method={}, path={}, targetUrl={}",
                call.request.httpMethod.value,
                requestedPath,
                payload?.targetUrl
            )

            if (payload == null) {
                logger.warn(
                    "[STREAM_PROXY] Token decryption failed or expired for: {}",
                    token.take(TOKEN_LOG_PREVIEW)
                )
                return@handle call.respond(HttpStatusCode.Forbidden, "Invalid or expired playback token")
            }

            handleProxyRequest(
                spec = ProxyRequestSpec(
                    call = call,
                    baseTargetUrl = payload.targetUrl,
                    requestedSubPath = requestedPath,
                    userId = payload.userId,
                    flags = payload.flags,
                    customHeaders = payload.headers,
                    authHeader = payload.authHeader
                ),
                tokenService = tokenService,
                proxyHttpClient = proxyHttpClient
            )
        }
    }
}

private suspend fun handleProxyRequest(
    spec: ProxyRequestSpec,
    tokenService: StreamTokenService,
    proxyHttpClient: HttpClient
) {
    val targetUrl = resolveTargetUrl(spec) ?: return
    val effectiveTargetUrl = appendForwardedQueryParams(targetUrl, spec.call)
    val effectiveHeaders = buildUpstreamHeaders(effectiveTargetUrl, spec.customHeaders)
    val isHead = spec.call.request.httpMethod == HttpMethod.Head
    val target = UpstreamTarget(targetUrl, effectiveTargetUrl, effectiveHeaders, isHead)
    val maxAttempts = if (effectiveTargetUrl.contains(GST_PATH_MARKER)) GST_MAX_RETRY_ATTEMPTS else 1

    for (attempt in 1..maxAttempts) {
        val shouldRetry = attemptUpstreamRequest(spec, target, tokenService, proxyHttpClient, attempt, maxAttempts)
        if (!shouldRetry) return
        delay(GST_RETRY_DELAY_MS)
    }
}

private suspend fun attemptUpstreamRequest(
    spec: ProxyRequestSpec,
    target: UpstreamTarget,
    tokenService: StreamTokenService,
    proxyHttpClient: HttpClient,
    attempt: Int,
    maxAttempts: Int
): Boolean = try {
    val statement = proxyHttpClient.prepareRequest(target.effectiveTargetUrl) {
        configureUpstreamRequest(spec.call, target.isHead, target.effectiveHeaders, spec.authHeader)
    }
    statement.execute { proxyResponse ->
        if (attempt < maxAttempts && proxyResponse.status in RETRYABLE_GST_STATUSES) {
            val errorBody = proxyResponse.bodyAsText()
            logger.warn(
                "[STREAM_PROXY] Transient GST {} (attempt {}/{}) for {}: {}",
                proxyResponse.status.value,
                attempt,
                maxAttempts,
                target.targetUrl,
                errorBody.take(GST_RETRY_LOG_PREVIEW)
            )
            if (attempt == 1) {
                tryResetStuckGstSegment(spec, target, proxyHttpClient)
            }
            return@execute true
        }
        dispatchProxyResponse(
            spec,
            UpstreamResponseContext(target.targetUrl, target.effectiveHeaders, target.isHead, proxyResponse),
            tokenService,
            logger
        )
        false
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    handleUpstreamException(spec.call, target.targetUrl, e, attempt, maxAttempts)
}

private suspend fun tryResetStuckGstSegment(
    spec: ProxyRequestSpec,
    target: UpstreamTarget,
    proxyHttpClient: HttpClient
) {
    val match = GST_SEGMENT_URL_REGEX.find(target.effectiveTargetUrl) ?: return
    val segIndex = match.groupValues[2].toIntOrNull() ?: return
    if (segIndex < GST_SEEK_RESET_OFFSET) return
    val resetIndex = segIndex - GST_SEEK_RESET_OFFSET
    val resetUrl = GST_SEGMENT_URL_REGEX.replace(target.effectiveTargetUrl) {
        "${it.groupValues[1]}$resetIndex${it.groupValues[3]}"
    }
    try {
        proxyHttpClient.prepareRequest(resetUrl) {
            configureUpstreamRequest(spec.call, false, target.effectiveHeaders, spec.authHeader)
        }.execute { response ->
            val _ = response.bodyAsChannel().discard()
            logger.info(
                "[STREAM_PROXY] GST seek reset seg/{} -> seg/{} status={}",
                segIndex,
                resetIndex,
                response.status.value
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.debug("[STREAM_PROXY] GST seek reset failed for {}: {}", resetUrl, e.message)
    }
}

private suspend fun handleUpstreamException(
    call: ApplicationCall,
    targetUrl: String,
    error: Exception,
    attempt: Int,
    maxAttempts: Int
): Boolean {
    if (isClientDisconnectException(error)) return false
    if (attempt < maxAttempts) {
        logger.warn(
            "[STREAM_PROXY] Transient upstream error (attempt {}/{}) for {}: {}",
            attempt,
            maxAttempts,
            targetUrl,
            error.message
        )
        return true
    }
    logger.error("Stream proxy error for target {}: {}", targetUrl, error.message)
    respondBadGatewaySafe(call)
    return false
}

private suspend fun resolveTargetUrl(spec: ProxyRequestSpec): String? {
    val subPath = spec.requestedSubPath
    val base = spec.baseTargetUrl
    val basePathOnly = base.substringBefore("?")
    val isRelative = subPath != null &&
        subPath !in STATIC_PROXY_FILENAMES &&
        !basePathOnly.endsWith(subPath, ignoreCase = true)
    return if (isRelative) runCatchingResolveUri(spec, base, subPath) else base
}

private suspend fun runCatchingResolveUri(spec: ProxyRequestSpec, base: String, subPath: String): String? {
    return try {
        val baseUri = URI(base)
        val resolvedUri = baseUri.resolve(subPath)
        val sameOrigin = resolvedUri.scheme == baseUri.scheme &&
            resolvedUri.host == baseUri.host &&
            resolvedUri.port == baseUri.port
        when {
            !sameOrigin -> {
                spec.call.respond(HttpStatusCode.Forbidden, "Cross-origin subpath resolution forbidden")
                null
            }
            resolvedUri.query == null && baseUri.query != null ->
                URI(resolvedUri.scheme, resolvedUri.authority, resolvedUri.path, baseUri.query, resolvedUri.fragment)
                    .toString()
            else -> resolvedUri.toString()
        }
    } catch (_: Exception) {
        base
    }
}

private fun appendForwardedQueryParams(targetUrl: String, call: ApplicationCall): String {
    if (call.request.queryParameters.isEmpty()) return targetUrl
    return try {
        val urlBuilder = URLBuilder(targetUrl)
        call.request.queryParameters.forEach { key, values ->
            if (key !in IGNORED_PROXY_QUERY_PARAMS && !urlBuilder.parameters.contains(key)) {
                values.forEach { v -> urlBuilder.parameters.append(key, v) }
            }
        }
        urlBuilder.buildString()
    } catch (_: Exception) {
        targetUrl
    }
}

private fun buildUpstreamHeaders(
    effectiveTargetUrl: String,
    customHeaders: Map<String, String>
): MutableMap<String, String> {
    val targetUri = try { URI(effectiveTargetUrl) } catch (_: Exception) { null }
    val headers = customHeaders.toMutableMap()
    if (!headers.containsKey(HttpHeaders.Referrer) && !headers.containsKey("Referer")) {
        if (targetUri != null && !targetUri.scheme.isNullOrBlank() && !targetUri.host.isNullOrBlank()) {
            headers[HttpHeaders.Referrer] = "${targetUri.scheme}://${targetUri.host}/"
        }
    }
    if (!headers.containsKey(HttpHeaders.UserAgent) && !headers.containsKey("User-Agent")) {
        headers[HttpHeaders.UserAgent] = CHROME_FALLBACK_USER_AGENT
    }
    return headers
}

private fun HttpRequestBuilder.configureUpstreamRequest(
    call: ApplicationCall,
    isHead: Boolean,
    effectiveHeaders: Map<String, String>,
    authHeader: String?
) {
    method = if (isHead) HttpMethod.Head else HttpMethod.Get
    call.request.headers.forEach { key, values ->
        val lower = key.lowercase()
        if (lower !in STRIPPED_REQUEST_HEADERS && !lower.startsWith("sec-")) {
            values.forEach { header(key, it) }
        }
    }
    call.request.header(HttpHeaders.Range)?.let { header(HttpHeaders.Range, it) }
    call.request.header(HttpHeaders.IfRange)?.let { header(HttpHeaders.IfRange, it) }
    effectiveHeaders.forEach { (key, value) -> header(key, value) }
    authHeader?.let { header(HttpHeaders.Authorization, it) }
    timeout {
        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        socketTimeoutMillis = SOCKET_TIMEOUT_MS
        connectTimeoutMillis = CONNECT_TIMEOUT_MS
    }
}

private suspend fun respondBadGatewaySafe(call: ApplicationCall) {
    try {
        call.respond(HttpStatusCode.BadGateway, "Stream proxy upstream error")
    } catch (_: Exception) {
        // Ignore if response already committed or client disconnected
    }
}
