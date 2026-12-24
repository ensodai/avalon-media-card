package org.ensodai.avalonmediacard.feature.stats.domain

import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType


internal data class UserMovieStatSnapshot(
    val mediaId: Uuid,
    val mediaType: MediaType,
    val status: MediaStatus,
    val progressSeconds: Long,
    val durationSeconds: Long,
    val userRating: Int?
)

internal data class UserEpisodeStatSnapshot(
    val showMediaId: Uuid,
    val isWatched: Boolean,
    val progressSeconds: Long,
    val durationSeconds: Long,
    val userRating: Int?
)

internal data class WatchActivityEvent(
    val watchedAt: Instant,
    val watchedSeconds: Long,
    val userRating: Int?
)

@JvmInline
internal value class TmdbPersonId(val value: String)

internal data class PersonMediaCredit(
    val personUuid: Uuid,
    val tmdbPersonId: TmdbPersonId,
    val mediaId: Uuid,
    val creditId: Uuid
)
