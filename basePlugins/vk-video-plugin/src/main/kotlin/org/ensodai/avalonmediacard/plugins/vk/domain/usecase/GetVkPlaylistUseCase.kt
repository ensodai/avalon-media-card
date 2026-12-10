package org.ensodai.avalonmediacard.plugins.vk.domain.usecase

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.vk.VkPlugin
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoItem
import org.ensodai.avalonmediacard.plugins.vk.domain.repository.VkRepository

private const val SECONDS_PER_MINUTE = 60.0

/**
 * Resolves the bound movie MediaStream for VK Video playback.
 */
class GetVkPlaylistUseCase(
    private val context: PluginContext,
    private val repository: VkRepository
) {
    suspend fun execute(
        key: MediaKey,
        sourceId: String?,
        userId: Uuid?
    ): List<MediaStream> {
        val video = resolveVideo(sourceId) ?: return emptyList()
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }.getOrNull()
        val movieItem = loadMovieProgress(key, userId)
        return listOf(buildMediaStream(sourceId.orEmpty(), video, metadata, movieItem))
    }

    private suspend fun resolveVideo(sourceId: String?): VkVideoItem? {
        if (sourceId.isNullOrBlank()) return null
        val parts = sourceId.removePrefix("vk_movie_").split("_")
        val ownerId = parts.getOrNull(0)?.toLongOrNull()
        val videoId = parts.getOrNull(1)?.toLongOrNull()
        return if (ownerId != null && videoId != null) repository.getVideo(ownerId, videoId) else null
    }

    private suspend fun loadMovieProgress(key: MediaKey, userId: Uuid?): UserMovieItem? =
        if (userId != null) {
            suspendRunCatching {
                context.userMovies.getUserMovies(userId).find { it.mediaId == key.id }
            }.getOrNull()
        } else {
            null
        }

    private fun buildMediaStream(
        sourceId: String,
        video: VkVideoItem,
        metadata: MediaMetadata?,
        movieItem: UserMovieItem?
    ): MediaStream {
        val finalTitle = metadata?.title ?: video.title
        val format = if (video.directUrl.contains(".mp4")) "MP4" else "HLS"
        val streamType = if (video.directUrl.endsWith(".m3u8") || video.hlsUrl == video.directUrl) {
            StreamType.Hls
        } else {
            StreamType.DirectUrl
        }
        return MediaStream(
            id = sourceId,
            title = finalTitle,
            url = video.directUrl,
            type = streamType,
            quality = video.bestQuality,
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
            qualityVariants = video.qualities,
            subtitleTracks = video.subtitles,
            headers = VkPlugin.STREAM_HEADERS
        )
    }
}
