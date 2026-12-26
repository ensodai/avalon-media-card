package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeAuthorId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeDateText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalAuthorId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalDuration
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalInt
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeSeasonMetadataLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository
import java.time.LocalDate

private const val MAX_REQUEST_PERMITS = 3
private const val SEARCH_LIMIT_SERIES = 100
private const val DEFAULT_RUNTIME_MINUTES = 45
private const val DEFAULT_FALLBACK_SEASONS = 3
private const val MAX_SEASON_RANGE = 15
private const val MIN_AUTHOR_EXPANSION_EPISODES = 2
private const val MAX_SNIPER_GAPS_PER_SEASON = 3
private const val MIN_DIRECT_ORIGINAL_LENGTH = 3
private const val SECOND_PAGE = 2
private const val DEFAULT_AUTHOR_NAME = "Rutube"

internal data class SeasonSearchMeta(
    val targetSeasonHint: RutubeOptionalInt,
    val metadataSeasons: List<SeasonMetadata>,
    val totalSeasonsCount: RutubeOptionalInt,
    val expectedRuntimeMinutes: RutubeOptionalInt
)

internal data class SeasonSearchTitles(
    val mainTitle: RutubeTextValue,
    val originalTitle: RutubeOptionalText
)

internal data class SeasonSearchRequest(
    val key: MediaKey,
    val meta: SeasonSearchMeta,
    val titles: SeasonSearchTitles
)

private data class SeriesSearchIndex(
    val mainNorm: RutubeTextValue,
    val origNorm: RutubeTextValue,
    val mainWords: List<RutubeTextValue>,
    val seasonMetadataMap: Map<Int, SeasonMetadata>
)

private class SeriesSearchMutableState(
    val seenIds: MutableSet<RutubeVideoId>,
    val parsedEpisodes: MutableList<ParsedRutubeEpisode>
)

private class SeriesSearchContext(
    val request: SeasonSearchRequest,
    val index: SeriesSearchIndex,
    val state: SeriesSearchMutableState
) {
    fun collectMatchingVideos(videos: List<RutubeVideoItem>, episodeMatcher: EpisodeMatcher) {
        for (item in videos) {
            if (state.seenIds.add(item.id) && isValidSeriesCandidate(item)) {
                if (matchesSeriesTitleKeywords(item, index.mainNorm, index.origNorm, index.mainWords)) {
                    val parsedLookup = parseSeasonEpisodeCandidate(
                        item = item,
                        episodeMatcher = episodeMatcher,
                        mainTitle = request.titles.mainTitle,
                        targetSeasonHint = request.meta.targetSeasonHint
                    )
                    if (parsedLookup is RutubeParsedEpisodeLookup.Matched) {
                        state.parsedEpisodes.add(parsedLookup.parsed)
                    }
                }
            }
        }
    }

    fun parsedForSeason(seasonNum: Int): List<ParsedRutubeEpisode> =
        state.parsedEpisodes.filter { it.season == seasonNum }
}

private fun createSeriesSearchContext(request: SeasonSearchRequest): SeriesSearchContext {
    val mainNorm = normalizeTitleForSearch(request.titles.mainTitle)
    val origRaw = when (val orig = request.titles.originalTitle) {
        is RutubeOptionalText.Present -> orig.text
        RutubeOptionalText.Absent -> RutubeTextValue("")
    }
    val index = SeriesSearchIndex(
        mainNorm = mainNorm,
        origNorm = normalizeTitleForSearch(origRaw),
        mainWords = extractSearchTitleKeywords(mainNorm),
        seasonMetadataMap = request.meta.metadataSeasons.associateBy { it.seasonNumber }
    )
    return SeriesSearchContext(
        request = request,
        index = index,
        state = SeriesSearchMutableState(seenIds = mutableSetOf(), parsedEpisodes = mutableListOf())
    )
}

private data class SeasonAuthorSummary(
    val dominantAuthorId: RutubeOptionalAuthorId,
    val dominantAuthorName: RutubeOptionalText,
    val episodes: List<Int>
) {
    val count: Int get() = episodes.size
}

