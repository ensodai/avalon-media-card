package org.ensodai.avalonmediacard.plugins.lampac.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacBalancerId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisode
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisodeItemLookup
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisodeProgressLookup
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacImdbId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacMetadataLookup
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalImdbId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalInt
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalLong
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalTranslationId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSourceId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacUserMovieLookup
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacUserOwner
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacEpisodeQuery
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacMediaLookupIds
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacMediaLookupTitles
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacRepository
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacStreamQuery

private const val SECONDS_PER_MINUTE = 60.0
private const val YEAR_PREFIX_LENGTH = 4

private data class ResolvedTmdbEpisode(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val tmdbEpisode: EpisodeItemLookupResult
)

private sealed interface EpisodeItemLookupResult {
    data class Present(val item: EpisodeItem) : EpisodeItemLookupResult
    data object Absent : EpisodeItemLookupResult
}

private data class SeasonEpisodeStreamInput(
    val balancer: LampacBalancerId,
    val requestedSeason: Int,
    val mainTitle: LampacText,
    val metadata: LampacMetadataLookup,
    val episode: LampacEpisode,
    val resolved: ResolvedTmdbEpisode
)

private data class MovieStreamInput(
    val sourceId: LampacSourceId,
    val balancer: LampacBalancerId,
    val streamInfos: List<LampacStreamInfo>,
    val defaultStream: LampacStreamInfo,
    val metadata: LampacMetadataLookup,
    val movieLookup: LampacUserMovieLookup
)

