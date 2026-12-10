package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository

private const val SECONDS_PER_MINUTE = 60
private const val SPAM_DURATION_RATIO = 0.5
private const val DEFAULT_MAX_SEASON = 20
private const val MIN_COMPLETE_SEASON_COMPARISON = 4
private const val INCOMPLETE_AUTHOR_THRESHOLD_RATIO = 0.5
private const val MIN_COMPOSITE_EPISODES = 2
private const val FALLBACK_SORT_SEASON = 99
private const val PLURAL_MOD_HUNDRED = 100
private const val PLURAL_MOD_TEN = 10
private const val PLURAL_TEEN_MIN = 11
private const val PLURAL_TEEN_MAX = 19
private const val PLURAL_FEW_MIN = 2
private const val PLURAL_FEW_MAX = 4
private const val DEFAULT_AUTHOR_NAME = "Rutube"
private const val DEFAULT_QUALITY = "1080p"

internal data class SeasonReleaseConfig(
    val key: MediaKey,
    val mainTitle: String,
    val targetSeasonHint: Int?,
    val totalSeasonsCount: Int?,
    val targetSeasons: List<Int>,
    val seasonMetadataMap: Map<Int, SeasonMetadata>,
    val expectedRuntimeMinutes: Int
)

private class ReleaseBuildState(
    val maxEpisodesPerSeason: Map<Int, Int>,
    val seasonsWithFullReleases: MutableSet<Int> = mutableSetOf(),
    val streams: MutableList<MediaStream> = mutableListOf()
)

