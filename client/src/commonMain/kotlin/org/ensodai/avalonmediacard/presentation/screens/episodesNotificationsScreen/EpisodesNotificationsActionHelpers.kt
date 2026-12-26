package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.slot.MarkNotificationsReadCommand
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand

private const val SECTION_TODAY = "today"
private const val SECTION_THIS_WEEK = "this_week"

internal fun SlotData.EpisodesFeed.applyOptimisticAction(
    action: ServerAction
): SlotData.EpisodesFeed = when (action) {
    is ToggleEpisodeWatchedCommand -> applyToggleEpisodeWatched(action)
    is RateEpisodeCommand -> applyRateEpisode(action)
    is SetStatusCommand -> applySetStatus(action)
    is MarkNotificationsReadCommand -> applyMarkAllRead()
    else -> this
}

private fun SlotData.EpisodesFeed.applyToggleEpisodeWatched(
    action: ToggleEpisodeWatchedCommand
): SlotData.EpisodesFeed {
    val counters = WatchedDeltaCounters()
    val updatedSections = sections.map { section ->
        val isRecent = section.sectionId == SECTION_TODAY || section.sectionId == SECTION_THIS_WEEK
        section.copy(
            episodes = section.episodes.map { ep ->
                if (matchesEpisode(ep, action.key, action.seasonNumber, action.episodeNumber)) {
                    counters.recordToggle(ep, action.isWatched, isRecent)
                    ep.withToggledWatched(action)
                } else {
                    ep
                }
            }
        )
    }
    return copy(
        sections = updatedSections,
        totalUnreadCount = (totalUnreadCount + counters.unreadDelta).coerceAtLeast(0),
        recentUnreadCount = (recentUnreadCount + counters.recentUnreadDelta).coerceAtLeast(0),
        unwatchedCount = (unwatchedCount + counters.unwatchedDelta).coerceAtLeast(0)
    )
}

private fun SlotData.EpisodesFeed.applyRateEpisode(
    action: RateEpisodeCommand
): SlotData.EpisodesFeed {
    val updatedSections = sections.map { section ->
        section.copy(
            episodes = section.episodes.map { ep ->
                if (matchesEpisode(ep, action.key, action.seasonNumber, action.episodeNumber)) {
                    ep.copy(userRating = action.rating)
                } else {
                    ep
                }
            }
        )
    }
    return copy(sections = updatedSections)
}

private fun SlotData.EpisodesFeed.applySetStatus(
    action: SetStatusCommand
): SlotData.EpisodesFeed {
    val isCompleted = action.status == MediaStatus.COMPLETED
    var unreadDelta = 0
    val updatedSections = sections.map { section ->
        section.copy(
            episodes = section.episodes.map { ep ->
                val updated = applyStatusToEpisode(ep, action.key, isCompleted)
                if (updated.wasUnreadCleared) unreadDelta--
                updated.episode
            }
        )
    }
    return copy(
        sections = updatedSections,
        totalUnreadCount = (totalUnreadCount + unreadDelta).coerceAtLeast(0)
    )
}

private data class EpisodeStatusUpdate(val episode: NewEpisodeCardItem, val wasUnreadCleared: Boolean)

private fun applyStatusToEpisode(
    ep: NewEpisodeCardItem,
    targetKey: MediaKey,
    isCompleted: Boolean
): EpisodeStatusUpdate {
    if (ep.mediaKey != targetKey) return EpisodeStatusUpdate(ep, wasUnreadCleared = false)
    val cleared = isCompleted && ep.isNew
    return EpisodeStatusUpdate(
        episode = ep.copy(isWatched = isCompleted, isNew = if (isCompleted) false else ep.isNew),
        wasUnreadCleared = cleared
    )
}

private fun SlotData.EpisodesFeed.applyMarkAllRead(): SlotData.EpisodesFeed {
    val updatedSections = sections.map { section ->
        section.copy(episodes = section.episodes.map { it.copy(isNew = false) })
    }
    return copy(
        sections = updatedSections,
        totalUnreadCount = 0,
        recentUnreadCount = 0
    )
}

private class WatchedDeltaCounters(
    var unreadDelta: Int = 0,
    var recentUnreadDelta: Int = 0,
    var unwatchedDelta: Int = 0
) {
    fun recordToggle(ep: NewEpisodeCardItem, targetWatched: Boolean, isRecentSection: Boolean) {
        if (targetWatched) {
            if (ep.isNew) {
                unreadDelta--
                if (isRecentSection) recentUnreadDelta--
            }
            if (!ep.isWatched) unwatchedDelta--
        } else if (ep.isWatched) {
            unwatchedDelta++
        }
    }
}

private fun matchesEpisode(
    ep: NewEpisodeCardItem,
    mediaKey: MediaKey,
    seasonNumber: Int,
    episodeNumber: Int
): Boolean = ep.mediaKey == mediaKey &&
    ep.seasonNumber == seasonNumber &&
    ep.episodeNumber == episodeNumber

private fun NewEpisodeCardItem.withToggledWatched(
    action: ToggleEpisodeWatchedCommand
): NewEpisodeCardItem = copy(
    isWatched = action.isWatched,
    isNew = if (action.isWatched) false else isNew,
    markWatchedAction = ToggleEpisodeWatchedCommand(
        key = action.key,
        seasonNumber = action.seasonNumber,
        episodeNumber = action.episodeNumber,
        isWatched = !action.isWatched
    )
)
