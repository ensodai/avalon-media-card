package org.ensodai.avalonmediacard.plugins.rutube

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.model.TelemetryEvent
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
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
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.contract.plugins.SourceMappingProvider
import org.ensodai.avalonmediacard.contract.plugins.TelemetryProvider
import org.ensodai.avalonmediacard.contract.plugins.TorrentMapping
import org.ensodai.avalonmediacard.contract.plugins.TorrentMappingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.contract.plugins.UserPluginSettings
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.rutube.data.network.RutubeApiClient
import org.ensodai.avalonmediacard.plugins.rutube.data.repository.RutubeRepositoryImpl
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalDuration
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalInt
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.usecase.SearchRutubeStreamsUseCase
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

private const val REQUEST_TIMEOUT_MS = 30_000L
private const val CONNECT_TIMEOUT_MS = 15_000L
private const val MIN_DURATION_SECONDS = 300.0
private const val LOST_WORLD_SEASONS = 3
private const val RUNTIME_MINUTES = 45
private const val MAX_PREVIEW_AUTHORS = 5
private const val MAX_PREVIEW_VIDEOS = 15

class RutubeIntegrationTest {

    private val testLogger = DefaultPluginLogger("Rutube Test")

    @Ignore
    @Test
    fun testDiagnosticSilo() = runBlocking {
        val client = createTimeoutHttpClient()
        val apiClient = RutubeApiClient(client, testLogger)
        val matcher = EpisodeMatcher()

        for (q in listOf("Укрытие 1 сезон", "Укрытие сериал", "Silo season 1")) {
            val results = apiClient.searchVideos(query = q, duration = "long", limit = 50)
            val authorGroups = results.groupBy { it.author?.name ?: "Unknown" }
            println("\n--- Query '$q' -> ${results.size} videos, ${authorGroups.size} authors ---")
            authorGroups.entries
                .sortedByDescending { it.value.size }
                .take(MAX_PREVIEW_AUTHORS)
                .forEach { (author, vids) ->
                    println("  Channel '$author' (ID: ${vids.first().author?.id}): ${vids.size} videos")
                    vids.take(3).forEach { v ->
                        println("     -> '${v.title}' (parsed: ${matcher.parse("Укрытие", v.title)})")
                    }
                }
            val found = collectSeasonEpisodes(results, matcher, "Укрытие", season = 1)
            println("Season 1 unique episodes across authors: $found")
        }

        val channelVids = apiClient.getAuthorVideos(authorId = "34835052", limit = 100, maxPages = 1)
        val s1Eps = collectSeasonEpisodes(channelVids, matcher, "Укрытие", season = 1)
        println("Channel 34835052 season 1 episodes: $s1Eps")
        client.close()
    }

    @Ignore
    @Test
    fun testSearchSeasonPlusChannelName() = runBlocking {
        val client = createTimeoutHttpClient()
        val apiClient = RutubeApiClient(client, testLogger)
        val matcher = EpisodeMatcher()
        val testCases = listOf(
            "Укрытие 1 сезон Фильмач" to "Укрытие",
            "Укрытие 1 сезон Сериал Укрытие" to "Укрытие",
            "Укрытие 1 сезон Apple TV+" to "Укрытие",
            "Звездный путь глубокий космос 9 1 сезон Дальний космос 9" to "Звездный путь глубокий космос 9",
            "Звездный путь глубокий космос 9 2 сезон Дальний космос 9" to "Звездный путь глубокий космос 9"
        )
        for ((query, titleKey) in testCases) {
            val results = apiClient.searchVideos(query = query, duration = "long", limit = 50)
            results.groupBy { it.author?.name ?: "Unknown" }.forEach { (author, vids) ->
                val eps = vids.flatMapTo(mutableSetOf()) { v ->
                    (matcher.parse(titleKey, v.title) as? MappingResult.Success)?.episodes.orEmpty()
                }
                println("  Channel '$author': ${vids.size} videos -> episodes: ${eps.sorted()}")
            }
        }
        client.close()
    }

    @Ignore
    @Test
    fun testSearchTheLostWorld() = runBlocking {
        val client = createTimeoutHttpClient()
        val apiClient = RutubeApiClient(client, testLogger)
        val queries = listOf(
            "Затерянный мир",
            "Затерянный мир сериал",
            "Затерянный мир 1 сезон",
            "Затерянный мир 2 сезон",
            "Затерянный мир 3 сезон"
        )
        for (q in queries) {
            val results = apiClient.searchVideos(q)
            println("--- Query: '$q' -> ${results.size} videos ---")
            results.take(MAX_PREVIEW_VIDEOS).forEachIndexed { idx, r ->
                println("  [$idx] id=${r.id}, dur=${r.duration}s, author='${r.author?.name}', title='${r.title}'")
            }
        }
        client.close()
    }

