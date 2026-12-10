package org.ensodai.avalonmediacard.plugin

import java.util.Base64
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.plugins.IntegrationSettingSource
import org.ensodai.avalonmediacard.contract.plugins.IntegrationSettingsManager
import org.ensodai.avalonmediacard.contract.plugins.ResolvedIntegrationSetting
import org.ensodai.avalonmediacard.contract.plugins.ResolvedSearchEngineSetting
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.repository.UserIntegrationSettingsRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository

private const val DEFAULT_PROWLARR_URL = "http://localhost:9696"
private const val DEFAULT_JACKETT_URL = "http://localhost:9117"
private const val TORRSERVER_PLUGIN_ID = "torrserver-plugin"

class IntegrationSettingsManagerImpl(
    private val pluginId: String,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val userIntegrationSettingsRepository: UserIntegrationSettingsRepository,
    private val userExternalAuthRepository: UserExternalAuthRepository,
    private val userSettingsRepository: UserSettingsRepository
) : IntegrationSettingsManager {

    override suspend fun getTmdbToken(userId: Uuid?): ResolvedIntegrationSetting? {
        val personal = if (userId != null) {
            userSettingsRepository.getUserSettings(userId).tmdbReadToken?.takeIf { it.isNotBlank() }
                ?: userIntegrationSettingsRepository.getSetting(userId, pluginId, "tmdb_read_token")
                ?: userIntegrationSettingsRepository.getSetting(userId, "core", "tmdb_read_token")
        } else {
            null
        }
        val allowShared = isGlobalFlagEnabled(systemSettingsRepository, "tmdb_share_with_users")
        val shared = if (personal.isNullOrBlank() && allowShared) {
            systemSettingsRepository.getSetting("tmdb_read_token")
        } else {
            null
        }
        return when {
            !personal.isNullOrBlank() -> ResolvedIntegrationSetting(personal, IntegrationSettingSource.PERSONAL)
            !shared.isNullOrBlank() -> ResolvedIntegrationSetting(shared, IntegrationSettingSource.SHARED)
            else -> null
        }
    }

    override suspend fun getTorrServerHost(userId: Uuid?): ResolvedIntegrationSetting? {
        val personal = if (userId != null && readTorrBool(userId, "use_torrserver")) {
            readUserTorrSetting(userId, "torrserver_host")
        } else {
            null
        }
        val allowShared = isGlobalFlagEnabled(systemSettingsRepository, "torrserver_share_with_users")
        val shared = if (personal.isNullOrBlank() && allowShared) {
            readGlobalTorrSetting(systemSettingsRepository, "torrserver_host")
        } else {
            null
        }
        return when {
            !personal.isNullOrBlank() -> ResolvedIntegrationSetting(personal, IntegrationSettingSource.PERSONAL)
            !shared.isNullOrBlank() -> ResolvedIntegrationSetting(shared, IntegrationSettingSource.SHARED)
            else -> null
        }
    }

    override suspend fun getTorrServerAuth(userId: Uuid?): String? {
        val resolvedHost = getTorrServerHost(userId) ?: return null
        val (login, pass) = if (resolvedHost.source == IntegrationSettingSource.PERSONAL && userId != null) {
            readUserTorrSetting(userId, "torrserver_login") to
                readUserTorrSetting(userId, "torrserver_password")
        } else {
            readGlobalTorrSetting(systemSettingsRepository, "torrserver_login") to
                readGlobalTorrSetting(systemSettingsRepository, "torrserver_password")
        }
        return if (!login.isNullOrBlank() && !pass.isNullOrBlank()) {
            "Basic " + Base64.getEncoder().encodeToString("$login:$pass".toByteArray())
        } else {
            null
        }
    }

    override suspend fun getTorrServerUseGst(userId: Uuid?): Boolean {
        val resolvedHost = getTorrServerHost(userId) ?: return false
        return if (resolvedHost.source == IntegrationSettingSource.PERSONAL && userId != null) {
            readTorrBool(userId, "use_torrserver_gst")
        } else {
            systemSettingsRepository.getSetting("torrserver_use_gst")?.toBooleanStrictOrNull()
                ?: systemSettingsRepository.getSetting("plugin:$TORRSERVER_PLUGIN_ID:use_torrserver_gst")
                    ?.toBooleanStrictOrNull()
                ?: false
        }
    }

    override suspend fun getProwlarrSettings(userId: Uuid?): ResolvedSearchEngineSetting? =
        resolveSearchEngineSettings(userId, engineKey = "prowlarr", defaultUrl = DEFAULT_PROWLARR_URL)

    override suspend fun getJackettSettings(userId: Uuid?): ResolvedSearchEngineSetting? =
        resolveSearchEngineSettings(userId, engineKey = "jackett", defaultUrl = DEFAULT_JACKETT_URL)

    override suspend fun hasTraktAuth(userId: Uuid?): Boolean =
        userId != null && userExternalAuthRepository.getToken(userId, IntegrationService.TRAKT) != null

    private suspend fun resolveSearchEngineSettings(
        userId: Uuid?,
        engineKey: String,
        defaultUrl: String
    ): ResolvedSearchEngineSetting? {
        val personal = if (userId != null && readTorrBool(userId, "use_$engineKey")) {
            val userUrl = readUserTorrSetting(userId, "${engineKey}_url") ?: defaultUrl
            val userApiKey = readUserTorrSetting(userId, "${engineKey}_api_key").orEmpty()
            ResolvedSearchEngineSetting(userUrl, userApiKey, IntegrationSettingSource.PERSONAL)
        } else {
            null
        }
        val allowShared = isGlobalFlagEnabled(systemSettingsRepository, "${engineKey}_share_with_users")
        val shared = if (personal == null && allowShared) {
            val globalUrl = readGlobalTorrSetting(systemSettingsRepository, "${engineKey}_url")
            val globalApiKey = readGlobalTorrSetting(systemSettingsRepository, "${engineKey}_api_key").orEmpty()
            globalUrl?.takeIf { it.isNotBlank() }?.let {
                ResolvedSearchEngineSetting(it, globalApiKey, IntegrationSettingSource.SHARED)
            }
        } else {
            null
        }
        return personal ?: shared
    }

    private suspend fun readUserTorrSetting(userId: Uuid, key: String): String? =
        userIntegrationSettingsRepository.getSetting(userId, pluginId, key)
            ?: userIntegrationSettingsRepository.getSetting(userId, TORRSERVER_PLUGIN_ID, key)

    private suspend fun readTorrBool(userId: Uuid, key: String): Boolean =
        userIntegrationSettingsRepository.getSetting(userId, pluginId, key)?.toBooleanStrictOrNull()
            ?: userIntegrationSettingsRepository
                .getSetting(userId, TORRSERVER_PLUGIN_ID, key)
                ?.toBooleanStrictOrNull()
            ?: false
}

private suspend fun isGlobalFlagEnabled(repository: SystemSettingsRepository, key: String): Boolean =
    repository.getSetting(key)?.toBooleanStrictOrNull() ?: false

private suspend fun readGlobalTorrSetting(repository: SystemSettingsRepository, key: String): String? =
    repository.getSetting(key)
        ?: repository.getSetting("plugin:$TORRSERVER_PLUGIN_ID:$key")
