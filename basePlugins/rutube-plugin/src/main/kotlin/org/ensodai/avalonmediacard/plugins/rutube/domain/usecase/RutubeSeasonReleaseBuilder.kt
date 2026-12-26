package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.SourceMapping
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalInt
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQualityLabel
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeSourceId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfoLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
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

internal data class SeasonReleaseTarget(
    val key: MediaKey,
    val mainTitle: RutubeTextValue,
    val targetSeasonHint: RutubeOptionalInt,
    val totalSeasonsCount: RutubeOptionalInt
)

internal data class SeasonReleaseMeta(
    val targetSeasons: List<Int>,
    val seasonMetadataMap: Map<Int, SeasonMetadata>,
    val expectedRuntimeMinutes: Int
)

internal data class SeasonReleaseConfig(
    val target: SeasonReleaseTarget,
    val meta: SeasonReleaseMeta
)

private class ReleaseBuildState(
    val maxEpisodesPerSeason: Map<Int, Int>,
    val seasonsWithFullReleases: MutableSet<Int>,
    val streams: MutableList<MediaStream>
)

internal class RutubeSeasonReleaseBuilder(
    private val context: PluginContext,
    private val repository: RutubeRepository
) {
    suspend fun buildReleases(
        config: SeasonReleaseConfig,
        parsedEpisodes: List<ParsedRutubeEpisode>
    ): List<MediaStream> {
        val minValidDurationSeconds = config.meta.expectedRuntimeMinutes * SECONDS_PER_MINUTE * SPAM_DURATION_RATIO
        val validEpisodes = parsedEpisodes.filter { it.video.durationSeconds >= minValidDurationSeconds }

        val authorGroups = validEpisodes.groupBy { ep ->
            val author = when (val name = ep.video.authorName) {
                is RutubeOptionalText.Present -> name.text
                RutubeOptionalText.Absent -> RutubeTextValue(DEFAULT_AUTHOR_NAME)
            }
            Pair(ep.season, author)
        }
        val state = ReleaseBuildState(
            maxEpisodesPerSeason = computeMaxEpisodesPerSeason(authorGroups),
            seasonsWithFullReleases = mutableSetOf(),
            streams = mutableListOf()
        )

        emitAuthorReleases(config, authorGroups, state)
        emitCompositeReleases(config, validEpisodes, state)

        state.streams.sortWith(compareBy({ it.seasonNumber ?: FALLBACK_SORT_SEASON }, { -(it.episodesCount ?: 0) }))
        context.logger.info(
            "Rutube: Successfully emitted ${state.streams.size} optimized season releases " +
                "for '${config.target.mainTitle.value}'"
        )
        return state.streams
    }

    private fun computeMaxEpisodesPerSeason(
        groups: Map<Pair<Int, RutubeTextValue>, List<ParsedRutubeEpisode>>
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
        groups: Map<Pair<Int, RutubeTextValue>, List<ParsedRutubeEpisode>>,
        state: ReleaseBuildState
    ) {
        val maxAllowedSeason = when (val total = config.target.totalSeasonsCount) {
            is RutubeOptionalInt.Present -> total.value
            RutubeOptionalInt.Absent -> DEFAULT_MAX_SEASON
        }
        for ((groupKey, episodeList) in groups) {
            val seasonNum = groupKey.first
            val seasonOutOfRange = seasonNum < 1 || seasonNum > maxAllowedSeason
            val wrongHint = config.target.targetSeasonHint is RutubeOptionalInt.Present &&
                seasonNum != config.target.targetSeasonHint.value
            val distinctEpisodes = episodeList.distinctBy { it.episode }.sortedBy { it.episode }

            if (!seasonOutOfRange && !wrongHint && distinctEpisodes.isNotEmpty()) {
                maybeEmitAuthorRelease(config, seasonNum, groupKey.second, distinctEpisodes, state)
            }
        }
    }

    private suspend fun maybeEmitAuthorRelease(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        author: RutubeTextValue,
        distinctEpisodes: List<ParsedRutubeEpisode>,
        state: ReleaseBuildState
    ) {
        val epCount = distinctEpisodes.size
        val maxForSeason = state.maxEpisodesPerSeason[seasonNum] ?: 0
        val threshold = (maxForSeason * INCOMPLETE_AUTHOR_THRESHOLD_RATIO).toInt()
        if (maxForSeason >= MIN_COMPLETE_SEASON_COMPARISON && epCount < threshold) {
            context.logger.info(
                "Rutube: Filtered out incomplete channel '${author.value}' " +
                    "for Season $seasonNum ($epCount < $threshold)"
            )
            return
        }

        val expectedTotal = resolveExpectedTotal(config, seasonNum)
        if (expectedTotal is RutubeOptionalInt.Present && epCount >= expectedTotal.value) {
            state.seasonsWithFullReleases.add(seasonNum)
        }

        val authorClean = author.value.replace("✔", "").trim()
        val subtitleResolver: suspend (RutubeQualityLabel) -> RutubeTextValue = { quality ->
            val text = if (authorClean.isNotBlank() && authorClean != DEFAULT_AUTHOR_NAME) {
                context.i18n.t("rutube.channel_quality_fmt", authorClean, quality.value)
            } else {
                context.i18n.t("rutube.all_episodes_quality_fmt", quality.value)
            }
            RutubeTextValue(text)
        }
        val groupId = RutubeSourceId(
            "rutube_season_${config.target.key.id}_${seasonNum}_author_${author.value.hashCode()}"
        )
        state.streams.add(
            buildAndPersistReleaseStream(config, seasonNum, groupId, distinctEpisodes, expectedTotal, subtitleResolver)
        )
    }

    private suspend fun emitCompositeReleases(
        config: SeasonReleaseConfig,
        validEpisodes: List<ParsedRutubeEpisode>,
        state: ReleaseBuildState
    ) {
        for (seasonNum in config.meta.targetSeasons) {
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
        val expectedTotal = resolveExpectedTotal(config, seasonNum)
        val maxSingleAuthor = state.maxEpisodesPerSeason[seasonNum] ?: 0
        val completeComposite = expectedTotal is RutubeOptionalInt.Present &&
            epCount == expectedTotal.value &&
            maxSingleAuthor < expectedTotal.value
        val shouldEmit = epCount >= MIN_COMPOSITE_EPISODES && (epCount > maxSingleAuthor || completeComposite)
        val compositeId = RutubeSourceId("rutube_season_${config.target.key.id}_${seasonNum}_composite")

        if (shouldEmit && state.streams.none { it.id == compositeId.value }) {
            val stream = buildAndPersistReleaseStream(
                config = config,
                seasonNum = seasonNum,
                streamId = compositeId,
                episodes = uniqueEpisodes,
                expectedTotal = expectedTotal,
                subtitleResolver = { quality ->
                    RutubeTextValue(context.i18n.t("rutube.composite_release_fmt", quality.value))
                }
            )
            state.streams.add(stream)
            context.logger.info("Rutube: Emitted Composite Virtual Release for Season $seasonNum ($epCount episodes)")
        }
    }

    private suspend fun buildAndPersistReleaseStream(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        streamId: RutubeSourceId,
        episodes: List<ParsedRutubeEpisode>,
        expectedTotal: RutubeOptionalInt,
        subtitleResolver: suspend (RutubeQualityLabel) -> RutubeTextValue
    ): MediaStream {
        val sampleVideo = episodes.first().video
        val streamLookup = repository.getStreamInfo(sampleVideo.id)
        val streamInfo = (streamLookup as? RutubeStreamInfoLookup.Found)?.info
        val bestQuality = RutubeQualityLabel(streamInfo?.qualities?.firstOrNull()?.label ?: DEFAULT_QUALITY)
        saveReleaseMappings(config, seasonNum, streamId, episodes, bestQuality)

        val epCount = episodes.size
        val countLabel = formatEpisodeCountLabel(epCount, expectedTotal)
        val expectedTotalInt = (expectedTotal as? RutubeOptionalInt.Present)?.value
        val resolvedUrl = streamInfo?.masterHlsUrl?.value.orEmpty()
        val resolvedQualities = streamInfo?.qualities.orEmpty()
        return MediaStream(
            id = streamId.value,
            title = context.i18n.t(
                "rutube.season_title_fmt",
                config.target.mainTitle.value,
                seasonNum,
                countLabel.value
            ),
            url = resolvedUrl,
            type = StreamType.Hls,
            quality = bestQuality.value,
            format = "HLS",
            videoCodec = "H.264",
            sourceName = DEFAULT_AUTHOR_NAME,
            durationSeconds = sampleVideo.durationSeconds,
            isMapped = true,
            seasonNumber = seasonNum,
            episodeNumber = null,
            episodesCount = epCount,
            episodesTotal = expectedTotalInt,
            episodeName = subtitleResolver(bestQuality).value,
            qualityVariants = resolvedQualities,
            subFilterId = "season_$seasonNum",
            subFilterLabel = context.i18n.t("rutube.season_filter_fmt", seasonNum)
        )
    }

    private suspend fun saveReleaseMappings(
        config: SeasonReleaseConfig,
        seasonNum: Int,
        streamId: RutubeSourceId,
        episodes: List<ParsedRutubeEpisode>,
        quality: RutubeQualityLabel
    ) {
        context.sourceMappings.saveMappingsBatch(
            episodes.map { ep ->
                SourceMapping(
                    sourceType = "rutube-plugin",
                    sourceId = streamId.value,
                    itemKey = ep.video.id.value,
                    seasons = listOf(seasonNum),
                    episodes = listOf(ep.episode),
                    mediaId = config.target.key.id,
                    streamUrl = null,
                    quality = quality.value
                )
            }
        )
    }

    private fun resolveExpectedTotal(config: SeasonReleaseConfig, seasonNum: Int): RutubeOptionalInt {
        val count = config.meta.seasonMetadataMap[seasonNum]?.episodeCount ?: 0
        return if (count > 0) RutubeOptionalInt.Present(count) else RutubeOptionalInt.Absent
    }
}

private fun formatEpisodeCountLabel(
    epCount: Int,
    expectedTotal: RutubeOptionalInt
): RutubeTextValue = RutubeTextValue(
    when {
        expectedTotal is RutubeOptionalInt.Present && expectedTotal.value > 0 && epCount >= expectedTotal.value ->
            "$epCount ${pluralizeEpisodes(epCount).value} (все)"
        expectedTotal is RutubeOptionalInt.Present && expectedTotal.value > 0 ->
            "$epCount из ${expectedTotal.value} ${pluralizeEpisodes(expectedTotal.value).value}"
        else -> "$epCount ${pluralizeEpisodes(epCount).value}"
    }
)

private fun pluralizeEpisodes(count: Int): RutubeTextValue {
    val rem100 = count % PLURAL_MOD_HUNDRED
    val rem10 = count % PLURAL_MOD_TEN
    val label = when {
        rem100 in PLURAL_TEEN_MIN..PLURAL_TEEN_MAX -> "серий"
        rem10 == 1 -> "серия"
        rem10 in PLURAL_FEW_MIN..PLURAL_FEW_MAX -> "серии"
        else -> "серий"
    }
    return RutubeTextValue(label)
}
