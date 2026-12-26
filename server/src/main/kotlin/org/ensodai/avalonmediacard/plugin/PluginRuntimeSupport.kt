package org.ensodai.avalonmediacard.plugin

import io.ktor.client.HttpClient
import java.io.File
import java.io.IOException
import java.net.URLClassLoader
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.ensodai.avalonmediacard.contract.model.UserSettingsDto
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.DefaultPluginLogger
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ServiceRegistry
import org.ensodai.avalonmediacard.contract.plugins.StreamRegistry
import org.ensodai.avalonmediacard.contract.plugins.UserGlobalSettingsProvider
import org.slf4j.Logger

private const val PLUGIN_SCOPE_DRAIN_TIMEOUT_MS = 5_000L

internal fun resolvePluginsDirectory(): File {
    val devDir = File("server/plugins")
    val hasDevPlugins = devDir.exists() && devDir.listFiles { it.extension == "jar" }?.isNotEmpty() == true
    return if (hasDevPlugins) {
        devDir
    } else {
        File("plugins").apply { if (!exists()) mkdirs() }
    }
}

internal fun safelyDestroyPlugin(plugin: AvalonPlugin, logger: Logger) {
    try {
        plugin.onDestroy()
    } catch (e: IllegalStateException) {
        logger.error("Failed to destroy plugin {}", plugin.name, e)
    } catch (e: IllegalArgumentException) {
        logger.error("Failed to destroy plugin {}", plugin.name, e)
    }
}

internal fun safelyCloseClassLoader(classLoader: URLClassLoader?, logger: Logger) {
    if (classLoader == null) return
    try {
        classLoader.close()
    } catch (e: IOException) {
        logger.debug("Failed to close plugin classLoader: {}", e.message)
    }
}

internal fun buildPluginContext(
    plugin: AvalonPlugin,
    jarFile: File,
    classLoader: URLClassLoader,
    deps: PluginContextDependencies
): PluginContext {
    val i18n = PluginI18nLoader.loadI18n(classLoader, jarFile)
    val pluginHttpClient: HttpClient = runBlocking { deps.pluginProxyService.getHttpClientForPlugin(plugin.id) }
    return PluginContext(
        pluginDir = jarFile.parentFile.absolutePath,
        pluginName = plugin.name,
        logger = DefaultPluginLogger(plugin.name),
        httpClient = pluginHttpClient,
        catalog = deps.catalog,
        i18n = i18n,
        userMovies = deps.userMovieProvider,
        userEpisodes = deps.userEpisodeProvider,
        userCustomLists = deps.userCustomLists,
        settings = PluginSettingsImpl(plugin.id, deps.systemSettingsRepository, deps.changeEvents),
        userSettings = UserPluginSettingsImpl(plugin.id, deps.userIntegrationSettingsRepository),
        integrationManager = IntegrationSettingsManagerImpl(
            plugin.id,
            deps.systemSettingsRepository,
            deps.userIntegrationSettingsRepository,
            deps.userExternalAuthRepository,
            deps.userSettingsRepository
        ),
        userMediaBindings = deps.userMediaBindings,
        sourceMappings = deps.sourceMappingProvider,
        updater = SlotUpdaterImpl(deps.slotUpdates),
        streams = StreamRegistry(
            fallbackProvider = deps.fallbackProvider,
            fallbackPreparer = deps.fallbackPreparer
        ),
        recommendations = deps.recommendationRegistry,
        telemetry = deps.telemetryProvider,
        affinityStore = deps.affinityVectorStore,
        genreDictionary = deps.genreDictionaryProvider,
        feedCache = deps.userFeedCacheRepository,
        userGlobalSettings = object : UserGlobalSettingsProvider {
            override suspend fun getUserSettings(userId: Uuid): UserSettingsDto? =
                deps.userSettingsRepository.getUserSettings(userId)
        },
        episodeNotifications = deps.episodeNotificationProvider
    )
}

internal data class PluginRuntimeMaps(
    val loadedPlugins: MutableList<AvalonPlugin>,
    val pluginContexts: MutableMap<String, PluginContext>,
    val pluginClassLoaders: MutableMap<String, URLClassLoader>,
    val pluginJarFiles: MutableMap<String, File>,
    val serviceRegistry: ServiceRegistry
)

internal fun registerSingleLoadedPlugin(
    plugin: AvalonPlugin,
    jarFile: File,
    classLoader: URLClassLoader,
    deps: PluginContextDependencies,
    maps: PluginRuntimeMaps,
    logger: Logger
) {
    maps.loadedPlugins.filter { it.id == plugin.id }.forEach { safelyDestroyPlugin(it, logger) }
    maps.loadedPlugins.removeIf { it.id == plugin.id }
    safelyCloseClassLoader(maps.pluginClassLoaders.remove(plugin.id), logger)
    maps.pluginClassLoaders[plugin.id] = classLoader
    maps.pluginContexts.remove(plugin.id)?.scope?.cancel()
    maps.pluginJarFiles[plugin.id] = jarFile

    val context = buildPluginContext(plugin, jarFile, classLoader, deps)
    maps.pluginContexts[plugin.id] = context
    try {
        plugin.onInitialize(context)
        plugin.onBind(maps.serviceRegistry)
    } catch (e: IllegalStateException) {
        logger.error("Failed to initialize plugin {}", plugin.name, e)
    } catch (e: IllegalArgumentException) {
        logger.error("Failed to initialize plugin {}", plugin.name, e)
    } catch (e: IOException) {
        logger.error("Failed to initialize plugin {}", plugin.name, e)
    }
    if (maps.loadedPlugins.none { it.id == plugin.id }) {
        maps.loadedPlugins.add(plugin)
    }
}

internal fun releasePluginResources(
    loadedPlugins: MutableList<AvalonPlugin>,
    pluginContexts: MutableMap<String, PluginContext>,
    pluginClassLoaders: MutableMap<String, URLClassLoader>,
    pluginJarFiles: MutableMap<String, File>,
    logger: Logger
) {
    loadedPlugins.forEach { safelyDestroyPlugin(it, logger) }
    loadedPlugins.clear()
    cancelAndDrainPluginScopes(pluginContexts.values.map { it.scope }, logger)
    pluginContexts.clear()
    pluginClassLoaders.values.forEach { safelyCloseClassLoader(it, logger) }
    pluginClassLoaders.clear()
    pluginJarFiles.clear()
}

private fun cancelAndDrainPluginScopes(scopes: List<CoroutineScope>, logger: Logger) {
    if (scopes.isEmpty()) return
    val jobs = scopes.mapNotNull { it.coroutineContext[Job] }
    scopes.forEach { it.cancel() }
    runBlocking {
        val drained = withTimeoutOrNull(PLUGIN_SCOPE_DRAIN_TIMEOUT_MS) {
            jobs.joinAll()
            true
        } ?: false
        if (!drained) {
            logger.warn("Timed out draining plugin coroutine scopes after {}ms", PLUGIN_SCOPE_DRAIN_TIMEOUT_MS)
        }
    }
}
