package org.ensodai.avalonmediacard.rpc

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.GlobalIntegrationSettingsDto
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.admin.UpdateGlobalIntegrationSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateJackettSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateProwlarrSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTorrServerSettingsRequest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaDiscoverCacheRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.diagnoseToken
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserFeedCacheRepository

internal class AdminSettingsRpcDelegate(
    private val systemSettingsRepository: SystemSettingsRepository,
    private val pluginManager: PluginManager,
    private val tmdbApi: TmdbApi,
    private val httpClient: HttpClient,
    private val discoverCacheRepository: MediaDiscoverCacheRepository,
    private val userFeedCacheRepository: UserFeedCacheRepository
) {
    suspend fun getGlobalIntegrationSettings(): GlobalIntegrationSettingsDto = GlobalIntegrationSettingsDto(
        tmdbReadToken = systemSettingsRepository.getSetting("tmdb_read_token"),
        tmdbShareWithUsers = readAdminBoolSetting(systemSettingsRepository, "tmdb_share_with_users", default = true),
        torrServerHost = systemSettingsRepository.getSetting("torrserver_host"),
        torrServerLogin = systemSettingsRepository.getSetting("torrserver_login"),
        torrServerPassword = systemSettingsRepository.getSetting("torrserver_password"),
        torrServerShareWithUsers =
            readAdminBoolSetting(systemSettingsRepository, "torrserver_share_with_users", default = false),
        torrServerUseGst = readAdminBoolSetting(systemSettingsRepository, "torrserver_use_gst", default = false),
        prowlarrUrl = systemSettingsRepository.getSetting("prowlarr_url"),
        prowlarrApiKey = systemSettingsRepository.getSetting("prowlarr_api_key"),
        prowlarrShareWithUsers =
            readAdminBoolSetting(systemSettingsRepository, "prowlarr_share_with_users", default = false),
        jackettUrl = systemSettingsRepository.getSetting("jackett_url"),
        jackettApiKey = systemSettingsRepository.getSetting("jackett_api_key"),
        jackettShareWithUsers =
            readAdminBoolSetting(systemSettingsRepository, "jackett_share_with_users", default = false)
    )

    suspend fun updateGlobalIntegrationSettings(
        request: UpdateGlobalIntegrationSettingsRequest
    ): AdminActionResponse = runAdminAction {
        saveGlobalStringSettings(systemSettingsRepository, request)
        saveGlobalBooleanSettings(systemSettingsRepository, request)
        if (request.tmdbReadToken != null || request.tmdbShareWithUsers != null) {
            userFeedCacheRepository.invalidateAll()
            val _ = discoverCacheRepository.clearAll()
            pluginManager.emitChangeEvent("plugin:core:tmdb_read_token")
        }
        AdminActionResponse(success = true)
    }

    suspend fun updateTmdbSettings(request: UpdateTmdbSettingsRequest): AdminActionResponse = runAdminAction {
        systemSettingsRepository.saveSetting("tmdb_read_token", request.token.orEmpty().trim())
        systemSettingsRepository.saveSetting("tmdb_share_with_users", request.shareWithUsers.toString())
        userFeedCacheRepository.invalidateAll()
        val _ = discoverCacheRepository.clearAll()
        pluginManager.emitChangeEvent("plugin:core:tmdb_read_token")
        AdminActionResponse(success = true)
    }

    suspend fun updateTorrServerSettings(
        request: UpdateTorrServerSettingsRequest
    ): AdminActionResponse = runAdminAction {
        systemSettingsRepository.saveSetting("torrserver_host", request.host.orEmpty().trim())
        systemSettingsRepository.saveSetting("torrserver_login", request.login.orEmpty().trim())
        systemSettingsRepository.saveSetting("torrserver_password", request.password.orEmpty().trim())
        systemSettingsRepository.saveSetting("torrserver_share_with_users", request.shareWithUsers.toString())
        systemSettingsRepository.saveSetting("torrserver_use_gst", request.useGst.toString())
        pluginManager.emitChangeEvent("plugin:torrserver:host")
        AdminActionResponse(success = true)
    }

    suspend fun updateProwlarrSettings(request: UpdateProwlarrSettingsRequest): AdminActionResponse = runAdminAction {
        systemSettingsRepository.saveSetting("prowlarr_url", request.url.orEmpty().trim())
        systemSettingsRepository.saveSetting("prowlarr_api_key", request.apiKey.orEmpty().trim())
        systemSettingsRepository.saveSetting("prowlarr_share_with_users", request.shareWithUsers.toString())
        pluginManager.emitChangeEvent("plugin:prowlarr:url")
        AdminActionResponse(success = true)
    }

    suspend fun updateJackettSettings(request: UpdateJackettSettingsRequest): AdminActionResponse = runAdminAction {
        systemSettingsRepository.saveSetting("jackett_url", request.url.orEmpty().trim())
        systemSettingsRepository.saveSetting("jackett_api_key", request.apiKey.orEmpty().trim())
        systemSettingsRepository.saveSetting("jackett_share_with_users", request.shareWithUsers.toString())
        pluginManager.emitChangeEvent("plugin:jackett:url")
        AdminActionResponse(success = true)
    }

    suspend fun testTmdbConnection(token: String): AdminActionResponse {
        val cleanToken = token.trim()
        return if (cleanToken.isBlank()) {
            AdminActionResponse(success = false, error = "Токен TMDB не указан")
        } else {
            suspendRunCatching {
                if (tmdbApi.validateToken(cleanToken)) {
                    AdminActionResponse(success = true)
                } else {
                    AdminActionResponse(
                        success = false,
                        error = "Не удалось авторизоваться в TMDB. Проверьте правильность токена."
                    )
                }
            }.getOrElse { e ->
                AdminActionResponse(success = false, error = "Ошибка при проверке TMDB: ${e.message.orEmpty()}")
            }
        }
    }

    suspend fun diagnoseTmdbConnection(token: String): TmdbConnectionOutcome =
        tmdbApi.diagnoseToken(token)

    suspend fun testTorrServerConnection(host: String, login: String?, password: String?): AdminActionResponse {
        val cleanHost = host.trim().trimEnd('/')
        if (cleanHost.isBlank()) {
            return AdminActionResponse(success = false, error = "URL хоста TorrServer не указан")
        }
        val url = ensureAdminHttpScheme(cleanHost)
        val auth = buildAdminBasicAuth(login, password)
        return probeAdminEndpoint(
            serviceName = "TorrServer",
            authErrorText = "неверный логин или пароль"
        ) {
            httpClient.post("$url/settings") {
                contentType(ContentType.Application.Json)
                setBody("""{"action":"get"}""")
                if (auth != null) header(HttpHeaders.Authorization, auth)
                applyAdminTestTimeout()
            }
        }
    }

    suspend fun testProwlarrConnection(url: String, apiKey: String): AdminActionResponse {
        val cleanUrl = url.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return AdminActionResponse(success = false, error = "URL Prowlarr не указан")
        }
        val fullUrl = ensureAdminHttpScheme(cleanUrl)
        return probeAdminEndpoint(serviceName = "Prowlarr", authErrorText = "неверный API-ключ") {
            httpClient.get("$fullUrl/api/v1/system/status") {
                header("X-Api-Key", apiKey.trim())
                applyAdminTestTimeout()
            }
        }
    }

    suspend fun testJackettConnection(url: String, apiKey: String): AdminActionResponse {
        val cleanUrl = url.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return AdminActionResponse(success = false, error = "URL Jackett не указан")
        }
        val fullUrl = ensureAdminHttpScheme(cleanUrl)
        return probeAdminEndpoint(serviceName = "Jackett", authErrorText = "неверный API-ключ") {
            httpClient.get("$fullUrl/api/v2.0/indexers/all/results") {
                parameter("apikey", apiKey.trim())
                parameter("Query", "test_connection_dummy_123")
                applyAdminTestTimeout()
            }
        }
    }
}
