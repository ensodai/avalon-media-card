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

internal data class SeasonSearchRequest(
    val key: MediaKey,
    val targetSeasonHint: Int?,
    val metadataSeasons: List<SeasonMetadata>,
    val totalSeasonsCount: Int?,
    val expectedRuntimeMinutes: Int?,
    val mainTitle: String,
    val originalTitle: String?
)

private class SeriesSearchContext(
    val request: SeasonSearchRequest,
    val mainNorm: String = normalizeTitleForSearch(request.mainTitle),
    val origNorm: String = normalizeTitleForSearch(request.originalTitle ?: ""),
    val mainWords: List<String> = extractSearchTitleKeywords(mainNorm),
    val seasonMetadataMap: Map<Int, SeasonMetadata> = request.metadataSeasons.associateBy { it.seasonNumber },
    val seenIds: MutableSet<String> = mutableSetOf(),
    val parsedEpisodes: MutableList<ParsedRutubeEpisode> = mutableListOf()
) {
    fun collectMatchingVideos(videos: List<RutubeVideoItem>, episodeMatcher: EpisodeMatcher) {
        for (item in videos) {
            if (seenIds.add(item.id) && isValidSeriesCandidate(item)) {
                if (matchesSeriesTitleKeywords(item, mainNorm, origNorm, mainWords)) {
                    parseSeasonEpisodeCandidate(item, episodeMatcher, request.mainTitle, request.targetSeasonHint)
                        ?.let(parsedEpisodes::add)
                }
            }
        }
    }

    fun parsedForSeason(seasonNum: Int): List<ParsedRutubeEpisode> =
        parsedEpisodes.filter { it.season == seasonNum }
}

