package org.ensodai.avalonmediacard.presentation.screens.detailsScreen

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.MarkSeasonWatchedCommand
import org.ensodai.avalonmediacard.contract.slot.SeasonContent
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState

internal fun DetailsViewState.updateTvSeasonsData(
    transform: (SlotData.TvSeasons) -> SlotData.TvSeasons
): DetailsViewState {
    val slot = tvSeasons
    val data = slot?.state?.data
    return if (slot == null || data == null) {
        this
    } else {
        copy(
            tvSeasons = slot.copy(
                state = slot.state.copy(data = transform(data))
            )
        )
    }
}

internal fun Map<Int, SeasonContent>.toggleEpisodeWatched(
    action: ToggleEpisodeWatchedCommand
): Map<Int, SeasonContent> = mapValues { (seasonNum, content) ->
    if (seasonNum != action.seasonNumber) return@mapValues content
    content.copy(
        episodes = content.episodes?.map { ep ->
            if (ep.episodeNumber == action.episodeNumber) {
                ep.copy(
                    isWatched = action.isWatched,
                    toggleWatchedAction = ToggleEpisodeWatchedCommand(
                        key = action.key,
                        seasonNumber = action.seasonNumber,
                        episodeNumber = action.episodeNumber,
                        isWatched = !action.isWatched
                    )
                )
            } else {
                ep
            }
        }
    )
}

internal fun List<SeasonItem>.recalculateSeasonWatched(
    key: MediaKey,
    targetSeasonNumber: Int,
    updatedContents: Map<Int, SeasonContent>
): List<SeasonItem> = map { season ->
    if (season.seasonNumber != targetSeasonNumber) return@map season
    val eps = updatedContents[season.seasonNumber]?.episodes.orEmpty()
    val watchedCount = eps.count { it.isWatched }
    val isFullyWatched = watchedCount > 0 && watchedCount >= season.episodeCount
    season.copy(
        isFullyWatched = isFullyWatched,
        isWatching = watchedCount > 0 && watchedCount < season.episodeCount,
        markWatchedAction = MarkSeasonWatchedCommand(key, season.seasonNumber, !isFullyWatched)
    )
}

internal fun List<SeasonItem>.markSeasonWatched(
    action: MarkSeasonWatchedCommand
): List<SeasonItem> = map { season ->
    if (season.seasonNumber == action.seasonNumber) {
        season.copy(
            isFullyWatched = action.isWatched,
            isWatching = false,
            markWatchedAction = MarkSeasonWatchedCommand(
                action.key,
                action.seasonNumber,
                !action.isWatched
            )
        )
    } else {
        season
    }
}

internal fun Map<Int, SeasonContent>.markSeasonEpisodesWatched(
    action: MarkSeasonWatchedCommand
): Map<Int, SeasonContent> = mapValues { (seasonNum, content) ->
    if (seasonNum != action.seasonNumber) return@mapValues content
    content.copy(
        episodes = content.episodes?.map { ep ->
            ep.copy(
                isWatched = action.isWatched,
                toggleWatchedAction = ToggleEpisodeWatchedCommand(
                    key = action.key,
                    seasonNumber = seasonNum,
                    episodeNumber = ep.episodeNumber,
                    isWatched = !action.isWatched
                )
            )
        }
    )
}
