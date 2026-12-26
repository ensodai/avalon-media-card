package org.ensodai.avalonmediacard.service.stats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.Iso3166CountryCode
import org.ensodai.avalonmediacard.contract.model.CriticProfileType
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneType
import org.ensodai.avalonmediacard.feature.stats.domain.ActivityDateKey
import org.ensodai.avalonmediacard.feature.stats.domain.ActivityHeatmapCalculator
import org.ensodai.avalonmediacard.feature.stats.domain.OptionalAverageRating
import org.ensodai.avalonmediacard.feature.stats.domain.OptionalUserRating
import org.ensodai.avalonmediacard.feature.stats.domain.PersonMediaCredit
import org.ensodai.avalonmediacard.feature.stats.domain.TmdbPersonId
import org.ensodai.avalonmediacard.feature.stats.domain.StatsBreakdownCalculator
import org.ensodai.avalonmediacard.feature.stats.domain.TopPeopleCalculator
import org.ensodai.avalonmediacard.feature.stats.domain.UserEpisodeStatSnapshot
import org.ensodai.avalonmediacard.feature.stats.domain.UserMovieStatSnapshot
import org.ensodai.avalonmediacard.feature.stats.domain.WatchActivityEvent
import org.ensodai.avalonmediacard.feature.stats.domain.WatchedCriteria
import org.ensodai.avalonmediacard.feature.stats.infrastructure.DayActivityRawItem


class StatsCalculatorsTest {

    @Test
    fun `watched criteria respects threshold and effective durations`() {
        assertFalse(WatchedCriteria.isMovieConsideredWatched(MediaStatus.WATCHING, 59L))
        assertTrue(WatchedCriteria.isMovieConsideredWatched(MediaStatus.WATCHING, 60L))
        assertTrue(WatchedCriteria.isMovieConsideredWatched(MediaStatus.COMPLETED, 0L))

        assertEquals(
            7200L,
            WatchedCriteria.effectiveMovieDurationSeconds(MediaStatus.COMPLETED, 7200L, 1200L)
        )
        assertEquals(
            1200L,
            WatchedCriteria.effectiveMovieDurationSeconds(MediaStatus.WATCHING, 7200L, 1200L)
        )
        assertEquals(
            2700L,
            WatchedCriteria.effectiveEpisodeDurationSeconds(
                isWatched = true,
                durationSeconds = 2700L,
                progressSeconds = 300L
            )
        )
    }

    @Test
    fun `breakdown calculator computes time library and watched ids`() {
        val m1 = Uuid.random()
        val m2 = Uuid.random()
        val tv1 = Uuid.random()
        val tv2 = Uuid.random()

        val movies = listOf(
            UserMovieStatSnapshot(
                m1,
                MediaType.MOVIE,
                MediaStatus.COMPLETED,
                5000L,
                7200L,
                OptionalUserRating.Rated(9)
            ),
            UserMovieStatSnapshot(m2, MediaType.MOVIE, MediaStatus.NONE, 120L, 6000L, OptionalUserRating.Unrated),
            UserMovieStatSnapshot(tv1, MediaType.TV, MediaStatus.WATCHING, 30L, 0L, OptionalUserRating.Rated(8))
        )
        val episodes = listOf(
            UserEpisodeStatSnapshot(
                tv1,
                isWatched = true,
                progressSeconds = 100L,
                durationSeconds = 3600L,
                userRating = OptionalUserRating.Rated(8)
            ),
            UserEpisodeStatSnapshot(
                tv2,
                isWatched = true,
                progressSeconds = 1800L,
                durationSeconds = 1800L,
                userRating = OptionalUserRating.Unrated
            )
        )

        val time = StatsBreakdownCalculator.calculateTimeStats(movies, episodes)
        assertEquals(122L, time.moviesMinutes)
        assertEquals(90L, time.showsMinutes)
        assertEquals(212L, time.totalMinutes)
        assertEquals(TimeMilestoneType.FIRST_STEPS, time.milestone.type)

        val library = StatsBreakdownCalculator.calculateLibraryStats(movies, episodes)
        assertEquals(2, library.totalMoviesCount)
        assertEquals(2, library.totalEpisodesCount)
        assertEquals(2, library.totalShowsCount)
        assertEquals(1, library.watchingMoviesCount)
        assertEquals(1, library.completedMoviesCount)
        assertEquals(1, library.watchingShowsCount)

        val watchedIds = StatsBreakdownCalculator.extractWatchedMediaIds(movies, episodes)
        assertEquals(setOf(m1, m2, tv1, tv2), watchedIds)
    }

