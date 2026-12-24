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
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import kotlin.uuid.Uuid

private const val SECONDS_PER_MINUTE = 60

class GetMappedStreamsUseCase(
    private val context: PluginContext,
    private val torrServerRepository: TorrServerRepository
) {
    suspend fun execute(key: MediaKey, boundHash: String? = null, userId: Uuid? = null): List<MediaStream> {
        val dbMappings = loadSortedMappings(key, boundHash)
        if (dbMappings.isEmpty()) return emptyList()

        val progressHistory = if (userId != null) {
            context.userEpisodes.getEpisodesProgress(userId, key.id)
        } else {
            emptyList()
        }
        val isTvShow = key.type == EntityType.TV || dbMappings.any { !it.seasons.isNullOrEmpty() }
        val mappedStreams = if (!isTvShow || key.type == EntityType.MOVIE) {
            buildMovieStreams(key, userId, dbMappings)
        } else {
            buildTvStreams(key, userId, dbMappings, progressHistory)
        }
        return mappedStreams.sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }))
    }

    private suspend fun loadSortedMappings(key: MediaKey, boundHash: String?): List<TorrentMapping> {
        val raw = context.torrentMappings.getMappingsByMediaId(key.id)
        val filtered = if (boundHash != null) raw.filter { it.torrentHash == boundHash } else raw
        context.logger.info(
            "GetMappedStreamsUseCase: found ${filtered.size} mappings for mediaId=${key.id} (type: ${key.type})"
        )
        return filtered.sortedWith(
            compareBy({ it.seasons?.firstOrNull() ?: 0 }, { it.episodes?.firstOrNull() ?: 0 })
        )
    }

    private suspend fun buildMovieStreams(
        key: MediaKey,
        userId: Uuid?,
        mappings: List<TorrentMapping>
    ): List<MediaStream> {
        val userMovie = if (userId != null) {
            context.userMovies.getUserMovies(userId).find { it.mediaId == key.id }
        } else {
            null
        }
        val useGst = context.integrationManager.getTorrServerUseGst(userId)
        val progressSec = userMovie?.progressSeconds?.takeIf { it > 0 }
        val isWatched = userMovie?.status == MediaStatus.COMPLETED

        return mappings.map { mapping ->
            val resolvedUrl = resolveMappingStreamUrl(mapping, userId, useGst)
            val fileName = mapping.filePath.substringAfterLast('/')
            MediaStream(
                id = "movie",
                title = if (useGst) "[GST] $fileName" else fileName,
                url = resolvedUrl,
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
        userId: Uuid?,
        sortedMappings: List<TorrentMapping>,
        progressHistory: List<UserEpisodeProgress>
    ): List<MediaStream> {
        val seasonCacheRu = mutableMapOf<Int, List<EpisodeItem>>()
        val seasonCacheEn = mutableMapOf<Int, List<EpisodeItem>>()
        val tvMappings = sortedMappings.filter { !it.seasons.isNullOrEmpty() && !it.episodes.isNullOrEmpty() }
        val bySeason = tvMappings.groupBy { it.seasons!!.first() }

        return bySeason.flatMap { (season, seasonMappings) ->
            val episodesRu = seasonCacheRu.getOrPut(season) { fetchSeasonSafe(key, season, "ru") }
            val episodesEn = seasonCacheEn.getOrPut(season) { fetchSeasonSafe(key, season, "en") }
            val fileInputs = seasonMappings.map { mapping ->
                EpisodeAligner.FileInput(
                    filePath = mapping.filePath,
                    parsedSeason = season,
                    parsedEpisodes = mapping.episodes.orEmpty(),
                    isManual = mapping.isManual
                )
            }
            val alignedMap = EpisodeAligner.alignSeason(season, fileInputs, episodesRu, episodesEn)
            seasonMappings.map { mapping ->
                buildEpisodeStream(
                    key = key,
                    season = season,
                    userId = userId,
                    mapping = mapping,
                    aligned = alignedMap[mapping.filePath],
                    episodesRu = episodesRu,
                    progressHistory = progressHistory
                )
            }
        }
    }

    private suspend fun fetchSeasonSafe(key: MediaKey, season: Int, lang: String): List<EpisodeItem> =
        suspendRunCatching {
            context.catalog.getSeasonDetails(key, season, lang)
        }.getOrElse { e ->
            context.logger.warn(
                "GetMappedStreamsUseCase: Failed to fetch metadata ($lang) for season $season: ${e.message}"
            )
            emptyList()
        }

    private suspend fun buildEpisodeStream(
        key: MediaKey,
        season: Int,
        userId: Uuid?,
        mapping: TorrentMapping,
        aligned: AlignedEpisodeResult?,
        episodesRu: List<EpisodeItem>,
        progressHistory: List<UserEpisodeProgress>
    ): MediaStream {
        val finalEpNum = aligned?.episodeNumber ?: mapping.episodes?.firstOrNull() ?: 1
        val matchedTmdb = aligned?.matchedEpisode ?: episodesRu.find { it.episodeNumber == finalEpNum }
        persistAutoAlignedMappingIfNeeded(key, season, mapping, aligned, finalEpNum)

        val useGst = context.integrationManager.getTorrServerUseGst(userId)
        val streamUrl = resolveMappingStreamUrl(mapping, userId, useGst)
        val fileName = mapping.filePath.substringAfterLast('/')
        val progress = progressHistory.find { it.season == season && it.episode == finalEpNum }

        return MediaStream(
            id = "s${season}e$finalEpNum",
            title = if (useGst) "[GST] $fileName" else fileName,
            url = streamUrl,
            type = StreamType.DirectUrl,
            sourceName = "TorrServer",
            isMapped = true,
            episodeName = matchedTmdb?.name?.ifBlank { null } ?: context.i18n.t("stream.episode_fmt", finalEpNum),
            episodePosterUrl = matchedTmdb?.stillUrl,
            durationSeconds = matchedTmdb?.runtime?.let { (it * SECONDS_PER_MINUTE).toDouble() },
            seasonNumber = season,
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
        aligned: AlignedEpisodeResult?,
        finalEpisodeNumber: Int
    ) {
        if (aligned == null || mapping.isManual || mapping.episodes?.firstOrNull() == finalEpisodeNumber) return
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
            context.logger.warn("GetMappedStreamsUseCase: Failed to auto-align mapping in DB: ${e.message}")
        }
    }

    private suspend fun resolveMappingStreamUrl(
        mapping: TorrentMapping,
        userId: Uuid?,
        useGst: Boolean
    ): String = torrServerRepository.buildStreamUrl(
        hash = mapping.torrentHash,
        fileIndex = mapping.fileIndex,
        filePath = mapping.filePath,
        userId = userId,
        useGst = useGst
    )
}
