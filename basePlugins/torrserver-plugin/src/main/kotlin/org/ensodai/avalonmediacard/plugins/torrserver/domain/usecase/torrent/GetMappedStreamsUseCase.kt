package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.TorrentMapping
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFilePath
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrLanguageCode
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalEpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrStreamUrlRequest

private const val SECONDS_PER_MINUTE = 60

private sealed interface OptionalAlignedEpisode {
    data class Present(val result: AlignedEpisodeResult) : OptionalAlignedEpisode
    data object Absent : OptionalAlignedEpisode
}

private data class EpisodeStreamInput(
    val key: MediaKey,
    val season: Int,
    val user: TorrOptionalUserId,
    val mapping: TorrentMapping,
    val aligned: OptionalAlignedEpisode
)

class GetMappedStreamsUseCase(
    private val context: PluginContext,
    private val torrServerRepository: TorrServerRepository
) {
    suspend fun execute(
        key: MediaKey,
        boundHash: TorrOptionalHash,
        user: TorrOptionalUserId
    ): List<MediaStream> {
        val dbMappings = loadSortedMappings(key, boundHash)
        if (dbMappings.isEmpty()) return emptyList()

        val progressHistory = when (user) {
            is TorrOptionalUserId.Identified -> context.userEpisodes.getEpisodesProgress(user.userId, key.id)
            TorrOptionalUserId.Anonymous -> emptyList()
        }
        val isTvShow = key.type == EntityType.TV || dbMappings.any { !it.seasons.isNullOrEmpty() }
        val mappedStreams = if (!isTvShow || key.type == EntityType.MOVIE) {
            buildMovieStreams(key, user, dbMappings)
        } else {
            buildTvStreams(key, user, dbMappings, progressHistory)
        }
        return mappedStreams.sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }))
    }

    private suspend fun loadSortedMappings(key: MediaKey, boundHash: TorrOptionalHash): List<TorrentMapping> {
        val raw = context.torrentMappings.getMappingsByMediaId(key.id)
        val filtered = when (boundHash) {
            is TorrOptionalHash.Present -> raw.filter { it.torrentHash == boundHash.hash.value }
            TorrOptionalHash.Absent -> raw
        }
        context.logger.info(
            "GetMappedStreamsUseCase: found ${filtered.size} mappings for mediaId=${key.id} (type: ${key.type})"
        )
        return filtered.sortedWith(
            compareBy({ it.seasons?.firstOrNull() ?: 0 }, { it.episodes?.firstOrNull() ?: 0 })
        )
    }

    private suspend fun buildMovieStreams(
        key: MediaKey,
        user: TorrOptionalUserId,
        mappings: List<TorrentMapping>
    ): List<MediaStream> {
        val rawUserId = (user as? TorrOptionalUserId.Identified)?.userId
        val userMovie = if (rawUserId != null) {
            context.userMovies.getUserMovies(rawUserId).find { it.mediaId == key.id }
        } else {
            null
        }
        val useGst = context.integrationManager.getTorrServerUseGst(rawUserId)
        val progressSec = userMovie?.progressSeconds?.takeIf { it > 0 }
        val isWatched = userMovie?.status == MediaStatus.COMPLETED

        return mappings.map { mapping ->
            val resolvedUrl = resolveMappingStreamUrl(mapping, user, useGst)
            val fileName = mapping.filePath.substringAfterLast('/')
            MediaStream(
                id = "movie",
                title = if (useGst) "[GST] $fileName" else fileName,
                url = resolvedUrl.value,
                type = StreamType.DirectUrl,
                sourceName = "TorrServer",
                isMapped = true,
                episodeName = fileName,
                sizeBytes = null,
                durationSeconds = userMovie?.durationSeconds?.toDouble(),
                watchedProgressSeconds = progressSec,
                isWatched = isWatched
            )
        }
    }

    private suspend fun buildTvStreams(
        key: MediaKey,
        user: TorrOptionalUserId,
        sortedMappings: List<TorrentMapping>,
        progressHistory: List<UserEpisodeProgress>
    ): List<MediaStream> {
        val seasonCacheRu = mutableMapOf<Int, List<EpisodeItem>>()
        val seasonCacheEn = mutableMapOf<Int, List<EpisodeItem>>()
        val tvMappings = sortedMappings.filter { !it.seasons.isNullOrEmpty() && !it.episodes.isNullOrEmpty() }
        val bySeason = tvMappings.groupBy { it.seasons?.firstOrNull() ?: 1 }

        return bySeason.flatMap { (season, seasonMappings) ->
            val episodesRu = seasonCacheRu.getOrPut(season) { fetchSeasonSafe(key, season, TorrLanguageCode("ru")) }
            val episodesEn = seasonCacheEn.getOrPut(season) { fetchSeasonSafe(key, season, TorrLanguageCode("en")) }
            val fileInputs = seasonMappings.map { mapping ->
                EpisodeAligner.FileInput(
                    filePath = TorrFilePath(mapping.filePath),
                    parsedSeason = season,
                    parsedEpisodes = mapping.episodes.orEmpty(),
                    isManual = mapping.isManual
                )
            }
            val alignedMap = EpisodeAligner.alignSeason(season, fileInputs, episodesRu, episodesEn)
            seasonMappings.map { mapping ->
                val aligned = alignedMap[TorrFilePath(mapping.filePath)]
                    ?.let(OptionalAlignedEpisode::Present)
                    ?: OptionalAlignedEpisode.Absent
                buildEpisodeStream(
                    input = EpisodeStreamInput(key, season, user, mapping, aligned),
                    episodesRu = episodesRu,
                    progressHistory = progressHistory
                )
            }
        }
    }

    private suspend fun fetchSeasonSafe(
        key: MediaKey,
        season: Int,
        lang: TorrLanguageCode
    ): List<EpisodeItem> = suspendRunCatching {
        context.catalog.getSeasonDetails(key, season, lang.value)
    }.getOrElse { e ->
        context.logger.warn(
            "GetMappedStreamsUseCase: Failed to fetch metadata (${lang.value}) for season $season: " +
                e.message.orEmpty()
        )
        emptyList()
    }

    private suspend fun buildEpisodeStream(
        input: EpisodeStreamInput,
        episodesRu: List<EpisodeItem>,
        progressHistory: List<UserEpisodeProgress>
    ): MediaStream {
        val alignedResult = (input.aligned as? OptionalAlignedEpisode.Present)?.result
        val finalEpNum = alignedResult?.episodeNumber ?: input.mapping.episodes?.firstOrNull() ?: 1
        val alignedEpisode = (alignedResult?.matchedEpisode as? TorrOptionalEpisodeItem.Found)?.item
        val matchedTmdb = alignedEpisode ?: episodesRu.find { it.episodeNumber == finalEpNum }
        persistAutoAlignedMappingIfNeeded(input.key, input.season, input.mapping, input.aligned, finalEpNum)

        val useGst = context.integrationManager.getTorrServerUseGst(
            (input.user as? TorrOptionalUserId.Identified)?.userId
        )
        val streamUrl = resolveMappingStreamUrl(input.mapping, input.user, useGst)
        val fileName = input.mapping.filePath.substringAfterLast('/')
        val progress = progressHistory.find { it.season == input.season && it.episode == finalEpNum }

        return MediaStream(
            id = "s${input.season}e$finalEpNum",
            title = if (useGst) "[GST] $fileName" else fileName,
            url = streamUrl.value,
            type = StreamType.DirectUrl,
            sourceName = "TorrServer",
            isMapped = true,
            episodeName = matchedTmdb?.name?.ifBlank { null } ?: context.i18n.t("stream.episode_fmt", finalEpNum),
            episodePosterUrl = matchedTmdb?.stillUrl,
            durationSeconds = matchedTmdb?.runtime?.let { (it * SECONDS_PER_MINUTE).toDouble() },
            seasonNumber = input.season,
            episodeNumber = finalEpNum,
            sizeBytes = null,
            watchedProgressSeconds = progress?.progressSeconds,
            isWatched = progress?.isWatched ?: false,
            userRating = progress?.userRating,
            lastWatchedAtEpochMs = progress?.lastWatchedAtEpochMs
        )
    }

    private suspend fun persistAutoAlignedMappingIfNeeded(
        key: MediaKey,
        season: Int,
        mapping: TorrentMapping,
        aligned: OptionalAlignedEpisode,
        finalEpisodeNumber: Int
    ) {
        if (aligned !is OptionalAlignedEpisode.Present ||
            mapping.isManual ||
            mapping.episodes?.firstOrNull() == finalEpisodeNumber
        ) {
            return
        }
        suspendRunCatching {
            val _ = context.torrentMappings.saveMapping(
                torrentHash = mapping.torrentHash,
                filePath = mapping.filePath,
                fileSize = mapping.fileSize,
                fileIndex = mapping.fileIndex,
                seasons = listOf(season),
                episodes = listOf(finalEpisodeNumber),
                isAbsolute = mapping.isAbsolute,
                isManual = false,
                mediaId = key.id
            )
            context.logger.info(
                "GetMappedStreamsUseCase: Auto-aligned S$season mapping for ${mapping.filePath} " +
                    "-> Episode $finalEpisodeNumber"
            )
        }.onFailure { e ->
            context.logger.warn("GetMappedStreamsUseCase: Failed to auto-align mapping in DB: ${e.message.orEmpty()}")
        }
    }

    private suspend fun resolveMappingStreamUrl(
        mapping: TorrentMapping,
        user: TorrOptionalUserId,
        useGst: Boolean
    ): TorrUrl = torrServerRepository.buildStreamUrl(
        TorrStreamUrlRequest(
            hash = TorrHash(mapping.torrentHash),
            fileIndex = mapping.fileIndex?.let(TorrOptionalInt::Present) ?: TorrOptionalInt.Absent,
            filePath = TorrFilePath(mapping.filePath),
            user = user,
            useGst = useGst,
            audioTrackIndex = TorrOptionalInt.Absent
        )
    )
}