class GetLampacPlaylistUseCase(
    private val context: PluginContext,
    private val repository: LampacRepository
) {
    private val episodeMatcher = EpisodeMatcher()
    private val seasonSourceRegex = Regex("""lampac_season_(?:.+_)?(\d+)_([^_]+)$""")

    suspend fun execute(
        key: MediaKey,
        sourceId: LampacSourceId,
        user: LampacUserOwner
    ): List<MediaStream> {
        val isMovie = key.type == EntityType.MOVIE || sourceId.value.startsWith("lampac_movie_")
        return if (isMovie) {
            buildMoviePlaylist(key, sourceId, user)
        } else {
            buildSeasonPlaylist(key, sourceId, user)
        }
    }

    private suspend fun buildMoviePlaylist(
        key: MediaKey,
        sourceId: LampacSourceId,
        user: LampacUserOwner
    ): List<MediaStream> {
        val balancer = LampacBalancerId(sourceId.value.removePrefix("lampac_movie_").substringBefore("_"))
        val metadataLookup = loadMediaMetadataSafe(key)
        val streamInfos = repository.getMovieStreams(
            LampacStreamQuery(
                balancer = balancer,
                titles = buildLookupTitles(metadataLookup),
                ids = buildLookupIds(key, metadataLookup)
            )
        )
        val defaultStream = streamInfos.firstOrNull() ?: return emptyList()
        val movieLookup = loadMovieProgressSafe(key, user)
        return listOf(
            buildMovieMediaStream(
                MovieStreamInput(
                    sourceId = sourceId,
                    balancer = balancer,
                    streamInfos = streamInfos,
                    defaultStream = defaultStream,
                    metadata = metadataLookup,
                    movieLookup = movieLookup
                )
            )
        )
    }

    private suspend fun buildSeasonPlaylist(
        key: MediaKey,
        sourceId: LampacSourceId,
        user: LampacUserOwner
    ): List<MediaStream> {
        val seasonMatch = seasonSourceRegex.find(sourceId.value)
        val seasonNum = seasonMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val balancer = LampacBalancerId(seasonMatch?.groupValues?.get(2) ?: "rezka")
        val metadataLookup = loadMediaMetadataSafe(key)
        val episodes = repository.getEpisodes(
            LampacEpisodeQuery(
                balancer = balancer,
                titles = buildLookupTitles(metadataLookup),
                ids = buildLookupIds(key, metadataLookup),
                season = seasonNum,
                translationId = LampacOptionalTranslationId.Absent
            )
        )
        if (episodes.isEmpty()) {
            context.logger.warn("Lampac: No episodes returned by balancer '${balancer.value}' for season $seasonNum")
            return emptyList()
        }
        val playlist = assembleSeasonStreams(key, balancer, seasonNum, metadataLookup, episodes, user)
        context.logger.info("Lampac: Assembled ${playlist.size} episodes for season $seasonNum (${balancer.value})")
        return playlist
    }

    private suspend fun assembleSeasonStreams(
        key: MediaKey,
        balancer: LampacBalancerId,
        seasonNum: Int,
        metadataLookup: LampacMetadataLookup,
        episodes: List<LampacEpisode>,
        user: LampacUserOwner
    ): List<MediaStream> {
        val mainTitle = LampacText((metadataLookup as? LampacMetadataLookup.Loaded)?.metadata?.title.orEmpty())
        val seasonCache = mutableMapOf<Int, List<EpisodeItem>>()
        val progressList = loadEpisodesProgressSafe(key, user)
        return episodes.map { ep ->
            val resolved = resolveTmdbEpisode(key, metadataLookup, seasonCache, seasonNum, ep)
            buildSeasonEpisodeMediaStream(
                input = SeasonEpisodeStreamInput(balancer, seasonNum, mainTitle, metadataLookup, ep, resolved),
                progressList = progressList
            )
        }
    }

    private suspend fun resolveTmdbEpisode(
        key: MediaKey,
        metadataLookup: LampacMetadataLookup,
        seasonCache: MutableMap<Int, List<EpisodeItem>>,
        requestedSeason: Int,
        episode: LampacEpisode
    ): ResolvedTmdbEpisode {
        val metadata = (metadataLookup as? LampacMetadataLookup.Loaded)?.metadata
        val tmdbSeasons = metadata?.seasons
            ?.filter { it.seasonNumber > 0 }
            ?.sortedBy { it.seasonNumber }
            .orEmpty()
        val rawName = episode.text.name.value.ifBlank { episode.text.title.value }
        val parsedEpNum = parseEpisodeNumber(episodeMatcher, episode.position.episodeNumber, LampacText(rawName))
        val explicitSeason = when {
            tmdbSeasons.isEmpty() -> LampacOptionalInt.Present(requestedSeason)
            tmdbSeasons.size == 1 -> LampacOptionalInt.Present(tmdbSeasons.first().seasonNumber)
            else -> findExplicitMultiSeason(tmdbSeasons, requestedSeason, parsedEpNum)
        }
        return if (explicitSeason is LampacOptionalInt.Present) {
            val sEpisodes = getSeasonEpisodesCached(key, explicitSeason.value, seasonCache)
            val ep = sEpisodes.find { it.episodeNumber == parsedEpNum } ?: sEpisodes.getOrNull(parsedEpNum - 1)
            ResolvedTmdbEpisode(explicitSeason.value, parsedEpNum, ep.toLookupResult())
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
    ): ResolvedTmdbEpisode {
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
                return ResolvedTmdbEpisode(season.seasonNumber, relativeEp, found.toLookupResult())
            }
            accumulated += seasonEpisodesCount
        }
        val fallbackEpisodes = getSeasonEpisodesCached(key, requestedSeason, seasonCache)
        val found = fallbackEpisodes.find { it.episodeNumber == parsedEpNum }
        return ResolvedTmdbEpisode(requestedSeason, parsedEpNum, found.toLookupResult())
    }

    private suspend fun getSeasonEpisodesCached(
        key: MediaKey,
        seasonNumber: Int,
        seasonCache: MutableMap<Int, List<EpisodeItem>>
    ): List<EpisodeItem> = seasonCache.getOrPut(seasonNumber) {
        suspendRunCatching { context.catalog.getSeasonDetails(key, seasonNumber) }.getOrDefault(emptyList())
    }

    private suspend fun loadMediaMetadataSafe(key: MediaKey): LampacMetadataLookup =
        suspendRunCatching { LampacMetadataLookup.Loaded(context.catalog.getMediaDetails(key)) }
            .getOrDefault(LampacMetadataLookup.Missing)

    private suspend fun loadMovieProgressSafe(key: MediaKey, user: LampacUserOwner): LampacUserMovieLookup =
        when (user) {
            is LampacUserOwner.Identified -> suspendRunCatching {
                when (val item = context.userMovies.getUserMovies(user.userId).find { it.mediaId == key.id }) {
                    null -> LampacUserMovieLookup.Missing
                    else -> LampacUserMovieLookup.Loaded(item)
                }
            }.getOrDefault(LampacUserMovieLookup.Missing)
            LampacUserOwner.Anonymous -> LampacUserMovieLookup.Missing
        }

    private suspend fun loadEpisodesProgressSafe(
        key: MediaKey,
        user: LampacUserOwner
    ): List<UserEpisodeProgress> = when (user) {
        is LampacUserOwner.Identified -> suspendRunCatching {
            context.userEpisodes.getEpisodesProgress(user.userId, key.id)
        }.getOrDefault(emptyList())
        LampacUserOwner.Anonymous -> emptyList()
    }
}

