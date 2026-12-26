package org.ensodai.avalonmediacard.plugins.anilibria.domain.model

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality

@JvmInline
value class AniLibriaTitle(val value: String)

@JvmInline
value class AniLibriaSearchQuery(val value: String)

@JvmInline
value class AniLibriaSourceId(val value: String)

@JvmInline
value class AniLibriaEpisodeName(val value: String)

@JvmInline
value class AniLibriaQualityLabel(val value: String)

@JvmInline
value class AniLibriaTextValue(val value: String)

sealed interface AniLibriaOptionalText {
    data object Absent : AniLibriaOptionalText
    data class Present(val text: AniLibriaTextValue) : AniLibriaOptionalText
}

sealed interface AniLibriaOptionalInt {
    data object Absent : AniLibriaOptionalInt
    data class Present(val value: Int) : AniLibriaOptionalInt
}

sealed interface AniLibriaOptionalDouble {
    data object Absent : AniLibriaOptionalDouble
    data class Present(val value: Double) : AniLibriaOptionalDouble
}

sealed interface AniLibriaDetailsLookup {
    data object NotFound : AniLibriaDetailsLookup
    data class Found(val details: AniLibriaReleaseDetails) : AniLibriaDetailsLookup
}

sealed interface AniLibriaUserOwner {
    data object Anonymous : AniLibriaUserOwner
    data class Authenticated(val userId: Uuid) : AniLibriaUserOwner
}

data class AniLibriaReleaseNames(
    val titleRu: AniLibriaTitle,
    val titleEn: AniLibriaOptionalText,
    val alias: AniLibriaOptionalText
)

/**
 * Domain entity representing an anime release summary found via search.
 */
data class AniLibriaRelease(
    val id: Long,
    val names: AniLibriaReleaseNames,
    val year: AniLibriaOptionalInt,
    val posterUrl: AniLibriaOptionalText,
    val episodesTotal: AniLibriaOptionalInt
)

/**
 * Domain entity representing detailed release metadata and full list of available episodes.
 */
data class AniLibriaReleaseDetails(
    val id: Long,
    val names: AniLibriaReleaseNames,
    val year: AniLibriaOptionalInt,
    val episodes: List<AniLibriaEpisode>
)

data class AniLibriaHlsStreams(
    val hls1080: AniLibriaOptionalText,
    val hls720: AniLibriaOptionalText,
    val hls480: AniLibriaOptionalText
)

/**
 * Domain entity representing an individual episode with multi-bitrate HLS streams.
 */
data class AniLibriaEpisode(
    val id: AniLibriaOptionalText,
    val ordinal: Int,
    val name: AniLibriaOptionalText,
    val durationSeconds: AniLibriaOptionalDouble,
    val streams: AniLibriaHlsStreams
) {
    /**
     * Resolves the highest resolution HLS stream URL available for this episode.
     */
    val bestHlsUrl: AniLibriaOptionalText
        get() = listOf(streams.hls1080, streams.hls720, streams.hls480)
            .firstOrNull { it is AniLibriaOptionalText.Present }
            ?: AniLibriaOptionalText.Absent

    /**
     * Human-readable label of the highest available quality tier.
     */
    val bestQuality: AniLibriaQualityLabel
        get() = when {
            streams.hls1080 is AniLibriaOptionalText.Present -> AniLibriaQualityLabel("1080p")
            streams.hls720 is AniLibriaOptionalText.Present -> AniLibriaQualityLabel("720p")
            streams.hls480 is AniLibriaOptionalText.Present -> AniLibriaQualityLabel("480p")
            else -> AniLibriaQualityLabel("720p")
        }

    /**
     * Real list of available [VideoQuality] variants dynamically built from non-null stream URLs.
     */
    val qualityVariants: List<VideoQuality>
        get() = listOfNotNull(
            (streams.hls1080 as? AniLibriaOptionalText.Present)?.let { VideoQuality("1080p", it.text.value) },
            (streams.hls720 as? AniLibriaOptionalText.Present)?.let { VideoQuality("720p", it.text.value) },
            (streams.hls480 as? AniLibriaOptionalText.Present)?.let { VideoQuality("480p", it.text.value) }
        )
}
