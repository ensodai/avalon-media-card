package org.ensodai.avalonmediacard.feature.catalog.application

import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.CountryBackfillTarget
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbNotFoundException
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory


/**
 * Одноразовый фоновый воркер дозаполнения стран производства (`media_countries`)
 * для старых TMDB-записей после старта сервера.
 */
@Single
class MediaCountryBackfillWorker(
    private val tmdbRepository: TmdbRepository,
    private val mediaRepository: MediaRepository,
    private val supervisor: BackgroundWorkerSupervisor,
    private val appDispatchers: AppDispatchers
) {
    private companion object {
        const val TV_PREFIX = "tv:"
        const val TMDB_REQUEST_LANGUAGE = "ru"
        val REQUEST_DELAY = 400.milliseconds
    }

    private val logger = LoggerFactory.getLogger(MediaCountryBackfillWorker::class.java)
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = supervisor.launchWorker("MediaCountryBackfillWorker", appDispatchers.pluginIo) {
            try {
                suspendRunCatching {
                    runBackfillPass()
                }.onFailure { e ->
                    logger.error("MediaCountryBackfillWorker failed unexpectedly", e)
                }
            } finally {
                if (currentCoroutineContext()[Job] == job) {
                    job = null
                }
            }
        }
    }

    private suspend fun runBackfillPass() {
        val targets = mediaRepository.getTmdbMediaWithoutCountries()
        if (targets.isEmpty()) {
            logger.info("MediaCountryBackfillWorker: no media items missing production countries.")
            return
        }

        logger.info("MediaCountryBackfillWorker started: {} media items queued for country backfill.", targets.size)

        val processedIds = mutableSetOf<Uuid>()
        var updatedCount = 0
        var emptyCount = 0
        var errorCount = 0

        for (target in targets.asSequence().filter { processedIds.add(it.mediaId) }) {
            if (!currentCoroutineContext().isActive) break

            when (processTarget(target)) {
                BackfillItemResult.UPDATED -> updatedCount++
                BackfillItemResult.EMPTY -> emptyCount++
                BackfillItemResult.ERROR -> errorCount++
            }

            delay(REQUEST_DELAY)
        }

        logger.info(
            "MediaCountryBackfillWorker finished: updated={}, empty={}, errors={}, total={}",
            updatedCount,
            emptyCount,
            errorCount,
            targets.size
        )
    }

    private suspend fun processTarget(target: CountryBackfillTarget): BackfillItemResult {
        val tmdbId = formatTmdbRequestId(target)
        return suspendRunCatching {
            val details = tmdbRepository.getMovieDetails(
                mediaId = tmdbId,
                appendVideos = false,
                language = TMDB_REQUEST_LANGUAGE
            )
            val countries = details?.originCountry?.map { it.value }.orEmpty()
            if (countries.isEmpty()) {
                mediaRepository.markCountriesBackfilled(target.mediaId)
                BackfillItemResult.EMPTY
            } else {
                mediaRepository.saveProductionCountries(target.mediaId, countries)
                BackfillItemResult.UPDATED
            }
        }.getOrElse { e ->
            if (e is TmdbNotFoundException) {
                mediaRepository.markCountriesBackfilled(target.mediaId)
                logger.debug("TMDB resource {} not found (404), marked as backfilled", tmdbId)
                BackfillItemResult.EMPTY
            } else {
                logger.warn("Failed to backfill countries for tmdbId={}: {}", tmdbId, e.message)
                BackfillItemResult.ERROR
            }
        }
    }

    private fun formatTmdbRequestId(target: CountryBackfillTarget): String {
        if (target.mediaType != EntityType.TV || target.externalId.startsWith(TV_PREFIX)) {
            return target.externalId
        }
        return "$TV_PREFIX${target.externalId}"
    }

    fun stop() {
        job?.cancel()
        job = null
        logger.info("MediaCountryBackfillWorker stopped.")
    }

    private enum class BackfillItemResult {
        UPDATED,
        EMPTY,
        ERROR
    }
}
