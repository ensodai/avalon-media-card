package org.ensodai.avalonmediacard.plugins.vk.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.vk.VkPlugin
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkOptionalText
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkSourceId
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkUserOwner
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoItem
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoLookup
import org.ensodai.avalonmediacard.plugins.vk.domain.repository.VkRepository

private const val SECONDS_PER_MINUTE = 60.0

private sealed interface MetadataLookup {
    data object Absent : MetadataLookup
    data class Present(val metadata: MediaMetadata) : MetadataLookup
}

private sealed interface UserMovieLookup {
    data object Absent : UserMovieLookup
    data class Present(val item: UserMovieItem) : UserMovieLookup
}

/**
 * Resolves the bound movie MediaStream for VK Video playback.
 */
class GetVkPlaylistUseCase(
    private val context: PluginContext,
    private val repository: VkRepository
) {
    suspend fun execute(
        key: MediaKey,
        sourceId: VkOptionalText,
        owner: VkUserOwner
    ): List<MediaStream> {
        val rawSourceId = when (sourceId) {
            is VkOptionalText.Absent -> return emptyList()
            is VkOptionalText.Present -> VkSourceId(sourceId.text.value)
        }
        val videoLookup = resolveVideo(rawSourceId)
        val video = (videoLookup as? VkVideoLookup.Found)?.video ?: return emptyList()
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .fold(
                onSuccess = { MetadataLookup.Present(it) },
                onFailure = { MetadataLookup.Absent }
            )
        val movieItem = loadMovieProgress(key, owner)
        return listOf(buildMediaStream(rawSourceId, video, metadata, movieItem))
    }

    private suspend fun resolveVideo(sourceId: VkSourceId): VkVideoLookup {
        if (sourceId.value.isBlank()) return VkVideoLookup.NotFound
        val parts = sourceId.value.removePrefix("vk_movie_").split("_")
        val ownerId = parts.getOrNull(0)?.toLongOrNull()
        val videoId = parts.getOrNull(1)?.toLongOrNull()
        return if (ownerId != null && videoId != null) {
            repository.getVideo(ownerId, videoId)
        } else {
            VkVideoLookup.NotFound
        }
    }

    private suspend fun loadMovieProgress(key: MediaKey, owner: VkUserOwner): UserMovieLookup = when (owner) {
        is VkUserOwner.Anonymous -> UserMovieLookup.Absent
        is VkUserOwner.Authenticated -> suspendRunCatching {
            context.userMovies.getUserMovies(owner.userId).find { it.mediaId == key.id }
        }.getOrNull()?.let { UserMovieLookup.Present(it) } ?: UserMovieLookup.Absent
    }

    private fun buildMediaStream(
        sourceId: VkSourceId,
        video: VkVideoItem,
        metadataLookup: MetadataLookup,
        movieLookup: UserMovieLookup
    ): MediaStream {
        val metadata = (metadataLookup as? MetadataLookup.Present)?.metadata
        val movieItem = (movieLookup as? UserMovieLookup.Present)?.item
        val finalTitle = metadata?.title ?: video.identity.title.value
        val directUrl = video.media.directUrl.value
        val format = if (directUrl.contains(".mp4")) "MP4" else "HLS"
        val hlsUrl = (video.media.hlsUrl as? VkOptionalText.Present)?.text?.value
        val streamType = if (directUrl.endsWith(".m3u8") || hlsUrl == directUrl) {
            StreamType.Hls
        } else {
            StreamType.DirectUrl
        }
        return MediaStream(
            id = sourceId.value,
            title = finalTitle,
            url = directUrl,
            type = streamType,
            quality = video.media.bestQuality.value,
            format = format,
            videoCodec = "H.264",
            sourceName = "VK Video",
            durationSeconds = metadata?.runtime?.let { it * SECONDS_PER_MINUTE } ?: video.durationSeconds,
            isMapped = true,
            seasonNumber = null,
            episodeNumber = null,
            episodeName = finalTitle,
            episodePosterUrl = metadata?.posterUrl,
            watchedProgressSeconds = movieItem?.progressSeconds,
            isWatched = movieItem?.status == MediaStatus.COMPLETED,
            userRating = movieItem?.userRating,
            lastWatchedAtEpochMs = movieItem?.lastWatchedAt?.toEpochMilliseconds(),
            qualityVariants = video.media.qualities,
            subtitleTracks = video.media.subtitles,
            headers = VkPlugin.STREAM_HEADERS
        )
    }
}
