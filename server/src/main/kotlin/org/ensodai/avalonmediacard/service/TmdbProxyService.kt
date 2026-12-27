package org.ensodai.avalonmediacard.service

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TestTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val TMDB_PROXY_SETTING_KEY = "tmdb:proxy:config"
private const val TMDB_PROXY_OWNER_KEY = "tmdb:proxy"
private const val DEFAULT_TMDB_PROXY_PORT = 8080
private const val TMDB_PROBE_TIMEOUT_MS = 15_000L
private const val TMDB_PROBE_CONNECT_TIMEOUT_MS = 12_000L
private const val HTTP_SERVER_ERROR_START = 500
private const val TMDB_API_PROBE_URL = "https://api.themoviedb.org/3/configuration"
private const val TMDB_IMAGE_PROBE_URL = "https://image.tmdb.org/t/p/w500/"

@Serializable
data class StoredTmdbProxyConfig(
    val isEnabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val host: String = "",
    val port: Int = DEFAULT_TMDB_PROXY_PORT,
    val username: String? = null,
    val password: String? = null,
    val proxyApi: Boolean = true,
    val proxyImages: Boolean = true
)

@Single
class TmdbProxyService(
    private val systemSettingsRepository: SystemSettingsRepository,
    private val sharedHttpClient: HttpClient,
    @Named("safeProxyHttpClient") private val safeProxyHttpClient: HttpClient,
    private val clock: Clock = Clock.System
) {
    init {
        ScopedProxyAuthenticator.ensureInstalled()
    }

    private val logger = LoggerFactory.getLogger(TmdbProxyService::class.java)
    private val json = ContractJson
    private val clientLock = Any()

    @Volatile
    private var cachedApiClient: HttpClient? = null

    @Volatile
    private var cachedImageClient: HttpClient? = null

    suspend fun getProxySetting(): TmdbProxySettingDto {
        val config = loadConfigOrNull() ?: StoredTmdbProxyConfig()
        return TmdbProxySettingDto(
            isEnabled = config.isEnabled,
            type = config.type,
            host = config.host,
            port = config.port,
            username = config.username,
            password = config.password,
            proxyApi = config.proxyApi,
            proxyImages = config.proxyImages
        )
    }

    suspend fun saveProxySetting(request: UpdateTmdbProxyRequest) {
        val cleanHost = ScopedProxyAuthenticator.sanitizeHost(request.host)
        val username = request.username?.trim()?.takeIf { it.isNotBlank() }
        val password = request.password?.takeIf { it.isNotBlank() }
        val config = StoredTmdbProxyConfig(
            isEnabled = request.isEnabled,
            type = request.type,
            host = cleanHost,
            port = request.port,
            username = username,
            password = password,
            proxyApi = request.proxyApi,
            proxyImages = request.proxyImages
        )
        systemSettingsRepository.saveSetting(TMDB_PROXY_SETTING_KEY, json.encodeToString(config))
        invalidateClients()

        val shouldRegisterSocks = config.isEnabled &&
            (config.proxyApi || config.proxyImages) &&
            config.type == ProxyType.SOCKS5 &&
            username != null &&
            password != null
        if (shouldRegisterSocks) {
            ScopedProxyAuthenticator.register(TMDB_PROXY_OWNER_KEY, cleanHost, config.port, username, password)
        } else {
            ScopedProxyAuthenticator.unregister(TMDB_PROXY_OWNER_KEY)
        }

        logger.info(
            "Saved TMDB proxy setting: enabled={}, type={}, host={}:{}, api={}, images={}",
            config.isEnabled,
            config.type,
            config.host,
            config.port,
            config.proxyApi,
            config.proxyImages
        )
    }

    suspend fun getApiHttpClient(): HttpClient {
        val activeConfig = loadActiveConfig()?.takeIf { it.proxyApi } ?: return sharedHttpClient
        cachedApiClient?.let { return it }
        return synchronized(clientLock) {
            cachedApiClient ?: ProxyHttpClientFactory.createClient(
                ownerKey = TMDB_PROXY_OWNER_KEY,
                config = activeConfig.toEndpointConfig(),
                profile = ProxyClientProfile.TMDB_API
            ).also { cachedApiClient = it }
        }
    }

    suspend fun getImageHttpClient(): HttpClient {
        val activeConfig = loadActiveConfig()?.takeIf { it.proxyImages } ?: return safeProxyHttpClient
        cachedImageClient?.let { return it }
        return synchronized(clientLock) {
            cachedImageClient ?: ProxyHttpClientFactory.createClient(
                ownerKey = TMDB_PROXY_OWNER_KEY,
                config = activeConfig.toEndpointConfig(),
                profile = ProxyClientProfile.TMDB_IMAGES
            ).also { cachedImageClient = it }
        }
    }

    fun invalidateClients() {
        val apiToClose: HttpClient?
        val imageToClose: HttpClient?
        synchronized(clientLock) {
            apiToClose = cachedApiClient
            imageToClose = cachedImageClient
            cachedApiClient = null
            cachedImageClient = null
        }
        apiToClose?.let(ProxyHttpClientFactory::closeQuietly)
        imageToClose?.let(ProxyHttpClientFactory::closeQuietly)
    }

    suspend fun testProxy(request: TestTmdbProxyRequest): AdminActionResponse {
        val validationError = when {
            !request.proxyApi && !request.proxyImages ->
                "Выберите хотя бы одну область проксирования (TMDB API или картинки)"
            else -> ProxyHttpClientFactory.validateEndpoint(request.host, request.port)
        }
        return validationError?.let { AdminActionResponse(success = false, error = it) }
            ?: executeTmdbProbe(request)
    }

    private suspend fun executeTmdbProbe(request: TestTmdbProxyRequest): AdminActionResponse {
        val cleanHost = ScopedProxyAuthenticator.sanitizeHost(request.host)
        val probeOwnerKey = "test:tmdb:${Uuid.generateV4()}"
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
            profile = ProxyClientProfile.TMDB_API
        )
        return try {
            runTmdbProbes(testClient, request, cleanHost)
        } finally {
            ProxyHttpClientFactory.closeQuietly(testClient)
            ScopedProxyAuthenticator.unregister(probeOwnerKey)
        }
    }

    private suspend fun runTmdbProbes(
        testClient: HttpClient,
        request: TestTmdbProxyRequest,
        cleanHost: String
    ): AdminActionResponse = suspendRunCatching {
        val startMark = clock.now()
        val checkedTargets = mutableListOf<String>()
        if (request.proxyApi) {
            val apiError = verifyTmdbApiReachable(testClient)
            if (apiError != null) return@suspendRunCatching AdminActionResponse(success = false, error = apiError)
            checkedTargets.add("API")
        }
        if (request.proxyImages) {
            val imageError = verifyTmdbImagesReachable(testClient)
            if (imageError != null) return@suspendRunCatching AdminActionResponse(success = false, error = imageError)
            checkedTargets.add("Картинки")
        }
        val elapsed = (clock.now() - startMark).inWholeMilliseconds
        AdminActionResponse(
            success = true,
            error = "Прокси TMDB работает! Проверено: ${checkedTargets.joinToString(", ")} (пинг: ${elapsed}мс)"
        )
    }.getOrElse { e ->
        val rootMsg = e.cause?.message ?: e.message ?: "Неизвестная ошибка"
        logger.warn("TMDB proxy test failed for {}:{}: {}", cleanHost, request.port, rootMsg)
        AdminActionResponse(success = false, error = "Ошибка подключения к TMDB через прокси: $rootMsg")
    }

    private suspend fun verifyTmdbApiReachable(testClient: HttpClient): String? {
        val token = systemSettingsRepository.getSetting("tmdb_read_token")
            ?.takeIf { it.isNotBlank() }
            ?: EnvHelper.getEnv("TMDB_READ_TOKEN")?.takeIf { it.isNotBlank() }
        val response = testClient.get(TMDB_API_PROBE_URL) {
            if (token != null) header("Authorization", "Bearer $token")
            applyTmdbProbeTimeout()
        }
        val status = response.status
        val isReachable = status.isSuccess() || status == HttpStatusCode.Unauthorized
        return if (isReachable) null else "TMDB API ответил HTTP ${status.value} (${status.description})"
    }

    private suspend fun verifyTmdbImagesReachable(testClient: HttpClient): String? {
        val response = testClient.get(TMDB_IMAGE_PROBE_URL) { applyTmdbProbeTimeout() }
        return if (response.status.value >= HTTP_SERVER_ERROR_START) {
            "TMDB Images ответил HTTP ${response.status.value} (${response.status.description})"
        } else {
            null
        }
    }

    private suspend fun loadActiveConfig(): StoredTmdbProxyConfig? =
        loadConfigOrNull()?.takeIf { it.isEnabled && it.host.isNotBlank() && it.port > 0 }

    private suspend fun loadConfigOrNull(): StoredTmdbProxyConfig? {
        val storedJson = systemSettingsRepository.getSetting(TMDB_PROXY_SETTING_KEY) ?: return null
        if (storedJson.isBlank()) return null
        return try {
            json.decodeFromString<StoredTmdbProxyConfig>(storedJson)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

private fun StoredTmdbProxyConfig.toEndpointConfig(): ProxyEndpointConfig = ProxyEndpointConfig(
    type = type,
    host = host,
    port = port,
    username = username,
    password = password
)

private fun HttpRequestBuilder.applyTmdbProbeTimeout() {
    timeout {
        requestTimeoutMillis = TMDB_PROBE_TIMEOUT_MS
        connectTimeoutMillis = TMDB_PROBE_CONNECT_TIMEOUT_MS
        socketTimeoutMillis = TMDB_PROBE_TIMEOUT_MS
    }
}