    @Test
    fun testEpisodeMatcherOnRutubeTitles() {
        val matcher = EpisodeMatcher()
        val titles = listOf(
            "Сериал Затерянный мир / The Lost World Сезон 1 серия 2. Сели на мель",
            "Сериал Затерянный мир / The Lost World Сезон 2 серия 8. Узник",
            "Сериал Затерянный мир / The Lost World Сезон 3 серия 8. Бесплодная победа"
        )
        for (t in titles) {
            val res = matcher.parse("Затерянный мир", t)
            println("Title: '$t' -> Matcher Result: $res")
        }
    }

    @Ignore
    @Test
    fun testSeasonDiscoveryForLostWorld() = runBlocking {
        val client = createTimeoutHttpClient()
        val repo = RutubeRepositoryImpl(RutubeApiClient(client, testLogger))
        val matcher = EpisodeMatcher()
        val mainTitle = "Затерянный мир"
        val queries = (1..LOST_WORLD_SEASONS).map { "$mainTitle $it сезон" } +
            listOf("$mainTitle сериал", mainTitle)
        val discovered = discoverUniqueVideos(repo, queries)
        val parsed = discovered.mapNotNull { v ->
            val match = matcher.parse(mainTitle, v.title.value) as? MappingResult.Success
            val s = match?.seasons?.firstOrNull()
            val e = match?.episodes?.firstOrNull()
            if (s != null && e != null) Triple(s, e, v) else null
        }
        parsed.groupBy { it.first }.toSortedMap().forEach { (season, eps) ->
            println("=== Season $season: ${eps.size} items (${eps.distinctBy { it.second }.size} unique) ===")
        }
        client.close()
    }

    @Test
    fun testEpisodeMatcherEdgeCases() {
        val matcher = EpisodeMatcher()
        val testCases = listOf(
            "Сериал Затерянный мир / The Lost World Сезон 1 серия 1 Приключения начинаются" to (1 to 1),
            "Затерянный мир Сезон 1серия 3. Больше, чем люди" to (1 to 3),
            "Затерянный мир 1 сезон, 7 серия" to (1 to 7),
            "Затерянный мир 1 сезон 7.серия" to (1 to 7),
            "Затерянный мир 01х05 (Cyrillic x)" to (1 to 5),
            "Затерянный мир 1x05 (Latin x)" to (1 to 5),
            "Затерянный мир (1 сезон) [01-22 из 22]" to (1 to 1),
            "Затерянный мир 2 сезон 1-2 серии" to (2 to 1),
            "Затерянный мир s02e05" to (2 to 5),
            "Затерянный мир S2 E5" to (2 to 5),
            "Затерянный мир - Сезон 1 (Серия 4)" to (1 to 4),
            "Затерянный мир Серия 5 (2 сезон)" to (2 to 5),
            "Сериал Затерянный мир / The Lost World Сезон 1 сериал 18. Неотъемлемое право" to (1 to 18),
            "Сериал Частилище 1 сезон 5 серия" to (1 to 5),
            "Сериал Человек 2 сезон 3 серия" to (2 to 3),
            "Затерянный мир 3 сезон [05/22]" to (3 to 5)
        )
        for ((title, expected) in testCases) {
            val result = matcher.parse("Затерянный мир", title)
            println("CASE: '$title' -> RESULT: $result (Expected S${expected.first}E${expected.second})")
        }
    }

    @Ignore
    @Test
    fun testEndToEndGroupingForLostWorld() = runBlocking {
        val client = HttpClient(CIO)
        val repo = RutubeRepositoryImpl(RutubeApiClient(client, testLogger))
        val matcher = EpisodeMatcher()
        val mainTitle = "Затерянный мир"
        val queries = (1..LOST_WORLD_SEASONS).flatMap {
            listOf("Сериал $mainTitle $it сезон", "$mainTitle $it сезон", "The Lost World Season $it")
        } + listOf("Сериал $mainTitle", "$mainTitle сериал", mainTitle, "The Lost World")
        val videos = discoverUniqueVideos(repo, queries)
        val parsed = videos.mapNotNull { item ->
            val match = matcher.parse(mainTitle, item.title.value) as? MappingResult.Success
            val e = match?.episodes?.firstOrNull()
            val s = match?.seasons?.firstOrNull() ?: 1
            if (e != null) Triple(s, e, item) else null
        }
        parsed.groupBy {
            it.first to ((it.third.authorName as? RutubeOptionalText.Present)?.text?.value ?: "Rutube")
        }.forEach { (key, list) ->
            println("  -> $mainTitle • S${key.first} (${list.distinctBy { it.second }.size} eps) | ${key.second}")
        }
        client.close()
    }