internal class RutubeSeasonSearchCoordinator(
    private val context: PluginContext,
    private val repository: RutubeRepository,
    private val episodeMatcher: EpisodeMatcher,
    private val releaseBuilder: RutubeSeasonReleaseBuilder
) {
    private val requestSemaphore = Semaphore(MAX_REQUEST_PERMITS)

    suspend fun searchSeasonGroupedStreams(request: SeasonSearchRequest): List<MediaStream> = coroutineScope {
        val searchCtx = createSeriesSearchContext(request)
        val broadQueries = RutubeQueryBuilder.buildBroadSeriesQueries(
            request.titles.mainTitle,
            request.titles.originalTitle,
            request.meta.targetSeasonHint
        )
        context.logger.info(
            "Rutube: [Phase 1: Broad Search] Starting for '${request.titles.mainTitle.value}' " +
                "(queries=${broadQueries.map { it.value }})"
        )

        val broadResults = broadQueries.map { query ->
            async {
                repository.searchVideos(
                    query = query,
                    duration = RutubeOptionalDuration.Absent,
                    limit = SEARCH_LIMIT_SERIES,
                    page = 1
                )
            }
        }.awaitAll().flatten()

        searchCtx.collectMatchingVideos(broadResults, episodeMatcher)
        context.logger.info("Rutube: [Phase 1: Broad Search] Parsed ${searchCtx.state.parsedEpisodes.size} episodes")

        val targetSeasons = resolveTargetSeasons(request)
        val sniperSearches = runGapAnalysis(searchCtx, targetSeasons)
        executeSniperFallback(searchCtx, sniperSearches)
        val config = buildReleaseConfig(request, searchCtx, targetSeasons)
        releaseBuilder.buildReleases(config, searchCtx.state.parsedEpisodes)
    }

    private suspend fun runGapAnalysis(
        searchCtx: SeriesSearchContext,
        targetSeasons: List<Int>
    ): List<RutubeQuery> {
        val sniperSearches = mutableListOf<RutubeQuery>()
        val today = RutubeDateText(LocalDate.now().toString())
        for (seasonNum in targetSeasons) {
            analyzeSingleSeason(searchCtx, seasonNum, today, sniperSearches)
        }
        return sniperSearches
    }

    private suspend fun analyzeSingleSeason(
        searchCtx: SeriesSearchContext,
        seasonNum: Int,
        today: RutubeDateText,
        sniperSearches: MutableList<RutubeQuery>
    ) {
        val seasonMetaLookup = when (val meta = searchCtx.index.seasonMetadataMap[seasonNum]) {
            null -> RutubeSeasonMetadataLookup.Absent
            else -> RutubeSeasonMetadataLookup.Present(meta)
        }
        if (isUnairedSeason(seasonNum, seasonMetaLookup, today)) return

        val expectedLookup = resolveExpectedEpisodesCount(searchCtx.request.key, seasonNum, seasonMetaLookup, today)
        if (expectedLookup is RutubeOptionalInt.Present && expectedLookup.value == 0) {
            context.logger.info("Rutube: [Gap Analysis] Season $seasonNum has 0 aired episodes. Skipping.")
            return
        }

        val initialSummary = summarizeDominantAuthor(searchCtx.parsedForSeason(seasonNum))
        val summary = tryExpandDominantAuthor(searchCtx, seasonNum, expectedLookup, initialSummary)
        scheduleGapQueries(searchCtx.request, seasonNum, expectedLookup, summary, sniperSearches)
    }

    private fun isUnairedSeason(
        seasonNum: Int,
        seasonMetaLookup: RutubeSeasonMetadataLookup,
        today: RutubeDateText
    ): Boolean {
        val seasonAirDate = (seasonMetaLookup as? RutubeSeasonMetadataLookup.Present)?.metadata?.airDate
        if (seasonAirDate != null && seasonAirDate > today.value) {
            context.logger.info("Rutube: [Gap Analysis] Season $seasonNum hasn't aired ($seasonAirDate). Skipping.")
            return true
        }
        return false
    }

    private suspend fun tryExpandDominantAuthor(
        searchCtx: SeriesSearchContext,
        seasonNum: Int,
        expectedLookup: RutubeOptionalInt,
        summary: SeasonAuthorSummary
    ): SeasonAuthorSummary {
        val isAiredComplete = expectedLookup is RutubeOptionalInt.Present && summary.count >= expectedLookup.value
        val dominantName = (summary.dominantAuthorName as? RutubeOptionalText.Present)?.text?.value.orEmpty()
        val canExpand = summary.dominantAuthorId is RutubeOptionalAuthorId.Present &&
            dominantName.isNotBlank() &&
            dominantName != DEFAULT_AUTHOR_NAME
        if (isAiredComplete || !canExpand || summary.count < MIN_AUTHOR_EXPANSION_EPISODES) {
            return summary
        }
        val authorId = summary.dominantAuthorId.authorId
        context.logger.info(
            "Rutube: [Phase 2: Author Expansion] Fetching '$dominantName' (ID: ${authorId.value})"
        )
        expandAuthorVideos(searchCtx, authorId)
        return summarizeDominantAuthor(searchCtx.parsedForSeason(seasonNum))
    }

    private suspend fun resolveExpectedEpisodesCount(
        key: MediaKey,
        seasonNum: Int,
        seasonMetaLookup: RutubeSeasonMetadataLookup,
        today: RutubeDateText
    ): RutubeOptionalInt {
        val tmdbEpisodes = suspendRunCatching {
            context.catalog.getSeasonDetails(key, seasonNum)
        }.onFailure { error ->
            context.logger.warn("Rutube: Failed TMDB season $seasonNum lookup: ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())

        val resolved = if (tmdbEpisodes.isNotEmpty()) {
            tmdbEpisodes.count { ep -> val d = ep.airDate; d == null || d <= today.value }
        } else {
            val count = (seasonMetaLookup as? RutubeSeasonMetadataLookup.Present)?.metadata?.episodeCount ?: 0
            if (count > 0) count else -1
        }
        return if (resolved >= 0) RutubeOptionalInt.Present(resolved) else RutubeOptionalInt.Absent
    }

    private suspend fun expandAuthorVideos(searchCtx: SeriesSearchContext, authorId: RutubeAuthorId) {
        val videos = suspendRunCatching {
            repository.getAuthorVideos(authorId = authorId, limit = SEARCH_LIMIT_SERIES)
        }.onFailure { error ->
            context.logger.warn("Rutube: Person API failed for author ${authorId.value}: ${error.message.orEmpty()}")
        }.getOrDefault(emptyList())

        searchCtx.collectMatchingVideos(videos, episodeMatcher)
    }

    private fun scheduleGapQueries(
        request: SeasonSearchRequest,
        seasonNum: Int,
        expectedLookup: RutubeOptionalInt,
        summary: SeasonAuthorSummary,
        sniperSearches: MutableList<RutubeQuery>
    ) {
        val updatedMaxFound = summary.episodes.maxOrNull() ?: 0
        val remainingInnerGaps = (1..updatedMaxFound).filter { it !in summary.episodes }
        val authorComplete = expectedLookup is RutubeOptionalInt.Present && summary.count >= expectedLookup.value
        val dominantName = (summary.dominantAuthorName as? RutubeOptionalText.Present)?.text?.value.orEmpty()

        when {
            authorComplete -> context.logger.info(
                "Rutube: [Gap Analysis: COMPLETE] Season $seasonNum '$dominantName' complete"
            )
            remainingInnerGaps.isNotEmpty() ->
                addInnerGapQueries(context, request, seasonNum, remainingInnerGaps, sniperSearches)
            summary.count == 0 -> addMissingSeasonQueries(request, seasonNum, sniperSearches)
            else -> context.logger.info(
                "Rutube: [Gap Analysis: ONGOING] Season $seasonNum: " +
                    "1..${summary.count}/${formatExpectedCount(expectedLookup).value}"
            )
        }
    }

    private suspend fun executeSniperFallback(
        searchCtx: SeriesSearchContext,
        sniperSearches: List<RutubeQuery>
    ) = coroutineScope {
        if (sniperSearches.isEmpty()) return@coroutineScope
        context.logger.info("Rutube: [Phase 3: Fallback Execution] Executing ${sniperSearches.size} sniper queries")

        val tasks = sniperSearches.distinct().map { query ->
            async {
                requestSemaphore.withPermit {
                    val p1 = repository.searchVideos(
                        query = query,
                        duration = RutubeOptionalDuration.Absent,
                        limit = SEARCH_LIMIT_SERIES,
                        page = 1
                    )
                    if (p1.size >= SEARCH_LIMIT_SERIES) {
                        val p2 = repository.searchVideos(
                            query = query,
                            duration = RutubeOptionalDuration.Absent,
                            limit = SEARCH_LIMIT_SERIES,
                            page = SECOND_PAGE
                        )
                        p1 + p2
                    } else {
                        p1
                    }
                }
            }
        }
        searchCtx.collectMatchingVideos(tasks.awaitAll().flatten(), episodeMatcher)
    }

    private fun summarizeDominantAuthor(seasonEpisodes: List<ParsedRutubeEpisode>): SeasonAuthorSummary {
        val groups = seasonEpisodes.groupBy { ep ->
            when (val name = ep.video.authorName) {
                is RutubeOptionalText.Present -> name.text.value
                RutubeOptionalText.Absent -> DEFAULT_AUTHOR_NAME
            }
        }
        val dominantEntry = groups.maxByOrNull { it.value.distinctBy { ep -> ep.episode }.size }
        val dominantEpisodes = dominantEntry?.value?.map { it.episode }?.distinct()?.sorted().orEmpty()
        val dominantAuthorId = dominantEntry?.value?.firstOrNull()?.video?.authorId ?: RutubeOptionalAuthorId.Absent
        val cleanedName = dominantEntry?.key?.replace("✔", "")?.trim().orEmpty()
        val dominantAuthorName = if (cleanedName.isNotBlank()) {
            RutubeOptionalText.Present(RutubeTextValue(cleanedName))
        } else {
            RutubeOptionalText.Absent
        }
        return SeasonAuthorSummary(
            dominantAuthorId = dominantAuthorId,
            dominantAuthorName = dominantAuthorName,
            episodes = dominantEpisodes
        )
    }

    private fun resolveTargetSeasons(request: SeasonSearchRequest): List<Int> {
        val hint = request.meta.targetSeasonHint
        if (hint is RutubeOptionalInt.Present && hint.value > 0) {
            return listOf(hint.value)
        }
        val total = request.meta.totalSeasonsCount
        val inferredMax = if (total is RutubeOptionalInt.Present) {
            total.value
        } else {
            request.meta.metadataSeasons.maxOfOrNull { it.seasonNumber } ?: DEFAULT_FALLBACK_SEASONS
        }
        return (1..inferredMax.coerceIn(1, MAX_SEASON_RANGE)).toList()
    }
}

private fun buildReleaseConfig(
    request: SeasonSearchRequest,
    searchCtx: SeriesSearchContext,
    targetSeasons: List<Int>
): SeasonReleaseConfig {
    val expectedRuntime = when (val runtime = request.meta.expectedRuntimeMinutes) {
        is RutubeOptionalInt.Present -> runtime.value
        RutubeOptionalInt.Absent -> DEFAULT_RUNTIME_MINUTES
    }
    return SeasonReleaseConfig(
        target = SeasonReleaseTarget(
            key = request.key,
            mainTitle = request.titles.mainTitle,
            targetSeasonHint = request.meta.targetSeasonHint,
            totalSeasonsCount = request.meta.totalSeasonsCount
        ),
        meta = SeasonReleaseMeta(
            targetSeasons = targetSeasons,
            seasonMetadataMap = searchCtx.index.seasonMetadataMap,
            expectedRuntimeMinutes = expectedRuntime
        )
    )
}

private fun addInnerGapQueries(
    context: PluginContext,
    request: SeasonSearchRequest,
    seasonNum: Int,
    remainingInnerGaps: List<Int>,
    sniperSearches: MutableList<RutubeQuery>
) {
    remainingInnerGaps.take(MAX_SNIPER_GAPS_PER_SEASON).forEach { missingEp ->
        val query = RutubeQuery("${request.titles.mainTitle.value} $seasonNum сезон $missingEp серия")
        context.logger.info(
            "Rutube: [Gap Analysis: INNER GAP] S$seasonNum E$missingEp -> '${query.value}'"
        )
        sniperSearches.add(query)
    }
}

private fun addMissingSeasonQueries(
    request: SeasonSearchRequest,
    seasonNum: Int,
    sniperSearches: MutableList<RutubeQuery>
) {
    sniperSearches.add(RutubeQuery("${request.titles.mainTitle.value} $seasonNum сезон"))
    val orig = (request.titles.originalTitle as? RutubeOptionalText.Present)?.text?.value.orEmpty()
    if (orig.isNotBlank() && orig.length >= MIN_DIRECT_ORIGINAL_LENGTH) {
        sniperSearches.add(RutubeQuery("$orig Season $seasonNum"))
    }
}

private fun formatExpectedCount(expectedLookup: RutubeOptionalInt): RutubeTextValue = RutubeTextValue(
    when (expectedLookup) {
        is RutubeOptionalInt.Present -> expectedLookup.value.toString()
        RutubeOptionalInt.Absent -> "?"
    }
)
