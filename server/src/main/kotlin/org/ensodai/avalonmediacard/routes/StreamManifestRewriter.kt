package org.ensodai.avalonmediacard.routes

import java.net.URI
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.security.StreamTokenService

private const val M3U8_BUFFER_SLACK = 2048
private const val URI_ATTR_PREFIX = "URI=\""
private val MPD_BASE_URL_REGEX = Regex("<BaseURL>([^<]+)</BaseURL>")
private val MPD_LOCATION_REGEX = Regex("<Location>([^<]+)</Location>")

private data class ManifestRewriteContext(
    val baseUrl: URI?,
    val baseUrlStr: String,
    val userId: Uuid?,
    val flags: Byte,
    val customHeaders: Map<String, String>,
    val authHeader: String?,
    val tokenService: StreamTokenService
) {
    fun resolveAndTokenize(rawUri: String): Pair<String, String> {
        val resolved = if (baseUrl != null) {
            try {
                baseUrl.resolve(rawUri).toString()
            } catch (_: Exception) {
                rawUri
            }
        } else {
            rawUri
        }
        val token = tokenService.generateToken(
            targetUrl = resolved,
            userId = userId,
            flags = flags,
            headers = customHeaders,
            authHeader = authHeader
        )
        return resolved to token
    }
}

/**
 * Потоковый рерайтер M3U8 (HLS) с поддержкой скользящего TTL.
 */
fun rewriteM3u8Playlist(
    content: String,
    baseUrlStr: String,
    userId: Uuid?,
    flags: Byte,
    customHeaders: Map<String, String>,
    authHeader: String?,
    tokenService: StreamTokenService
): String {
    val ctx = ManifestRewriteContext(
        baseUrl = runCatchingUri(baseUrlStr),
        baseUrlStr = baseUrlStr,
        userId = userId,
        flags = flags,
        customHeaders = customHeaders,
        authHeader = authHeader,
        tokenService = tokenService
    )
    val sb = StringBuilder(content.length + M3U8_BUFFER_SLACK)
    var isStreamInfPlaylist = false
    var isSegmentInf = false

    for (line in content.lineSequence()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue
        val nextFlags = appendRewrittenM3u8Line(trimmed, isStreamInfPlaylist, isSegmentInf, ctx, sb)
        isStreamInfPlaylist = nextFlags.first
        isSegmentInf = nextFlags.second
    }
    return sb.toString()
}

private fun appendRewrittenM3u8Line(
    trimmed: String,
    isStreamInfPlaylist: Boolean,
    isSegmentInf: Boolean,
    ctx: ManifestRewriteContext,
    sb: StringBuilder
): Pair<Boolean, Boolean> {
    val rewrittenTag = rewriteCompositeM3u8TagIfApplicable(trimmed, ctx)
    var nextStreamInf = isStreamInfPlaylist
    var nextSegmentInf = isSegmentInf
    when {
        rewrittenTag != null -> sb.append(rewrittenTag).append('\n')
        trimmed.startsWith("#EXT-X-STREAM-INF") -> {
            nextStreamInf = true
            nextSegmentInf = false
            sb.append(trimmed).append('\n')
        }
        trimmed.startsWith("#EXTINF") -> {
            nextSegmentInf = true
            nextStreamInf = false
            sb.append(trimmed).append('\n')
        }
        !trimmed.startsWith("#") && (isStreamInfPlaylist || isSegmentInf) -> {
            sb.append(buildProxiedSegmentUri(trimmed, isStreamInfPlaylist, ctx)).append('\n')
            nextStreamInf = false
            nextSegmentInf = false
        }
        else -> sb.append(trimmed).append('\n')
    }
    return nextStreamInf to nextSegmentInf
}

private fun rewriteCompositeM3u8TagIfApplicable(trimmed: String, ctx: ManifestRewriteContext): String? {
    val isCompositeTag = trimmed.startsWith("#EXT-X-MEDIA:") ||
        trimmed.startsWith("#EXT-X-KEY:") ||
        trimmed.startsWith("#EXT-X-MAP:") ||
        trimmed.startsWith("#EXT-X-I-FRAME-STREAM-INF:")
    val uriIndex = if (isCompositeTag) trimmed.indexOf(URI_ATTR_PREFIX) else -1
    val start = if (uriIndex != -1) uriIndex + URI_ATTR_PREFIX.length else -1
    val end = if (start != -1) trimmed.indexOf('"', start) else -1
    return if (start != -1 && end != -1) {
        val (resolved, token) = ctx.resolveAndTokenize(trimmed.substring(start, end))
        val ext = resolveCompositeTagExt(trimmed, resolved)
        val newUri = "/api/stream-proxy/$token/$ext"
        trimmed.substring(0, start) + newUri + trimmed.substring(end)
    } else {
        null
    }
}

