package org.ensodai.avalonmediacard.plugin.recommendation

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.ClickstreamEventType
import org.ensodai.avalonmediacard.contract.model.ClickstreamPayload
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.TelemetryEvent
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.AffinityVectorStore
import org.ensodai.avalonmediacard.contract.plugins.CustomListInfo
import org.ensodai.avalonmediacard.contract.plugins.CustomListStatus
import org.ensodai.avalonmediacard.contract.plugins.DefaultPluginLogger
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.plugins.IntegrationSettingsManager
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.PluginSettings
import org.ensodai.avalonmediacard.contract.plugins.RecommendationEngine
import org.ensodai.avalonmediacard.contract.plugins.RecommendationEngineRegistrar
import org.ensodai.avalonmediacard.contract.plugins.ResolvedIntegrationSetting
import org.ensodai.avalonmediacard.contract.plugins.TelemetryProvider
import org.ensodai.avalonmediacard.contract.plugins.TorrentMapping
import org.ensodai.avalonmediacard.contract.plugins.TorrentMappingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.contract.plugins.UserPluginSettings
import org.ensodai.avalonmediacard.plugin.recommendation.calculator.AffinityVectorCalculator
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.DashboardGenerator
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class RealDataVisualSimulationTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val catalog = FileSystemMediaCatalog(json)

    @Test
    fun `test Visual Dashboard Generation for Sci-Fi Enthusiast (Interstellar + Dune)`() = runBlocking {
        val now = Clock.System.now()
        val telemetryEvents = listOf(
            TelemetryEvent(
                eventType = ClickstreamEventType.PLAYBACK_STOP,
                targetId = "438631",
                targetType = ClickstreamTargetType.MEDIA_MOVIE,
                dwellTimeMs = 7_200_000L,
                timestamp = now.minus(2.hours),
                context = ClickstreamContext.DETAILS_PAGE,
                payload = ClickstreamPayload.PlaybackStop(completionPercentage = 0.95)
            ),
            TelemetryEvent(
                eventType = ClickstreamEventType.PLAYBACK_STOP,
                targetId = "157336",
                targetType = ClickstreamTargetType.MEDIA_MOVIE,
                dwellTimeMs = 7_200_000L,
                timestamp = now,
                context = ClickstreamContext.DETAILS_PAGE,
                payload = ClickstreamPayload.PlaybackStop(completionPercentage = 0.98)
            )
        )
        runDashboardSimulation("Sci-Fi (Interstellar + Dune)", telemetryEvents)
    }

    @Test
    fun `test Visual Dashboard Generation for Anime Enthusiast (Spirited Away)`() = runBlocking {
        val telemetryEvents = listOf(
            TelemetryEvent(
                eventType = ClickstreamEventType.PLAYBACK_STOP,
                targetId = "129",
                targetType = ClickstreamTargetType.MEDIA_MOVIE,
                dwellTimeMs = 7_200_000L,
                timestamp = Clock.System.now(),
                context = ClickstreamContext.DETAILS_PAGE,
                payload = ClickstreamPayload.PlaybackStop(completionPercentage = 1.0)
            )
        )
        runDashboardSimulation("Anime (Spirited Away)", telemetryEvents)
    }

    private suspend fun runDashboardSimulation(label: String, events: List<TelemetryEvent>) {
        val userId = Uuid.random()
        val context = createRealDataContext(events)
        AffinityVectorCalculator(context).recalculateVector(userId)
        val vector = context.affinityStore.getVector(userId) ?: AffinityVector()
        val sections = DashboardGenerator(context).generate(vector)
        println("=== $label: genres=${vector.genreWeights.size}, sections=${sections.size} ===")
    }

    private fun createRealDataContext(events: List<TelemetryEvent>): PluginContext {
        var storedVector: AffinityVector? = null
        val affinityStore = object : AffinityVectorStore {
            override suspend fun getVector(userId: Uuid): AffinityVector? = storedVector
            override suspend fun getCachedEventCount(userId: Uuid): Int = 0
            override suspend fun getUserEventCount(userId: Uuid): Int = events.size
            override suspend fun saveVector(userId: Uuid, vector: AffinityVector, eventCount: Int) {
                storedVector = vector
            }
            override val vectorUpdates: Flow<Uuid> = emptyFlow()
            override suspend fun getPendingUsers(limit: Int): List<Uuid> = emptyList()
        }

        return PluginContext(
            pluginDir = ".",
            logger = DefaultPluginLogger("RealDataSimTest"),
            httpClient = HttpClient(MockEngine { respondOk("") }),
            catalog = catalog,
            userMovies = object : UserMovieProvider {
                override suspend fun getUserMovies(userId: Uuid): List<UserMovieItem> = emptyList()
                override fun observeUserMovies(userId: Uuid): Flow<List<UserMovieItem>> = emptyFlow()
                override suspend fun updateUserMovie(item: UserMovieItem): Boolean = false
                override suspend fun deleteUserMovie(userId: Uuid, mediaId: String): Boolean = false
                override suspend fun getUserEpisodes(userId: Uuid, mediaId: String): List<UserEpisodeItem> = emptyList()
                override suspend fun updateUserEpisode(item: UserEpisodeItem): Boolean = false
                override suspend fun notifyUpdate() = Unit
            },
            userCustomLists = object : UserCustomListProvider {
                override fun observeUserLists(userId: Uuid): Flow<List<CustomListInfo>> = emptyFlow()
                override fun observeListItems(listId: Uuid): Flow<List<MediaKey>> = emptyFlow()
                override suspend fun getCustomListsWithStatus(
                    userId: Uuid,
                    mediaKey: MediaKey
                ): List<CustomListStatus> = emptyList()
                override suspend fun toggleList(userId: Uuid, listId: String, mediaKey: MediaKey) = Unit
                override suspend fun createList(userId: Uuid, listName: String, mediaKey: MediaKey) = Unit
            },
            userEpisodes = object : UserEpisodeProvider {
                override suspend fun getEpisodesProgress(userId: Uuid, mediaId: String, catalogId: String) =
                    emptyList<UserEpisodeProgress>()
                override suspend fun saveEpisodeProgress(
                    userId: Uuid,
                    catalogId: String,
                    mediaId: String,
                    season: Int,
                    episode: Int,
                    progressSeconds: Long,
                    durationSeconds: Long,
                    isWatched: Boolean
                ) = Unit
            },
            torrentMappings = object : TorrentMappingProvider {
                override suspend fun getMappingsByHash(torrentHash: String) = emptyList<TorrentMapping>()
                override suspend fun getMappingsByMediaId(mediaId: String) = emptyList<TorrentMapping>()
                override suspend fun saveMapping(
                    torrentHash: String,
                    filePath: String,
                    seasons: List<Int>?,
                    episodes: List<Int>?,
                    isAbsolute: Boolean,
                    isManual: Boolean,
                    mediaId: String?,
                    fileIndex: Int?,
                    fileSize: Long?
                ): TorrentMapping = TODO()
                override suspend fun clearMappingsByMediaId(mediaId: String) = Unit
            },
            settings = object : PluginSettings {
                override suspend fun getString(key: String): String? = null
                override suspend fun setString(key: String, value: String) = Unit
                override suspend fun getBoolean(key: String, defaultValue: Boolean): Boolean = false
                override suspend fun setBoolean(key: String, value: Boolean) = Unit
                override fun observeString(key: String, defaultValue: String?): Flow<String?> = emptyFlow()
                override fun observeBoolean(key: String, defaultValue: Boolean): Flow<Boolean> = emptyFlow()
            },
            userMediaBindings = object : UserMediaBindingProvider {
                override suspend fun getBinding(userId: Uuid, mediaId: String, sourceType: String): String? = null
                override suspend fun saveBinding(userId: Uuid, mediaId: String, sourceType: String, sourceId: String) =
                    Unit
                override suspend fun deleteBinding(userId: Uuid, mediaId: String, sourceType: String) = Unit
            },
            recommendations = object : RecommendationEngineRegistrar {
                override fun registerEngine(engine: RecommendationEngine) = Unit
                override fun unregisterEngine() = Unit
            },
            telemetry = object : TelemetryProvider {
                override suspend fun getUserEvents(userId: Uuid, limit: Int): List<TelemetryEvent> = events
            },
            affinityStore = affinityStore,
            genreDictionary = object : GenreDictionaryProvider {
                override suspend fun getLocalizedGenres(language: String): Map<String, String> = mapOf(
                    "878" to "Фантастика",
                    "12" to "Приключения",
                    "16" to "Мультфильм",
                    "18" to "Драма",
                    "28" to "Боевик"
                )
            },
            integrationManager = object : IntegrationSettingsManager {
                override suspend fun getTmdbToken(userId: Uuid?): ResolvedIntegrationSetting? = null
                override suspend fun getTorrServerHost(userId: Uuid?): ResolvedIntegrationSetting? = null
                override suspend fun getTorrServerAuth(userId: Uuid?): String? = null
            },
            userSettings = object : UserPluginSettings {
                override suspend fun getString(userId: Uuid, key: String): String? = null
                override suspend fun setString(userId: Uuid, key: String, value: String) = Unit
                override suspend fun getBoolean(userId: Uuid, key: String, defaultValue: Boolean): Boolean =
                defaultValue
                override suspend fun setBoolean(userId: Uuid, key: String, value: Boolean) = Unit
                override fun observeString(userId: Uuid, key: String, defaultValue: String?): Flow<String?> =
                    flowOf(defaultValue)
                override fun observeBoolean(userId: Uuid, key: String, defaultValue: Boolean): Flow<Boolean> =
                    flowOf(defaultValue)
            }
        )
    }
}
