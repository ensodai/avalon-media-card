package org.ensodai.avalonmediacard.plugin

import io.ktor.client.HttpClient
import java.io.File
import java.net.URLClassLoader
import java.util.ServiceLoader
import kotlin.uuid.Uuid
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.plus
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.AffinityVectorStore
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ServiceRegistry
import org.ensodai.avalonmediacard.contract.plugins.SlotUpdater
import org.ensodai.avalonmediacard.contract.plugins.SourceMappingProvider
import org.ensodai.avalonmediacard.contract.plugins.StreamRegistry
import org.ensodai.avalonmediacard.contract.plugins.TelemetryProvider
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserEpisodeNotificationRepository
import org.ensodai.avalonmediacard.recommendation.RecommendationEngineRegistry
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.repository.UserFeedCacheRepository
import org.ensodai.avalonmediacard.repository.UserIntegrationSettingsRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.service.PluginProxyService
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val EVENT_BUFFER_CAPACITY = 64

@Single
class PluginManager(
    catalog: MediaCatalog,
    @Suppress("UNUSED_PARAMETER") sharedHttpClient: HttpClient,
    pluginProxyService: PluginProxyService,
    userMovieProvider: UserMovieProvider,
    userEpisodeProvider: UserEpisodeProvider,
    userCustomLists: UserCustomListProvider,
    systemSettingsRepository: SystemSettingsRepository,
    @Suppress("UNUSED_PARAMETER") tmdbApi: TmdbApi,
    userExternalAuthRepository: UserExternalAuthRepository,
    internal val coreIntegrations: CoreIntegrations,
    sourceMappingProvider: SourceMappingProvider,
    userMediaBindings: UserMediaBindingProvider,
    private val userIntegrationSettingsRepository: UserIntegrationSettingsRepository,
    recommendationRegistry: RecommendationEngineRegistry,
    telemetryProvider: TelemetryProvider,
    affinityVectorStore: AffinityVectorStore,
    genreDictionaryProvider: GenreDictionaryProvider,
    userFeedCacheRepository: UserFeedCacheRepository,
    userSettingsRepository: UserSettingsRepository,
    userEpisodeNotificationRepository: UserEpisodeNotificationRepository
) {
    private val logger = LoggerFactory.getLogger(PluginManager::class.java)
    private val loadedPlugins = mutableListOf<AvalonPlugin>()
    internal val pluginContexts = mutableMapOf<String, PluginContext>()
    private val pluginClassLoaders = mutableMapOf<String, URLClassLoader>()
    private val pluginJarFiles = mutableMapOf<String, File>()
    val serviceRegistry = ServiceRegistry()
    var serializersModule = SerializersModule {}
        private set

    private val changeEvents = MutableSharedFlow<String>(
        extraBufferCapacity = EVENT_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    data class SlotUpdateEvent(
        val userId: Uuid,
        val key: MediaKey,
        val update: SlotUpdate
    )

    private val _slotUpdates = MutableSharedFlow<SlotUpdateEvent>(
        extraBufferCapacity = EVENT_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val slotUpdates = _slotUpdates.asSharedFlow()

    private val _pluginUpdates = MutableSharedFlow<Unit>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    ).apply { tryEmit(Unit) }
    val pluginUpdates = _pluginUpdates.asSharedFlow()

    private val contextDeps = PluginContextDependencies(
        catalog = catalog,
        pluginProxyService = pluginProxyService,
        userMovieProvider = userMovieProvider,
        userEpisodeProvider = userEpisodeProvider,
        userCustomLists = userCustomLists,
        systemSettingsRepository = systemSettingsRepository,
        userExternalAuthRepository = userExternalAuthRepository,
        sourceMappingProvider = sourceMappingProvider,
        userMediaBindings = userMediaBindings,
        userIntegrationSettingsRepository = userIntegrationSettingsRepository,
        recommendationRegistry = recommendationRegistry,
        telemetryProvider = telemetryProvider,
        affinityVectorStore = affinityVectorStore,
        genreDictionaryProvider = genreDictionaryProvider,
        userFeedCacheRepository = userFeedCacheRepository,
        userSettingsRepository = userSettingsRepository,
        episodeNotificationProvider = userEpisodeNotificationRepository,
        changeEvents = changeEvents,
        slotUpdates = _slotUpdates,
        fallbackProvider = { key, sourceId, userId, providerId ->
            getPlaylistForMedia(key, sourceId, userId, providerId)
        },
        fallbackPreparer = { stream, userId -> prepareStream(stream, userId) }
    )

    private val runtimeMaps = PluginRuntimeMaps(
        loadedPlugins = loadedPlugins,
        pluginContexts = pluginContexts,
        pluginClassLoaders = pluginClassLoaders,
        pluginJarFiles = pluginJarFiles,
        serviceRegistry = serviceRegistry
    )

    init {
        initializeCoreIntegrations()
        val jarFiles = resolvePluginsDirectory().listFiles { it.extension == "jar" } ?: emptyArray()
        jarFiles.forEach { val _ = loadPlugin(it) }
        updateSerializersModule()
    }

    private fun initializeCoreIntegrations() {
        coreIntegrations.initialize(
            changeEvents = changeEvents,
            pluginContexts = pluginContexts,
            userIntegrationSettingsRepository = userIntegrationSettingsRepository,
            streams = StreamRegistry(
                fallbackProvider = { key, sourceId, userId, providerId ->
                    getPlaylistForMedia(key, sourceId, userId, providerId)
                },
                fallbackPreparer = { stream, userId -> prepareStream(stream, userId) }
            ),
            slotUpdater = SlotUpdaterImpl(_slotUpdates)
        )
    }

    suspend fun emitChangeEvent(event: String) {
        changeEvents.emit(event)
    }

    fun loadPlugin(jarFile: File): List<AvalonPlugin> {
        val classLoader = URLClassLoader(arrayOf(jarFile.toURI().toURL()), this::class.java.classLoader)
        val newPlugins = ServiceLoader.load(AvalonPlugin::class.java, classLoader).toList()

        newPlugins.forEach { plugin ->
            registerSingleLoadedPlugin(plugin, jarFile, classLoader, contextDeps, runtimeMaps, logger)
        }
        logger.info("Loaded {} plugins from {}", newPlugins.size, jarFile.name)
        newPlugins.forEach { logger.info(" - Plugin: {} (Version: {})", it.name, it.version) }

        _pluginUpdates.tryEmit(Unit)
        updateSerializersModule()
        return newPlugins
    }

    private fun updateSerializersModule() {
        var combined = coreIntegrations.provideSerializers()
        loadedPlugins.forEach { plugin ->
            plugin.provideSerializers()?.let { combined += it }
        }
        serializersModule = combined
    }

    fun getPluginContext(pluginId: String): PluginContext? = pluginContexts[pluginId]

    fun getLoadedPluginsCount(): Int = loadedPlugins.size

    fun getLoadedPlugins(): List<AvalonPlugin> = loadedPlugins.toList()

    fun unloadPlugin(pluginId: String) {
        val plugin = loadedPlugins.find { it.id == pluginId } ?: return
        safelyDestroyPlugin(plugin, logger)
        loadedPlugins.remove(plugin)
        safelyCloseClassLoader(pluginClassLoaders.remove(pluginId), logger)
        pluginContexts.remove(pluginId)?.scope?.cancel()
        _pluginUpdates.tryEmit(Unit)
        updateSerializersModule()
    }

    fun reloadPlugin(pluginId: String): Boolean {
        val jarFile = pluginJarFiles[pluginId] ?: return false
        logger.info("Hot-reloading plugin {} from {}", pluginId, jarFile.name)
        return loadPlugin(jarFile).any { it.id == pluginId }
    }

    fun destroyAll() {
        releasePluginResources(loadedPlugins, pluginContexts, pluginClassLoaders, pluginJarFiles, logger)
        _pluginUpdates.tryEmit(Unit)
        updateSerializersModule()
    }

    fun reloadAllPlugins(): Int {
        logger.info("Starting hot reload of all plugins...")
        releasePluginResources(loadedPlugins, pluginContexts, pluginClassLoaders, pluginJarFiles, logger)
        initializeCoreIntegrations()
        val jarFiles = resolvePluginsDirectory().listFiles { it.extension == "jar" } ?: emptyArray()
        jarFiles.forEach { jarFile ->
            try {
                val _ = loadPlugin(jarFile)
            } catch (e: java.io.IOException) {
                logger.error("Failed to reload plugin from {}", jarFile.name, e)
            } catch (e: IllegalStateException) {
                logger.error("Failed to reload plugin from {}", jarFile.name, e)
            } catch (e: LinkageError) {
                logger.error("Failed to reload plugin from {}", jarFile.name, e)
            }
        }
        updateSerializersModule()
        _pluginUpdates.tryEmit(Unit)
        logger.info("Plugin reload complete. Active plugins count: {}", loadedPlugins.size)
        return loadedPlugins.size
    }
}

class SlotUpdaterImpl(
    private val events: MutableSharedFlow<PluginManager.SlotUpdateEvent>
) : SlotUpdater {
    override suspend fun emitSlotUpdate(
        userId: Uuid,
        key: MediaKey,
        update: SlotUpdate
    ) {
        events.emit(PluginManager.SlotUpdateEvent(userId, key, update))
    }
}