private fun resolveCompositeTagExt(tagLine: String, resolvedUri: String): String {
    val isMediaOrIframe = tagLine.startsWith("#EXT-X-MEDIA:") || tagLine.startsWith("#EXT-X-I-FRAME-STREAM-INF:")
    val isSubtitle = resolvedUri.contains(".vtt", ignoreCase = true) ||
        resolvedUri.contains(".webvtt", ignoreCase = true)
    return when {
        isMediaOrIframe && !isSubtitle -> "playlist.m3u8"
        resolvedUri.contains(".m3u8", ignoreCase = true) -> "playlist.m3u8"
        else -> "meta"
    }
}

private fun buildProxiedSegmentUri(
    trimmedLine: String,
    isStreamInfPlaylist: Boolean,
    ctx: ManifestRewriteContext
): String {
    val (resolved, token) = ctx.resolveAndTokenize(trimmedLine)
    val ext = if (isStreamInfPlaylist) "playlist.m3u8" else resolveSegmentExtension(resolved)
    return "/api/stream-proxy/$token/$ext"
}

private fun resolveSegmentExtension(resolved: String): String {
    val clean = resolved.substringBefore("?")
    val isM4s = clean.endsWith(".m4s", ignoreCase = true) || resolved.contains(".m4s", ignoreCase = true)
    val isM3u8 = clean.endsWith(".m3u8", ignoreCase = true) || resolved.contains(".m3u8", ignoreCase = true)
    val isVtt = clean.endsWith(".vtt", ignoreCase = true) ||
        clean.endsWith(".webvtt", ignoreCase = true) ||
        resolved.contains(".vtt", ignoreCase = true) ||
        resolved.contains(".webvtt", ignoreCase = true)
    return when {
        isM4s -> "segment.m4s"
        isM3u8 -> "playlist.m3u8"
        isVtt -> "subtitles.vtt"
        else -> "segment.ts"
    }
}

/**
 * Рерайтер для манифестов MPEG-DASH (.mpd).
 */
fun rewriteMpdManifest(
    content: String,
    baseUrlStr: String,
    userId: Uuid?,
    flags: Byte,
    customHeaders: Map<String, String>,
    authHeader: String?,
    tokenService: StreamTokenService
): String {
    val ctx = ManifestRewriteContext(
        baseUrl = runCatchingUri(baseUrlStr),
        baseUrlStr = baseUrlStr,
        userId = userId,
        flags = flags,
        customHeaders = customHeaders,
        authHeader = authHeader,
        tokenService = tokenService
    )
    var result = if (content.contains("<BaseURL>")) {
        content.replace(MPD_BASE_URL_REGEX) { match ->
            val (_, token) = ctx.resolveAndTokenize(match.groupValues[1].trim())
            "<BaseURL>/api/stream-proxy/$token/</BaseURL>"
        }
    } else if (ctx.baseUrl != null) {
        insertFallbackMpdBaseUrl(content, ctx)
    } else {
        content
    }

    if (result.contains("<Location>")) {
        result = result.replace(MPD_LOCATION_REGEX) { match ->
            val (_, token) = ctx.resolveAndTokenize(match.groupValues[1].trim())
            "<Location>/api/stream-proxy/$token/manifest.mpd</Location>"
        }
    }
    return result
}

private fun insertFallbackMpdBaseUrl(content: String, ctx: ManifestRewriteContext): String {
    val (_, baseToken) = ctx.resolveAndTokenize(ctx.baseUrlStr)
    val proxyBaseTag = "\n  <BaseURL>/api/stream-proxy/$baseToken/</BaseURL>"
    val mpdTagIndex = content.indexOf("<MPD")
    val closeIndex = if (mpdTagIndex != -1) content.indexOf(">", mpdTagIndex) else -1
    return if (closeIndex != -1) {
        content.substring(0, closeIndex + 1) + proxyBaseTag + content.substring(closeIndex + 1)
    } else {
        content
    }
}

private fun runCatchingUri(raw: String): URI? = try {
    URI(raw)
} catch (_: Exception) {
    null
}
