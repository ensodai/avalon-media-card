package org.ensodai.avalonmediacard.service

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.net.Authenticator as JavaAuthenticator
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.UnknownHostException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import okhttp3.Authenticator as OkHttpAuthenticator
import okhttp3.Credentials
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.PluginId
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val OKHTTP_CONNECT_TIMEOUT_SECONDS = 15L
private const val OKHTTP_IO_TIMEOUT_SECONDS = 60L
private const val CLIENT_REQUEST_TIMEOUT_MS = 60_000L
private const val CLIENT_CONNECT_TIMEOUT_MS = 15_000L
private const val TEST_PROBE_TIMEOUT_MS = 15_000L
private const val TEST_PROBE_CONNECT_TIMEOUT_MS = 12_000L
private const val MIN_PORT_NUMBER = 1
private const val MAX_PORT_NUMBER = 65_535
private val IPV4_REGEX = Regex("""\b(?:[0-9]{1,3}\.){3}[0-9]{1,3}\b""")

@Serializable
data class StoredPluginProxyConfig(
    val isEnabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val host: String = "",
    val port: Int = 8080,
    val username: String? = null,
    val password: String? = null
)

internal object PluginProxyAuthenticator : JavaAuthenticator() {
    private data class ProxyKey(val host: String, val port: Int)

    private val credentials = ConcurrentHashMap<String, PasswordAuthentication>()
    private val registeredProxies = ConcurrentHashMap.newKeySet<ProxyKey>()

    fun register(host: String, port: Int, username: String, password: String) {
        val cleanHost = sanitizeHost(host).lowercase()
        val auth = PasswordAuthentication(username, password.toCharArray())
        registeredProxies.add(ProxyKey(cleanHost, port))
        credentials["$cleanHost:$port"] = auth
        try {
            val ip = InetAddress.getByName(cleanHost).hostAddress
            if (!ip.isNullOrBlank() && ip != cleanHost) {
                credentials["$ip:$port"] = auth
            }
        } catch (_: UnknownHostException) {
            // Optional DNS pre-resolution for IP-keyed lookup
        }
    }

    fun unregister(host: String, port: Int) {
        val cleanHost = sanitizeHost(host).lowercase()
        registeredProxies.remove(ProxyKey(cleanHost, port))
        credentials.remove("$cleanHost:$port")
        try {
            val ip = InetAddress.getByName(cleanHost).hostAddress
            if (!ip.isNullOrBlank()) {
                credentials.remove("$ip:$port")
            }
        } catch (_: UnknownHostException) {
            // Optional DNS cleanup
        }
    }

    override fun getPasswordAuthentication(): PasswordAuthentication? {
        val port = requestingPort
        val directMatch = listOfNotNull(
            requestingHost?.lowercase()?.trim()?.let { "$it:$port" },
            requestingSite?.hostAddress?.let { "$it:$port" },
            requestingSite?.hostName?.lowercase()?.trim()?.let { "$it:$port" }
        ).firstNotNullOfOrNull { credentials[it] }
        return directMatch ?: resolveSocksFallback(port)
    }

