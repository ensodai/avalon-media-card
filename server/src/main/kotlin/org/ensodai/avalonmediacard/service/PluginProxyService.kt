package org.ensodai.avalonmediacard.service

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.PluginId
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val DEFAULT_PLUGIN_PROXY_PORT = 8080
private const val TEST_PROBE_TIMEOUT_MS = 15_000L
private const val TEST_PROBE_CONNECT_TIMEOUT_MS = 12_000L
private val IPV4_REGEX = Regex("""\b(?:[0-9]{1,3}\.){3}[0-9]{1,3}\b""")

@Serializable
data class StoredPluginProxyConfig(
    val isEnabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val host: String = "",
    val port: Int = DEFAULT_PLUGIN_PROXY_PORT,
    val username: String? = null,
    val password: String? = null
)

@Single
class PluginProxyService(
    private val systemSettingsRepository: SystemSettingsRepository,
    private val sharedHttpClient: HttpClient,
    private val clock: Clock = Clock.System
) {
    init {
        ScopedProxyAuthenticator.ensureInstalled()
    }

    private val logger = LoggerFactory.getLogger(PluginProxyService::class.java)
    private val json = ContractJson
    private val pluginClients = ConcurrentHashMap<String, HttpClient>()

    private fun settingKey(pluginId: String): String = "plugin:proxy:$pluginId"
    private fun authOwnerKey(pluginId: String): String = "plugin:$pluginId"

    suspend fun getProxySetting(
        pluginId: String,
        pluginName: String,
        pluginVersion: String
    ): PluginProxySettingDto {
        val config = loadConfigOrDefault(pluginId)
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
        val cleanHost = ScopedProxyAuthenticator.sanitizeHost(request.host)
        val username = request.username?.trim()?.takeIf { it.isNotBlank() }
        val password = request.password?.takeIf { it.isNotBlank() }
        val pluginId = request.pluginId.value

        val config = StoredPluginProxyConfig(
            isEnabled = request.isEnabled,
            type = request.type,
            host = cleanHost,
            port = request.port,
            username = username,
            password = password
        )
        systemSettingsRepository.saveSetting(settingKey(pluginId), json.encodeToString(config))
        invalidateClient(pluginId)

        val ownerKey = authOwnerKey(pluginId)
        val registerSocks = config.isEnabled && config.type == ProxyType.SOCKS5 && username != null && password != null
        if (registerSocks) {
            ScopedProxyAuthenticator.register(ownerKey, cleanHost, config.port, username, password)
        } else {
            ScopedProxyAuthenticator.unregister(ownerKey)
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
        val config = loadConfigOrNull(pluginId)
        val activeConfig = config?.takeIf { it.isEnabled && it.host.isNotBlank() && it.port > 0 }
        return if (activeConfig == null) {
            sharedHttpClient
        } else {
            pluginClients.computeIfAbsent(pluginId) {
                ProxyHttpClientFactory.createClient(
                    ownerKey = authOwnerKey(pluginId),
                    config = activeConfig.toEndpointConfig(),
                    profile = ProxyClientProfile.PLUGIN
                )
            }
        }
    }

    fun invalidateClient(pluginId: String) {
        pluginClients.remove(pluginId)?.let(ProxyHttpClientFactory::closeQuietly)
    }

    suspend fun testProxy(request: TestPluginProxyRequest): AdminActionResponse {
        val validationError = ProxyHttpClientFactory.validateEndpoint(request.host, request.port)
        return validationError?.let { AdminActionResponse(success = false, error = it) }
            ?: executeProxyProbe(request)
    }

    private suspend fun executeProxyProbe(request: TestPluginProxyRequest): AdminActionResponse {
        val cleanHost = ScopedProxyAuthenticator.sanitizeHost(request.host)
        val probeOwnerKey = "test:plugin:${Uuid.generateV4()}"
        val endpoint = ProxyEndpointConfig(
            type = request.type,
            host = cleanHost,
            port = request.port,
            username = request.username?.trim()?.takeIf { it.isNotBlank() },
            password = request.password?.takeIf { it.isNotBlank() }
        )
        val testClient = ProxyHttpClientFactory.createClient(
            ownerKey = probeOwnerKey,
            config = endpoint,
            profile = ProxyClientProfile.PLUGIN
        )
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
            ProxyHttpClientFactory.closeQuietly(testClient)
            ScopedProxyAuthenticator.unregister(probeOwnerKey)
        }
    }

    private suspend fun loadConfigOrDefault(pluginId: String): StoredPluginProxyConfig =
        loadConfigOrNull(pluginId) ?: StoredPluginProxyConfig()

    private suspend fun loadConfigOrNull(pluginId: String): StoredPluginProxyConfig? {
        val storedJson = systemSettingsRepository.getSetting(settingKey(pluginId)) ?: return null
        if (storedJson.isBlank()) return null
        return try {
            json.decodeFromString<StoredPluginProxyConfig>(storedJson)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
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

private fun StoredPluginProxyConfig.toEndpointConfig(): ProxyEndpointConfig = ProxyEndpointConfig(
    type = type,
    host = host,
    port = port,
    username = username,
    password = password
)

private fun HttpRequestBuilder.applyProbeTimeout() {
    timeout {
        requestTimeoutMillis = TEST_PROBE_TIMEOUT_MS
        connectTimeoutMillis = TEST_PROBE_CONNECT_TIMEOUT_MS
        socketTimeoutMillis = TEST_PROBE_TIMEOUT_MS
    }
}
