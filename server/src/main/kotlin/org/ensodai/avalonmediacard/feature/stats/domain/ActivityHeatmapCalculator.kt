package org.ensodai.avalonmediacard.feature.stats.domain

import java.time.Instant as JavaInstant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt
import kotlin.time.Instant
import org.ensodai.avalonmediacard.contract.model.ActivityHeatmapDto
import org.ensodai.avalonmediacard.contract.model.DayActivityDto
import org.ensodai.avalonmediacard.contract.model.DayActivityItemDto
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.HeatmapDayDto
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.feature.stats.infrastructure.DayActivityRawItem


@JvmInline
internal value class ActivityDateKey(val value: String)

/**
 * Чистый расчётчик тепловой карты активности (52 недели) и детализации активности за день.
 */
internal object ActivityHeatmapCalculator {
    private const val WEEKS_IN_HEATMAP = 52L
    private const val DAYS_PER_WEEK = 7L
    private const val SECONDS_PER_MINUTE = 60L
    private const val RATING_ROUND_FACTOR = 10

    private class DayAccumulator(
        var totalSeconds: Long,
        var count: Int,
        val ratings: MutableList<Int>
    )

    private data class StreakSummary(
        val currentStreakDays: Int,
        val longestStreakDays: Int
    )

    fun heatmapStartInstant(now: Instant): Instant {
        val today = toUtcLocalDate(now)
        val startDate = heatmapStartDate(today)
        return Instant.fromEpochMilliseconds(
            startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
    }

    fun calculateHeatmap(now: Instant, events: List<WatchActivityEvent>): ActivityHeatmapDto {
        val today = toUtcLocalDate(now)
        val startDate = heatmapStartDate(today)
        val dayMap = accumulateByDate(events)
        val days = buildCalendarDays(startDate, today, dayMap)

        val peakDay = days.maxByOrNull { it.minutes }
        val peakDayDate = if (peakDay != null && peakDay.minutes > 0L) peakDay.date else null
        val streaks = calculateStreaks(days, today)

        return ActivityHeatmapDto(
            days = days,
            totalActiveDays = days.count { it.minutes > 0L },
            currentStreakDays = streaks.currentStreakDays,
            longestStreakDays = streaks.longestStreakDays,
            peakDayDate = peakDayDate,
            peakDayMinutes = peakDay?.minutes ?: 0L
        )
    }

    fun extractMediaKeys(rawItems: List<DayActivityRawItem>): List<MediaKey> =
        rawItems.map(::parseMediaKey).distinct()

    fun calculateDayActivity(
        date: ActivityDateKey,
        rawItems: List<DayActivityRawItem>,
        detailsMap: Map<MediaKey, MediaMetadata>
    ): DayActivityDto {
        if (rawItems.isEmpty()) {
            return DayActivityDto(date = date.value, totalMinutes = 0L, items = emptyList(), averageRating = null)
        }

        val ratings = mutableListOf<Int>()
        var totalSeconds = 0L
        val activityItems = rawItems.map { raw ->
            val key = parseMediaKey(raw)
            val details = detailsMap[key]
            totalSeconds += raw.watchedSeconds
            raw.userRating?.let(ratings::add)

            DayActivityItemDto(
                mediaKey = key,
                title = details?.title ?: raw.externalId,
                posterUrl = details?.posterUrl,
                isEpisode = raw.isEpisode,
                seasonNumber = raw.seasonNumber,
                episodeNumber = raw.episodeNumber,
                episodeTitle = raw.episodeName,
                watchedMinutes = (raw.watchedSeconds / SECONDS_PER_MINUTE).toInt().coerceAtLeast(1),
                durationMinutes = (raw.durationSeconds / SECONDS_PER_MINUTE).toInt(),
                isCompleted = raw.isCompleted,
                userRating = raw.userRating
            )
        }

        val avgRating = if (ratings.isNotEmpty()) {
            (ratings.average() * RATING_ROUND_FACTOR).roundToInt() / RATING_ROUND_FACTOR.toDouble()
        } else {
            null
        }
        return DayActivityDto(
            date = date.value,
            totalMinutes = totalSeconds / SECONDS_PER_MINUTE,
            items = activityItems,
            averageRating = avgRating
        )
    }

    private fun parseMediaKey(raw: DayActivityRawItem): MediaKey {
        val provider = when (raw.catalogId?.lowercase()) {
            "tmdb", null, "" -> MediaProvider.Tmdb
            "trakt" -> MediaProvider.Trakt
            "youtube" -> MediaProvider.Youtube
            else -> MediaProvider.Custom(raw.catalogId)
        }
        val entityType = if (raw.mediaType.equals("movie", ignoreCase = true)) {
            EntityType.MOVIE
        } else {
            EntityType.TV
        }
        return MediaKey(provider, entityType, raw.externalId)
    }

    private fun accumulateByDate(events: List<WatchActivityEvent>): Map<String, DayAccumulator> {
        val dayMap = mutableMapOf<String, DayAccumulator>()
        for (event in events) {
            val dateStr = toUtcLocalDate(event.watchedAt).toString()
            val acc = dayMap.getOrPut(dateStr) { DayAccumulator(0L, 0, mutableListOf()) }
            acc.totalSeconds += event.watchedSeconds
            acc.count += 1
            if (event.userRating is OptionalUserRating.Rated) {
                acc.ratings.add(event.userRating.value)
            }
        }
        return dayMap
    }

    private fun buildCalendarDays(
        startDate: LocalDate,
        today: LocalDate,
        dayMap: Map<String, DayAccumulator>
    ): List<HeatmapDayDto> {
        val days = mutableListOf<HeatmapDayDto>()
        var current = startDate
        while (!current.isAfter(today)) {
            val dateStr = current.toString()
            val acc = dayMap[dateStr]
            val avgRating = if (acc != null && acc.ratings.isNotEmpty()) {
                (acc.ratings.average() * RATING_ROUND_FACTOR).roundToInt() / RATING_ROUND_FACTOR.toDouble()
            } else {
                null
            }
            days.add(
                HeatmapDayDto(
                    date = dateStr,
                    minutes = (acc?.totalSeconds ?: 0L) / SECONDS_PER_MINUTE,
                    count = acc?.count ?: 0,
                    avgRating = avgRating
                )
            )
            current = current.plusDays(1)
        }
        return days
    }

    private fun calculateStreaks(days: List<HeatmapDayDto>, today: LocalDate): StreakSummary {
        var longestStreak = 0
        var runningStreak = 0
        for (day in days) {
            if (day.minutes > 0L) {
                runningStreak++
                if (runningStreak > longestStreak) {
                    longestStreak = runningStreak
                }
            } else {
                runningStreak = 0
            }
        }

        val currentStreak = calculateCurrentStreak(days, today)
        return StreakSummary(currentStreakDays = currentStreak, longestStreakDays = longestStreak)
    }

    private fun calculateCurrentStreak(days: List<HeatmapDayDto>, today: LocalDate): Int {
        val todayIndex = days.indexOfLast { it.date == today.toString() }
        if (todayIndex < 0) return 0
        val anchorIndex = if (days[todayIndex].minutes > 0L) todayIndex else todayIndex - 1
        return days.subList(0, (anchorIndex + 1).coerceAtLeast(0))
            .asReversed()
            .takeWhile { it.minutes > 0L }
            .count()
    }

    private fun toUtcLocalDate(instant: Instant): LocalDate =
        JavaInstant.ofEpochMilli(instant.toEpochMilliseconds())
            .atZone(ZoneOffset.UTC)
            .toLocalDate()

    private fun heatmapStartDate(today: LocalDate): LocalDate {
        val daysSinceMonday = today.dayOfWeek.value - 1
        return today.minusDays(WEEKS_IN_HEATMAP * DAYS_PER_WEEK + daysSinceMonday)
    }
}
