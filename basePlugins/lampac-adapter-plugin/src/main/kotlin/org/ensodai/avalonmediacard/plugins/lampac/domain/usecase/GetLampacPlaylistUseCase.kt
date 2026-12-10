package org.ensodai.avalonmediacard.plugins.lampac.domain.usecase

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisode
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacRepository

private const val SECONDS_PER_MINUTE = 60.0
private const val YEAR_PREFIX_LENGTH = 4

class GetLampacPlaylistUseCase(
    private val context: PluginContext,
    private val repository: LampacRepository
) {
    private val episodeMatcher = EpisodeMatcher()
    private val seasonSourceRegex = Regex("""lampac_season_(?:.+_)?(\d+)_([^_]+)$""")

    suspend fun execute(key: MediaKey, sourceId: String, userId: Uuid?): List<MediaStream> {
        val isMovie = key.type == EntityType.MOVIE || sourceId.startsWith("lampac_movie_")
        return if (isMovie) {
            buildMoviePlaylist(key, sourceId, userId)
        } else {
            buildSeasonPlaylist(key, sourceId, userId)
        }
    }

    private suspend fun buildMoviePlaylist(key: MediaKey, sourceId: String, userId: Uuid?): List<MediaStream> {
        val balancer = sourceId.removePrefix("lampac_movie_").substringBefore("_")
        val metadata = loadMediaMetadataSafe(key)
        val streamInfos = repository.getMovieStreams(
            balancer = balancer,
            title = metadata?.title ?: "",
            originalTitle = metadata?.originalTitle,
            year = metadata?.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull(),
            tmdbId = key.id.substringAfterLast(":").toLongOrNull(),
            imdbId = metadata?.imdbId
        )
        val defaultStream = streamInfos.firstOrNull() ?: return emptyList()
        val movieItem = loadMovieProgressSafe(key, userId)
        return listOf(toMovieMediaStream(sourceId, balancer, streamInfos, defaultStream, metadata, movieItem))
    }

    private fun toMovieMediaStream(
        sourceId: String,
        balancer: String,
        streamInfos: List<LampacStreamInfo>,
        defaultStream: LampacStreamInfo,
        metadata: MediaMetadata?,
        movieItem: UserMovieItem?
    ): MediaStream = buildMovieMediaStream(sourceId, balancer, streamInfos, defaultStream, metadata, movieItem)

    private suspend fun buildSeasonPlaylist(key: MediaKey, sourceId: String, userId: Uuid?): List<MediaStream> {
        val seasonMatch = seasonSourceRegex.find(sourceId)
        val seasonNum = seasonMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val balancer = seasonMatch?.groupValues?.get(2) ?: "rezka"
        val metadata = loadMediaMetadataSafe(key)
        val mainTitle = metadata?.title ?: ""
        val episodes = fetchSeasonEpisodes(key, metadata, balancer, seasonNum, mainTitle)
        if (episodes.isEmpty()) {
            context.logger.warn("Lampac: No episodes returned by balancer '$balancer' for season $seasonNum")
            return emptyList()
        }

        val seasonCache = mutableMapOf<Int, List<EpisodeItem>>()
        val progressList = loadEpisodesProgressSafe(key, userId)
        val playlist = episodes.map { ep ->
            val (resolvedSeason, epInfo) = resolveTmdbEpisode(
                key = key,
                metadata = metadata,
                seasonCache = seasonCache,
                requestedSeason = seasonNum,
                rawEpNum = ep.episodeNumber,
                rawName = ep.name.ifBlank { ep.title }
            )
            buildSeasonEpisodeMediaStream(
                balancer = balancer,
                requestedSeason = seasonNum,
                mainTitle = mainTitle,
                metadata = metadata,
                ep = ep,
                resolvedSeason = resolvedSeason,
                resolvedEpNum = epInfo.first,
                tmdbEp = epInfo.second,
                progressList = progressList
            )
        }
        context.logger.info("Lampac: Assembled ${playlist.size} episodes for season $seasonNum ($balancer)")
        return playlist
    }

    private suspend fun fetchSeasonEpisodes(
        key: MediaKey,
        metadata: MediaMetadata?,
        balancer: String,
        seasonNum: Int,
        mainTitle: String
    ): List<LampacEpisode> = repository.getEpisodes(
        balancer = balancer,
        title = mainTitle,
        season = seasonNum,
        originalTitle = metadata?.originalTitle,
        year = metadata?.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull(),
        tmdbId = key.id.substringAfterLast(":").toLongOrNull(),
        imdbId = metadata?.imdbId
    )

    private suspend fun resolveTmdbEpisode(
        key: MediaKey,
        metadata: MediaMetadata?,
        seasonCache: MutableMap<Int, List<EpisodeItem>>,
        requestedSeason: Int,
        rawEpNum: Int,
        rawName: String
    ): Pair<Int, Pair<Int, EpisodeItem?>> {
        val tmdbSeasons = metadata?.seasons
            ?.filter { it.seasonNumber > 0 }
            ?.sortedBy { it.seasonNumber }
            ?: emptyList()
        val parsedEpNum = parseEpisodeNumber(episodeMatcher, rawEpNum, rawName)
        val explicitSeasonTarget = when {
            tmdbSeasons.isEmpty() -> requestedSeason
            tmdbSeasons.size == 1 -> tmdbSeasons.first().seasonNumber
            else -> findExplicitMultiSeason(tmdbSeasons, requestedSeason, parsedEpNum)
        }
        return if (explicitSeasonTarget != null) {
            val sEpisodes = getSeasonEpisodesCached(key, explicitSeasonTarget, seasonCache)
            val ep = sEpisodes.find { it.episodeNumber == parsedEpNum } ?: sEpisodes.getOrNull(parsedEpNum - 1)
            explicitSeasonTarget to (parsedEpNum to ep)
        } else {
            resolveContinuousMultiSeason(key, tmdbSeasons, requestedSeason, parsedEpNum, seasonCache)
        }
    }

    private suspend fun resolveContinuousMultiSeason(
        key: MediaKey,
        tmdbSeasons: List<SeasonMetadata>,
        requestedSeason: Int,
        parsedEpNum: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): Pair<Int, Pair<Int, EpisodeItem?>> {
        var accumulated = 0
        for (season in tmdbSeasons) {
            val seasonEpisodesCount = if (season.episodeCount > 0) {
                season.episodeCount
            } else {
                getSeasonEpisodesCached(key, season.seasonNumber, seasonCache).size
            }
            if (seasonEpisodesCount > 0 && parsedEpNum in (accumulated + 1)..(accumulated + seasonEpisodesCount)) {
                val actualEpisodes = getSeasonEpisodesCached(key, season.seasonNumber, seasonCache)
                val relativeEp = parsedEpNum - accumulated
                val found = actualEpisodes.find { it.episodeNumber == relativeEp }
                    ?: actualEpisodes.getOrNull(relativeEp - 1)
                return season.seasonNumber to (relativeEp to found)
            }
            accumulated += seasonEpisodesCount
        }
        val fallbackEpisodes = getSeasonEpisodesCached(key, requestedSeason, seasonCache)
        return requestedSeason to (parsedEpNum to fallbackEpisodes.find { it.episodeNumber == parsedEpNum })
    }

    private suspend fun getSeasonEpisodesCached(
        key: MediaKey,
        seasonNumber: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): List<EpisodeItem> = seasonCache.getOrPut(seasonNumber) {
        suspendRunCatching { context.catalog.getSeasonDetails(key, seasonNumber) }.getOrDefault(emptyList())
    }

    private suspend fun loadMediaMetadataSafe(key: MediaKey): MediaMetadata? =
        suspendRunCatching { context.catalog.getMediaDetails(key) }.getOrNull()

    private suspend fun loadMovieProgressSafe(key: MediaKey, userId: Uuid?): UserMovieItem? =
        if (userId != null) {
            suspendRunCatching { context.userMovies.getUserMovies(userId).find { it.mediaId == key.id } }.getOrNull()
        } else {
            null
        }

    private suspend fun loadEpisodesProgressSafe(key: MediaKey, userId: Uuid?): List<UserEpisodeProgress> =
        if (userId != null) {
            suspendRunCatching { context.userEpisodes.getEpisodesProgress(userId, key.id) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
}

private fun parseEpisodeNumber(matcher: EpisodeMatcher, rawEpNum: Int, rawName: String): Int =
    when (val match = matcher.parse("", rawName)) {
        is MappingResult.Success -> match.episodes.firstOrNull() ?: rawEpNum
        is MappingResult.Partial -> match.episodes.firstOrNull() ?: rawEpNum
        is MappingResult.Failed -> rawEpNum
    }

private fun findExplicitMultiSeason(
    tmdbSeasons: List<SeasonMetadata>,
    requestedSeason: Int,
    parsedEpNum: Int
): Int? {
    val targetSeasonMeta = tmdbSeasons.find { it.seasonNumber == requestedSeason }
    val isExplicit = requestedSeason > 1 &&
        targetSeasonMeta != null &&
        parsedEpNum <= targetSeasonMeta.episodeCount
    return if (isExplicit) requestedSeason else null
}

private fun buildMovieMediaStream(
    sourceId: String,
    balancer: String,
    streamInfos: List<LampacStreamInfo>,
    defaultStream: LampacStreamInfo,
    metadata: MediaMetadata?,
    movieItem: UserMovieItem?
): MediaStream {
    val combinedAudioTracks = if (streamInfos.size > 1) {
        streamInfos.mapIndexed { idx, info ->
            AudioTrack(
                id = "$idx",
                name = info.translation ?: "$balancer #${idx + 1}",
                isDefault = idx == 0,
                url = info.streamUrl
            )
        }
    } else {
        defaultStream.audioTracks
    }
    val finalTitle = metadata?.title ?: defaultStream.title
    val bestQuality = defaultStream.qualities.firstOrNull()?.label ?: "1080p"
    val isDirect = defaultStream.streamUrl.contains(".mp4", ignoreCase = true)
    return MediaStream(
        id = sourceId,
        title = finalTitle,
        url = defaultStream.streamUrl,
        type = if (isDirect) StreamType.DirectUrl else StreamType.Hls,
        quality = bestQuality,
        format = if (isDirect) "MP4" else "HLS",
        videoCodec = "H.264",
        sourceName = "Lampac ($balancer)",
        durationSeconds = metadata?.runtime?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = null,
        episodeNumber = null,
        episodeName = defaultStream.translation ?: finalTitle,
        episodePosterUrl = metadata?.posterUrl,
        watchedProgressSeconds = movieItem?.progressSeconds,
        isWatched = movieItem?.status == MediaStatus.COMPLETED,
        userRating = movieItem?.userRating,
        lastWatchedAtEpochMs = movieItem?.lastWatchedAt?.toEpochMilliseconds(),
        audioTracks = combinedAudioTracks,
        qualityVariants = defaultStream.qualities,
        subtitleTracks = defaultStream.subtitles
    )
}

private fun buildSeasonEpisodeMediaStream(
    balancer: String,
    requestedSeason: Int,
    mainTitle: String,
    metadata: MediaMetadata?,
    ep: LampacEpisode,
    resolvedSeason: Int,
    resolvedEpNum: Int,
    tmdbEp: EpisodeItem?,
    progressList: List<UserEpisodeProgress>
): MediaStream {
    val progress = findMatchingProgress(
        progressList = progressList,
        resolvedSeason = resolvedSeason,
        resolvedEpNum = resolvedEpNum,
        requestedSeason = requestedSeason,
        rawEpNum = ep.episodeNumber
    )
    val episodeName = resolveEpisodeDisplayName(tmdbEp, ep, resolvedEpNum)
    val isDirect = ep.url.contains(".mp4", ignoreCase = true)
    return MediaStream(
        id = "lampac_ep_${balancer}_s${resolvedSeason}e$resolvedEpNum",
        title = formatEpisodeStreamTitle(mainTitle, resolvedSeason, resolvedEpNum, episodeName),
        url = ep.url,
        type = if (isDirect) StreamType.DirectUrl else StreamType.Hls,
        quality = ep.qualities.firstOrNull()?.label ?: "1080p",
        format = if (isDirect) "MP4" else "HLS",
        videoCodec = "H.264",
        sourceName = "Lampac ($balancer)",
        durationSeconds = (tmdbEp?.runtime ?: metadata?.runtime)?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = resolvedSeason,
        episodeNumber = resolvedEpNum,
        episodeName = episodeName,
        episodePosterUrl = tmdbEp?.stillUrl ?: metadata?.posterUrl,
        watchedProgressSeconds = progress?.progressSeconds,
        isWatched = progress?.isWatched ?: false,
        userRating = progress?.userRating,
        lastWatchedAtEpochMs = progress?.lastWatchedAtEpochMs,
        audioTracks = ep.voices.map { v ->
            AudioTrack(id = "${balancer}_${v.id}", name = v.name, isDefault = v.isActive)
        },
        qualityVariants = ep.qualities,
        subtitleTracks = ep.subtitles
    )
}

private fun findMatchingProgress(
    progressList: List<UserEpisodeProgress>,
    resolvedSeason: Int,
    resolvedEpNum: Int,
    requestedSeason: Int,
    rawEpNum: Int
): UserEpisodeProgress? = progressList.find {
    (it.season == resolvedSeason && it.episode == resolvedEpNum) ||
        (it.season == requestedSeason && it.episode == rawEpNum)
}

private fun resolveEpisodeDisplayName(
    tmdbEp: EpisodeItem?,
    ep: LampacEpisode,
    resolvedEpNum: Int
): String = tmdbEp?.name?.ifBlank { null } ?: ep.name.ifBlank { null } ?: "$resolvedEpNum серия"

private fun formatEpisodeStreamTitle(
    mainTitle: String,
    resolvedSeason: Int,
    resolvedEpNum: Int,
    episodeName: String
): String = if (mainTitle.isNotBlank()) {
    "$mainTitle • S${resolvedSeason}E$resolvedEpNum «$episodeName»"
} else {
    "S${resolvedSeason}E$resolvedEpNum «$episodeName»"
}
