package org.ensodai.avalonmediacard.feature.catalog.application

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.PersonMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.catalog.domain.FreshnessStatus
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalExpectedEpisodeCount
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalLastUpdatedAt
import org.ensodai.avalonmediacard.feature.catalog.domain.SeasonCacheSnapshot
import org.ensodai.avalonmediacard.feature.catalog.domain.SeasonFreshnessPolicy
import kotlin.time.Clock
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalLanguage
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbLanguageCode
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbMediaId
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbMetadataMapper
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaDiscoverCacheRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbChartsRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

// Реализация внешнего контрактного интерфейса MediaCatalog (17 методов) требует полного набора override-методов
@Suppress("TooManyFunctions")
@Single
class TmdbMediaCatalog(
    private val repository: TmdbRepository,
    private val chartsRepository: TmdbChartsRepository,
    private val mapper: TmdbMetadataMapper,
    private val cacheRepository: MediaRepository,
    private val discoverCache: MediaDiscoverCacheRepository,
    private val freshnessPolicy: SeasonFreshnessPolicy,
    private val supervisor: BackgroundWorkerSupervisor,
    private val appDispatchers: AppDispatchers
) : MediaCatalog {
    private val activeRequests = ConcurrentHashMap<MediaKey, Mutex>()
    private val inFlightRevalidations = ConcurrentHashMap<String, Job>()
    private val logger = LoggerFactory.getLogger(TmdbMediaCatalog::class.java)

    override suspend fun getTrending(page: Int, language: String): List<TmdbMovieDto> =
        fetchCachedCategory("trending_movies", EntityType.MOVIE, page, language) {
            chartsRepository.getTrendingMovies(page, language)
        }

    override suspend fun getTopRated(page: Int, language: String): List<TmdbMovieDto> =
        fetchCachedCategory("top_rated_movies", EntityType.MOVIE, page, language) {
            chartsRepository.getTopRatedMovies(page, language)
        }

    override suspend fun getUpcoming(page: Int, language: String): List<TmdbMovieDto> =
        fetchCachedCategory("upcoming_movies", EntityType.MOVIE, page, language) {
            chartsRepository.getUpcomingMovies(page, language)
        }

    override suspend fun getTrendingShows(page: Int, language: String): List<TmdbMovieDto> =
        fetchCachedCategory("trending_shows", EntityType.TV, page, language) {
            chartsRepository.getTrendingShows(page, language)
        }

    override suspend fun getPopularShows(page: Int, language: String): List<TmdbMovieDto> =
        fetchCachedCategory("popular_shows", EntityType.TV, page, language) {
            chartsRepository.getPopularShows(page, language)
        }

    override suspend fun getTopRatedShows(page: Int, language: String): List<TmdbMovieDto> =
        fetchCachedCategory("top_rated_shows", EntityType.TV, page, language) {
            chartsRepository.getTopRatedShows(page, language)
        }

    override suspend fun getRecommendations(key: MediaKey, page: Int, language: String): List<TmdbMovieDto> {
        val params = mapOf("category" to "recommendations", "media_id" to key.id)
        discoverCache.get(params, key.type, page, language)?.let { return it }
        val tmdbId = formatTmdbMediaId(key)
        val fresh = repository.getRecommendations(tmdbId, page, language)
        if (fresh.isNotEmpty()) discoverCache.put(params, key.type, page, language, results = fresh)
        return fresh
    }

    override suspend fun getSimilar(key: MediaKey, page: Int, language: String): List<TmdbMovieDto> {
        val params = mapOf("category" to "similar", "media_id" to key.id)
        discoverCache.get(params, key.type, page, language)?.let { return it }
        val tmdbId = formatTmdbMediaId(key)
        val fresh = repository.getSimilarMovies(tmdbId, page, language)
        if (fresh.isNotEmpty()) discoverCache.put(params, key.type, page, language, results = fresh)
        return fresh
    }

    override suspend fun searchMedia(query: String, page: Int, language: String): List<TmdbMultiSearchDto> =
        repository.searchMulti(query, page, language)

    override suspend fun discoverMedia(
        genres: List<Int>,
        keywords: List<Int>,
        page: Int,
        isTv: Boolean,
        language: String
    ): List<TmdbMovieDto> {
        val params = buildMap {
            if (genres.isNotEmpty()) put("with_genres", genres.joinToString(","))
            if (keywords.isNotEmpty()) put("with_keywords", keywords.joinToString(","))
        }
        val targetType = if (isTv) EntityType.TV else EntityType.MOVIE
        discoverCache.get(params, targetType, page, language)?.let { return it }
        val fresh = repository.discoverMedia(genres, keywords, page, isTv, language)
        if (fresh.isNotEmpty()) discoverCache.put(params, targetType, page, language, results = fresh)
        return fresh
    }

    override suspend fun discoverMediaByParams(
        params: Map<String, String>,
        targetType: EntityType,
        page: Int,
        language: String
    ): List<TmdbMovieDto> {
        val cached = discoverCache.get(params, targetType, page, language)
        if (cached != null) {
            logger.info("discoverMediaByParams БД-КЭШ-ХИТ для targetType=$targetType, page=$page, lang=$language")
            return cached
        }
        val fresh = repository.discoverMediaByParams(params, targetType, page, language)
        if (fresh.isNotEmpty()) discoverCache.put(params, targetType, page, language, results = fresh)
        return fresh
    }

    override suspend fun getMediaDetails(
        key: MediaKey,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: String
    ): MediaMetadata {
        logger.debug("getMediaDetails called for key={}, lang={}", key, language)
        readCachedMediaMetadata(key, language)?.let { return it }

        val mutex = activeRequests.getOrPut(key) { Mutex() }
        return mutex.withLock {
            cacheRepository.getMetadata("tmdb", key.id, language, key.type.name)
                ?.takeIf { it.rating != null }
                ?.let { return@withLock it }

            val tmdbId = formatTmdbMediaId(key)
            val details = repository.getMovieDetails(tmdbId, requireVideos, language)
                ?: throw NoSuchElementException("Медиа не найдено в TMDB: $tmdbId")
            val metadata = mapper.mapMediaDetails(
                mediaId = TmdbMediaId(key.id),
                movie = details,
                recs = emptyList(),
                similar = emptyList(),
                language = OptionalLanguage.Explicit(TmdbLanguageCode(language))
            )
            enqueueMetadataPersistence(key, metadata, language)
            metadata
        }.also {
            activeRequests.remove(key)
        }
    }

    override suspend fun getMediaDetailsBatch(
        keys: List<MediaKey>,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: String
    ): Map<MediaKey, MediaMetadata> {
        if (keys.isEmpty()) return emptyMap()
        val result = mutableMapOf<MediaKey, MediaMetadata>()
        val dbCachedBatch = try {
            cacheRepository.getMetadataBatchByTypedIds(
                catalogId = "tmdb",
                typedIds = keys.map { it.id to it.type.name }.distinct(),
                language = language
            )
        } catch (e: Exception) {
            logger.error("Ошибка при пакетном чтении кэша БД", e)
            emptyMap()
        }
        for (key in keys) {
            val cached = dbCachedBatch[key.id to key.type.name]
            if (cached != null && cached.rating != null) {
                result[key] = cached
            }
        }
        val missingKeys = keys.filter { !result.containsKey(it) }
        if (missingKeys.isNotEmpty()) {
            logger.info(
                "getMediaDetailsBatch: {} найдено в БД, {} отсутствует. Запрашиваем TMDB...",
                result.size,
                missingKeys.size
            )
            missingKeys.forEach { key ->
                runFetchMissingDetails(key, requireSeasons, requireVideos, language)?.let { result[key] = it }
            }
        }
        return result
    }

    override suspend fun getPersonDetails(key: MediaKey, language: String): PersonMetadata {
        val person = repository.getPersonDetails(key.id, language)
            ?: throw NoSuchElementException("Актер не найден в TMDB: ${key.id}")
        return mapper.mapPersonDetails(person)
    }

    override suspend fun getSeasonDetails(
        key: MediaKey,
        seasonNumber: Int,
        language: String
    ): List<EpisodeItem> {
        val cached = cacheRepository.getSeasonDetails("tmdb", key.id, language, seasonNumber)
        val snapshot = if (cached == null) {
            SeasonCacheSnapshot.Empty
        } else {
            SeasonCacheSnapshot.Cached(
                episodes = cached.episodes,
                lastUpdatedAt = cached.updatedAt?.let(OptionalLastUpdatedAt::At) ?: OptionalLastUpdatedAt.Never,
                expectedEpisodeCount = cached.expectedCount?.let(OptionalExpectedEpisodeCount::Known)
                    ?: OptionalExpectedEpisodeCount.Unknown
            )
        }
        val status = freshnessPolicy.evaluate(snapshot, Clock.System.now())
        return when (status) {
            FreshnessStatus.FRESH -> cached?.episodes.orEmpty()
            FreshnessStatus.STALE_REVALIDATE -> {
                logger.info(
                    "getSeasonDetails SWR hit for key={}, season={}, lang={} - фоновая ревалидация",
                    key,
                    seasonNumber,
                    language
                )
                revalidateSeasonInBackground(key, seasonNumber, language)
                cached?.episodes.orEmpty()
            }
            FreshnessStatus.EXPIRED -> {
                logger.info(
                    "getSeasonDetails cache miss/expired for key={}, season={}, lang={} - синхронная загрузка",
                    key,
                    seasonNumber,
                    language
                )
                fetchAndCacheSeasonDetails(key, seasonNumber, language)
            }
        }
    }

    private suspend inline fun fetchCachedCategory(
        category: String,
        entityType: EntityType,
        page: Int,
        language: String,
        crossinline fetcher: suspend () -> List<TmdbMovieDto>
    ): List<TmdbMovieDto> {
        val params = mapOf("category" to category)
        discoverCache.get(params, entityType, page, language)?.let { return it }
        val fresh = fetcher()
        if (fresh.isNotEmpty()) discoverCache.put(params, entityType, page, language, results = fresh)
        return fresh
    }

    private fun formatTmdbMediaId(key: MediaKey): String =
        if (key.type == EntityType.TV && !key.id.startsWith("tv:")) "tv:${key.id}" else key.id

    private suspend fun readCachedMediaMetadata(key: MediaKey, language: String): MediaMetadata? {
        return try {
            val dbCached = cacheRepository.getMetadata("tmdb", key.id, language, key.type.name)
            if (dbCached != null && dbCached.rating != null) {
                logger.info("getMediaDetails БД-КЭШ-ХИТ для key=$key, lang=$language")
                dbCached
            } else {
                null
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logger.error("Ошибка при чтении кэша БД для key=$key", e)
            null
        }
    }

    private suspend fun runFetchMissingDetails(
        key: MediaKey,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: String
    ): MediaMetadata? {
        return try {
            getMediaDetails(key, requireSeasons, requireVideos, language)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Ошибка при получении отсутствующих медиа key=$key", e)
            null
        }
    }

    private fun enqueueMetadataPersistence(key: MediaKey, metadata: MediaMetadata, language: String) {
        supervisor.scope.launch(appDispatchers.pluginIo) {
            try {
                cacheRepository.upsertMetadata(
                    catalogId = "tmdb",
                    externalId = key.id,
                    mediaType = key.type.name,
                    metadata = metadata,
                    language = language
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Ошибка сохранения кэша метаданных key={}", key, e)
            }
        }
    }

    private fun revalidateSeasonInBackground(key: MediaKey, seasonNumber: Int, language: String) {
        val requestKey = "${key.provider}:${key.type}:${key.id}:$seasonNumber:$language"
        if (inFlightRevalidations[requestKey]?.isActive == true) return

        val job = supervisor.scope.launch(appDispatchers.pluginIo) {
            try {
                val _ = fetchAndCacheSeasonDetails(key, seasonNumber, language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Ошибка фоновой ревалидации сезона key=$key, season=$seasonNumber", e)
            } finally {
                inFlightRevalidations.remove(requestKey)
            }
        }
        inFlightRevalidations[requestKey] = job
    }

    private suspend fun fetchAndCacheSeasonDetails(
        key: MediaKey,
        seasonNumber: Int,
        language: String
    ): List<EpisodeItem> {
        val tmdbId = formatTmdbMediaId(key)
        val seasonDetail = repository.getSeasonDetails(tmdbId, seasonNumber, language) ?: return emptyList()
        val mapped = mapper.mapSeasonDetails(seasonDetail)
        try {
            cacheRepository.upsertSeasonDetails("tmdb", key.id, language, seasonNumber, mapped)
        } catch (e: Exception) {
            logger.error("Ошибка сохранения кэша сезона key=$key, season=$seasonNumber", e)
        }
        return mapped
    }
}
