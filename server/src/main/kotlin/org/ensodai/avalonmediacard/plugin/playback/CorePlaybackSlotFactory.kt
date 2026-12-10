package org.ensodai.avalonmediacard.plugin.playback

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.ActionOpenSources
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.ButtonItem
import org.ensodai.avalonmediacard.contract.slot.IconType
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate

private const val WATCHED_RATIO_THRESHOLD = 0.95

class CorePlaybackSlotFactory(
    private val pluginId: String = "core",
    private val context: PluginContext
) {
    fun buildPlayButtonsFlow(
        key: MediaKey,
        userId: Uuid?,
        isTvShow: Boolean,
        locale: String = "ru"
    ): Flow<SlotUpdate> {
        val isEn = locale.startsWith("en", ignoreCase = true)
        val moviesFlow = userId?.let { context.userMovies.observeUserMovies(it) } ?: flowOf(emptyList())
        val bindingFlow = userId?.let { context.userMediaBindings.observeActiveBinding(it, key.id) } ?: flowOf(null)

        return combine(bindingFlow, moviesFlow) { binding, userMovies ->
            when {
                binding == null -> buildNoBindingSlot(key, isEn)
                key.type == EntityType.MOVIE || !isTvShow -> buildMovieSlot(key, userMovies, isEn)
                else -> buildSeriesSlot(key, userId, isEn)
            }
        }
    }

    private fun buildNoBindingSlot(key: MediaKey, isEn: Boolean): SlotUpdate = SlotUpdate(
        slotId = SlotId.PlayButtons,
        nodeId = pluginId,
        state = SlotState.Content(
            SlotData.ButtonGroup(
                buttons = listOf(
                    ButtonItem(
                        label = if (isEn) "Watch Online" else "Смотреть онлайн",
                        icon = IconType.PLAY,
                        action = ActionOpenSources(key = key)
                    )
                )
            )
        )
    )

    private fun buildMovieSlot(
        key: MediaKey,
        userMovies: List<org.ensodai.avalonmediacard.contract.model.UserMovieItem>,
        isEn: Boolean
    ): SlotUpdate {
        val userMovie = userMovies.find { it.mediaId == key.id }
        val hasProgress = userMovie != null &&
            userMovie.progressSeconds > 0 &&
            userMovie.status != MediaStatus.COMPLETED
        val buttonLabel = when {
            hasProgress && isEn -> "Continue Watching"
            hasProgress -> "Продолжить просмотр"
            isEn -> "Watch Movie"
            else -> "Смотреть фильм"
        }
        return SlotUpdate(
            slotId = SlotId.PlayButtons,
            nodeId = pluginId,
            state = SlotState.Content(
                SlotData.ButtonGroup(
                    buttons = listOf(
                        ButtonItem(
                            label = buttonLabel,
                            icon = IconType.PLAY,
                            action = ActionPreparePlayer(key = key, title = if (isEn) "Movie" else "Фильм")
                        )
                    )
                )
            )
        )
    }

    private suspend fun buildSeriesSlot(key: MediaKey, userId: Uuid?, isEn: Boolean): SlotUpdate {
        val userEpisodes = userId?.let { context.userEpisodes.getEpisodesProgress(it, key.id) } ?: emptyList()
        val (targetSeason, targetEpisode, hasActiveProgress) = resolveSeriesCursor(userEpisodes)
        val buttonLabel = formatSeriesButtonLabel(targetSeason, targetEpisode, hasActiveProgress, isEn)

        return SlotUpdate(
            slotId = SlotId.PlayButtons,
            nodeId = pluginId,
            state = SlotState.Content(
                SlotData.ButtonGroup(
                    buttons = listOf(
                        ButtonItem(
                            label = buttonLabel,
                            icon = IconType.PLAY,
                            action = ActionPreparePlayer(
                                key = key,
                                title = if (isEn) "Series" else "Сериал",
                                targetSeason = targetSeason,
                                targetEpisode = targetEpisode
                            )
                        )
                    )
                )
            )
        )
    }

    private fun resolveSeriesCursor(userEpisodes: List<UserEpisodeProgress>): Triple<Int?, Int?, Boolean> {
        val recent = userEpisodes.filter { it.isWatched || it.progressSeconds > 0 }
            .maxWithOrNull(
                compareBy<UserEpisodeProgress> { it.lastWatchedAtEpochMs ?: 0L }
                    .thenBy { it.season }
                    .thenBy { it.episode }
            ) ?: return Triple(null, null, false)

        val duration = if (recent.durationSeconds > 0) recent.durationSeconds else Long.MAX_VALUE
        val hasActiveProgress = recent.progressSeconds > 0L &&
            recent.progressSeconds < (duration * WATCHED_RATIO_THRESHOLD).toLong()
        val targetEpisode = if (hasActiveProgress || !recent.isWatched) recent.episode else recent.episode + 1
        return Triple(recent.season, targetEpisode, hasActiveProgress)
    }

    private fun formatSeriesButtonLabel(
        targetSeason: Int?,
        targetEpisode: Int?,
        hasActiveProgress: Boolean,
        isEn: Boolean
    ): String {
        if (targetSeason == null || targetEpisode == null) {
            return if (isEn) "Watch Series" else "Смотреть сериал"
        }
        val prefix = when {
            hasActiveProgress && isEn -> "Continue"
            hasActiveProgress -> "Продолжить"
            isEn -> "Watch"
            else -> "Смотреть"
        }
        val s = targetSeason.toString().padStart(2, '0')
        val e = targetEpisode.toString().padStart(2, '0')
        return "$prefix S${s}E$e"
    }
}
