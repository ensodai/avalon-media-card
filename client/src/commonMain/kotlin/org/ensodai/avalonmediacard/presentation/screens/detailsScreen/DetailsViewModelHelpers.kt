package org.ensodai.avalonmediacard.presentation.screens.detailsScreen

import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.SaveEpisodeProgressCommand
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState

internal fun DetailsViewModel.loadDetailsSlots() {
    viewModelScope.launch {
        try {
            logger.d { "[PROFILING] DetailsViewModel start stream: ${Clock.System.now()}" }
            val currentSlotsMap = mutableMapOf<SlotId, MutableMap<String, SlotUpdate>>()
            streamScreenSlots(Screen.Details(mediaKey)).collect { event ->
                handleStreamEvent(event, currentSlotsMap)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Failed to stream details slots for $mediaKey" }
        }
    }
}

private fun DetailsViewModel.handleStreamEvent(
    event: ScreenStreamEvent,
    currentSlotsMap: MutableMap<SlotId, MutableMap<String, SlotUpdate>>
) {
    when (event) {
        is ScreenStreamEvent.Layout ->
            logger.d { "[LAYOUT_STREAM_DUMP] Layout nodes: ${event.nodes}" }
        is ScreenStreamEvent.Update -> {
            val update = event.update
            val stateType = update.state::class.simpleName
            logger.d {
                "[PROFILING] DetailsViewModel SlotUpdate" +
                    "(${update.slotId}, ${stateType ?: "none"}): ${Clock.System.now()}"
            }
            currentSlotsMap.getOrPut(update.slotId) { mutableMapOf() }[update.nodeId] = update
            stateUpdater { current ->
                DetailsSlotMapper.applySlotUpdate(current, update.slotId, currentSlotsMap)
            }
        }
    }
}

internal fun DetailsViewModel.updatePlayingEpisodeForAction(action: ServerAction) {
    when (action) {
        is SaveEpisodeProgressCommand -> updatePlayingEpisode(action.season, action.episode) {
            it.copy(
                watchedProgressSeconds = action.progressSeconds,
                isWatched = if (action.isWatched) true else it.isWatched
            )
        }
        is ToggleEpisodeWatchedCommand ->
            updatePlayingEpisode(action.seasonNumber, action.episodeNumber) {
                it.copy(isWatched = action.isWatched)
            }
        is RateEpisodeCommand ->
            updatePlayingEpisode(action.seasonNumber, action.episodeNumber) {
                it.copy(userRating = action.rating)
            }
        else -> Unit
    }
}

private fun DetailsViewModel.updatePlayingEpisode(
    season: Int,
    episode: Int,
    update: (MediaStream) -> MediaStream
) {
    val state = viewState.value.playerState as? DetailsViewState.PlayerState.Playing ?: return
    val updatedPlaylist = state.playlist.map { ep ->
        if (ep.seasonNumber == season && ep.episodeNumber == episode) update(ep) else ep
    }
    setPlayerState(state.copy(playlist = updatedPlaylist))
}

internal fun DetailsViewModel.applySourceSelectionResult(
    result: SourceSelectionResult,
    providerId: String,
    sourceId: String,
    seasonNumber: Int?,
    episodeNumber: Int?
) {
    when (result) {
        is SourceSelectionResult.Ready -> setPlayerState(
            DetailsViewState.PlayerState.Preparing(
                title = viewState.value.header?.state?.data?.title.orEmpty(),
                hasEpisodes = mediaKey.type == EntityType.TV,
                targetSeason = result.targetSeason ?: seasonNumber,
                targetEpisode = result.targetEpisode ?: episodeNumber,
                playlist = emptyList(),
                sourceType = providerId,
                sourceId = sourceId
            )
        )
        is SourceSelectionResult.RequiresManualMapping -> stateUpdater {
            it.copy(
                torrentInspector = SduiSlot(
                    nodeId = "torrserver-plugin",
                    state = SlotUiState(
                        data = SlotData.TorrentInspector(
                            torrentHash = result.torrentHash,
                            torrentTitle = result.torrentTitle,
                            files = result.files
                        )
                    )
                )
            )
        }
        is SourceSelectionResult.Error -> Unit
    }
}

internal fun DetailsViewModel.handlePlayVideoAction(action: ActionPlayVideo) {
    val serverUrl = tokenStorage.cachedServerUrl?.takeIf { it.isNotBlank() }
        ?: platformServerUrl
    val resolveUrl = { url: String -> StreamUrlResolver.resolveAbsoluteUrl(url, serverUrl) }
    setPlayerState(
        DetailsViewState.PlayerState.Playing(
            streamUrl = resolveUrl(action.url),
            title = action.title,
            streamId = action.streamId,
            duration = action.durationSeconds,
            startPositionSeconds = action.startPositionSeconds,
            playlist = action.playlist.map { it.copy(url = resolveUrl(it.url)) },
            audioTracks = action.audioTracks,
            subtitleTracks = action.subtitleTracks,
            audioTrackIndex = action.audioTrackIndex
        )
    )
}

internal fun DetailsViewModel.handlePreparePlayerAction(action: ActionPreparePlayer) {
    toggleSources(false)
    val canonicalTitle = viewState.value.header?.state?.data?.title
        ?.takeIf { it.isNotBlank() }
        ?: action.title
    setPlayerState(
        DetailsViewState.PlayerState.Preparing(
            title = canonicalTitle,
            hasEpisodes = action.key.type == EntityType.TV,
            playlist = action.playlist,
            targetSeason = action.targetSeason,
            targetEpisode = action.targetEpisode
        )
    )
}
