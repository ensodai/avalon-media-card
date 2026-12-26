package org.ensodai.avalonmediacard.plugins.lampac.domain.model

import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import kotlin.uuid.Uuid

@Serializable
@JvmInline
value class LampacText(val value: String)

@Serializable
@JvmInline
value class LampacId(val value: String)

@Serializable
@JvmInline
value class LampacUrl(val value: String)

@Serializable
@JvmInline
value class LampacBalancerId(val value: String)

@Serializable
@JvmInline
value class LampacSourceId(val value: String)

@Serializable
@JvmInline
value class LampacImdbId(val value: String)

@Serializable
@JvmInline
value class LampacTranslationId(val value: String)

@Serializable
@JvmInline
value class LampacLanguageCode(val value: String)

@Serializable
@JvmInline
value class LampacMagnetUri(val value: String)

@Serializable
sealed interface LampacOptionalText {
    @Serializable
    data class Present(val text: LampacText) : LampacOptionalText
    @Serializable
    data object Absent : LampacOptionalText
}

@Serializable
sealed interface LampacOptionalInt {
    @Serializable
    data class Present(val value: Int) : LampacOptionalInt
    @Serializable
    data object Absent : LampacOptionalInt
}

@Serializable
sealed interface LampacOptionalLong {
    @Serializable
    data class Present(val value: Long) : LampacOptionalLong
    @Serializable
    data object Absent : LampacOptionalLong
}

@Serializable
sealed interface LampacOptionalId {
    @Serializable
    data class Present(val id: LampacId) : LampacOptionalId
    @Serializable
    data object Absent : LampacOptionalId
}

@Serializable
sealed interface LampacOptionalImdbId {
    @Serializable
    data class Present(val imdbId: LampacImdbId) : LampacOptionalImdbId
    @Serializable
    data object Absent : LampacOptionalImdbId
}

@Serializable
sealed interface LampacOptionalTranslationId {
    @Serializable
    data class Present(val translationId: LampacTranslationId) : LampacOptionalTranslationId
    @Serializable
    data object Absent : LampacOptionalTranslationId
}

@Serializable
sealed interface LampacOptionalLanguage {
    @Serializable
    data class Present(val language: LampacLanguageCode) : LampacOptionalLanguage
    @Serializable
    data object Absent : LampacOptionalLanguage
}

@Serializable
sealed interface LampacOptionalMagnetUri {
    @Serializable
    data class Present(val uri: LampacMagnetUri) : LampacOptionalMagnetUri
    @Serializable
    data object Absent : LampacOptionalMagnetUri
}

sealed interface LampacUserOwner {
    data class Identified(val userId: Uuid) : LampacUserOwner
    data object Anonymous : LampacUserOwner
}

sealed interface LampacMetadataLookup {
    data class Loaded(val metadata: MediaMetadata) : LampacMetadataLookup
    data object Missing : LampacMetadataLookup
}

sealed interface LampacUserMovieLookup {
    data class Loaded(val movie: UserMovieItem) : LampacUserMovieLookup
    data object Missing : LampacUserMovieLookup
}

sealed interface LampacEpisodeItemLookup {
    data class Found(val item: EpisodeItem) : LampacEpisodeItemLookup
    data object Missing : LampacEpisodeItemLookup
}

sealed interface LampacEpisodeProgressLookup {
    data class Found(val progress: UserEpisodeProgress) : LampacEpisodeProgressLookup
    data object Missing : LampacEpisodeProgressLookup
}

sealed interface LampacStreamInfoLookup {
    data class Found(val info: LampacStreamInfo) : LampacStreamInfoLookup
    data object Missing : LampacStreamInfoLookup
}

/**
 * Domain entity representing an available balancer provider.
 */
data class LampacBalancer(
    val id: LampacBalancerId,
    val name: LampacText,
    val endpointUrl: LampacUrl
)

/**
 * Domain voiceover / studio translation model.
 */
data class LampacVoice(
    val id: LampacId,
    val name: LampacText,
    val isActive: Boolean
)

/**
 * Domain season descriptor for series.
 */
data class LampacSeason(
    val seasonNumber: Int,
    val name: LampacText,
    val url: LampacUrl,
    val voices: List<LampacVoice>,
    val maxQuality: LampacOptionalText
)

data class LampacEpisodePosition(
    val seasonNumber: Int,
    val episodeNumber: Int
)

data class LampacEpisodeText(
    val name: LampacText,
    val title: LampacText,
    val url: LampacUrl,
    val translation: LampacOptionalText
)

data class LampacEpisodeMedia(
    val qualities: List<VideoQuality>,
    val subtitles: List<SubtitleTrack>,
    val voices: List<LampacVoice>
)

/**
 * Domain episode descriptor for series.
 */
data class LampacEpisode(
    val position: LampacEpisodePosition,
    val text: LampacEpisodeText,
    val media: LampacEpisodeMedia
)

@Serializable
data class LampacDescriptorIds(
    val externalId: LampacOptionalId,
    val tmdbId: LampacOptionalLong,
    val imdbId: LampacOptionalImdbId,
    val kinopoiskId: LampacOptionalLong
)

@Serializable
data class LampacDescriptorTitles(
    val title: LampacOptionalText,
    val originalTitle: LampacOptionalText,
    val year: LampacOptionalInt
)

@Serializable
data class LampacDescriptorEpisode(
    val season: LampacOptionalInt,
    val episode: LampacOptionalInt,
    val translationId: LampacOptionalTranslationId
)

@Serializable
data class LampacDescriptorFlags(
    val isSerial: Boolean,
    val isTorrent: Boolean,
    val magnetUri: LampacOptionalMagnetUri
)

/**
 * Canonical source descriptor stored in database for JIT stream resolution.
 */
@Serializable
data class LampacSourceDescriptor(
    val balancer: LampacBalancerId,
    val ids: LampacDescriptorIds,
    val titles: LampacDescriptorTitles,
    val episode: LampacDescriptorEpisode,
    val flags: LampacDescriptorFlags
)

data class LampacStreamMedia(
    val qualities: List<VideoQuality>,
    val audioTracks: List<AudioTrack>,
    val subtitles: List<SubtitleTrack>,
    val headers: Map<LampacText, LampacText>
)

/**
 * Resolved stream information ready for playback.
 */
data class LampacStreamInfo(
    val title: LampacText,
    val translation: LampacOptionalText,
    val streamUrl: LampacUrl,
    val media: LampacStreamMedia
)
