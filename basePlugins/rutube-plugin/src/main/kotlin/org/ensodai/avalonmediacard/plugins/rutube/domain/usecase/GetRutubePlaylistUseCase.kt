package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMappedEpisode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository
import kotlin.uuid.Uuid

private const val MIN_SEASON_EPISODE_DURATION_SECONDS = 300.0
private const val FALLBACK_EPISODE_SORT_KEY = 999
private val AUTHOR_HASH_REGEX = Regex("""_author_(-?\d+)""")

/**
 * **Get Rutube Playlist UseCase**
 *
 * Constructs the playback playlist of [MediaStream] items for movie or TV show playback from Rutube.
 */
class GetRutubePlaylistUseCase(
    private val context: PluginContext,
    private val repository: RutubeRepository
) {
    private val episodeMatcher = EpisodeMatcher()

    suspend fun execute(
        key: MediaKey,
        sourceId: String,
        userId: Uuid?
    ): List<MediaStream> = when {
        key.type == EntityType.MOVIE -> buildMoviePlaylist(key, sourceId, userId)
        sourceId.startsWith("rutube_season_") -> buildSeasonPlaylist(key, sourceId, userId)
        else -> buildSingleEpisodePlaylist(key, sourceId, userId)
    }

    private suspend fun buildMoviePlaylist(
        key: MediaKey,
        sourceId: String,
        userId: Uuid?
    ): List<MediaStream> {
        val videoId = sourceId.removePrefix("rutube_")
        val streamInfo = repository.getStreamInfo(videoId) ?: return emptyList()
        val userLang = resolveUserLocale(context, userId)
        val metadata = loadMediaMetadataSafe(context, key, userLang)
        val movieItem = loadUserMovieSafe(context, userId, key)
        return listOf(toMovieMediaStream(videoId, streamInfo, metadata, movieItem))
    }

    private suspend fun buildSingleEpisodePlaylist(
        key: MediaKey,
        sourceId: String,
        userId: Uuid?
    ): List<MediaStream> {
        val videoId = sourceId.removePrefix("rutube_ep_").removePrefix("rutube_")
        val streamInfo = repository.getStreamInfo(videoId) ?: return emptyList()
        val userLang = resolveUserLocale(context, userId)
        val metadata = loadMediaMetadataSafe(context, key, userLang)
        val progress = loadEpisodesProgressSafe(context, userId, key).firstOrNull()
        return listOf(toSingleEpisodeMediaStream(videoId, streamInfo, metadata, progress))
    }

    private suspend fun buildSeasonPlaylist(
        key: MediaKey,
        sourceId: String,
        userId: Uuid?
    ): List<MediaStream> {
        val dbMappings = context.sourceMappings.getMappings(key.id, sourceId)
        val seasonNum = extractSeasonNumber(sourceId, dbMappings)
        val userLang = resolveUserLocale(context, userId)
        val metadata = loadMediaMetadataSafe(context, key, userLang)
        val resolvedMappings = dbMappings.ifEmpty {
            discoverAndSaveSeasonMappings(key, sourceId, seasonNum, metadata)
        }
        return if (resolvedMappings.isEmpty()) {
            emptyList()
        } else {
            buildPlaylistFromDbMappings(key, resolvedMappings, seasonNum, userId, userLang, metadata)
        }
    }

    private suspend fun discoverAndSaveSeasonMappings(
        key: MediaKey,
        sourceId: String,
        seasonNum: Int,
        metadata: MediaMetadata?
    ): List<SourceMapping> {
        val mainTitle = metadata?.title.orEmpty()
        val discoveredVideos = fetchSeasonCandidateVideos(mainTitle, metadata?.originalTitle, seasonNum)
        val mappedEpisodes = filterAndSortSeasonEpisodes(discoveredVideos, mainTitle, sourceId, seasonNum)
        if (mappedEpisodes.isEmpty()) {
            context.logger.warn("Rutube: No episodes discovered for season $seasonNum")
            return emptyList()
        }
        val mappingsToSave = mappedEpisodes.map { ep ->
            SourceMapping(
                sourceType = "rutube-plugin",
                sourceId = sourceId,
                itemKey = ep.video.id,
                seasons = listOf(seasonNum),
                episodes = listOf(ep.episode),
                mediaId = key.id,
                streamUrl = null,
                quality = "1080p"
            )
        }
        context.sourceMappings.saveMappingsBatch(mappingsToSave)
        return mappingsToSave
    }

    private suspend fun fetchSeasonCandidateVideos(
        mainTitle: String,
        originalTitle: String?,
        seasonNum: Int
    ): List<RutubeVideoItem> {
        val queries = buildSeasonQueries(mainTitle, originalTitle, seasonNum)
        val discoveredVideos = mutableListOf<RutubeVideoItem>()
        val seenIds = mutableSetOf<String>()

        for (query in queries) {
            val results = repository.searchVideos(query, duration = null)
            for (item in results) {
                if (seenIds.add(item.id) && item.durationSeconds >= MIN_SEASON_EPISODE_DURATION_SECONDS) {
                    discoveredVideos.add(item)
                }
            }
        }
        return discoveredVideos
    }

    private fun filterAndSortSeasonEpisodes(
        videos: List<RutubeVideoItem>,
        mainTitle: String,
        sourceId: String,
        seasonNum: Int
    ): List<RutubeMappedEpisode> {
        val mappedList = videos.mapNotNull { item ->
            mapVideoToSeasonEpisode(episodeMatcher, item, mainTitle, seasonNum)
        }
        val authorHash = AUTHOR_HASH_REGEX.find(sourceId)?.groupValues?.get(1)?.toIntOrNull()
        val filtered = if (authorHash != null) {
            mappedList.filter { it.video.authorName?.hashCode() == authorHash }.ifEmpty { mappedList }
        } else {
            mappedList
        }
        return filtered.distinctBy { it.episode }.sortedBy { it.episode }
    }

    private suspend fun buildPlaylistFromDbMappings(
        key: MediaKey,
        dbMappings: List<SourceMapping>,
        seasonNum: Int,
        userId: Uuid?,
        userLang: String,
        metadata: MediaMetadata?
    ): List<MediaStream> {
        val tmdbEpisodes = loadSeasonDetailsSafe(context, key, seasonNum, userLang)
        val progressList = loadEpisodesProgressSafe(context, userId, key)
        val sortedMappings = dbMappings
            .distinctBy { it.episodes?.firstOrNull() ?: it.itemKey }
            .sortedBy { it.episodes?.firstOrNull() ?: FALLBACK_EPISODE_SORT_KEY }

        val playlist = sortedMappings.map { mapping ->
            toMappedSeasonStream(context, mapping, seasonNum, userLang, metadata, tmdbEpisodes, progressList)
        }
        context.logger.info(
            "Rutube: Assembled instant DB playlist of ${playlist.size} episodes for season $seasonNum"
        )
        return playlist
    }
}
