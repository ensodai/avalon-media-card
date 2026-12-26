package org.ensodai.avalonmediacard.feature.stats.domain

import kotlin.math.roundToLong
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.GenreId
import org.ensodai.avalonmediacard.contract.common.Iso3166CountryCode
import org.ensodai.avalonmediacard.contract.model.CountryStatDto
import org.ensodai.avalonmediacard.contract.model.CriticProfileType
import org.ensodai.avalonmediacard.contract.model.DecadeStatDto
import org.ensodai.avalonmediacard.contract.model.GenreStatDto
import org.ensodai.avalonmediacard.contract.model.LibraryStatsDto
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.RatingDistributionDto
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneDto
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneType
import org.ensodai.avalonmediacard.contract.model.TimeStatsDto


/**
 * Чистые расчётчики агрегатов статистики просмотра, библиотеки, оценок, жанров, эпох и стран.
 */
internal object StatsBreakdownCalculator {
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val HOURS_PER_DAY = 24L
    private const val FIRST_STEPS_HOURS = 5L
    private const val LOTR_MARATHON_HOURS = 30L
    private const val LOTR_TRILOGY_HOURS = 11L
    private const val APOLLO_11_HOURS = 100L
    private const val APOLLO_11_TARGET_PERCENT = 72
    private const val ORBITAL_MISSION_HOURS = 300L

    private const val MIN_RATING = 1
    private const val MAX_RATING = 10
    private const val RATING_ROUND_FACTOR = 10.0
    private const val ENTHUSIAST_THRESHOLD = 8.0
    private const val GENEROUS_THRESHOLD = 7.0
    private const val BALANCED_THRESHOLD = 6.0

    private const val TOP_GENRES_LIMIT = 10
    private const val PERCENT_MULTIPLIER = 100f

    private const val DECADE_1970 = 1970
    private const val DECADE_1979 = 1979
    private const val DECADE_1980 = 1980
    private const val DECADE_1989 = 1989
    private const val DECADE_1990 = 1990
    private const val DECADE_1999 = 1999
    private const val DECADE_2000 = 2000
    private const val DECADE_2009 = 2009
    private const val DECADE_2010 = 2010
    private const val DECADE_2019 = 2019
    private const val DECADE_2020 = 2020

    private val DECADE_PREDICATES: List<Pair<Int, (Int) -> Boolean>> = listOf(
        0 to { year -> year < DECADE_1970 },
        DECADE_1970 to { year -> year in DECADE_1970..DECADE_1979 },
        DECADE_1980 to { year -> year in DECADE_1980..DECADE_1989 },
        DECADE_1990 to { year -> year in DECADE_1990..DECADE_1999 },
        DECADE_2000 to { year -> year in DECADE_2000..DECADE_2009 },
        DECADE_2010 to { year -> year in DECADE_2010..DECADE_2019 },
        DECADE_2020 to { year -> year >= DECADE_2020 }
    )

    fun calculateTimeStats(
        movies: List<UserMovieStatSnapshot>,
        episodes: List<UserEpisodeStatSnapshot>
    ): TimeStatsDto {
        val moviesSeconds = movies
            .filter { it.mediaType == MediaType.MOVIE }
            .sumOf { row ->
                WatchedCriteria.effectiveMovieDurationSeconds(
                    status = row.status,
                    durationSeconds = row.durationSeconds,
                    progressSeconds = row.progressSeconds
                )
            }
        val showsSeconds = episodes.sumOf { row ->
            WatchedCriteria.effectiveEpisodeDurationSeconds(
                isWatched = row.isWatched,
                durationSeconds = row.durationSeconds,
                progressSeconds = row.progressSeconds
            )
        }
        val moviesMinutes = moviesSeconds / SECONDS_PER_MINUTE
        val showsMinutes = showsSeconds / SECONDS_PER_MINUTE
        val totalMinutes = moviesMinutes + showsMinutes
        return TimeStatsDto(
            totalMinutes = totalMinutes,
            moviesMinutes = moviesMinutes,
            showsMinutes = showsMinutes,
            milestone = calculateTimeMilestone(totalMinutes)
        )
    }

    private fun calculateTimeMilestone(totalMinutes: Long): TimeMilestoneDto {
        val hours = totalMinutes / MINUTES_PER_HOUR
        return when {
            hours < FIRST_STEPS_HOURS -> TimeMilestoneDto(TimeMilestoneType.FIRST_STEPS, 0)
            hours < LOTR_MARATHON_HOURS -> {
                val lotrCount = (hours / LOTR_TRILOGY_HOURS).toInt().coerceAtLeast(1)
                TimeMilestoneDto(TimeMilestoneType.LOTR_MARATHON, lotrCount)
            }
            hours < APOLLO_11_HOURS -> TimeMilestoneDto(TimeMilestoneType.APOLLO_11, APOLLO_11_TARGET_PERCENT)
            hours < ORBITAL_MISSION_HOURS -> TimeMilestoneDto(TimeMilestoneType.ORBITAL_MISSION, 0)
            else -> TimeMilestoneDto(TimeMilestoneType.ARCHIVIST, (hours / HOURS_PER_DAY).toInt())
        }
    }

