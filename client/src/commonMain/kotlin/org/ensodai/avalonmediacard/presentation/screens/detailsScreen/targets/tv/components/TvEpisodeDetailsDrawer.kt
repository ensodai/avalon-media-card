package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_episodes_mark_watched
import avalonmediacard.client.generated.resources.details_episodes_unmark_watched
import avalonmediacard.client.generated.resources.details_rating_my
import avalonmediacard.client.generated.resources.details_rating_rate
import avalonmediacard.client.generated.resources.details_seasons_completed
import avalonmediacard.client.generated.resources.details_seasons_no_desc
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvEpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerEffect
import org.jetbrains.compose.resources.stringResource

private const val OVERVIEW_SCROLL_STEP_PX = 120f
private const val RATING_ROUND_FACTOR = 10

@Composable
internal fun TvEpisodeDetailsDrawer(
    isOpen: Boolean,
    episode: EpisodeItem?,
    selectedSeasonNumber: Int,
    callerFocusRequester: FocusRequester? = null,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit
) {
    if (!isOpen || episode == null) return
    var isRatingPopupOpen by remember { mutableStateOf(false) }

    TvDrawerEffect(
        title = "${episode.episodeNumber}. ${episode.name}",
        subtitle = episode.airDate,
        icon = Lucide.Info,
        callerFocusRequester = callerFocusRequester,
        onDismiss = onDismiss
    ) {
        EpisodeDetailsDrawerList(
            episode = episode,
            onOpenRatingPopup = { isRatingPopupOpen = true },
            onAction = onAction
        )
    }

    if (isRatingPopupOpen) {
        TvEpisodeRatingPopup(
            currentRating = episode.userRating,
            onDismiss = { isRatingPopupOpen = false },
            onRate = { rating ->
                isRatingPopupOpen = false
                val playAct = episode.playAction as? ActionPreparePlayer
                if (playAct != null) {
                    onAction(RateEpisodeCommand(playAct.key, selectedSeasonNumber, episode.episodeNumber, rating))
                }
            }
        )
    }
}

@Composable
private fun EpisodeDetailsDrawerList(
    episode: EpisodeItem,
    onOpenRatingPopup: () -> Unit,
    onAction: (Action) -> Unit
) {
    val userRating = episode.userRating
    val hasRating = userRating != null && userRating > 0
    val rateLabel = if (hasRating && userRating != null) {
        stringResource(Res.string.details_rating_my, userRating)
    } else {
        stringResource(Res.string.details_rating_rate)
    }
    val watchedLabel = if (episode.isWatched) {
        stringResource(Res.string.details_episodes_unmark_watched)
    } else {
        stringResource(Res.string.details_episodes_mark_watched)
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "episode_metadata_badges") { EpisodeMetadataBadgesRow(episode = episode) }
        item(key = "episode_action_rate") {
            AvalonTvDrawerItem(
                title = rateLabel,
                icon = Lucide.Star,
                isSelected = hasRating,
                onClick = onOpenRatingPopup
            )
        }
        item(key = "episode_action_toggle_watched") {
            AvalonTvDrawerItem(
                title = watchedLabel,
                icon = if (episode.isWatched) Lucide.EyeOff else Lucide.CheckCheck,
                isSelected = episode.isWatched,
                onClick = { episode.toggleWatchedAction?.let(onAction) }
            )
        }
        item(key = "episode_overview_block") { EpisodeOverviewScrollableBlock(overview = episode.overview) }
    }
}

@Composable
private fun EpisodeMetadataBadgesRow(episode: EpisodeItem) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val typography = AvalonTheme.typography
    val runtime = episode.runtime
    val voteAvg = episode.voteAverage

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (runtime != null && runtime > 0) {
            Box(
                modifier = Modifier
                    .clip(shapes.micro)
                    .background(colors.bgElevated)
                    .border(1.dp, colors.borderSubtle, shapes.micro)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                AvalonText(
                    text = stringResource(Res.string.player_duration_mins_single_fmt, runtime),
                    style = typography.metadata,
                    color = colors.textSecondary
                )
            }
        }
        if (voteAvg != null && voteAvg > 0.0) {
            EpisodeDrawerRatingBadge(voteAvg = voteAvg)
        }
        if (episode.isWatched) {
            EpisodeDrawerWatchedBadge()
        }
    }
}

@Composable
private fun EpisodeDrawerRatingBadge(voteAvg: Double) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val formattedRating = ((voteAvg * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_FACTOR.toDouble()).toString()
    Row(
        modifier = Modifier
            .clip(shapes.micro)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderSubtle, shapes.micro)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(Lucide.Star, contentDescription = null, tint = colors.accentGold, modifier = Modifier.size(12.dp))
        AvalonText(text = formattedRating, style = AvalonTheme.typography.metadata, color = colors.accentGold)
    }
}

@Composable
private fun EpisodeDrawerWatchedBadge() {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Row(
        modifier = Modifier
            .clip(shapes.micro)
            .background(colors.statusLive.copy(alpha = 0.15f))
            .border(1.dp, colors.statusLive.copy(alpha = 0.35f), shapes.micro)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(Lucide.Check, contentDescription = null, tint = colors.statusLive, modifier = Modifier.size(12.dp))
        AvalonText(
            text = stringResource(Res.string.details_seasons_completed),
            style = AvalonTheme.typography.labelSmall,
            color = colors.statusLive
        )
    }
}

@Composable
private fun EpisodeOverviewScrollableBlock(overview: String?) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val overviewScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var isTextFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .clip(shapes.control)
            .background(if (isTextFocused) colors.bgElevated else colors.bgSurface)
            .border(
                width = 1.dp,
                color = if (isTextFocused) colors.accentPrimary else colors.borderSubtle,
                shape = shapes.control
            )
            .onFocusChanged { isTextFocused = it.isFocused }
            .onKeyEvent { event -> handleOverviewKeyEvent(event, overviewScrollState, coroutineScope) }
            .focusable()
            .verticalScroll(overviewScrollState)
            .padding(16.dp)
    ) {
        AvalonText(
            text = overview?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.details_seasons_no_desc),
            style = AvalonTheme.typography.bodyMedium,
            color = if (isTextFocused) colors.textPrimary else colors.textSecondary
        )
    }
}

private fun handleOverviewKeyEvent(
    event: KeyEvent,
    scrollState: ScrollState,
    coroutineScope: CoroutineScope
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionDown -> if (scrollState.canScrollForward) {
            coroutineScope.launch { scrollState.animateScrollBy(OVERVIEW_SCROLL_STEP_PX) }
            true
        } else {
            false
        }
        Key.DirectionUp -> if (scrollState.canScrollBackward) {
            coroutineScope.launch { scrollState.animateScrollBy(-OVERVIEW_SCROLL_STEP_PX) }
            true
        } else {
            false
        }
        else -> false
    }
}