    @Ignore
    @Test
    fun testAdaptiveSearchUseCaseWithGapAnalysis() = runBlocking {
        val client = HttpClient(CIO)
        val repo = RutubeRepositoryImpl(RutubeApiClient(client, testLogger))
        val catalog = createStubCatalog(
            MediaMetadata(
                title = "Затерянный мир",
                originalTitle = "The Lost World",
                numberOfSeasons = LOST_WORLD_SEASONS,
                runtime = RUNTIME_MINUTES,
                seasons = listOf(
                    SeasonMetadata(id = "s1", seasonNumber = 1, name = "Season 1", episodeCount = 22),
                    SeasonMetadata(id = "s2", seasonNumber = 2, name = "Season 2", episodeCount = 22),
                    SeasonMetadata(id = "s3", seasonNumber = 3, name = "Season 3", episodeCount = 22)
                )
            )
        )
        val useCase = SearchRutubeStreamsUseCase(createTestContext(catalog, testLogger), repo)
        val streams = useCase.execute(
            key = MediaKey(provider = MediaProvider.Tmdb, type = EntityType.TV, id = "100"),
            season = RutubeOptionalInt.Absent,
            episode = RutubeOptionalInt.Absent
        )
        assertTrue(streams.isNotEmpty(), "Adaptive search should emit streams for The Lost World")
        client.close()
    }

    @Ignore
    @Test
    fun testDiagnosticSearchStarTrekDeepSpaceNine() = runBlocking {
        val client = createTimeoutHttpClient()
        val repo = RutubeRepositoryImpl(RutubeApiClient(client, testLogger))
        val seasons = listOf(20, 26, 26, 26, 26, 26, 26).mapIndexed { index, count ->
            val num = index + 1
            SeasonMetadata(id = "s$num", seasonNumber = num, name = "Season $num", episodeCount = count)
        }
        val catalog = createStubCatalog(
            MediaMetadata(
                title = "Звёздный путь: Глубокий космос 9",
                originalTitle = "Star Trek: Deep Space Nine",
                numberOfSeasons = seasons.size,
                runtime = RUNTIME_MINUTES,
                seasons = seasons
            )
        )
        val useCase = SearchRutubeStreamsUseCase(createTestContext(catalog, testLogger), repo)
        val streams = useCase.execute(
            key = MediaKey(provider = MediaProvider.Tmdb, type = EntityType.TV, id = "580"),
            season = RutubeOptionalInt.Absent,
            episode = RutubeOptionalInt.Absent
        )
        println("DS9 emitted ${streams.size} streams")
        client.close()
    }

    @Ignore
    @Test
    fun testDiagnosticVisitors() = runBlocking {
        val client = createTimeoutHttpClient()
        val apiClient = RutubeApiClient(client, testLogger)
        val repo = RutubeRepositoryImpl(apiClient)
        val catalog = createStubCatalog(
            MediaMetadata(
                title = "Визитеры",
                originalTitle = "V",
                numberOfSeasons = 2,
                runtime = RUNTIME_MINUTES,
                seasons = listOf(
                    SeasonMetadata(id = "s1", seasonNumber = 1, name = "Season 1", episodeCount = 12),
                    SeasonMetadata(id = "s2", seasonNumber = 2, name = "Season 2", episodeCount = 10)
                )
            )
        )
        val mockContext = createTestContext(catalog, testLogger)
        val useCase = SearchRutubeStreamsUseCase(mockContext, repo)
        val key = MediaKey(provider = MediaProvider.Tmdb, type = EntityType.TV, id = "4364")
        val streamsS1 = useCase.execute(
            key = key,
            season = RutubeOptionalInt.Present(1),
            episode = RutubeOptionalInt.Absent
        )
        val streamsS2 = useCase.execute(
            key = key,
            season = RutubeOptionalInt.Present(2),
            episode = RutubeOptionalInt.Absent
        )
        println("Visitors streams: S1=${streamsS1.size}, S2=${streamsS2.size}")
        client.close()
    }
}

