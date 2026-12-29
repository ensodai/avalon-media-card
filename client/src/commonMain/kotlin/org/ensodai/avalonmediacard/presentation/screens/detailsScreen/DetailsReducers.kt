package org.ensodai.avalonmediacard.presentation.screens.detailsScreen

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.IconType
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MarkSeasonWatchedCommand
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.SelectSeasonCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SetRatingCommand
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ToggleCollectionCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.core.extractSlot
import org.ensodai.avalonmediacard.presentation.core.extractSlots
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState

internal object DetailsSlotMapper {

    fun createInitialMirageState(mediaKey: MediaKey, layout: List<LayoutNode>): DetailsViewState {
        fun <T : SlotData> singleSlot(id: SlotId): SduiSlot<T>? =
            layout.firstOrNull { it.slotId == id }
                ?.let { node ->
                    SduiSlot(node.nodeId, SlotUiState(isLoading = true, placeholderTitle = node.title.orEmpty()))
                }

        fun <T : SlotData> multiSlots(id: SlotId): List<SduiSlot<T>> =
            layout.filter { it.slotId == id }
                .map { node ->
                    SduiSlot(node.nodeId, SlotUiState(isLoading = true, placeholderTitle = node.title.orEmpty()))
                }

        return DetailsViewState(
            mediaKey = mediaKey,
            header = singleSlot(SlotId.Header),
            playButtons = singleSlot(SlotId.PlayButtons),
            description = singleSlot(SlotId.Description),
            cast = singleSlot(SlotId.Cast),
            tvSeasons = singleSlot(SlotId.TvSeasons),
            carousels = multiSlots(SlotId.Carousels),
            comments = singleSlot(SlotId.Comments),
            collectionButtons = singleSlot(SlotId.CollectionButtons),
            userActions = singleSlot(SlotId.UserActions),
            syncStatus = singleSlot(SlotId.SyncStatus),
            mediaSourcesList = multiSlots(SlotId.MediaSources),
            torrentInspector = singleSlot(SlotId.TorrentInspector)
        )
    }

    fun applySlotUpdate(
        current: DetailsViewState,
        slotId: SlotId,
        slotsMap: Map<SlotId, Map<String, SlotUpdate>>
    ): DetailsViewState = applyPrimarySlotUpdate(current, slotId, slotsMap)
        ?: applySecondarySlotUpdate(current, slotId, slotsMap)

    private fun applyPrimarySlotUpdate(
        current: DetailsViewState,
        slotId: SlotId,
        slotsMap: Map<SlotId, Map<String, SlotUpdate>>
    ): DetailsViewState? = when (slotId) {
        SlotId.Header -> current.copy(header = slotsMap.extractSlot<SlotData.Header>(SlotId.Header, current.header))
        SlotId.PlayButtons -> current.copy(
            playButtons = slotsMap.extractSlot<SlotData.ButtonGroup>(SlotId.PlayButtons, current.playButtons)
        )
        SlotId.CollectionButtons -> current.copy(
            collectionButtons = slotsMap.extractSlot<SlotData.ButtonGroup>(
                SlotId.CollectionButtons,
                current.collectionButtons
            )
        )
        SlotId.ContinueWatching -> current.copy(
            continueWatching = slotsMap.extractSlot<SlotData.ContinueWatching>(
                SlotId.ContinueWatching,
                current.continueWatching
            )
        )
        SlotId.UserActions -> current.copy(
            userActions = slotsMap.extractSlot<SlotData.UserActions>(SlotId.UserActions, current.userActions)
        )
        SlotId.SyncStatus -> current.copy(
            syncStatus = slotsMap.extractSlot<SlotData.SyncStatus>(SlotId.SyncStatus, current.syncStatus)
        )
        SlotId.Description, SlotId.TvSeasons, SlotId.MediaSources, SlotId.TorrentInspector,
        SlotId.Cast, SlotId.Carousels, SlotId.Comments, SlotId.Sidebar, SlotId.HomeWidget,
        SlotId.Integrations, SlotId.PersonHeader, SlotId.PersonImages, SlotId.PersonBio,
        SlotId.PersonCredits, SlotId.MediaList, SlotId.MediaGrid, SlotId.SearchResults,
        SlotId.HeroBanner, SlotId.CarouselBackdrops, SlotId.Exploration, SlotId.Banner,
        SlotId.EpisodesFeed -> null
    }

    private fun applySecondarySlotUpdate(
        current: DetailsViewState,
        slotId: SlotId,
        slotsMap: Map<SlotId, Map<String, SlotUpdate>>
    ): DetailsViewState = when (slotId) {
        SlotId.Description -> current.copy(
            description = slotsMap.extractSlot<SlotData.Text>(SlotId.Description, current.description)
        )
        SlotId.TvSeasons -> current.copy(
            tvSeasons = slotsMap.extractSlot<SlotData.TvSeasons>(SlotId.TvSeasons, current.tvSeasons)
        )
        SlotId.MediaSources -> current.copy(
            mediaSourcesList = slotsMap.extractSlots<SlotData.MediaSources>(
                SlotId.MediaSources,
                current.mediaSourcesList
            )
        )
        SlotId.TorrentInspector -> current.copy(
            torrentInspector = slotsMap.extractSlot<SlotData.TorrentInspector>(
                SlotId.TorrentInspector,
                current.torrentInspector
            )
        )
        SlotId.Cast -> current.copy(cast = slotsMap.extractSlot<SlotData.Cast>(SlotId.Cast, current.cast))
        SlotId.Carousels -> current.copy(
            carousels = slotsMap.extractSlots<SlotData.Carousel>(SlotId.Carousels, current.carousels)
        )
        SlotId.Comments -> current.copy(
            comments = slotsMap.extractSlot<SlotData.Comments>(SlotId.Comments, current.comments)
        )
        SlotId.Header, SlotId.PlayButtons, SlotId.CollectionButtons, SlotId.ContinueWatching,
        SlotId.UserActions, SlotId.SyncStatus, SlotId.Sidebar, SlotId.HomeWidget,
        SlotId.Integrations, SlotId.PersonHeader, SlotId.PersonImages, SlotId.PersonBio,
        SlotId.PersonCredits, SlotId.MediaList, SlotId.MediaGrid, SlotId.SearchResults,
        SlotId.HeroBanner, SlotId.CarouselBackdrops, SlotId.Exploration, SlotId.Banner,
        SlotId.EpisodesFeed -> current
    }

