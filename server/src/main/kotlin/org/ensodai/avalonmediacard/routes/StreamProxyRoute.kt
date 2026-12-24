package org.ensodai.avalonmediacard.routes

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareRequest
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
import java.net.URI
import org.ensodai.avalonmediacard.security.StreamTokenService
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("StreamProxyRoute")

private const val SOCKET_TIMEOUT_MS = 60_000L
private const val CONNECT_TIMEOUT_MS = 15_000L
private const val TOKEN_LOG_PREVIEW = 20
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

    try {
        val statement = proxyHttpClient.prepareRequest(effectiveTargetUrl) {
            configureUpstreamRequest(spec.call, isHead, effectiveHeaders, spec.authHeader)
        }
        statement.execute { proxyResponse ->
            dispatchProxyResponse(
                spec,
                UpstreamResponseContext(targetUrl, effectiveHeaders, isHead, proxyResponse),
                tokenService,
                logger
            )
        }
    } catch (e: Exception) {
        if (!isClientDisconnectException(e)) {
            logger.error("Stream proxy error for target {}: {}", targetUrl, e.message)
            respondBadGatewaySafe(spec.call)
        }
    }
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
