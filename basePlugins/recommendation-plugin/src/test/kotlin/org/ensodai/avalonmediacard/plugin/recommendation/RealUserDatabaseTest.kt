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
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.DashboardGenerator
import org.junit.Test
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class RealUserDatabaseTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val rawVectorJson = buildString {
        append("""{"genreWeights":{"18":0.9999959,"27":0.1923,"9648":0.1233,"10759":0.9999,"10765":0.9999},""")
        append(""""directorWeights":{"3688382":0.9965,"489":0.8776,"28741":0.9252},""")
        append(""""actorWeights":{"1512452":0.9358,"2391":1.0,"29446":0.9999},""")
        append(""""eraWeights":{"1990s":0.99999},""")
        append(""""recentWatchedIds":["1083381","71365","580"],""")
        append(""""sessionBingeVector":{"28":0.8,"16":0.8,"878":1.0}}""")
    }

    @Test
    fun `test Visual Dashboard Generation for Realistic User Profile`() = runBlocking {
        val realVector = json.decodeFromString(AffinityVector.serializer(), rawVectorJson)
        val sections = DashboardGenerator(createRealUserContext()).generate(realVector)
        println("Genres=${realVector.genreWeights.size}, Sections=${sections.size}")
        sections.forEachIndexed { i, section ->
            println("[#${i + 1}] [${section.type}] \"${section.title}\" (score=${section.weight})")
        }
    }

    private fun createRealUserContext(): PluginContext = PluginContext(
        pluginDir = ".",
        logger = DefaultPluginLogger("RealUserDbTest"),
        httpClient = HttpClient(MockEngine { respondOk("") }),
        catalog = FileSystemMediaCatalog(json),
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
            override suspend fun getCustomListsWithStatus(userId: Uuid, mediaKey: MediaKey): List<CustomListStatus> =
                emptyList()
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
            override suspend fun saveBinding(userId: Uuid, mediaId: String, sourceType: String, sourceId: String) = Unit
            override suspend fun deleteBinding(userId: Uuid, mediaId: String, sourceType: String) = Unit
        },
        recommendations = object : RecommendationEngineRegistrar {
            override fun registerEngine(engine: RecommendationEngine) = Unit
            override fun unregisterEngine() = Unit
        },
        telemetry = object : TelemetryProvider {
            override suspend fun getUserEvents(userId: Uuid, limit: Int): List<TelemetryEvent> = emptyList()
        },
        affinityStore = object : AffinityVectorStore {
            override val vectorUpdates: Flow<Uuid> = emptyFlow()
            override suspend fun getVector(userId: Uuid): AffinityVector? = null
            override suspend fun saveVector(userId: Uuid, vector: AffinityVector, eventCount: Int) = Unit
            override suspend fun getPendingUsers(limit: Int): List<Uuid> = emptyList()
            override suspend fun getUserEventCount(userId: Uuid): Int = 0
            override suspend fun getCachedEventCount(userId: Uuid): Int? = null
        },
        genreDictionary = object : GenreDictionaryProvider {
            override suspend fun getLocalizedGenres(language: String): Map<String, String> = mapOf(
                "878" to "Фантастика",
                "10765" to "Sci-Fi & Фэнтези",
                "10759" to "Боевик & Приключения",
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
            override suspend fun getBoolean(userId: Uuid, key: String, defaultValue: Boolean): Boolean = defaultValue
            override suspend fun setBoolean(userId: Uuid, key: String, value: Boolean) = Unit
            override fun observeString(userId: Uuid, key: String, defaultValue: String?): Flow<String?> =
                flowOf(defaultValue)
            override fun observeBoolean(userId: Uuid, key: String, defaultValue: Boolean): Flow<Boolean> =
                flowOf(defaultValue)
        }
    )
}