private fun buildLookupTitles(metadataLookup: LampacMetadataLookup): LampacMediaLookupTitles {
    val metadata = (metadataLookup as? LampacMetadataLookup.Loaded)?.metadata
    val orig = metadata?.originalTitle?.takeIf { it.isNotBlank() }
        ?.let { LampacOptionalText.Present(LampacText(it)) }
        ?: LampacOptionalText.Absent
    val year = metadata?.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
        ?.let(LampacOptionalInt::Present)
        ?: LampacOptionalInt.Absent
    return LampacMediaLookupTitles(
        title = LampacText(metadata?.title.orEmpty()),
        originalTitle = orig,
        year = year
    )
}

private fun buildLookupIds(key: MediaKey, metadataLookup: LampacMetadataLookup): LampacMediaLookupIds {
    val metadata = (metadataLookup as? LampacMetadataLookup.Loaded)?.metadata
    val tmdb = key.id.substringAfterLast(":").toLongOrNull()
        ?.let(LampacOptionalLong::Present)
        ?: LampacOptionalLong.Absent
    val imdb = metadata?.imdbId?.takeIf { it.isNotBlank() }
        ?.let { LampacOptionalImdbId.Present(LampacImdbId(it)) }
        ?: LampacOptionalImdbId.Absent
    return LampacMediaLookupIds(
        tmdbId = tmdb,
        imdbId = imdb,
        kinopoiskId = LampacOptionalLong.Absent
    )
}

private fun EpisodeItem?.toLookupResult(): EpisodeItemLookupResult =
    if (this != null) EpisodeItemLookupResult.Present(this) else EpisodeItemLookupResult.Absent

private fun parseEpisodeNumber(matcher: EpisodeMatcher, rawEpNum: Int, rawName: LampacText): Int =
    when (val match = matcher.parse("", rawName.value)) {
        is MappingResult.Success -> match.episodes.firstOrNull() ?: rawEpNum
        is MappingResult.Partial -> match.episodes.firstOrNull() ?: rawEpNum
        is MappingResult.Failed -> rawEpNum
    }

private fun findExplicitMultiSeason(
    tmdbSeasons: List<SeasonMetadata>,
    requestedSeason: Int,
    parsedEpNum: Int
): LampacOptionalInt {
    val targetSeasonMeta = tmdbSeasons.find { it.seasonNumber == requestedSeason }
    val isExplicit = requestedSeason > 1 &&
        targetSeasonMeta != null &&
        parsedEpNum <= targetSeasonMeta.episodeCount
    return if (isExplicit) LampacOptionalInt.Present(requestedSeason) else LampacOptionalInt.Absent
}

private fun buildMovieMediaStream(input: MovieStreamInput): MediaStream {
    val metadata = (input.metadata as? LampacMetadataLookup.Loaded)?.metadata
    val movieItem = (input.movieLookup as? LampacUserMovieLookup.Loaded)?.movie
    val defaultStream = input.defaultStream
    val finalTitle = metadata?.title ?: defaultStream.title.value
    val isDirect = defaultStream.streamUrl.value.contains(".mp4", ignoreCase = true)
    val defaultTranslation = (defaultStream.translation as? LampacOptionalText.Present)?.text?.value
    return MediaStream(
        id = input.sourceId.value,
        title = finalTitle,
        url = defaultStream.streamUrl.value,
        type = if (isDirect) StreamType.DirectUrl else StreamType.Hls,
        quality = defaultStream.media.qualities.firstOrNull()?.label ?: "1080p",
        format = if (isDirect) "MP4" else "HLS",
        videoCodec = "H.264",
        sourceName = "Lampac (${input.balancer.value})",
        durationSeconds = metadata?.runtime?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = null,
        episodeNumber = null,
        episodeName = defaultTranslation ?: finalTitle,
        episodePosterUrl = metadata?.posterUrl,
        watchedProgressSeconds = movieItem?.progressSeconds,
        isWatched = movieItem?.status == MediaStatus.COMPLETED,
        userRating = movieItem?.userRating,
        lastWatchedAtEpochMs = movieItem?.lastWatchedAt?.toEpochMilliseconds(),
        audioTracks = resolveMovieAudioTracks(input),
        qualityVariants = defaultStream.media.qualities,
        subtitleTracks = defaultStream.media.subtitles
    )
}

