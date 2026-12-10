package org.ensodai.avalonmediacard.security

import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.request.host
import java.net.URI

private const val HTTP_DEFAULT_PORT = 80
private const val HTTPS_DEFAULT_PORT = 443

/**
 * Resolves the client-facing origin of an incoming request so plugins can
 * build absolute LAN URLs without a dedicated setting.
 */
object RequestOriginResolver {
    fun fromCall(call: ApplicationCall): String? {
        normalizeHttpOrigin(call.request.header(HttpHeaders.Origin))?.let { return it }

        val forwardedProto = firstHeaderValue(call.request.header("X-Forwarded-Proto"))
        val forwardedHost = firstHeaderValue(call.request.header("X-Forwarded-Host"))
        val hostHeader = firstHeaderValue(call.request.header(HttpHeaders.Host))
            ?: call.request.host().takeIf { it.isNotBlank() }
        val point = call.request.origin
        return resolve(
            originHeader = null,
            forwardedProto = forwardedProto ?: point.scheme,
            forwardedHost = forwardedHost,
            hostHeader = hostHeader ?: point.serverHost,
            fallbackScheme = point.scheme.ifBlank { "http" },
            fallbackPort = point.serverPort.takeIf { it > 0 }
        )
    }

    fun resolve(
        originHeader: String?,
        forwardedProto: String? = null,
        forwardedHost: String? = null,
        hostHeader: String? = null,
        fallbackScheme: String = "http",
        fallbackPort: Int? = null
    ): String? = normalizeHttpOrigin(originHeader) ?: extractValidHostPort(forwardedHost, hostHeader)?.let { hostPort ->
        val scheme = normalizeScheme(firstHeaderValue(forwardedProto))
            ?: normalizeScheme(fallbackScheme)
            ?: "http"
        formatOrigin(scheme, hostPort.first, hostPort.second ?: fallbackPort)
    }

    private fun extractValidHostPort(forwardedHost: String?, hostHeader: String?): Pair<String, Int?>? {
        val hostRaw = firstHeaderValue(forwardedHost) ?: firstHeaderValue(hostHeader) ?: return null
        val hostPort = splitHostPort(hostRaw)
        val host = hostPort.first
        return if (host.isNotBlank() && !host.equals("unknown", ignoreCase = true)) hostPort else null
    }

    fun normalizeHttpOrigin(raw: String?): String? {
        val value = raw?.trim()?.trimEnd('/')
        val isInvalid = value.isNullOrBlank() ||
            value.equals("null", ignoreCase = true) ||
            value.equals("undefined", ignoreCase = true)
        if (isInvalid) return null

        return try {
            val uri = URI(value)
            val scheme = normalizeScheme(uri.scheme)
            val host = uri.host?.takeIf { it.isNotBlank() }
            if (scheme != null && host != null) formatOrigin(scheme, host, uri.port.takeIf { it > 0 }) else null
        } catch (_: Exception) {
            null
        }
    }

    internal fun formatOrigin(scheme: String, host: String, port: Int?): String {
        val omitPort = port == null || port <= 0 ||
            (scheme == "http" && port == HTTP_DEFAULT_PORT) ||
            (scheme == "https" && port == HTTPS_DEFAULT_PORT)
        return if (omitPort) "$scheme://$host" else "$scheme://$host:$port"
    }

    internal fun splitHostPort(hostPort: String): Pair<String, Int?> {
        val value = hostPort.trim()
        val bracketedResult = if (value.startsWith("[")) {
            val end = value.indexOf(']')
            if (end > 0) {
                value.substring(1, end) to value.substring(end + 1).removePrefix(":").toIntOrNull()
            } else {
                null
            }
        } else {
            null
        }
        if (bracketedResult != null) return bracketedResult

        val colon = value.lastIndexOf(':')
        val parsedHostPort = if (colon > 0 && value.indexOf(':') == colon) {
            value.substring(colon + 1).toIntOrNull()?.let { value.substring(0, colon) to it }
        } else {
            null
        }
        return parsedHostPort ?: (value to null)
    }

    private fun normalizeScheme(raw: String?): String? {
        val scheme = raw?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        return if (scheme == "http" || scheme == "https") scheme else null
    }

    private fun firstHeaderValue(raw: String?): String? =
        raw?.split(',')?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
}
