package org.ensodai.avalonmediacard.service

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import java.net.Authenticator as JavaAuthenticator
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.Authenticator as OkHttpAuthenticator
import okhttp3.ConnectionPool
import okhttp3.Credentials
import okhttp3.OkHttpClient
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson

private const val OKHTTP_CONNECT_TIMEOUT_SECONDS = 15L
private const val OKHTTP_IO_TIMEOUT_SECONDS = 60L
private const val OKHTTP_TMDB_API_READ_TIMEOUT_SECONDS = 15L
private const val OKHTTP_HTTP2_PING_INTERVAL_SECONDS = 15L
private const val CLIENT_REQUEST_TIMEOUT_MS = 60_000L
private const val CLIENT_CONNECT_TIMEOUT_MS = 15_000L
private const val API_PROXY_MAX_IDLE_CONNECTIONS = 5
private const val API_PROXY_KEEP_ALIVE_SECONDS = 30L
private const val IMAGE_PROXY_MAX_IDLE_CONNECTIONS = 200
private const val IMAGE_PROXY_KEEP_ALIVE_MINUTES = 5L
private const val MIN_PORT_NUMBER = 1
private const val MAX_PORT_NUMBER = 65_535

internal enum class ProxyClientProfile {
    PLUGIN,
    TMDB_API,
    TMDB_IMAGES
}

internal data class ProxyEndpointConfig(
    val type: ProxyType,
    val host: String,
    val port: Int,
    val username: String?,
    val password: String?
)

internal object ScopedProxyAuthenticator : JavaAuthenticator() {
    private data class ProxyRegistration(
        val host: String,
        val port: Int,
        val resolvedIp: String?,
        val auth: PasswordAuthentication
    )

    private val installed = AtomicBoolean(false)
    private val registrations = ConcurrentHashMap<String, ProxyRegistration>()

    fun ensureInstalled() {
        if (installed.compareAndSet(false, true)) {
            JavaAuthenticator.setDefault(this)
        }
    }

    fun register(ownerKey: String, host: String, port: Int, username: String, password: String) {
        ensureInstalled()
        val cleanHost = sanitizeHost(host).lowercase()
        val resolvedIp = resolveHostIpOrNull(cleanHost)
        val auth = PasswordAuthentication(username, password.toCharArray())
        registrations[ownerKey] = ProxyRegistration(
            host = cleanHost,
            port = port,
            resolvedIp = resolvedIp,
            auth = auth
        )
    }

    fun unregister(ownerKey: String) {
        registrations.remove(ownerKey)
    }

    internal fun clearAllForTest() {
        registrations.clear()
    }

    override fun getPasswordAuthentication(): PasswordAuthentication? {
        val port = requestingPort
        val hostCandidates = listOfNotNull(
            requestingHost?.lowercase()?.trim(),
            requestingSite?.hostAddress?.lowercase()?.trim(),
            requestingSite?.hostName?.lowercase()?.trim()
        ).toSet()
        return findDirectMatch(port, hostCandidates) ?: resolveSocksFallback(port)
    }

    private fun findDirectMatch(port: Int, hostCandidates: Set<String>): PasswordAuthentication? =
        registrations.values.firstOrNull { reg ->
            reg.port == port && (reg.host in hostCandidates || reg.resolvedIp in hostCandidates)
        }?.auth

    private fun resolveSocksFallback(port: Int): PasswordAuthentication? {
        val isSocks = requestingProtocol?.equals("SOCKS5", ignoreCase = true) == true ||
                requestingPrompt?.contains("SOCKS", ignoreCase = true) == true
        if (!isSocks) return null

        val matchingByPort = registrations.values.filter { it.port == port }
        val distinctForPort = matchingByPort.distinctBy { it.auth.userName to String(it.auth.password) }
        val distinctAll = registrations.values.distinctBy { it.auth.userName to String(it.auth.password) }
        return when {
            distinctForPort.size == 1 -> distinctForPort.first().auth
            distinctAll.size == 1 -> distinctAll.first().auth
            else -> null
        }
    }

    private fun resolveHostIpOrNull(cleanHost: String): String? = try {
        InetAddress.getByName(cleanHost).hostAddress?.lowercase()?.takeIf { it.isNotBlank() && it != cleanHost }
    } catch (_: UnknownHostException) {
        null
    }

    fun sanitizeHost(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("socks5://")
            .removePrefix("socks5h://")
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
        val hasSinglePortSuffix = !trimmed.startsWith("[") &&
                trimmed.count { it == ':' } == 1 &&
                trimmed.substringAfter(':').all { it.isDigit() }
        return if (hasSinglePortSuffix) trimmed.substringBefore(':') else trimmed
    }
}

internal object ProxyHttpClientFactory {