private data class SeasonAuthorSummary(
    val dominantAuthorId: String?,
    val dominantAuthorName: String?,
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
        val searchCtx = SeriesSearchContext(request)
        val broadQueries = RutubeQueryBuilder.buildBroadSeriesQueries(
            request.mainTitle,
            request.originalTitle,
            request.targetSeasonHint
        )
        context.logger.info(
            "Rutube: [Phase 1: Broad Search] Starting for '${request.mainTitle}' (queries=$broadQueries)"
        )

        val broadResults = broadQueries.map { query ->
            async { repository.searchVideos(query = query, duration = null, limit = SEARCH_LIMIT_SERIES) }
        }.awaitAll().flatten()

        searchCtx.collectMatchingVideos(broadResults, episodeMatcher)
        context.logger.info("Rutube: [Phase 1: Broad Search] Parsed ${searchCtx.parsedEpisodes.size} episodes")

        val targetSeasons = resolveTargetSeasons(request)
        val sniperSearches = runGapAnalysis(searchCtx, targetSeasons)
        executeSniperFallback(searchCtx, sniperSearches)

        val releaseConfig = SeasonReleaseConfig(
            key = request.key,
            mainTitle = request.mainTitle,
            targetSeasonHint = request.targetSeasonHint,
            totalSeasonsCount = request.totalSeasonsCount,
            targetSeasons = targetSeasons,
            seasonMetadataMap = searchCtx.seasonMetadataMap,
            expectedRuntimeMinutes = request.expectedRuntimeMinutes ?: DEFAULT_RUNTIME_MINUTES
        )
        releaseBuilder.buildReleases(releaseConfig, searchCtx.parsedEpisodes)
    }

    private suspend fun runGapAnalysis(
        searchCtx: SeriesSearchContext,
        targetSeasons: List<Int>
    ): List<String> {
        val sniperSearches = mutableListOf<String>()
        val todayStr = LocalDate.now().toString()
        for (seasonNum in targetSeasons) {
            analyzeSingleSeason(searchCtx, seasonNum, todayStr, sniperSearches)
        }
        return sniperSearches
    }

    private suspend fun analyzeSingleSeason(
        searchCtx: SeriesSearchContext,
        seasonNum: Int,
        todayStr: String,
        sniperSearches: MutableList<String>
    ) {
        val seasonMeta = searchCtx.seasonMetadataMap[seasonNum]
        val seasonAirDate = seasonMeta?.airDate
        if (seasonAirDate != null && seasonAirDate > todayStr) {
            context.logger.info("Rutube: [Gap Analysis] Season $seasonNum hasn't aired ($seasonAirDate). Skipping.")
            return
        }

        val expectedEpisodesCount = resolveExpectedEpisodesCount(searchCtx.request.key, seasonNum, seasonMeta, todayStr)
        if (expectedEpisodesCount == 0) {
            context.logger.info("Rutube: [Gap Analysis] Season $seasonNum has 0 aired episodes. Skipping.")
            return
        }

        var summary = summarizeDominantAuthor(searchCtx.parsedForSeason(seasonNum))
        val isAiredComplete = expectedEpisodesCount != null && summary.count >= expectedEpisodesCount
        val canExpand = summary.dominantAuthorId != null &&
            !summary.dominantAuthorName.isNullOrBlank() &&
            summary.dominantAuthorName != DEFAULT_AUTHOR_NAME

        if (!isAiredComplete && canExpand && summary.count >= MIN_AUTHOR_EXPANSION_EPISODES) {
            val authorId = requireNotNull(summary.dominantAuthorId)
            context.logger.info(
                "Rutube: [Phase 2: Author Expansion] Fetching '${summary.dominantAuthorName}' (ID: $authorId)"
            )
            expandAuthorVideos(searchCtx, authorId)
            summary = summarizeDominantAuthor(searchCtx.parsedForSeason(seasonNum))
        }

        scheduleGapQueries(searchCtx.request, seasonNum, expectedEpisodesCount, summary, sniperSearches)
    }

    private suspend fun resolveExpectedEpisodesCount(
        key: MediaKey,
        seasonNum: Int,
        seasonMeta: SeasonMetadata?,
        todayStr: String
    ): Int? {
        val tmdbEpisodes = suspendRunCatching {
            context.catalog.getSeasonDetails(key, seasonNum)
        }.onFailure { error ->
            context.logger.warn("Rutube: Failed TMDB season $seasonNum lookup: ${error.message}")
        }.getOrDefault(emptyList())

        val airedCount = if (tmdbEpisodes.isNotEmpty()) {
            tmdbEpisodes.count { ep -> val d = ep.airDate; d == null || d <= todayStr }
        } else {
            null
        }
        return airedCount ?: seasonMeta?.episodeCount?.takeIf { it > 0 }
    }

    private suspend fun expandAuthorVideos(searchCtx: SeriesSearchContext, authorId: String) {
        val videos = suspendRunCatching {
            repository.getAuthorVideos(authorId = authorId, limit = SEARCH_LIMIT_SERIES)
        }.onFailure { error ->
            context.logger.warn("Rutube: Person API failed for author $authorId: ${error.message}")
        }.getOrDefault(emptyList())

        searchCtx.collectMatchingVideos(videos, episodeMatcher)
    }

    private fun scheduleGapQueries(
        request: SeasonSearchRequest,
        seasonNum: Int,
        expectedEpisodesCount: Int?,
        summary: SeasonAuthorSummary,
        sniperSearches: MutableList<String>
    ) {
        val updatedMaxFound = summary.episodes.maxOrNull() ?: 0
        val remainingInnerGaps = (1..updatedMaxFound).filter { it !in summary.episodes }
        val authorComplete = expectedEpisodesCount != null && summary.count >= expectedEpisodesCount

        when {
            authorComplete -> context.logger.info(
                "Rutube: [Gap Analysis: COMPLETE] Season $seasonNum '${summary.dominantAuthorName}' complete"
            )
            remainingInnerGaps.isNotEmpty() -> {
                remainingInnerGaps.take(MAX_SNIPER_GAPS_PER_SEASON).forEach { missingEp ->
                    val query = "${request.mainTitle} $seasonNum сезон $missingEp серия"
                    context.logger.info("Rutube: [Gap Analysis: INNER GAP] S$seasonNum E$missingEp -> '$query'")
                    sniperSearches.add(query)
                }
            }
            summary.count == 0 -> {
                sniperSearches.add("${request.mainTitle} $seasonNum сезон")
                val orig = request.originalTitle
                if (!orig.isNullOrBlank() && orig.length >= MIN_DIRECT_ORIGINAL_LENGTH) {
                    sniperSearches.add("$orig Season $seasonNum")
                }
            }
            else -> context.logger.info(
                "Rutube: [Gap Analysis: ONGOING] Season $seasonNum: " +
                    "1..${summary.count}/$expectedEpisodesCount"
            )
        }
    }

    private suspend fun executeSniperFallback(
        searchCtx: SeriesSearchContext,
        sniperSearches: List<String>
    ) = coroutineScope {
        if (sniperSearches.isEmpty()) return@coroutineScope
        context.logger.info("Rutube: [Phase 3: Fallback Execution] Executing ${sniperSearches.size} sniper queries")

        val tasks = sniperSearches.distinct().map { query ->
            async {
                requestSemaphore.withPermit {
                    val p1 = repository.searchVideos(
                        query = query,
                        duration = null,
                        limit = SEARCH_LIMIT_SERIES,
                        page = 1
                    )
                    if (p1.size >= SEARCH_LIMIT_SERIES) {
                        val p2 = repository.searchVideos(
                            query = query,
                            duration = null,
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
        val groups = seasonEpisodes.groupBy { it.video.authorName ?: DEFAULT_AUTHOR_NAME }
        val dominantEntry = groups.maxByOrNull { it.value.distinctBy { ep -> ep.episode }.size }
        val dominantEpisodes = dominantEntry?.value?.map { it.episode }?.distinct()?.sorted().orEmpty()
        return SeasonAuthorSummary(
            dominantAuthorId = dominantEntry?.value?.firstOrNull()?.video?.authorId,
            dominantAuthorName = dominantEntry?.key?.replace("✔", "")?.trim(),
            episodes = dominantEpisodes
        )
    }

    private fun resolveTargetSeasons(request: SeasonSearchRequest): List<Int> =
        if (request.targetSeasonHint != null && request.targetSeasonHint > 0) {
            listOf(request.targetSeasonHint)
        } else {
            val inferredMax = request.totalSeasonsCount
                ?: request.metadataSeasons.maxOfOrNull { it.seasonNumber }
                ?: DEFAULT_FALLBACK_SEASONS
            (1..inferredMax.coerceIn(1, MAX_SEASON_RANGE)).toList()
        }
}
