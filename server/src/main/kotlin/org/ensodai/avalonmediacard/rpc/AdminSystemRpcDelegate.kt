package org.ensodai.avalonmediacard.rpc

import java.io.File
import java.io.IOException
import org.ensodai.avalonmediacard.ServerRuntimeInfo
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.ServerSystemInfoDto
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.version.CoreVersion
import org.ensodai.avalonmediacard.database.DatabaseFactory
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaDiscoverCacheRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaRepository
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.repository.UserFeedCacheRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.repository.countActiveUsers
import org.ensodai.avalonmediacard.repository.countTotalUsers
import org.ensodai.avalonmediacard.service.PluginProxyService
import org.slf4j.LoggerFactory

internal class AdminSystemRpcDelegate(
    private val pluginManager: PluginManager,
    private val pluginProxyService: PluginProxyService,
    private val userRepository: UserRepository,
    private val discoverCacheRepository: MediaDiscoverCacheRepository,
    private val userFeedCacheRepository: UserFeedCacheRepository,
    private val mediaRepository: MediaRepository
) {
    private val logger = LoggerFactory.getLogger(AdminSystemRpcDelegate::class.java)

    fun uploadPlugin(fileName: String, fileContent: ByteArray): Boolean = try {
        val safeName = File(fileName).name
        val pluginsDir = if (File("server/plugins").exists()) {
            File("server/plugins")
        } else {
            File("plugins").apply { mkdirs() }
        }
        val file = File(pluginsDir, safeName).canonicalFile
        val isJar = safeName.endsWith(".jar", ignoreCase = true)
        val inTargetDir = file.parentFile.canonicalPath == pluginsDir.canonicalPath
        if (!isJar || !inTargetDir) {
            logger.warn("Rejected invalid plugin upload path: {}", fileName)
            false
        } else {
            file.writeBytes(fileContent)
            pluginManager.loadPlugin(file).isNotEmpty()
        }
    } catch (e: IOException) {
        logger.error("Failed to upload plugin: $fileName", e)
        false
    } catch (e: SecurityException) {
        logger.error("Failed to upload plugin: $fileName", e)
        false
    } catch (e: IllegalStateException) {
        logger.error("Failed to upload plugin: $fileName", e)
        false
    } catch (e: IllegalArgumentException) {
        logger.error("Failed to upload plugin: $fileName", e)
        false
    }

    suspend fun getSystemInfo(): ServerSystemInfoDto {
        val dbType = if (DatabaseFactory.isSqlite) "SQLite (WAL mode)" else "PostgreSQL 17+"
        val javaVendor = System.getProperty("java.vendor") ?: "JVM"
        return ServerSystemInfoDto(
            coreVersion = CoreVersion.getDisplayVersion(ServerRuntimeInfo.serverVersion),
            protocolVersion = CoreVersion.PROTOCOL_VERSION,
            buildDate = CoreVersion.BUILD_DATE,
            uptimeSeconds = ServerRuntimeInfo.getUptimeSeconds(),
            databaseType = dbType,
            activeUsersCount = userRepository.countActiveUsers(),
            totalUsersCount = userRepository.countTotalUsers(),
            cachedMediaCount = mediaRepository.count(),
            cachedDiscoverQueriesCount = discoverCacheRepository.count(),
            cachedUserFeedsCount = userFeedCacheRepository.count(),
            loadedPluginsCount = pluginManager.getLoadedPluginsCount(),
            javaVersion = "${System.getProperty("java.version")} ($javaVendor)",
            osName = "${System.getProperty("os.name")} ${System.getProperty("os.arch")}"
        )
    }

    suspend fun clearDiscoverCache(): AdminActionResponse {
        val count = discoverCacheRepository.clearAll()
        return AdminActionResponse(success = true, error = "Кэш выборок каталога очищен (удалено записей: $count)")
    }

    suspend fun clearFeedCache(): AdminActionResponse {
        userFeedCacheRepository.invalidateAll()
        return AdminActionResponse(success = true, error = "Кэш персональных лент пользователей успешно сброшен")
    }

    suspend fun clearMediaCache(): AdminActionResponse {
        val count = mediaRepository.clearAll()
        return AdminActionResponse(success = true, error = "Кэш метаданных медиа очищен (удалено записей: $count)")
    }

    fun reloadPlugins(): AdminActionResponse = try {
        val count = pluginManager.reloadAllPlugins()
        AdminActionResponse(success = true, error = "Плагины успешно перезагружены (активно модулей: $count)")
    } catch (e: IOException) {
        logger.error("Failed to reload plugins", e)
        AdminActionResponse(success = false, error = "Ошибка перезагрузки плагинов: ${e.message.orEmpty()}")
    } catch (e: IllegalStateException) {
        logger.error("Failed to reload plugins", e)
        AdminActionResponse(success = false, error = "Ошибка перезагрузки плагинов: ${e.message.orEmpty()}")
    } catch (e: IllegalArgumentException) {
        logger.error("Failed to reload plugins", e)
        AdminActionResponse(success = false, error = "Ошибка перезагрузки плагинов: ${e.message.orEmpty()}")
    }

    suspend fun getPluginProxySettings(): List<PluginProxySettingDto> =
        pluginManager.getLoadedPlugins().map { plugin ->
            pluginProxyService.getProxySetting(
                pluginId = plugin.id,
                pluginName = plugin.name,
                pluginVersion = plugin.version
            )
        }

    suspend fun updatePluginProxySetting(request: UpdatePluginProxyRequest): AdminActionResponse =
        suspendRunCatching {
            pluginProxyService.saveProxySetting(request)
            val reloaded = pluginManager.reloadPlugin(request.pluginId.value)
            val reloadMsg = if (reloaded) {
                "Плагин успешно перезапущен с новыми настройками сети."
            } else {
                "Настройки сохранены. Перезапуск плагина не потребовался."
            }
            AdminActionResponse(success = true, error = reloadMsg)
        }.getOrElse { e ->
            logger.error("Failed to update proxy setting for plugin {}", request.pluginId.value, e)
            AdminActionResponse(success = false, error = e.message ?: "Ошибка при сохранении настроек прокси")
        }

    suspend fun testPluginProxy(request: TestPluginProxyRequest): AdminActionResponse =
        pluginProxyService.testProxy(request)
}