    fun validateEndpoint(host: String, port: Int): String? {
        val cleanHost = ScopedProxyAuthenticator.sanitizeHost(host)
        return when {
            cleanHost.isBlank() -> "Хост прокси не может быть пустым"
            port !in MIN_PORT_NUMBER..MAX_PORT_NUMBER ->
                "Недопустимый порт: $port (ожидается $MIN_PORT_NUMBER..$MAX_PORT_NUMBER)"

            else -> null
        }
    }

    fun createClient(
        ownerKey: String,
        config: ProxyEndpointConfig,
        profile: ProxyClientProfile
    ): HttpClient {
        val cleanHost = ScopedProxyAuthenticator.sanitizeHost(config.host)
        val javaProxyType = if (config.type == ProxyType.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
        val javaProxy = Proxy(javaProxyType, InetSocketAddress(cleanHost, config.port))
        val username = config.username?.trim()?.takeIf { it.isNotBlank() }
        val password = config.password?.takeIf { it.isNotBlank() }
        val hasAuth = username != null && password != null

        if (hasAuth && config.type == ProxyType.SOCKS5) {
            ScopedProxyAuthenticator.register(ownerKey, cleanHost, config.port, username, password)
        }

        return buildKtorClient(javaProxy, config.type, username, password, profile)
    }

    private fun buildKtorClient(
        javaProxy: Proxy,
        proxyType: ProxyType,
        username: String?,
        password: String?,
        profile: ProxyClientProfile
    ): HttpClient = HttpClient(OkHttp) {
        engine {
            proxy = javaProxy
            config {
                configureOkHttp(proxyType, username, password, profile)
            }
        }
        applyKtorPlugins(profile)
    }

    private fun OkHttpClient.Builder.configureOkHttp(
        proxyType: ProxyType,
        username: String?,
        password: String?,
        profile: ProxyClientProfile
    ) {
        val readTimeoutSeconds = if (profile == ProxyClientProfile.TMDB_API) {
            OKHTTP_TMDB_API_READ_TIMEOUT_SECONDS
        } else {
            OKHTTP_IO_TIMEOUT_SECONDS
        }
        connectTimeout(OKHTTP_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
        writeTimeout(OKHTTP_IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        pingInterval(OKHTTP_HTTP2_PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
        applyProfilePoolAndRedirects(profile)
        if (proxyType == ProxyType.HTTP && username != null && password != null) {
            proxyAuthenticator(
                OkHttpAuthenticator { _, response ->
                    val credential = Credentials.basic(username, password)
                    response.request.newBuilder()
                        .header("Proxy-Authorization", credential)
                        .build()
                }
            )
        }
    }

    private fun OkHttpClient.Builder.applyProfilePoolAndRedirects(profile: ProxyClientProfile) {
        when (profile) {
            ProxyClientProfile.TMDB_IMAGES -> {
                followRedirects(false)
                followSslRedirects(false)
                connectionPool(
                    ConnectionPool(IMAGE_PROXY_MAX_IDLE_CONNECTIONS, IMAGE_PROXY_KEEP_ALIVE_MINUTES, TimeUnit.MINUTES)
                )
            }

            ProxyClientProfile.TMDB_API,
            ProxyClientProfile.PLUGIN -> {
                connectionPool(
                    ConnectionPool(API_PROXY_MAX_IDLE_CONNECTIONS, API_PROXY_KEEP_ALIVE_SECONDS, TimeUnit.SECONDS)
                )
            }
        }
    }

    private fun HttpClientConfig<*>.applyKtorPlugins(profile: ProxyClientProfile) {
        when (profile) {
            ProxyClientProfile.PLUGIN -> {
                installStandardTimeout()
                install(ContentNegotiation) { json(ExternalApiJson) }
            }

            ProxyClientProfile.TMDB_API -> {
                install(HttpCache)
                installStandardTimeout()
                install(ContentNegotiation) { json(ExternalApiJson) }
            }

            ProxyClientProfile.TMDB_IMAGES -> {
                followRedirects = false
                install(HttpTimeout) {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    socketTimeoutMillis = CLIENT_REQUEST_TIMEOUT_MS
                    connectTimeoutMillis = CLIENT_CONNECT_TIMEOUT_MS
                }
            }
        }
    }

    private fun HttpClientConfig<*>.installStandardTimeout() {
        install(HttpTimeout) {
            requestTimeoutMillis = CLIENT_REQUEST_TIMEOUT_MS
            connectTimeoutMillis = CLIENT_CONNECT_TIMEOUT_MS
            socketTimeoutMillis = CLIENT_REQUEST_TIMEOUT_MS
        }
    }

    fun closeQuietly(client: HttpClient) {
        try {
            client.close()
        } catch (_: IOException) {
            // Ignore client close errors on teardown
        } catch (_: IllegalStateException) {
            // Ignore client close errors on teardown
        }
    }
}