    fun calculateLibraryStats(
        movies: List<UserMovieStatSnapshot>,
        episodes: List<UserEpisodeStatSnapshot>
    ): LibraryStatsDto {
        val movieRows = movies.filter { it.mediaType == MediaType.MOVIE }
        val tvRows = movies.filter { it.mediaType == MediaType.TV }

        val tvMediaIdsFromMovies = tvRows
            .filter { WatchedCriteria.isMovieConsideredWatched(it.status, it.progressSeconds) }
            .mapTo(mutableSetOf()) { it.mediaId }
        val tvMediaIdsFromEpisodes = episodes
            .filter { it.isWatched }
            .mapTo(mutableSetOf()) { it.showMediaId }

        val watchingMoviesCount = movieRows.count { row ->
            row.status == MediaStatus.WATCHING ||
                (row.status == MediaStatus.NONE && row.progressSeconds >= WatchedCriteria.MIN_WATCHED_PROGRESS_SECONDS)
        }

        return LibraryStatsDto(
            totalMoviesCount = movieRows.count {
                WatchedCriteria.isMovieConsideredWatched(it.status, it.progressSeconds)
            },
            totalEpisodesCount = episodes.count { it.isWatched },
            totalShowsCount = (tvMediaIdsFromMovies + tvMediaIdsFromEpisodes).size,
            watchingShowsCount = tvRows.count { it.status == MediaStatus.WATCHING },
            completedShowsCount = tvRows.count { it.status == MediaStatus.COMPLETED },
            onHoldShowsCount = tvRows.count { it.status == MediaStatus.PLANNED },
            dnfShowsCount = tvRows.count { it.status == MediaStatus.DROPPED },
            watchingMoviesCount = watchingMoviesCount,
            completedMoviesCount = movieRows.count { it.status == MediaStatus.COMPLETED },
            onHoldMoviesCount = movieRows.count { it.status == MediaStatus.PLANNED },
            dnfMoviesCount = movieRows.count { it.status == MediaStatus.DROPPED }
        )
    }

    fun extractWatchedMediaIds(
        movies: List<UserMovieStatSnapshot>,
        episodes: List<UserEpisodeStatSnapshot>
    ): Set<Uuid> {
        val fromMovies = movies
            .filter { WatchedCriteria.isMovieConsideredWatched(it.status, it.progressSeconds) }
            .mapTo(mutableSetOf()) { it.mediaId }
        val fromEpisodes = episodes
            .filter { it.isWatched }
            .mapTo(mutableSetOf()) { it.showMediaId }
        return fromMovies + fromEpisodes
    }

    fun extractUserRatingsMap(movies: List<UserMovieStatSnapshot>): Map<Uuid, Int> =
        movies.mapNotNull { row ->
            (row.userRating as? OptionalUserRating.Rated)?.let { row.mediaId to it.value }
        }.toMap()

    fun calculateRatingDistribution(
        movies: List<UserMovieStatSnapshot>,
        episodes: List<UserEpisodeStatSnapshot>
    ): RatingDistributionDto {
        val movieRatings = movies.mapNotNull { (it.userRating as? OptionalUserRating.Rated)?.value }
        val episodeRatings = episodes.mapNotNull { (it.userRating as? OptionalUserRating.Rated)?.value }
        val allRatings = (movieRatings + episodeRatings)
            .filter { it in MIN_RATING..MAX_RATING }

        val distribution = (MIN_RATING..MAX_RATING).associateWith { rating ->
            allRatings.count { it == rating }
        }
        val avg = if (allRatings.isNotEmpty()) {
            (allRatings.average() * RATING_ROUND_FACTOR).roundToLong() / RATING_ROUND_FACTOR
        } else {
            null
        }
        val criticProfile = when {
            avg == null -> CriticProfileType.NO_RATINGS
            avg >= ENTHUSIAST_THRESHOLD -> CriticProfileType.ENTHUSIAST
            avg >= GENEROUS_THRESHOLD -> CriticProfileType.GENEROUS
            avg >= BALANCED_THRESHOLD -> CriticProfileType.BALANCED
            else -> CriticProfileType.STRICT
        }
        return RatingDistributionDto(
            averageRating = avg,
            totalRatedCount = allRatings.size,
            distribution = distribution,
            criticProfile = criticProfile
        )
    }

    fun calculateGenreBreakdown(rawGenres: List<Pair<Int, String>>): List<GenreStatDto> {
        val genreCounts = rawGenres.groupingBy { it }.eachCount()
        val totalHits = genreCounts.values.sum().coerceAtLeast(1)
        return genreCounts.entries
            .sortedByDescending { it.value }
            .take(TOP_GENRES_LIMIT)
            .map { (pair, count) ->
                GenreStatDto(
                    genreId = GenreId(pair.first),
                    genreName = pair.second,
                    watchedCount = count,
                    percentage = (count.toFloat() / totalHits) * PERCENT_MULTIPLIER
                )
            }
    }

    fun calculateDecadesBreakdown(releaseYears: List<Int>): List<DecadeStatDto> =
        DECADE_PREDICATES.map { (startYear, predicate) ->
            DecadeStatDto(startYear = startYear, watchedCount = releaseYears.count(predicate))
        }

    fun calculateCountryBreakdown(rawCountries: List<Iso3166CountryCode>): List<CountryStatDto> {
        val countryCounts = rawCountries.groupingBy { it }.eachCount()
        val totalHits = countryCounts.values.sum().coerceAtLeast(1)
        return countryCounts.entries
            .sortedByDescending { it.value }
            .map { (code, count) ->
                CountryStatDto(
                    countryCode = code,
                    watchedCount = count,
                    percentage = (count.toFloat() / totalHits) * PERCENT_MULTIPLIER
                )
            }
    }
}
