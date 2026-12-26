package org.ensodai.avalonmediacard.presentation.screens.player.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.SetRatingCommand
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerEngine

private val logger = AppLogging.logger("PlayerEpisodeInteractions")

private fun hasSameCanonicalId(a: MediaStream, b: MediaStream): Boolean =
    a.canonicalId.isNotBlank() && a.canonicalId == b.canonicalId

private fun hasSameEpisodeNumber(a: MediaStream, b: MediaStream): Boolean =
    if (a.seasonNumber == null || a.episodeNumber == null) {
        false
    } else {
        a.seasonNumber == b.seasonNumber && a.episodeNumber == b.episodeNumber
    }

private fun isStreamMatching(a: MediaStream, b: MediaStream): Boolean =
    hasSameCanonicalId(a, b) || hasSameEpisodeNumber(a, b) || a.url == b.url

fun PlayerViewModel.onToggleEpisodeWatched(episode: MediaStream) {
    val mediaKey = viewState.value.mediaKey ?: return
    val isMovie = mediaKey.type == EntityType.MOVIE
    val newWatched = !episode.isWatched

    logger.d {
        "onToggleEpisodeWatched: mediaKey=$mediaKey, isMovie=$isMovie, " +
            "newWatched=$newWatched, epId=${episode.canonicalId}"
    }

    updateViewState { state ->
        state.copy(playlist = updatePlaylistWatched(state.playlist, episode, newWatched))
    }

    viewModelScope.launch {
        dispatchWatchedCommand(mediaKey, episode, isMovie, newWatched)
    }
}

private fun updatePlaylistWatched(
    playlist: List<MediaStream>,
    episode: MediaStream,
    newWatched: Boolean
): List<MediaStream> {
    if (playlist.isEmpty()) return listOf(episode.copy(isWatched = newWatched))
    return playlist.map { item ->
        if (isStreamMatching(item, episode)) item.copy(isWatched = newWatched) else item
    }
}

private suspend fun PlayerViewModel.dispatchWatchedCommand(
    mediaKey: MediaKey,
    episode: MediaStream,
    isMovie: Boolean,
    newWatched: Boolean
) {
    val action = if (isMovie) {
        val status = if (newWatched) MediaStatus.COMPLETED else MediaStatus.NONE
        SetStatusCommand(key = mediaKey, status = status)
    } else {
        ToggleEpisodeWatchedCommand(
            key = mediaKey,
            seasonNumber = episode.seasonNumber ?: 1,
            episodeNumber = episode.episodeNumber ?: 1,
            isWatched = newWatched
        )
    }
    executeServerAction(action).let { }
}

fun PlayerViewModel.onRateEpisode(episode: MediaStream, rating: Int) {
    val mediaKey = viewState.value.mediaKey ?: return
    val isMovie = mediaKey.type == EntityType.MOVIE

    logger.d { "onRateEpisode: mediaKey=$mediaKey, isMovie=$isMovie, rating=$rating, epId=${episode.canonicalId}" }

    updateViewState { state ->
        val updatedList = if (state.playlist.isEmpty()) {
            listOf(episode.copy(userRating = rating))
        } else {
            state.playlist.map {
                if (isStreamMatching(it, episode)) it.copy(userRating = rating) else it
            }
        }
        state.copy(playlist = updatedList)
    }

    viewModelScope.launch {
        if (isMovie) {
            executeServerAction(SetRatingCommand(key = mediaKey, rating = rating)).let { }
        } else {
            val season = episode.seasonNumber ?: 1
            val epNum = episode.episodeNumber ?: 1
            executeServerAction(
                RateEpisodeCommand(
                    key = mediaKey,
                    seasonNumber = season,
                    episodeNumber = epNum,
                    rating = rating
                )
            ).let { }
        }
    }
}

fun PlayerViewModel.onChangeDefaultPlayer(engine: PlayerEngine) {
    updateViewState { it.copy(defaultPlayerEngine = engine) }
    viewModelScope.launch {
        appSettings.saveDefaultPlayer(engine)
    }
}

