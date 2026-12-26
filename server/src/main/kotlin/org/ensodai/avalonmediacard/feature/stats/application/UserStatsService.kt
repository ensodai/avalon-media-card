package org.ensodai.avalonmediacard.feature.stats.application

import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.DayActivityDto
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.TopPeopleStatsDto
import org.ensodai.avalonmediacard.contract.model.UserStatsDto
import org.ensodai.avalonmediacard.feature.stats.domain.ActivityDateKey
import org.ensodai.avalonmediacard.feature.stats.domain.ActivityHeatmapCalculator
import org.ensodai.avalonmediacard.feature.stats.domain.ArchetypeClassification
import org.ensodai.avalonmediacard.feature.stats.domain.CinematicArchetypeClassifier
import org.ensodai.avalonmediacard.feature.stats.domain.StatsBreakdownCalculator
import org.ensodai.avalonmediacard.feature.stats.domain.TopPeopleCalculator
import org.ensodai.avalonmediacard.feature.stats.domain.UserMovieStatSnapshot
import org.ensodai.avalonmediacard.feature.stats.infrastructure.StatsMetadataRepository
import org.ensodai.avalonmediacard.feature.stats.infrastructure.UserStatsRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory


/**
 * Сервис-оркестратор расчёта пользовательской статистики.
 * Читает снимки фактов из репозиториев и делегирует вычисления чистым калькуляторам.
 */