internal class RutubeSeasonReleaseBuilder(
    private val context: PluginContext,
    private val repository: RutubeRepository
) {
    suspend fun buildReleases(
        config: SeasonReleaseConfig,
        parsedEpisodes: List<ParsedRutubeEpisode>
    ): List<MediaStream> {
        val minValidDurationSeconds = config.expectedRuntimeMinutes * SECONDS_PER_MINUTE * SPAM_DURATION_RATIO
        val validEpisodes = parsedEpisodes.filter { it.video.durationSeconds >= minValidDurationSeconds }

        val authorGroups = validEpisodes.groupBy { Pair(it.season, it.video.authorName ?: DEFAULT_AUTHOR_NAME) }
        val state = ReleaseBuildState(computeMaxEpisodesPerSeason(authorGroups))

        emitAuthorReleases(config, authorGroups, state)
        emitCompositeReleases(config, validEpisodes, state)

        state.streams.sortWith(compareBy({ it.seasonNumber ?: FALLBACK_SORT_SEASON }, { -(it.episodesCount ?: 0) }))
        context.logger.info(
            "Rutube: Successfully emitted ${state.streams.size} optimized season releases for '${config.mainTitle}'"
        )
        return state.streams
    }

    private fun computeMaxEpisodesPerSeason(
        groups: Map<Pair<Int, String>, List<ParsedRutubeEpisode>>
    ): Map<Int, Int> {
        val maxPerSeason = mutableMapOf<Int, Int>()
        for ((groupKey, episodeList) in groups) {
            val season = groupKey.first
            val count = episodeList.distinctBy { it.episode }.size
            maxPerSeason[season] = maxOf(maxPerSeason[season] ?: 0, count)
        }
        return maxPerSeason
    }

    private suspend fun emitAuthorReleases(
        config: SeasonReleaseConfig,
        groups: Map<Pair<Int, String>, List<ParsedRutubeEpisode>>,
        state: ReleaseBuildState
    ) {
        val maxAllowedSeason = config.totalSeasonsCount ?: DEFAULT_MAX_SEASON
        for ((groupKey, episodeList) in groups) {
            val seasonNum = groupKey.first
            val seasonOutOfRange = seasonNum < 1 || seasonNum > maxAllowedSeason
            val wrongHint = config.targetSeasonHint != null && seasonNum != config.targetSeasonHint
            val distinctEpisodes = episodeList.distinctBy { it.episode }.sortedBy { it.episode }

            if (!seasonOutOfRange && !wrongHint && distinctEpisodes.isNotEmpty()) {
                maybeEmitAuthorRelease(config, seasonNum, groupKey.second, distinctEpisodes, state)
            }
        }
    }

    private suspend fun maybeEmitAuthorRelease(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        author: String,
        distinctEpisodes: List<ParsedRutubeEpisode>,
        state: ReleaseBuildState
    ) {
        val epCount = distinctEpisodes.size
        val maxForSeason = state.maxEpisodesPerSeason[seasonNum] ?: 0
        val threshold = (maxForSeason * INCOMPLETE_AUTHOR_THRESHOLD_RATIO).toInt()
        if (maxForSeason >= MIN_COMPLETE_SEASON_COMPARISON && epCount < threshold) {
            context.logger.info(
                "Rutube: Filtered out incomplete channel '$author' for Season $seasonNum ($epCount < $threshold)"
            )
            return
        }

        val expectedTotal = config.seasonMetadataMap[seasonNum]?.episodeCount?.takeIf { it > 0 }
        if (expectedTotal != null && epCount >= expectedTotal) {
            state.seasonsWithFullReleases.add(seasonNum)
        }

        val authorClean = author.replace("✔", "").trim()
        val subtitleResolver: suspend (String) -> String = { quality ->
            if (authorClean.isNotBlank() && authorClean != DEFAULT_AUTHOR_NAME) {
                context.i18n.t("rutube.channel_quality_fmt", authorClean, quality)
            } else {
                context.i18n.t("rutube.all_episodes_quality_fmt", quality)
            }
        }
        val groupId = "rutube_season_${config.key.id}_${seasonNum}_author_${author.hashCode()}"
        state.streams.add(
            buildAndPersistReleaseStream(config, seasonNum, groupId, distinctEpisodes, expectedTotal, subtitleResolver)
        )
    }

    private suspend fun emitCompositeReleases(
        config: SeasonReleaseConfig,
        validEpisodes: List<ParsedRutubeEpisode>,
        state: ReleaseBuildState
    ) {
        for (seasonNum in config.targetSeasons) {
            if (seasonNum !in state.seasonsWithFullReleases) {
                maybeEmitCompositeForSeason(config, seasonNum, validEpisodes, state)
            }
        }
    }

    private suspend fun maybeEmitCompositeForSeason(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        validEpisodes: List<ParsedRutubeEpisode>,
        state: ReleaseBuildState
    ) {
        val uniqueEpisodes = validEpisodes
            .filter { it.season == seasonNum }
            .distinctBy { it.episode }
            .sortedBy { it.episode }
        val epCount = uniqueEpisodes.size
        val expectedTotal = config.seasonMetadataMap[seasonNum]?.episodeCount?.takeIf { it > 0 }
        val maxSingleAuthor = state.maxEpisodesPerSeason[seasonNum] ?: 0
        val completeComposite = expectedTotal != null && epCount == expectedTotal && maxSingleAuthor < expectedTotal
        val shouldEmit = epCount >= MIN_COMPOSITE_EPISODES && (epCount > maxSingleAuthor || completeComposite)
        val compositeId = "rutube_season_${config.key.id}_${seasonNum}_composite"

        if (shouldEmit && state.streams.none { it.id == compositeId }) {
            val stream = buildAndPersistReleaseStream(
                config = config,
                seasonNum = seasonNum,
                streamId = compositeId,
                episodes = uniqueEpisodes,
                expectedTotal = expectedTotal,
                subtitleResolver = { quality -> context.i18n.t("rutube.composite_release_fmt", quality) }
            )
            state.streams.add(stream)
            context.logger.info("Rutube: Emitted Composite Virtual Release for Season $seasonNum ($epCount episodes)")
        }
    }

    private suspend fun buildAndPersistReleaseStream(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        streamId: String,
        episodes: List<ParsedRutubeEpisode>,
        expectedTotal: Int?,
        subtitleResolver: suspend (String) -> String
    ): MediaStream {
        val sampleVideo = episodes.first().video
        val streamInfo = repository.getStreamInfo(sampleVideo.id)
        val bestQuality = streamInfo?.qualities?.firstOrNull()?.label ?: DEFAULT_QUALITY
        saveReleaseMappings(config, seasonNum, streamId, episodes, bestQuality)

        val epCount = episodes.size
        val countLabel = formatEpisodeCountLabel(epCount, expectedTotal)
        return MediaStream(
            id = streamId,
            title = context.i18n.t("rutube.season_title_fmt", config.mainTitle, seasonNum, countLabel),
            url = streamInfo?.masterHlsUrl ?: "",
            type = StreamType.Hls,
            quality = bestQuality,
            format = "HLS",
            videoCodec = "H.264",
            sourceName = DEFAULT_AUTHOR_NAME,
            durationSeconds = sampleVideo.durationSeconds,
            isMapped = true,
            seasonNumber = seasonNum,
            episodeNumber = null,
            episodesCount = epCount,
            episodesTotal = expectedTotal,
            episodeName = subtitleResolver(bestQuality),
            qualityVariants = streamInfo?.qualities ?: emptyList(),
            subFilterId = "season_$seasonNum",
            subFilterLabel = context.i18n.t("rutube.season_filter_fmt", seasonNum)
        )
    }

    private suspend fun saveReleaseMappings(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        streamId: String,
        episodes: List<ParsedRutubeEpisode>,
        quality: String
    ) {
        context.sourceMappings.saveMappingsBatch(
            episodes.map { ep ->
                SourceMapping(
                    sourceType = "rutube-plugin",
                    sourceId = streamId,
                    itemKey = ep.video.id,
                    seasons = listOf(seasonNum),
                    episodes = listOf(ep.episode),
                    mediaId = config.key.id,
                    streamUrl = null,
                    quality = quality
                )
            }
        )
    }
}

private fun formatEpisodeCountLabel(epCount: Int, expectedTotal: Int?): String = when {
    expectedTotal != null && expectedTotal > 0 && epCount >= expectedTotal ->
        "$epCount ${pluralizeEpisodes(epCount)} (все)"
    expectedTotal != null && expectedTotal > 0 ->
        "$epCount из $expectedTotal ${pluralizeEpisodes(expectedTotal)}"
    else -> "$epCount ${pluralizeEpisodes(epCount)}"
}

private fun pluralizeEpisodes(count: Int): String {
    val rem100 = count % PLURAL_MOD_HUNDRED
    val rem10 = count % PLURAL_MOD_TEN
    return when {
        rem100 in PLURAL_TEEN_MIN..PLURAL_TEEN_MAX -> "серий"
        rem10 == 1 -> "серия"
        rem10 in PLURAL_FEW_MIN..PLURAL_FEW_MAX -> "серии"
        else -> "серий"
    }
}
