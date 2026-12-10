package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_dialog_episode_prefix
import avalonmediacard.client.generated.resources.episodes_dialog_season_episode
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val DIALOG_SPACING_DP = 16

@Suppress("LongParameterList")
@Composable
fun EpisodeDetailsDialog(
    modifier: Modifier = Modifier,
    title: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    stillUrl: String?,
    airDate: String?,
    durationMinutes: Int?,
    voteAverage: Double?,
    overview: String?,
    isWatched: Boolean,
    userRating: Int? = null,
    onPlay: (() -> Unit)? = null,
    onToggleWatch: (() -> Unit)? = null,
    onRate: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit,
    callerFocusRequester: FocusRequester? = null
) {
    var isRatingPopupOpen by remember { mutableStateOf(false) }
    val headerText = resolveEpisodeHeaderText(seasonNumber, episodeNumber)

    AvalonDialog(
        isOpen = true,
        onDismissRequest = onDismiss,
        callerFocusRequester = callerFocusRequester,
        modifier = modifier
    ) {
        EpisodeDetailsDialogContent(
            headerText, title, stillUrl, airDate, durationMinutes, voteAverage, overview,
            isWatched, userRating, isRatingPopupOpen,
            onOpenRatingPopup = { isRatingPopupOpen = true },
            onDismissRatingPopup = { isRatingPopupOpen = false },
            onPlay = onPlay, onToggleWatch = onToggleWatch, onRate = onRate, onDismiss = onDismiss
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun EpisodeDetailsDialogContent(
    headerText: String?,
    title: String,
    stillUrl: String?,
    airDate: String?,
    durationMinutes: Int?,
    voteAverage: Double?,
    overview: String?,
    isWatched: Boolean,
    userRating: Int?,
    isRatingPopupOpen: Boolean,
    onOpenRatingPopup: () -> Unit,
    onDismissRatingPopup: () -> Unit,
    onPlay: (() -> Unit)?,
    onToggleWatch: (() -> Unit)?,
    onRate: ((Int) -> Unit)?,
    onDismiss: () -> Unit
) {
    val colors = AvalonTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(DIALOG_SPACING_DP.dp)
    ) {
        EpisodeDialogHeader(headerText = headerText, onDismiss = onDismiss)
        EpisodeDialogStillImage(stillUrl = stillUrl, title = title)
        AvalonText(text = title, style = AvalonTheme.typography.sectionTitle, color = colors.textPrimary)
        EpisodeDialogMetaRow(airDate = airDate, durationMinutes = durationMinutes, voteAverage = voteAverage)
        val cleanOverview = overview?.trim()
        if (!cleanOverview.isNullOrEmpty()) {
            AvalonText(text = cleanOverview, style = AvalonTheme.typography.bodySynopsis, color = colors.textBody)
        }
        EpisodeDialogActionsRow(
            isWatched = isWatched,
            userRating = userRating,
            isRatingPopupOpen = isRatingPopupOpen,
            onOpenRatingPopup = onOpenRatingPopup,
            onDismissRatingPopup = onDismissRatingPopup,
            onPlay = onPlay,
            onToggleWatch = onToggleWatch,
            onRate = onRate
        )
    }
}

@Composable
private fun resolveEpisodeHeaderText(seasonNumber: Int?, episodeNumber: Int?): String? = when {
    seasonNumber != null && episodeNumber != null ->
        stringResource(Res.string.episodes_dialog_season_episode, seasonNumber, episodeNumber)
    episodeNumber != null ->
        stringResource(Res.string.episodes_dialog_episode_prefix, episodeNumber)
    else -> null
}

@Suppress("LongParameterList")
@Composable
fun EpisodeDetailsDialog(
    episode: EpisodeItem,
    seasonNumber: Int,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onToggleWatch: (() -> Unit)? = null,
    onRate: ((Int) -> Unit)? = null,
    callerFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) = EpisodeDetailsDialog(
    title = episode.name,
    seasonNumber = seasonNumber,
    episodeNumber = episode.episodeNumber,
    stillUrl = episode.stillUrl,
    airDate = episode.airDate,
    durationMinutes = episode.runtime,
    voteAverage = episode.voteAverage,
    overview = episode.overview,
    isWatched = episode.isWatched,
    userRating = episode.userRating,
    onPlay = onPlay,
    onToggleWatch = onToggleWatch,
    onRate = onRate,
    onDismiss = onDismiss,
    callerFocusRequester = callerFocusRequester,
    modifier = modifier
)

@Suppress("LongParameterList")
@Composable
fun EpisodeDetailsDialog(
    item: NewEpisodeCardItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onToggleWatch: (() -> Unit)? = null,
    onRate: ((Int) -> Unit)? = null,
    callerFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) = EpisodeDetailsDialog(
    title = item.episodeTitle ?: item.showTitle,
    seasonNumber = item.seasonNumber,
    episodeNumber = item.episodeNumber,
    stillUrl = item.stillUrl ?: item.showPosterUrl,
    airDate = item.airDate,
    durationMinutes = item.durationMinutes,
    voteAverage = item.voteAverage,
    overview = item.overview,
    isWatched = item.isWatched,
    userRating = item.userRating,
    onPlay = onPlay,
    onToggleWatch = onToggleWatch,
    onRate = onRate,
    onDismiss = onDismiss,
    callerFocusRequester = callerFocusRequester,
    modifier = modifier
)
