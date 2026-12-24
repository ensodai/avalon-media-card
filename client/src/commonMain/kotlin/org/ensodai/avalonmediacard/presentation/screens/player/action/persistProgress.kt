package org.ensodai.avalonmediacard.presentation.screens.player.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.SaveEpisodeProgressCommand
import org.ensodai.avalonmediacard.contract.slot.SaveMovieProgressCommand
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import kotlin.coroutines.EmptyCoroutineContext

private val logger = AppLogging.logger("PlayerProgress")
private const val WATCHED_THRESHOLD = 0.9

fun PlayerViewModel.persistProgress(state: PlayerViewState, force: Boolean = false) {
    val mediaKey = state.mediaKey
    if (!shouldPersistProgress(state, force, mediaKey)) return

    val resolvedKey = mediaKey ?: return
    val currentSeconds = state.currentTime.toLong()
    lastPersistedSeconds = currentSeconds

    viewModelScope.launch {
        val context = if (force) NonCancellable else EmptyCoroutineContext
        withContext(context) {
            try {
                logger.d {
                    "persistProgress: type=${resolvedKey.type}, id=${resolvedKey.id}, " +
                        "pos=${currentSeconds}s/${state.duration.toLong()}s"
                }
                sendProgressToServer(state, resolvedKey, currentSeconds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e(e) { "Failed to persist progress: ${e.message.orEmpty()}" }
            }
        }
    }
}

private fun PlayerViewModel.shouldPersistProgress(
    state: PlayerViewState,
    force: Boolean,
    mediaKey: MediaKey?
): Boolean {
    val isExcludedMode = state.mode == PlayerMode.TEST_PREVIEW || state.mode == PlayerMode.WATCH_PARTY
    val isIdle = !force && state.status == PlaybackStatus.IDLE
    val hasValidRange = state.currentTime > 0.0 && state.duration > 0.0
    val isDuplicateSecond = !force && state.currentTime.toLong() == lastPersistedSeconds
    return !isExcludedMode && !isIdle && mediaKey != null && hasValidRange && !isDuplicateSecond
}

private suspend fun PlayerViewModel.sendProgressToServer(
    state: PlayerViewState,
    mediaKey: MediaKey,
    currentSeconds: Long
) {
    val duration = state.duration
    if (mediaKey.type == EntityType.TV) {
        saveTvEpisodeProgress(state, mediaKey, currentSeconds, duration)
    } else if (mediaKey.type == EntityType.MOVIE) {
        val _ = executeServerAction(
            SaveMovieProgressCommand(
                mediaId = mediaKey.id,
                progressSeconds = currentSeconds,
                durationSeconds = duration.toLong(),
                isWatched = state.currentTime >= duration * WATCHED_THRESHOLD
            )
        )
    }
}

private suspend fun PlayerViewModel.saveTvEpisodeProgress(
    state: PlayerViewState,
    mediaKey: MediaKey,
    currentSeconds: Long,
    duration: Double
) {
    val playingEp = state.playlist.find { it.url == state.currentStreamUrl }
        ?: state.currentEpisode
    val season = playingEp?.seasonNumber ?: return
    val episode = playingEp.episodeNumber ?: return
    val _ = executeServerAction(
        SaveEpisodeProgressCommand(
            mediaId = mediaKey.id,
            season = season,
            episode = episode,
            progressSeconds = currentSeconds,
            durationSeconds = duration.toLong(),
            isWatched = playingEp.isWatched || (state.currentTime >= duration * WATCHED_THRESHOLD)
        )
    )
}
