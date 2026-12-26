package org.ensodai.avalonmediacard.plugins.rutube.domain.model

import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import kotlin.uuid.Uuid

@JvmInline
value class RutubeVideoId(val value: String)

@JvmInline
value class RutubeTextValue(val value: String)

@JvmInline
value class RutubeStreamUrl(val value: String)

@JvmInline
value class RutubeAuthorId(val value: String)

@JvmInline
value class RutubeQuery(val value: String)

@JvmInline
value class RutubeDurationFilter(val value: String)

@JvmInline
value class RutubeLanguageCode(val value: String)

@JvmInline
value class RutubeSourceId(val value: String)

@JvmInline
value class RutubeQualityLabel(val value: String)

@JvmInline
value class RutubeIdPrefix(val value: String)

@JvmInline
value class RutubeDateText(val value: String)

sealed interface RutubeOptionalText {
    data class Present(val text: RutubeTextValue) : RutubeOptionalText
    data object Absent : RutubeOptionalText
}

sealed interface RutubeOptionalInt {
    data class Present(val value: Int) : RutubeOptionalInt
    data object Absent : RutubeOptionalInt
}

sealed interface RutubeOptionalAuthorId {
    data class Present(val authorId: RutubeAuthorId) : RutubeOptionalAuthorId
    data object Absent : RutubeOptionalAuthorId
}

sealed interface RutubeOptionalDuration {
    data class Present(val filter: RutubeDurationFilter) : RutubeOptionalDuration
    data object Absent : RutubeOptionalDuration
}

sealed interface RutubeStreamInfoLookup {
    data class Found(val info: RutubeStreamInfo) : RutubeStreamInfoLookup
    data object Missing : RutubeStreamInfoLookup
}

sealed interface RutubeUserOwner {
    data class Identified(val userId: Uuid) : RutubeUserOwner
    data object Anonymous : RutubeUserOwner
}

sealed interface RutubeMetadataLookup {
    data class Loaded(val metadata: MediaMetadata) : RutubeMetadataLookup
    data object Missing : RutubeMetadataLookup
}

sealed interface RutubeUserMovieLookup {
    data class Loaded(val movie: UserMovieItem) : RutubeUserMovieLookup
    data object Missing : RutubeUserMovieLookup
}

sealed interface RutubeEpisodeProgressLookup {
    data class Loaded(val progress: UserEpisodeProgress) : RutubeEpisodeProgressLookup
    data object Missing : RutubeEpisodeProgressLookup
}

sealed interface RutubeSeasonMetadataLookup {
    data class Present(val metadata: SeasonMetadata) : RutubeSeasonMetadataLookup
    data object Absent : RutubeSeasonMetadataLookup
}

/**
 * Domain entity representing a video item discovered via Rutube search.
 */
data class RutubeVideoItem(
    val id: RutubeVideoId,
    val title: RutubeTextValue,
    val durationSeconds: Double,
    val posterUrl: RutubeOptionalText,
    val authorName: RutubeOptionalText,
    val authorId: RutubeOptionalAuthorId
)

/**
 * Domain entity representing stream URLs and qualities for playback.
 */
data class RutubeStreamInfo(
    val videoId: RutubeVideoId,
    val title: RutubeTextValue,
    val masterHlsUrl: RutubeStreamUrl,
    val qualities: List<VideoQuality>
)

/**
 * Domain entity representing an episode mapped to a season and episode number.
 */
data class RutubeMappedEpisode(
    val video: RutubeVideoItem,
    val season: Int,
    val episode: Int
)

sealed interface RutubeMappedEpisodeLookup {
    data class Matched(val episode: RutubeMappedEpisode) : RutubeMappedEpisodeLookup
    data object Unmatched : RutubeMappedEpisodeLookup
}