    private fun resolveSocksFallback(port: Int): PasswordAuthentication? {
        val isSocks = requestingProtocol?.equals("SOCKS5", ignoreCase = true) == true ||
            requestingPrompt?.contains("SOCKS", ignoreCase = true) == true
        if (!isSocks) return null

        val byPort = credentials.entries.filter { it.key.endsWith(":$port") }
        return when {
            byPort.size == 1 -> byPort.first().value
            registeredProxies.size == 1 -> credentials.values.firstOrNull()
            else -> null
        }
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

@Single
class PluginProxyService(
    private val systemSettingsRepository: SystemSettingsRepository,
    private val sharedHttpClient: HttpClient,
    private val clock: Clock = Clock.System
) {
    init {
        JavaAuthenticator.setDefault(PluginProxyAuthenticator)
    }

    private val logger = LoggerFactory.getLogger(PluginProxyService::class.java)
    private val json = ContractJson
    private val pluginClients = ConcurrentHashMap<String, HttpClient>()

    private fun settingKey(pluginId: String): String = "plugin:proxy:$pluginId"

    suspend fun getProxySetting(
        pluginId: String,
        pluginName: String,
        pluginVersion: String
    ): PluginProxySettingDto {
        val storedJson = systemSettingsRepository.getSetting(settingKey(pluginId))
        val config = if (!storedJson.isNullOrBlank()) {
            try {
                json.decodeFromString<StoredPluginProxyConfig>(storedJson)
            } catch (_: SerializationException) {
                StoredPluginProxyConfig()
            } catch (_: IllegalArgumentException) {
                StoredPluginProxyConfig()
            }
        } else {
            StoredPluginProxyConfig()
        }

        return PluginProxySettingDto(
            pluginId = PluginId.of(pluginId),
            pluginName = pluginName,
            pluginVersion = pluginVersion,
            isEnabled = config.isEnabled,
            type = config.type,
            host = config.host,
            port = config.port,
            username = config.username,
            password = config.password
        )
    }

    suspend fun saveProxySetting(request: UpdatePluginProxyRequest) {
        val cleanHost = PluginProxyAuthenticator.sanitizeHost(request.host)
        val username = request.username?.trim()?.takeIf { it.isNotBlank() }
        val password = request.password?.takeIf { it.isNotBlank() }

        val config = StoredPluginProxyConfig(
            isEnabled = request.isEnabled,
            type = request.type,
            host = cleanHost,
            port = request.port,
            username = username,
            password = password
        )
        systemSettingsRepository.saveSetting(settingKey(request.pluginId.value), json.encodeToString(config))
        invalidateClient(request.pluginId.value)

        val registerSocks = config.isEnabled && config.type == ProxyType.SOCKS5
        if (registerSocks && username != null && password != null) {
            PluginProxyAuthenticator.register(cleanHost, config.port, username, password)
        } else {
            PluginProxyAuthenticator.unregister(cleanHost, config.port)
        }

        logger.info(
            "Saved proxy setting for plugin {}: enabled={}, type={}, host={}:{}",
            request.pluginId,
            config.isEnabled,
            config.type,
            config.host,
            config.port
        )
    }

    suspend fun getHttpClientForPlugin(pluginId: String): HttpClient {
        val storedJson = systemSettingsRepository.getSetting(settingKey(pluginId))
        val config = storedJson?.let { raw ->
            try {
                json.decodeFromString<StoredPluginProxyConfig>(raw)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val activeConfig = config?.takeIf { it.isEnabled && it.host.isNotBlank() && it.port > 0 }
        return if (activeConfig == null) {
            sharedHttpClient
        } else {
            pluginClients.computeIfAbsent(pluginId) { createConfiguredHttpClient(activeConfig) }
        }
    }

    fun invalidateClient(pluginId: String) {
        pluginClients.remove(pluginId)?.let { client ->
            try {
                client.close()
            } catch (_: IOException) {
                // Ignore client close errors on teardown
            } catch (_: IllegalStateException) {
                // Ignore client close errors on teardown
            }
        }
    }

    private fun createConfiguredHttpClient(config: StoredPluginProxyConfig): HttpClient {
        val cleanHost = PluginProxyAuthenticator.sanitizeHost(config.host)
        val javaProxyType = if (config.type == ProxyType.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
        val javaProxy = Proxy(javaProxyType, InetSocketAddress(cleanHost, config.port))

        val username = config.username?.trim()?.takeIf { it.isNotBlank() }
        val password = config.password?.takeIf { it.isNotBlank() }
        val hasAuth = username != null && password != null

        if (hasAuth && config.type == ProxyType.SOCKS5) {
            PluginProxyAuthenticator.register(cleanHost, config.port, username, password)
        }

        return HttpClient(OkHttp) {
            engine {
                proxy = javaProxy
                config {
                    connectTimeout(OKHTTP_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    readTimeout(OKHTTP_IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    writeTimeout(OKHTTP_IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    if (hasAuth && config.type == ProxyType.HTTP) {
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
            }
            install(HttpTimeout) {
                requestTimeoutMillis = CLIENT_REQUEST_TIMEOUT_MS
                connectTimeoutMillis = CLIENT_CONNECT_TIMEOUT_MS
                socketTimeoutMillis = CLIENT_REQUEST_TIMEOUT_MS
            }
            install(ContentNegotiation) {
                json(ExternalApiJson)
            }
        }
    }

    suspend fun testProxy(request: TestPluginProxyRequest): AdminActionResponse {
        val cleanHost = PluginProxyAuthenticator.sanitizeHost(request.host)
        val validationError = when {
            cleanHost.isBlank() -> "Хост прокси не может быть пустым"
            request.port !in MIN_PORT_NUMBER..MAX_PORT_NUMBER ->
                "Недопустимый порт: ${request.port} (ожидается $MIN_PORT_NUMBER..$MAX_PORT_NUMBER)"
            else -> null
        }
        return validationError?.let { AdminActionResponse(success = false, error = it) }
            ?: executeProxyProbe(cleanHost, request)
    }

    private suspend fun executeProxyProbe(
        cleanHost: String,
        request: TestPluginProxyRequest
    ): AdminActionResponse {
        val username = request.username?.trim()?.takeIf { it.isNotBlank() }
        val password = request.password?.takeIf { it.isNotBlank() }
        val tempConfig = StoredPluginProxyConfig(
            isEnabled = true,
            type = request.type,
            host = cleanHost,
            port = request.port,
            username = username,
            password = password
        )
        if (request.type == ProxyType.SOCKS5 && username != null && password != null) {
            PluginProxyAuthenticator.register(cleanHost, request.port, username, password)
        }

        val testClient = createConfiguredHttpClient(tempConfig)
        return try {
            suspendRunCatching {
                val startMark = clock.now()
                val response = probeExternalIpEndpoint(testClient)
                val elapsed = (clock.now() - startMark).inWholeMilliseconds
                formatProbeResponse(response, elapsed)
            }.getOrElse { e ->
                val rootMsg = e.cause?.message ?: e.message ?: "Неизвестная ошибка"
                logger.warn("Proxy connection test failed for {}:{}: {}", cleanHost, request.port, rootMsg)
                AdminActionResponse(success = false, error = "Ошибка подключения через прокси: $rootMsg")
            }
        } finally {
            try {
                testClient.close()
            } catch (_: IOException) {
                // Ignore temporary client close errors
            } catch (_: IllegalStateException) {
                // Ignore temporary client close errors
            }
        }
    }

    private suspend fun probeExternalIpEndpoint(testClient: HttpClient): HttpResponse =
        suspendRunCatching {
            testClient.get("https://api.ipify.org?format=json") { applyProbeTimeout() }
        }.getOrElse {
            testClient.get("https://icanhazip.com") { applyProbeTimeout() }
        }

    private suspend fun formatProbeResponse(response: HttpResponse, elapsedMs: Long): AdminActionResponse =
        if (response.status.isSuccess()) {
            val body = response.bodyAsText().trim()
            val externalIp = IPV4_REGEX.find(body)?.value ?: body
            AdminActionResponse(
                success = true,
                error = "Прокси работает! Внешний IP: $externalIp (пинг: ${elapsedMs}мс)"
            )
        } else {
            AdminActionResponse(
                success = false,
                error = "Прокси ответил ошибкой HTTP ${response.status.value}: ${response.status.description}"
            )
        }
}

private fun io.ktor.client.request.HttpRequestBuilder.applyProbeTimeout() {
    timeout {
        requestTimeoutMillis = TEST_PROBE_TIMEOUT_MS
        connectTimeoutMillis = TEST_PROBE_CONNECT_TIMEOUT_MS
        socketTimeoutMillis = TEST_PROBE_TIMEOUT_MS
    }
}