    @Test
    fun `breakdown calculator computes ratings and countries`() {
        val movies = listOf(
            UserMovieStatSnapshot(
                Uuid.random(),
                MediaType.MOVIE,
                MediaStatus.COMPLETED,
                5000L,
                7200L,
                OptionalUserRating.Rated(9)
            ),
            UserMovieStatSnapshot(
                Uuid.random(),
                MediaType.TV,
                MediaStatus.WATCHING,
                30L,
                0L,
                OptionalUserRating.Rated(8)
            )
        )
        val episodes = listOf(
            UserEpisodeStatSnapshot(Uuid.random(), true, 100L, 3600L, OptionalUserRating.Rated(8))
        )

        val ratingDist = StatsBreakdownCalculator.calculateRatingDistribution(movies, episodes)
        assertEquals(8.3, ratingDist.averageRating)
        assertEquals(3, ratingDist.totalRatedCount)
        assertEquals(CriticProfileType.ENTHUSIAST, ratingDist.criticProfile)

        val countries = StatsBreakdownCalculator.calculateCountryBreakdown(
            listOf(Iso3166CountryCode.of("US"), Iso3166CountryCode.of("US"), Iso3166CountryCode.of("JP"))
        )
        assertEquals(2, countries.size)
        assertEquals(Iso3166CountryCode.of("US"), countries.first().countryCode)
        assertEquals(2, countries.first().watchedCount)
    }

    @Test
    fun `top people calculator excludes self cameos and applies threshold`() {
        val dirId = Uuid.random()
        val actorId = Uuid.random()
        val cameoCreditId = Uuid.random()
        val normalCreditId = Uuid.random()
        val media1 = Uuid.random()
        val media2 = Uuid.random()
        val totalWatchedMoreThanTen = 12

        val directors = TopPeopleCalculator.rankDirectors(
            directorCredits = listOf(
                PersonMediaCredit(dirId, TmdbPersonId("101"), media1, Uuid.random()),
                PersonMediaCredit(dirId, TmdbPersonId("101"), media2, Uuid.random())
            ),
            totalWatchedCount = totalWatchedMoreThanTen,
            movieRatingMap = mapOf(media1 to 9, media2 to 7)
        )
        assertEquals(1, directors.size)
        assertEquals(OptionalAverageRating.Present(8.0), directors.single().averageRating)

        val actorGroups = TopPeopleCalculator.selectActorPreCandidates(
            actorCredits = listOf(
                PersonMediaCredit(actorId, TmdbPersonId("202"), media1, cameoCreditId),
                PersonMediaCredit(actorId, TmdbPersonId("202"), media2, normalCreditId)
            ),
            totalWatchedCount = totalWatchedMoreThanTen
        )
        val rankedActors = TopPeopleCalculator.rankActors(
            actorGroups = actorGroups,
            selfCreditIds = setOf(cameoCreditId),
            totalWatchedCount = totalWatchedMoreThanTen,
            movieRatingMap = emptyMap()
        )
        assertTrue(rankedActors.isEmpty())
    }

    @Test
    fun `activity heatmap and day activity compute streaks and parse providers`() {
        val now = Instant.parse("2026-12-10T12:00:00Z")
        val events = listOf(
            WatchActivityEvent(now - 2.days, 1800L, OptionalUserRating.Rated(8)),
            WatchActivityEvent(now - 1.days, 3600L, OptionalUserRating.Rated(9)),
            WatchActivityEvent(now, 1200L, OptionalUserRating.Unrated)
        )

        val heatmap = ActivityHeatmapCalculator.calculateHeatmap(now, events)
        assertEquals(3, heatmap.totalActiveDays)
        assertEquals(3, heatmap.currentStreakDays)
        assertEquals(3, heatmap.longestStreakDays)
        assertEquals(60L, heatmap.peakDayMinutes)

        val rawItems = listOf(
            DayActivityRawItem(
                catalogId = "tmdb",
                externalId = "550",
                mediaType = "movie",
                isEpisode = false,
                seasonNumber = null,
                episodeNumber = null,
                episodeName = null,
                watchedSeconds = 3600L,
                durationSeconds = 7200L,
                isCompleted = true,
                userRating = 9,
                lastWatchedAt = now
            )
        )
        val keys = ActivityHeatmapCalculator.extractMediaKeys(rawItems)
        assertEquals(MediaProvider.Tmdb, keys.single().provider)
        assertEquals(EntityType.MOVIE, keys.single().type)

        val day = ActivityHeatmapCalculator.calculateDayActivity(ActivityDateKey("2026-12-10"), rawItems, emptyMap())
        assertEquals(60L, day.totalMinutes)
        assertEquals(9.0, day.averageRating)
        assertEquals("550", day.items.single().title)
    }
}
