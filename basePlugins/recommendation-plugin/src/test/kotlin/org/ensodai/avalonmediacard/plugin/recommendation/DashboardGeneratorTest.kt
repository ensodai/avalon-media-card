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
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class DashboardGeneratorTest {

    private fun createMockPluginContext(): PluginContext = PluginContext(
        pluginDir = ".",
        logger = DefaultPluginLogger("DashboardTest"),
        httpClient = HttpClient(MockEngine { respondOk("") }),
        catalog = FileSystemMediaCatalog(Json { ignoreUnknownKeys = true }, "."),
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
            override suspend fun getLocalizedGenres(language: String): Map<String, String> =
                mapOf("878" to "Фантастика", "28" to "Боевик", "16" to "Мультфильм")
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

    @Test
    fun `test DashboardGenerator transforms AffinityVector to DynamicSections correctly`() = runBlocking {
        val generator = DashboardGenerator(createMockPluginContext())
        val vector = AffinityVector(
            genreWeights = mapOf("878" to 0.9, "28" to 0.8),
            moodWeights = mapOf("adrenaline" to 0.95),
            sessionBingeVector = mapOf("878" to 1.0)
        )

        val sections = generator.generate(vector)
        assertTrue(sections.isNotEmpty(), "DashboardGenerator should generate at least one section")

        val bingeSection = sections.firstOrNull { it.id.startsWith("exploit_current_obsession", ignoreCase = true) }
        assertTrue(bingeSection != null, "Should include ExploitCurrentObsession blueprint based on sessionBingeVector")
        assertTrue(
            bingeSection.title.contains("Фантастика") || bingeSection.title.contains("одержимость"),
            "Title should contain localized genre name 'Фантастика', but was: ${bingeSection.title}"
        )
        assertTrue(sections.size <= 20, "Should not exceed max sections limit (usually around 10-15)")
    }
}