@Single
class UserStatsService(
    private val userStatsRepository: UserStatsRepository,
    private val statsMetadataRepository: StatsMetadataRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val archetypeClassifier: CinematicArchetypeClassifier,
    private val mediaCatalog: MediaCatalog,
    private val clock: Clock = Clock.System
) {
    private val logger = LoggerFactory.getLogger(UserStatsService::class.java)

    suspend fun getUserStats(userId: Uuid): UserStatsDto {
        val startedAt = clock.now()
        val locale = resolveUserLocale(userId)

        val movieSnapshots = userStatsRepository.getUserMovieSnapshots(userId)
        val episodeSnapshots = userStatsRepository.getUserEpisodeSnapshots(userId)
        val watchedMediaIds = StatsBreakdownCalculator.extractWatchedMediaIds(movieSnapshots, episodeSnapshots)

        val timeOverview = StatsBreakdownCalculator.calculateTimeStats(movieSnapshots, episodeSnapshots)
        val libraryOverview = StatsBreakdownCalculator.calculateLibraryStats(movieSnapshots, episodeSnapshots)
        val ratingDistribution = StatsBreakdownCalculator.calculateRatingDistribution(movieSnapshots, episodeSnapshots)

        val rawGenres = statsMetadataRepository.getMediaGenres(watchedMediaIds, locale)
        val genreBreakdown = StatsBreakdownCalculator.calculateGenreBreakdown(rawGenres)

        val releaseYears = statsMetadataRepository.getMediaReleaseYears(watchedMediaIds)
        val decadesBreakdown = StatsBreakdownCalculator.calculateDecadesBreakdown(releaseYears)
        val archetype = when (val result = archetypeClassifier.classify(genreBreakdown, decadesBreakdown)) {
            is ArchetypeClassification.Classified -> result.archetype
            ArchetypeClassification.EmptyLibrary -> null
        }

        val topPeople = loadTopPeople(movieSnapshots, watchedMediaIds, locale)

        val startInstant = ActivityHeatmapCalculator.heatmapStartInstant(startedAt)
        val activityEvents = userStatsRepository.getWatchActivitySince(userId, startInstant)
        val activityHeatmap = ActivityHeatmapCalculator.calculateHeatmap(startedAt, activityEvents)

        val rawCountries = statsMetadataRepository.getMediaCountries(watchedMediaIds)
        val countryBreakdown = StatsBreakdownCalculator.calculateCountryBreakdown(rawCountries)
        logStatsTiming(userId, startedAt, watchedMediaIds.size, movieSnapshots.size, episodeSnapshots.size)

        return UserStatsDto(
            timeOverview = timeOverview,
            libraryOverview = libraryOverview,
            genreBreakdown = genreBreakdown,
            ratingDistribution = ratingDistribution,
            topPeople = topPeople,
            archetype = archetype,
            decadesBreakdown = decadesBreakdown,
            activityHeatmap = activityHeatmap,
            countryBreakdown = countryBreakdown
        )
    }

    private fun logStatsTiming(
        userId: Uuid,
        startedAt: kotlin.time.Instant,
        watchedCount: Int,
        moviesCount: Int,
        episodesCount: Int
    ) {
        val elapsedMs = (clock.now() - startedAt).inWholeMilliseconds
        logger.info(
            "[UserStatsService] Stats for user {} calculated in {}ms (watched={}, movies={}, episodes={})",
            userId,
            elapsedMs,
            watchedCount,
            moviesCount,
            episodesCount
        )
    }

    suspend fun getDayActivity(userId: Uuid, date: String): DayActivityDto =
        loadDayActivity(userId, date)

    private suspend fun loadDayActivity(
        userId: Uuid,
        date: String
    ): DayActivityDto {
        val locale = resolveUserLocale(userId)
        val rawItems = userStatsRepository.getDayActivityRaw(userId, date, locale)
        if (rawItems.isEmpty()) {
            return ActivityHeatmapCalculator.calculateDayActivity(ActivityDateKey(date), rawItems, emptyMap())
        }

        val keys = ActivityHeatmapCalculator.extractMediaKeys(rawItems)
        val detailsMap: Map<MediaKey, MediaMetadata> = suspendRunCatching {
            mediaCatalog.getMediaDetailsBatch(
                keys = keys,
                requireSeasons = false,
                requireVideos = false,
                language = locale
            )
        }.getOrDefault(emptyMap())

        return ActivityHeatmapCalculator.calculateDayActivity(ActivityDateKey(date), rawItems, detailsMap)
    }

    private suspend fun loadTopPeople(
        movieSnapshots: List<UserMovieStatSnapshot>,
        watchedMediaIds: Set<Uuid>,
        locale: String
    ): TopPeopleStatsDto {
        if (watchedMediaIds.isEmpty()) return TopPeopleStatsDto(emptyList(), emptyList())

        val ratingsMap = StatsBreakdownCalculator.extractUserRatingsMap(movieSnapshots)
        val directorCredits = statsMetadataRepository.getCreditsByRole(
            watchedMediaIds,
            TopPeopleCalculator.ROLE_DIRECTOR
        )
        val actorCredits = statsMetadataRepository.getCreditsByRole(
            watchedMediaIds,
            TopPeopleCalculator.ROLE_ACTOR
        )

        val directors = TopPeopleCalculator.rankDirectors(directorCredits, watchedMediaIds.size, ratingsMap)
        val actorPreCandidates = TopPeopleCalculator.selectActorPreCandidates(actorCredits, watchedMediaIds.size)
        val preCandidateCreditIds = actorPreCandidates.flatMap { group -> group.credits.map { it.creditId } }
        val selfCreditIds = statsMetadataRepository.findSelfCreditIds(preCandidateCreditIds)
        val actors = TopPeopleCalculator.rankActors(
            actorGroups = actorPreCandidates,
            selfCreditIds = selfCreditIds,
            totalWatchedCount = watchedMediaIds.size,
            movieRatingMap = ratingsMap
        )

        val personIds = (directors.map { it.personUuid } + actors.map { it.personUuid }).distinct()
        return if (personIds.isEmpty()) {
            TopPeopleStatsDto(emptyList(), emptyList())
        } else {
            val namesMap = statsMetadataRepository.getLocalizedPersonNames(personIds, locale)
            val photosMap = statsMetadataRepository.getPersonProfilePhotos(personIds)
            TopPeopleCalculator.buildTopPeopleStats(directors, actors, namesMap, photosMap)
        }
    }

    private suspend fun resolveUserLocale(userId: Uuid): String {
        val settings = userSettingsRepository.getUserSettings(userId)
        return settings.uiLocale.takeIf { it.isNotBlank() } ?: DEFAULT_LOCALE
    }

    private companion object {
        const val DEFAULT_LOCALE = "ru"
    }
}