    fun detailsScreenName(mediaKey: MediaKey): String =
        if (mediaKey.type == EntityType.TV) "TvShowDetails" else "MovieDetails"
}

internal object DetailsOptimisticActionReducer {

    fun reduce(current: DetailsViewState, action: ServerAction): DetailsViewState = when (action) {
        is ToggleEpisodeWatchedCommand -> applyToggleEpisodeWatched(current, action)
        is RateEpisodeCommand -> applyRateEpisode(current, action)
        is ToggleCollectionCommand -> applyToggleCollection(current, action)
        is ToggleCustomListCommand -> applyToggleCustomList(current, action)
        is SetStatusCommand -> applySetStatus(current, action)
        is SetRatingCommand -> applySetRating(current, action)
        is MarkSeasonWatchedCommand -> applyMarkSeasonWatched(current, action)
        is SelectSeasonCommand -> applySelectSeason(current, action)
        else -> current
    }

    private fun applyToggleEpisodeWatched(
        current: DetailsViewState,
        action: ToggleEpisodeWatchedCommand
    ): DetailsViewState = current.updateTvSeasonsData { seasonsData ->
        val updatedContents = seasonsData.seasonContents.toggleEpisodeWatched(action)
        val updatedSeasons = seasonsData.seasons.recalculateSeasonWatched(
            key = action.key,
            targetSeasonNumber = action.seasonNumber,
            updatedContents = updatedContents
        )
        seasonsData.copy(seasons = updatedSeasons, seasonContents = updatedContents)
    }

    private fun applyRateEpisode(
        current: DetailsViewState,
        action: RateEpisodeCommand
    ): DetailsViewState = current.updateTvSeasonsData { seasonsData ->
        val updatedContents = seasonsData.seasonContents.mapValues { (seasonNum, content) ->
            if (seasonNum == action.seasonNumber) {
                content.copy(
                    episodes = content.episodes?.map { ep ->
                        if (ep.episodeNumber == action.episodeNumber) {
                            ep.copy(userRating = action.rating)
                        } else {
                            ep
                        }
                    }
                )
            } else {
                content
            }
        }
        seasonsData.copy(seasonContents = updatedContents)
    }

    private fun applyToggleCollection(
        current: DetailsViewState,
        action: ToggleCollectionCommand
    ): DetailsViewState {
        val group = current.collectionButtons?.state?.data ?: return current
        val updatedButtons = group.buttons.map { btn ->
            if (btn.customLists == null && btn.createListActionTemplate == null) {
                btn.copy(
                    icon = if (action.inCollection) IconType.HEART_FILLED else IconType.HEART,
                    action = ToggleCollectionCommand(action.key, !action.inCollection)
                )
            } else {
                btn
            }
        }
        return current.copy(
            collectionButtons = current.collectionButtons.copy(
                state = current.collectionButtons.state.copy(
                    data = group.copy(buttons = updatedButtons)
                )
            )
        )
    }

    private fun applyToggleCustomList(
        current: DetailsViewState,
        action: ToggleCustomListCommand
    ): DetailsViewState {
        val group = current.collectionButtons?.state?.data ?: return current
        val updatedButtons = group.buttons.map { btn ->
            val lists = btn.customLists ?: return@map btn
            btn.copy(
                customLists = lists.map { list ->
                    if (list.id == action.listId) list.copy(isAdded = !list.isAdded) else list
                }
            )
        }
        return current.copy(
            collectionButtons = current.collectionButtons.copy(
                state = current.collectionButtons.state.copy(
                    data = group.copy(buttons = updatedButtons)
                )
            )
        )
    }

    private fun applySetStatus(
        current: DetailsViewState,
        action: SetStatusCommand
    ): DetailsViewState {
        val userActions = current.userActions?.state?.data ?: return current
        return current.copy(
            userActions = current.userActions.copy(
                state = current.userActions.state.copy(
                    data = userActions.copy(currentStatus = action.status)
                )
            )
        )
    }

    private fun applySetRating(
        current: DetailsViewState,
        action: SetRatingCommand
    ): DetailsViewState {
        val userActions = current.userActions?.state?.data ?: return current
        return current.copy(
            userActions = current.userActions.copy(
                state = current.userActions.state.copy(
                    data = userActions.copy(currentRating = action.rating)
                )
            )
        )
    }

    private fun applyMarkSeasonWatched(
        current: DetailsViewState,
        action: MarkSeasonWatchedCommand
    ): DetailsViewState = current.updateTvSeasonsData { seasonsData ->
        seasonsData.copy(
            seasons = seasonsData.seasons.markSeasonWatched(action),
            seasonContents = seasonsData.seasonContents.markSeasonEpisodesWatched(action)
        )
    }

    private fun applySelectSeason(
        current: DetailsViewState,
        action: SelectSeasonCommand
    ): DetailsViewState = current.updateTvSeasonsData { seasonsData ->
        seasonsData.copy(selectedSeasonNumber = action.seasonNumber)
    }
}
