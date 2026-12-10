package org.ensodai.avalonmediacard.feature.stats.domain

import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.database.UserEpisodeTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.or


/**
 * Единый источник истины (Single Source of Truth) для критерия просмотренного тайтла,
 * эпизода и эффективной длительности просмотра на всём сервере статистики.
 */
internal object WatchedCriteria {
    const val MIN_WATCHED_PROGRESS_SECONDS = 60L

    fun isWatchedUserMovieSql(): Op<Boolean> =
        (UserMovieTable.status eq MediaStatus.COMPLETED) or
            (UserMovieTable.progressSeconds greaterEq MIN_WATCHED_PROGRESS_SECONDS)

    fun isWatchedUserEpisodeSql(): Op<Boolean> =
        (UserEpisodeTable.isWatched eq true) or
            (UserEpisodeTable.progressSeconds greaterEq MIN_WATCHED_PROGRESS_SECONDS)

    fun isMovieConsideredWatched(status: MediaStatus, progressSeconds: Long): Boolean =
        status == MediaStatus.COMPLETED || progressSeconds >= MIN_WATCHED_PROGRESS_SECONDS

    fun effectiveMovieDurationSeconds(
        status: MediaStatus,
        durationSeconds: Long,
        progressSeconds: Long
    ): Long = if (status == MediaStatus.COMPLETED) {
        maxOf(durationSeconds, progressSeconds)
    } else {
        progressSeconds
    }

    fun effectiveEpisodeDurationSeconds(
        isWatched: Boolean,
        durationSeconds: Long,
        progressSeconds: Long
    ): Long = if (isWatched) {
        maxOf(durationSeconds, progressSeconds)
    } else {
        progressSeconds
    }
}
