package org.ensodai.avalonmediacard.tmdb

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.feature.catalog.domain.EpisodeTitle
import org.ensodai.avalonmediacard.feature.catalog.domain.FreshnessStatus
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalEpisodeTitle
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalExpectedEpisodeCount
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalLastUpdatedAt
import org.ensodai.avalonmediacard.feature.catalog.domain.SeasonCacheSnapshot
import org.ensodai.avalonmediacard.feature.catalog.domain.SeasonFreshnessPolicy

class SeasonFreshnessPolicyTest {

    private val policy = SeasonFreshnessPolicy()
    private val fixedNow = Instant.parse("2026-09-07T12:00:00Z")

    private fun createEpisode(
        number: Int,
        name: String,
        airDate: String? = "2026-09-01",
        stillUrl: String? = "https://image.tmdb.org/still$number.jpg",
        overview: String? = null,
        voteAverage: Double? = null,
        runtime: Int? = null
    ) = EpisodeItem(
        id = "ep-$number",
        episodeNumber = number,
        name = name,
        overview = overview,
        stillUrl = stillUrl,
        airDate = airDate,
        voteAverage = voteAverage,
        runtime = runtime
    )

    @Test
    fun testIsPlaceholderTitle() {
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Эпизод 8"))))
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Эпизод 10"))))
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Episode 1"))))
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Серия 5"))))
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle(""))))
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("   "))))
        assertTrue(policy.isPlaceholderTitle(OptionalEpisodeTitle.Absent))

        assertFalse(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Серая слизь"))))
        assertFalse(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Прощание"))))
        assertFalse(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Трой"))))
        assertFalse(policy.isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle("Пилотная серия"))))
    }

    @Test
    fun testHasPlaceholdersDetection() {
        val todayStr = fixedNow.toString().substringBefore("T")
        val withPlaceholder = listOf(
            createEpisode(1, "Начало", airDate = "2026-08-01"),
            createEpisode(2, "Эпизод 2", airDate = todayStr)
        )
        assertTrue(policy.hasPlaceholders(withPlaceholder, fixedNow))

        val withoutPlaceholder = listOf(
            createEpisode(1, "Начало", airDate = "2026-08-01"),
            createEpisode(2, "Серая слизь", airDate = todayStr)
        )
        assertFalse(policy.hasPlaceholders(withoutPlaceholder, fixedNow))

        val archiveMissingStill = listOf(
            createEpisode(1, "Начало", airDate = "2020-01-01", stillUrl = null)
        )
        assertFalse(policy.hasPlaceholders(archiveMissingStill, fixedNow))

        val recentMissingStill = listOf(
            createEpisode(1, "Начало", airDate = todayStr, stillUrl = null)
        )
        assertTrue(policy.hasPlaceholders(recentMissingStill, fixedNow))
    }

    @Test
    fun testHotWindowDetection() {
        val todayStr = fixedNow.toString().substringBefore("T")
        val episodesToday = listOf(createEpisode(1, "Новый день", airDate = todayStr))
        assertTrue(policy.isInHotWindow(episodesToday, fixedNow))

        val yesterdayStr = (fixedNow - 1.days).toString().substringBefore("T")
        val episodesYesterday = listOf(createEpisode(1, "Вчера", airDate = yesterdayStr))
        assertTrue(policy.isInHotWindow(episodesYesterday, fixedNow))

        val episodesFarPast = listOf(createEpisode(1, "Давным давно", airDate = "2026-01-01"))
        assertFalse(policy.isInHotWindow(episodesFarPast, fixedNow))
    }

    @Test
    fun testActiveOngoingDetection() {
        val futureDate = (fixedNow + 7.days).toString().substringBefore("T")
        val episodesFuture = listOf(createEpisode(1, "Будущая серия", airDate = futureDate))
        assertTrue(policy.isActiveOngoing(episodesFuture, fixedNow, OptionalExpectedEpisodeCount.Unknown))

        val episodesIncomplete = listOf(createEpisode(1, "Серия 1", airDate = "2025-01-01"))
        assertTrue(policy.isActiveOngoing(episodesIncomplete, fixedNow, OptionalExpectedEpisodeCount.Known(10)))

        val episodesArchive = listOf(createEpisode(1, "Серия 1", airDate = "2025-01-01"))
        assertFalse(policy.isActiveOngoing(episodesArchive, fixedNow, OptionalExpectedEpisodeCount.Known(1)))
    }

    @Test
    fun testEvaluateFreshnessStatuses() {
        assertEquals(FreshnessStatus.EXPIRED, policy.evaluate(SeasonCacheSnapshot.Empty, fixedNow))
        assertEquals(
            FreshnessStatus.EXPIRED,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    episodes = emptyList(),
                    lastUpdatedAt = OptionalLastUpdatedAt.Never,
                    expectedEpisodeCount = OptionalExpectedEpisodeCount.Unknown
                ),
                fixedNow
            )
        )

        val placeholderEpisodes = listOf(
            createEpisode(1, "Эпизод 8", airDate = fixedNow.toString().substringBefore("T"))
        )
        assertEquals(
            FreshnessStatus.STALE_REVALIDATE,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    placeholderEpisodes,
                    OptionalLastUpdatedAt.Never,
                    OptionalExpectedEpisodeCount.Unknown
                ),
                fixedNow
            )
        )
        assertEquals(
            FreshnessStatus.STALE_REVALIDATE,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    placeholderEpisodes,
                    OptionalLastUpdatedAt.At(fixedNow - 20.minutes),
                    OptionalExpectedEpisodeCount.Unknown
                ),
                fixedNow
            )
        )
        assertEquals(
            FreshnessStatus.FRESH,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    placeholderEpisodes,
                    OptionalLastUpdatedAt.At(fixedNow - 5.minutes),
                    OptionalExpectedEpisodeCount.Unknown
                ),
                fixedNow
            )
        )

        val hotWindowEpisodes = listOf(
            createEpisode(1, "Реальный заголовок", airDate = fixedNow.toString().substringBefore("T"))
        )
        assertEquals(
            FreshnessStatus.FRESH,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    hotWindowEpisodes,
                    OptionalLastUpdatedAt.At(fixedNow - 10.minutes),
                    OptionalExpectedEpisodeCount.Unknown
                ),
                fixedNow
            )
        )
        assertEquals(
            FreshnessStatus.STALE_REVALIDATE,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    hotWindowEpisodes,
                    OptionalLastUpdatedAt.At(fixedNow - 35.minutes),
                    OptionalExpectedEpisodeCount.Unknown
                ),
                fixedNow
            )
        )
    }

    @Test
    fun testEvaluateArchiveFreshnessStatuses() {
        val archiveEpisodes = listOf(
            createEpisode(1, "Архивная классика", airDate = "2020-01-01")
        )
        assertEquals(
            FreshnessStatus.FRESH,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    archiveEpisodes,
                    OptionalLastUpdatedAt.At(fixedNow - 10.days),
                    OptionalExpectedEpisodeCount.Known(1)
                ),
                fixedNow
            )
        )
        assertEquals(
            FreshnessStatus.STALE_REVALIDATE,
            policy.evaluate(
                SeasonCacheSnapshot.Cached(
                    archiveEpisodes,
                    OptionalLastUpdatedAt.At(fixedNow - 35.days),
                    OptionalExpectedEpisodeCount.Known(1)
                ),
                fixedNow
            )
        )
    }
}
