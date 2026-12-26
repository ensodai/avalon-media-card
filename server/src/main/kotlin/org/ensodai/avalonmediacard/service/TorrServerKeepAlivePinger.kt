package org.ensodai.avalonmediacard.service

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.util.Base64
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserIntegrationSettingsRepository
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val DEFAULT_LOCAL_TORRSERVER = "http://127.0.0.1:8090"
private const val PING_TIMEOUT_MS = 5_000L
private val MAGNET_BTIH_REGEX = Regex("xt=urn:btih:([a-zA-Z0-9]+)", RegexOption.IGNORE_CASE)

@Single
class TorrServerKeepAlivePinger(
    @Named("safeProxyHttpClient") private val httpClient: HttpClient,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val userIntegrationSettingsRepository: UserIntegrationSettingsRepository
) {
    private val logger = LoggerFactory.getLogger(TorrServerKeepAlivePinger::class.java)

    suspend fun getTorrServerHost(userId: Uuid?): String {
        val personalHost = loadPersonalHost(userId)
        val sharedHost = loadSharedHostIfAllowed()
        val envHost = System.getenv("TORRSERVER_HOST")?.takeIf { it.isNotBlank() }?.trimEnd('/')
        val localHost = loadFallbackGlobalHost()
        return personalHost ?: sharedHost ?: envHost ?: localHost ?: DEFAULT_LOCAL_TORRSERVER
    }

    private suspend fun isPersonalTorrServerEnabled(userId: Uuid): Boolean =
        userIntegrationSettingsRepository
            .getSetting(userId, "torrserver-plugin", "use_torrserver")
            ?.toBooleanStrictOrNull() == true

    private suspend fun loadPersonalHost(userId: Uuid?): String? =
        if (userId != null && isPersonalTorrServerEnabled(userId)) {
            userIntegrationSettingsRepository
                .getSetting(userId, "torrserver-plugin", "torrserver_host")
                ?.takeIf { it.isNotBlank() }
                ?.trimEnd('/')
        } else {
            null
        }

    private suspend fun loadSharedHostIfAllowed(): String? {
        val allowShared = systemSettingsRepository
            .getSetting("torrserver_share_with_users")
            ?.toBooleanStrictOrNull()
            ?: false
        return if (allowShared) loadFallbackGlobalHost() else null
    }

    private suspend fun loadFallbackGlobalHost(): String? =
        (systemSettingsRepository.getSetting("torrserver_host")
            ?: systemSettingsRepository.getSetting("plugin:torrserver-plugin:torrserver_host"))
            ?.takeIf { it.isNotBlank() }
            ?.trimEnd('/')

    suspend fun getAuthHeader(userId: Uuid?): String? {
        val (login, pass) = if (userId != null && isPersonalTorrServerEnabled(userId)) {
            userIntegrationSettingsRepository.getSetting(userId, "torrserver-plugin", "torrserver_login") to
                userIntegrationSettingsRepository.getSetting(userId, "torrserver-plugin", "torrserver_password")
        } else {
            val l = systemSettingsRepository.getSetting("torrserver_login")
                ?: systemSettingsRepository.getSetting("plugin:torrserver-plugin:torrserver_login")
            val p = systemSettingsRepository.getSetting("torrserver_password")
                ?: systemSettingsRepository.getSetting("plugin:torrserver-plugin:torrserver_password")
            l to p
        }
        return if (!login.isNullOrBlank() && !pass.isNullOrBlank()) {
            "Basic " + Base64.getEncoder().encodeToString("$login:$pass".toByteArray())
        } else {
            null
        }
    }

    suspend fun ping(hash: String, userId: Uuid?, isGst: Boolean? = null): Boolean {
        if (hash.isBlank()) return false
        val cleanHash = extractInfoHash(hash)
        return suspendRunCatching {
            val host = getTorrServerHost(userId)
            val auth = getAuthHeader(userId)
            val statResponse = httpClient.get("$host/stream/video.mp4?link=$cleanHash&stat") {
                if (auth != null) header(HttpHeaders.Authorization, auth)
                timeout {
                    requestTimeoutMillis = PING_TIMEOUT_MS
                    connectTimeoutMillis = PING_TIMEOUT_MS
                    socketTimeoutMillis = PING_TIMEOUT_MS
                }
            }
            val shouldPingGst = resolveShouldPingGst(userId, isGst)
            if (shouldPingGst) {
                pingGstHeartbeat(host, cleanHash, auth)
            }
            logPingResult(statResponse.status, cleanHash, host, shouldPingGst)
        }.getOrElse { e ->
            logger.warn("[TorrServerKeepAlive] Ping failed for hash={}: {}", cleanHash, e.message)
            false
        }
    }

    private suspend fun resolveShouldPingGst(userId: Uuid?, explicitIsGst: Boolean?): Boolean {
        if (explicitIsGst != null) return explicitIsGst
        val userUseGst = userId?.let {
            userIntegrationSettingsRepository
                .getSetting(it, "torrserver-plugin", "use_torrserver_gst")
                ?.toBooleanStrictOrNull()
        }
        return userUseGst
            ?: systemSettingsRepository.getSetting("torrserver_use_gst")?.toBooleanStrictOrNull()
            ?: systemSettingsRepository.getSetting("plugin:torrserver-plugin:use_torrserver_gst")
                ?.toBooleanStrictOrNull()
            ?: true
    }

    private suspend fun pingGstHeartbeat(host: String, cleanHash: String, auth: String?) {
        suspendRunCatching {
            httpClient.get("$host/gst/$cleanHash/heartbeat") {
                if (auth != null) header(HttpHeaders.Authorization, auth)
                timeout {
                    requestTimeoutMillis = PING_TIMEOUT_MS
                    connectTimeoutMillis = PING_TIMEOUT_MS
                    socketTimeoutMillis = PING_TIMEOUT_MS
                }
            }
        }.onFailure { e ->
            logger.debug("[TorrServerKeepAlive] GST heartbeat ping failed for hash={}: {}", cleanHash, e.message)
        }
    }

    private fun logPingResult(
        status: HttpStatusCode,
        cleanHash: String,
        host: String,
        shouldPingGst: Boolean
    ): Boolean = if (status == HttpStatusCode.OK) {
        logger.debug("[TorrServerKeepAlive] Ping OK for hash={} on {} (gst={})", cleanHash, host, shouldPingGst)
        true
    } else {
        logger.warn("[TorrServerKeepAlive] Ping non-OK ({}) for hash={} on {}", status, cleanHash, host)
        false
    }
}

private fun extractInfoHash(hash: String): String =
    if (hash.startsWith("magnet:", ignoreCase = true)) {
        MAGNET_BTIH_REGEX.find(hash)?.groupValues?.get(1) ?: hash
    } else {
        hash
    }