private fun resolveMovieAudioTracks(input: MovieStreamInput): List<AudioTrack> =
    if (input.streamInfos.size > 1) {
        input.streamInfos.mapIndexed { idx, info ->
            val label = (info.translation as? LampacOptionalText.Present)?.text?.value
                ?: "${input.balancer.value} #${idx + 1}"
            AudioTrack(id = "$idx", name = label, isDefault = idx == 0, url = info.streamUrl.value)
        }
    } else {
        input.defaultStream.media.audioTracks
    }

private fun buildSeasonEpisodeMediaStream(
    input: SeasonEpisodeStreamInput,
    progressList: List<UserEpisodeProgress>
): MediaStream {
    val metadata = (input.metadata as? LampacMetadataLookup.Loaded)?.metadata
    val ep = input.episode
    val resolved = input.resolved
    val tmdbEp = (resolved.tmdbEpisode as? EpisodeItemLookupResult.Present)?.item
    val progress = (findMatchingProgress(progressList, resolved, input.requestedSeason, ep.position.episodeNumber)
        as? LampacEpisodeProgressLookup.Found)?.progress
    val tmdbEpLookup = if (tmdbEp != null) LampacEpisodeItemLookup.Found(tmdbEp) else LampacEpisodeItemLookup.Missing
    val episodeName = resolveEpisodeDisplayName(tmdbEpLookup, ep, resolved.episodeNumber)
    val isDirect = ep.text.url.value.contains(".mp4", ignoreCase = true)
    return MediaStream(
        id = "lampac_ep_${input.balancer.value}_s${resolved.seasonNumber}e${resolved.episodeNumber}",
        title = formatEpisodeStreamTitle(input.mainTitle, resolved.seasonNumber, resolved.episodeNumber, episodeName)
            .value,
        url = ep.text.url.value,
        type = if (isDirect) StreamType.DirectUrl else StreamType.Hls,
        quality = ep.media.qualities.firstOrNull()?.label ?: "1080p",
        format = if (isDirect) "MP4" else "HLS",
        videoCodec = "H.264",
        sourceName = "Lampac (${input.balancer.value})",
        durationSeconds = (tmdbEp?.runtime ?: metadata?.runtime)?.let { it * SECONDS_PER_MINUTE },
        isMapped = true,
        seasonNumber = resolved.seasonNumber,
        episodeNumber = resolved.episodeNumber,
        episodeName = episodeName.value,
        episodePosterUrl = tmdbEp?.stillUrl ?: metadata?.posterUrl,
        watchedProgressSeconds = progress?.progressSeconds,
        isWatched = progress?.isWatched ?: false,
        userRating = progress?.userRating,
        lastWatchedAtEpochMs = progress?.lastWatchedAtEpochMs,
        audioTracks = buildEpisodeAudioTracks(input.balancer, ep),
        qualityVariants = ep.media.qualities,
        subtitleTracks = ep.media.subtitles
    )
}

private fun buildEpisodeAudioTracks(balancer: LampacBalancerId, ep: LampacEpisode): List<AudioTrack> =
    ep.media.voices.map { v ->
        AudioTrack(id = "${balancer.value}_${v.id.value}", name = v.name.value, isDefault = v.isActive)
    }

private fun findMatchingProgress(
    progressList: List<UserEpisodeProgress>,
    resolved: ResolvedTmdbEpisode,
    requestedSeason: Int,
    rawEpNum: Int
): LampacEpisodeProgressLookup {
    val match = progressList.find {
        (it.season == resolved.seasonNumber && it.episode == resolved.episodeNumber) ||
            (it.season == requestedSeason && it.episode == rawEpNum)
    }
    return if (match != null) LampacEpisodeProgressLookup.Found(match) else LampacEpisodeProgressLookup.Missing
}

private fun resolveEpisodeDisplayName(
    tmdbEpLookup: LampacEpisodeItemLookup,
    ep: LampacEpisode,
    resolvedEpNum: Int
): LampacText {
    val tmdbName = (tmdbEpLookup as? LampacEpisodeItemLookup.Found)?.item?.name?.ifBlank { null }
    val lampacName = ep.text.name.value.ifBlank { null }
    return LampacText(tmdbName ?: lampacName ?: "$resolvedEpNum серия")
}

private fun formatEpisodeStreamTitle(
    mainTitle: LampacText,
    resolvedSeason: Int,
    resolvedEpNum: Int,
    episodeName: LampacText
): LampacText = LampacText(
    if (mainTitle.value.isNotBlank()) {
        "${mainTitle.value} • S${resolvedSeason}E$resolvedEpNum «${episodeName.value}»"
    } else {
        "S${resolvedSeason}E$resolvedEpNum «${episodeName.value}»"
    }
)
