package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeEpisodeProgressLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeLanguageCode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMappedEpisode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMappedEpisodeLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMetadataLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalDuration
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeSourceId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfoLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeUserOwner
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository

private const val MIN_SEASON_EPISODE_DURATION_SECONDS = 300.0
private const val FALLBACK_EPISODE_SORT_KEY = 999
private const val DEFAULT_SEASON_SEARCH_LIMIT = 50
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
        sourceId: RutubeSourceId,
        user: RutubeUserOwner
    ): List<MediaStream> = when {
        key.type == EntityType.MOVIE -> buildMoviePlaylist(key, sourceId, user)
        sourceId.value.startsWith("rutube_season_") -> buildSeasonPlaylist(key, sourceId, user)
        else -> buildSingleEpisodePlaylist(key, sourceId, user)
    }

    private suspend fun buildMoviePlaylist(
        key: MediaKey,
        sourceId: RutubeSourceId,
        user: RutubeUserOwner
    ): List<MediaStream> {
        val videoId = RutubeVideoId(sourceId.value.removePrefix("rutube_"))
        val streamLookup = repository.getStreamInfo(videoId)
        if (streamLookup !is RutubeStreamInfoLookup.Found) return emptyList()
        val userLang = resolveUserLocale(context, user)
        val metadata = loadMediaMetadataSafe(context, key, userLang)
        val movieItem = loadUserMovieSafe(context, user, key)
        return listOf(toMovieMediaStream(videoId, streamLookup.info, metadata, movieItem))
    }

    private suspend fun buildSingleEpisodePlaylist(
        key: MediaKey,
        sourceId: RutubeSourceId,
        user: RutubeUserOwner
    ): List<MediaStream> {
        val videoId = RutubeVideoId(sourceId.value.removePrefix("rutube_ep_").removePrefix("rutube_"))
        val streamLookup = repository.getStreamInfo(videoId)
        if (streamLookup !is RutubeStreamInfoLookup.Found) return emptyList()
        val userLang = resolveUserLocale(context, user)
        val metadata = loadMediaMetadataSafe(context, key, userLang)
        val progressLookup = when (val first = loadEpisodesProgressSafe(context, user, key).firstOrNull()) {
            null -> RutubeEpisodeProgressLookup.Missing
            else -> RutubeEpisodeProgressLookup.Loaded(first)
        }
        return listOf(toSingleEpisodeMediaStream(videoId, streamLookup.info, metadata, progressLookup))
    }

    private suspend fun buildSeasonPlaylist(
        key: MediaKey,
        sourceId: RutubeSourceId,
        user: RutubeUserOwner
    ): List<MediaStream> {
        val dbMappings = context.sourceMappings.getMappings(key.id, sourceId.value)
        val seasonNum = extractSeasonNumber(sourceId, dbMappings)
        val userLang = resolveUserLocale(context, user)
        val metadata = loadMediaMetadataSafe(context, key, userLang)
        val resolvedMappings = dbMappings.ifEmpty {
            discoverAndSaveSeasonMappings(key, sourceId, seasonNum, metadata)
        }
        return if (resolvedMappings.isEmpty()) {
            emptyList()
        } else {
            buildPlaylistFromDbMappings(key, resolvedMappings, seasonNum, user, userLang, metadata)
        }
    }

    private suspend fun discoverAndSaveSeasonMappings(
        key: MediaKey,
        sourceId: RutubeSourceId,
        seasonNum: Int,
        metadataLookup: RutubeMetadataLookup
    ): List<SourceMapping> {
        val metadata = (metadataLookup as? RutubeMetadataLookup.Loaded)?.metadata
        val mainTitle = RutubeTextValue(metadata?.title.orEmpty())
        val originalTitle = metadata?.originalTitle
            ?.takeIf { it.isNotBlank() }
            ?.let { RutubeOptionalText.Present(RutubeTextValue(it)) }
            ?: RutubeOptionalText.Absent
        val discoveredVideos = fetchSeasonCandidateVideos(mainTitle, originalTitle, seasonNum)
        val mappedEpisodes = filterAndSortSeasonEpisodes(discoveredVideos, mainTitle, sourceId, seasonNum)
        if (mappedEpisodes.isEmpty()) {
            context.logger.warn("Rutube: No episodes discovered for season $seasonNum")
            return emptyList()
        }
        val mappingsToSave = mappedEpisodes.map { ep ->
            SourceMapping(
                sourceType = "rutube-plugin",
                sourceId = sourceId.value,
                itemKey = ep.video.id.value,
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
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        seasonNum: Int
    ): List<RutubeVideoItem> {
        val queries = buildSeasonQueries(mainTitle, originalTitle, seasonNum)
        val discoveredVideos = mutableListOf<RutubeVideoItem>()
        val seenIds = mutableSetOf<RutubeVideoId>()

        for (query in queries) {
            val results = repository.searchVideos(
                query = query,
                duration = RutubeOptionalDuration.Absent,
                limit = DEFAULT_SEASON_SEARCH_LIMIT,
                page = 1
            )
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
        mainTitle: RutubeTextValue,
        sourceId: RutubeSourceId,
        seasonNum: Int
    ): List<RutubeMappedEpisode> {
        val mappedList = videos.mapNotNull { item ->
            when (val mapped = mapVideoToSeasonEpisode(episodeMatcher, item, mainTitle, seasonNum)) {
                is RutubeMappedEpisodeLookup.Matched -> mapped.episode
                RutubeMappedEpisodeLookup.Unmatched -> null
            }
        }
        val authorHash = AUTHOR_HASH_REGEX.find(sourceId.value)?.groupValues?.get(1)?.toIntOrNull()
        val filtered = if (authorHash != null) {
            mappedList.filter { ep ->
                val authorName = (ep.video.authorName as? RutubeOptionalText.Present)?.text?.value
                authorName?.hashCode() == authorHash
            }.ifEmpty { mappedList }
        } else {
            mappedList
        }
        return filtered.distinctBy { it.episode }.sortedBy { it.episode }
    }

    private suspend fun buildPlaylistFromDbMappings(
        key: MediaKey,
        dbMappings: List<SourceMapping>,
        seasonNum: Int,
        user: RutubeUserOwner,
        userLang: RutubeLanguageCode,
        metadata: RutubeMetadataLookup
    ): List<MediaStream> {
        val tmdbEpisodes = loadSeasonDetailsSafe(context, key, seasonNum, userLang)
        val progressList = loadEpisodesProgressSafe(context, user, key)
        val sortedMappings = dbMappings
            .distinctBy { it.episodes?.firstOrNull() ?: it.itemKey }
            .sortedBy { it.episodes?.firstOrNull() ?: FALLBACK_EPISODE_SORT_KEY }

        val playlist = sortedMappings.map { mapping ->
            toMappedSeasonStream(
                context = context,
                input = MappedSeasonStreamInput(
                    mapping = mapping,
                    seasonNum = seasonNum,
                    userLang = userLang,
                    metadata = metadata,
                    tmdbEpisodes = tmdbEpisodes,
                    progressList = progressList
                )
            )
        }
        context.logger.info(
            "Rutube: Assembled instant DB playlist of ${playlist.size} episodes for season $seasonNum"
        )
        return playlist
    }
}
