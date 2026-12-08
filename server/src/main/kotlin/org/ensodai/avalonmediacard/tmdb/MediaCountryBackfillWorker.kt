package org.ensodai.avalonmediacard.tmdb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.repository.CountryBackfillTarget
import org.ensodai.avalonmediacard.repository.MediaRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

/**
 * Одноразовый фоновый воркер дозаполнения стран производства (`media_countries`)
 * для старых TMDB-записей после старта сервера.
 */
@Single
class MediaCountryBackfillWorker(
    private val tmdbRepository: TmdbRepository,
    private val mediaRepository: MediaRepository
) {
    private companion object {
        const val TV_PREFIX = "tv:"
        const val TMDB_REQUEST_LANGUAGE = "ru"
        val REQUEST_DELAY = 400.milliseconds
    }

    private val logger = LoggerFactory.getLogger(MediaCountryBackfillWorker::class.java)
    private var scope: CoroutineScope? = null
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        val workerScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope = workerScope
        job = workerScope.launch {
            try {
                runBackfillPass()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("MediaCountryBackfillWorker failed unexpectedly", e)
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

        for (target in targets) {
            if (!currentCoroutineContext().isActive) break
            if (!processedIds.add(target.mediaId)) continue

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
        return try {
            val details = tmdbRepository.getMovieDetails(
                mediaId = tmdbId,
                appendVideos = false,
                language = TMDB_REQUEST_LANGUAGE
            )
            val countries = details?.originCountry.orEmpty()
            if (countries.isEmpty()) {
                BackfillItemResult.EMPTY
            } else {
                mediaRepository.saveProductionCountries(target.mediaId, countries)
                BackfillItemResult.UPDATED
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.warn("Failed to backfill countries for tmdbId={}: {}", tmdbId, e.message)
            BackfillItemResult.ERROR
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
        scope?.cancel()
        scope = null
        logger.info("MediaCountryBackfillWorker stopped.")
    }

    private enum class BackfillItemResult {
        UPDATED,
        EMPTY,
        ERROR
    }
}