private fun createTimeoutHttpClient(): HttpClient = HttpClient(CIO) {
    install(HttpTimeout) {
        requestTimeoutMillis = REQUEST_TIMEOUT_MS
        connectTimeoutMillis = CONNECT_TIMEOUT_MS
        socketTimeoutMillis = REQUEST_TIMEOUT_MS
    }
}

private fun collectSeasonEpisodes(
    videos: List<org.ensodai.avalonmediacard.plugins.rutube.data.network.dto.RutubeVideoDto>,
    matcher: EpisodeMatcher,
    titleKey: String,
    season: Int
): List<Int> {
    val found = mutableSetOf<Int>()
    for (v in videos) {
        val m = matcher.parse(titleKey, v.title)
        if (m is MappingResult.Success && (season in m.seasons || m.seasons.isEmpty())) {
            found.addAll(m.episodes)
        }
    }
    return found.sorted()
}

private suspend fun discoverUniqueVideos(
    repo: RutubeRepositoryImpl,
    queries: List<String>
): List<RutubeVideoItem> {
    val discovered = mutableListOf<RutubeVideoItem>()
    val seenIds = mutableSetOf<RutubeVideoId>()
    for (q in queries.distinct()) {
        for (v in repo.searchVideos(RutubeQuery(q), RutubeOptionalDuration.Absent, limit = 50, page = 1)) {
            if (seenIds.add(v.id) && v.durationSeconds >= MIN_DURATION_SECONDS) {
                discovered.add(v)
            }
        }
    }
    return discovered
}

private fun createStubCatalog(metadata: MediaMetadata): MediaCatalog = object : MediaCatalog {
    override suspend fun getTrending(page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getTopRated(page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getUpcoming(page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getTrendingShows(page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getPopularShows(page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getTopRatedShows(page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getRecommendations(key: MediaKey, page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun getSimilar(key: MediaKey, page: Int, language: String) = emptyList<TmdbMovieDto>()
    override suspend fun searchMedia(query: String, page: Int, language: String) = emptyList<TmdbMultiSearchDto>()
    override suspend fun getMediaDetails(
        key: MediaKey,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: String
    ): MediaMetadata = metadata
    override suspend fun getMediaDetailsBatch(
        keys: List<MediaKey>,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: String
    ) = emptyMap<MediaKey, MediaMetadata>()
    override suspend fun getPersonDetails(key: MediaKey, language: String) = error("Not needed")
    override suspend fun getSeasonDetails(key: MediaKey, seasonNumber: Int, language: String) =
        emptyList<EpisodeItem>()
    override suspend fun discoverMedia(
        genres: List<Int>,
        keywords: List<Int>,
        page: Int,
        isTv: Boolean,
        language: String
    ) = emptyList<TmdbMovieDto>()
    override suspend fun discoverMediaByParams(
        params: Map<String, String>,
        targetType: EntityType,
        page: Int,
        language: String
    ) = emptyList<TmdbMovieDto>()
}

private fun createTestContext(catalog: MediaCatalog, logger: DefaultPluginLogger): PluginContext = PluginContext(
    pluginDir = ".",
    logger = logger,
    httpClient = HttpClient(CIO),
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
    sourceMappings = object : SourceMappingProvider {
        val list = mutableListOf<SourceMapping>()
        override suspend fun getMappingsBySourceId(sourceId: String) = list.filter { it.sourceId == sourceId }
        override suspend fun getMappingsByMediaId(mediaId: String) = list.filter { it.mediaId == mediaId }
        override suspend fun getMappings(mediaId: String, sourceId: String) =
            list.filter { it.mediaId == mediaId && it.sourceId == sourceId }
        override suspend fun saveMapping(mapping: SourceMapping): SourceMapping {
            list.removeIf { it.sourceId == mapping.sourceId && it.itemKey == mapping.itemKey }
            list.add(mapping)
            return mapping
        }
        override suspend fun saveMappingsBatch(mappings: List<SourceMapping>) = mappings.forEach { saveMapping(it) }
        override suspend fun clearMappingsByMediaId(mediaId: String) {
            list.removeIf { it.mediaId == mediaId }
        }
        override suspend fun clearMappingsBySourceId(sourceId: String) {
            list.removeIf { it.sourceId == sourceId }
        }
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
        ): TorrentMapping = error("stub")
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
        override suspend fun getLocalizedGenres(language: String): Map<String, String> = emptyMap()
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
