package org.ensodai.avalonmediacard.feature.catalog.domain

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.koin.core.annotation.Single

enum class FreshnessStatus {
    FRESH,
    STALE_REVALIDATE,
    EXPIRED
}

@JvmInline
value class EpisodeTitle(val value: String)

sealed interface OptionalEpisodeTitle {
    data object Absent : OptionalEpisodeTitle
    data class Present(val title: EpisodeTitle) : OptionalEpisodeTitle
}

sealed interface OptionalExpectedEpisodeCount {
    data object Unknown : OptionalExpectedEpisodeCount
    data class Known(val count: Int) : OptionalExpectedEpisodeCount
}

sealed interface OptionalLastUpdatedAt {
    data object Never : OptionalLastUpdatedAt
    data class At(val instant: Instant) : OptionalLastUpdatedAt
}

sealed interface SeasonCacheSnapshot {
    data object Empty : SeasonCacheSnapshot
    data class Cached(
        val episodes: List<EpisodeItem>,
        val lastUpdatedAt: OptionalLastUpdatedAt,
        val expectedEpisodeCount: OptionalExpectedEpisodeCount
    ) : SeasonCacheSnapshot
}

@Single
class SeasonFreshnessPolicy {

    companion object {
        private val PLACEHOLDER_TITLE_REGEX = Regex("^(?:Эпизод|Episode|Серия)\\s+\\d+$", RegexOption.IGNORE_CASE)

        val PLACEHOLDER_RECHECK_INTERVAL = 15.minutes
        val HOT_WINDOW_RECHECK_INTERVAL = 30.minutes
        val ACTIVE_ONGOING_RECHECK_INTERVAL = 6.hours
        val ARCHIVE_RECHECK_INTERVAL = 30.days
    }

    fun isPlaceholderTitle(title: OptionalEpisodeTitle): Boolean = when (title) {
        OptionalEpisodeTitle.Absent -> true
        is OptionalEpisodeTitle.Present -> {
            val raw = title.title.value
            raw.isBlank() || PLACEHOLDER_TITLE_REGEX.matches(raw.trim())
        }
    }

    fun hasPlaceholders(episodes: List<EpisodeItem>, now: Instant): Boolean {
        val todayPlus3DaysStr = (now + 3.days).toString().substringBefore("T")
        val todayMinus14DaysStr = (now - 14.days).toString().substringBefore("T")

        return episodes.any { ep ->
            val airDate = ep.airDate
            val isRelevantDate = airDate == null || airDate <= todayPlus3DaysStr
            val isPlaceholder = isPlaceholderTitle(OptionalEpisodeTitle.Present(EpisodeTitle(ep.name)))
            val isMissingRecentStill = ep.stillUrl.isNullOrBlank() &&
                airDate != null &&
                airDate >= todayMinus14DaysStr &&
                airDate <= todayPlus3DaysStr

            (isRelevantDate && isPlaceholder) || isMissingRecentStill
        }
    }

    fun isInHotWindow(episodes: List<EpisodeItem>, now: Instant): Boolean {
        val hotWindowStart = (now - 2.days).toString().substringBefore("T")
        val hotWindowEnd = (now + 2.days).toString().substringBefore("T")

        return episodes.any { ep ->
            val airDate = ep.airDate ?: return@any false
            airDate in hotWindowStart..hotWindowEnd
        }
    }

    fun isActiveOngoing(
        episodes: List<EpisodeItem>,
        now: Instant,
        expectedCount: OptionalExpectedEpisodeCount
    ): Boolean {
        val todayPlus2Days = (now + 2.days).toString().substringBefore("T")
        val todayMinus30Days = (now - 30.days).toString().substringBefore("T")

        if (expectedCount is OptionalExpectedEpisodeCount.Known &&
            expectedCount.count > 0 &&
            episodes.size < expectedCount.count
        ) {
            return true
        }

        return episodes.any { ep ->
            val airDate = ep.airDate ?: return@any false
            airDate > todayPlus2Days || airDate >= todayMinus30Days
        }
    }

    fun evaluate(snapshot: SeasonCacheSnapshot, now: Instant): FreshnessStatus = when (snapshot) {
        SeasonCacheSnapshot.Empty -> FreshnessStatus.EXPIRED
        is SeasonCacheSnapshot.Cached -> evaluateCached(snapshot, now)
    }

    private fun evaluateCached(snapshot: SeasonCacheSnapshot.Cached, now: Instant): FreshnessStatus {
        if (snapshot.episodes.isEmpty()) return FreshnessStatus.EXPIRED

        val requiredInterval = when {
            hasPlaceholders(snapshot.episodes, now) -> PLACEHOLDER_RECHECK_INTERVAL
            isInHotWindow(snapshot.episodes, now) -> HOT_WINDOW_RECHECK_INTERVAL
            isActiveOngoing(snapshot.episodes, now, snapshot.expectedEpisodeCount) -> ACTIVE_ONGOING_RECHECK_INTERVAL
            else -> ARCHIVE_RECHECK_INTERVAL
        }
        return when (val updated = snapshot.lastUpdatedAt) {
            OptionalLastUpdatedAt.Never -> FreshnessStatus.STALE_REVALIDATE
            is OptionalLastUpdatedAt.At ->
                if (now - updated.instant >= requiredInterval) {
                    FreshnessStatus.STALE_REVALIDATE
                } else {
                    FreshnessStatus.FRESH
                }
        }
    }
}
