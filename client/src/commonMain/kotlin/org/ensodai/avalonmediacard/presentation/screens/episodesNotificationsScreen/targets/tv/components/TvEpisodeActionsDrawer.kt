package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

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
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_episodes_unmark_watched
import avalonmediacard.client.generated.resources.details_rating_my
import avalonmediacard.client.generated.resources.details_rating_rate
import avalonmediacard.client.generated.resources.details_seasons_completed
import avalonmediacard.client.generated.resources.details_seasons_no_desc
import avalonmediacard.client.generated.resources.episodes_notifications_about_show
import avalonmediacard.client.generated.resources.episodes_notifications_mark_watched
import avalonmediacard.client.generated.resources.episodes_notifications_watch_episode
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Star
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvEpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerEffect
import org.jetbrains.compose.resources.stringResource

private const val STAR_GOLD_HEX = 0xFFFFC107
private const val WATCHED_GREEN_HEX = 0xFF4CAF50
private const val WATCHED_BG_ALPHA = 0.15f
private const val BADGE_BG_ALPHA = 0.08f
private const val DURATION_TEXT_ALPHA = 0.8f
private const val OVERVIEW_BG_FOCUSED_ALPHA = 0.08f
private const val OVERVIEW_BG_DEFAULT_ALPHA = 0.03f
private const val OVERVIEW_TEXT_ALPHA = 0.9f
private const val OVERVIEW_SCROLL_STEP_PX = 120f
private const val RATING_ROUND_FACTOR = 10

/**
 * Выдвижная правая ТВ-шторка с действиями над серией из уведомлений.
 */
@Composable
fun TvEpisodeActionsDrawer(
    isOpen: Boolean,
    episode: NewEpisodeCardItem?,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit
) {
    if (!isOpen || episode == null) return
    var isRatingPopupOpen by remember { mutableStateOf(false) }

    TvDrawerEffect(
        title = episode.episodeTitle ?: episode.showTitle,
        subtitle = formatDrawerSubtitle(episode),
        icon = Lucide.Info,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "tv_episode_badges") { TvEpisodeDrawerBadges(episode = episode) }
            tvEpisodePrimaryActions(episode, onDismiss, onAction)
            tvEpisodeSecondaryActions(episode, onDismiss, onAction) { isRatingPopupOpen = true }
            item(key = "episode_overview_block") { TvEpisodeOverviewBlock(overview = episode.overview) }
        }
    }

    if (isRatingPopupOpen) {
        TvDrawerRatingDialog(episode, onDismissPopup = { isRatingPopupOpen = false }, onAction = onAction)
    }
}

@Composable
private fun TvDrawerRatingDialog(
    episode: NewEpisodeCardItem,
    onDismissPopup: () -> Unit,
    onAction: (Action) -> Unit
) {
    TvEpisodeRatingPopup(
        currentRating = episode.userRating,
        onDismiss = onDismissPopup,
        onRate = { rating ->
            onDismissPopup()
            val seasonNum = episode.seasonNumber ?: 1
            val epNum = episode.episodeNumber ?: 1
            onAction(RateEpisodeCommand(episode.mediaKey, seasonNum, epNum, rating))
        }
    )
}

private fun formatDrawerSubtitle(episode: NewEpisodeCardItem): String {
    val episodePrefix = when {
        episode.seasonNumber != null && episode.episodeNumber != null -> {
            "S${episode.seasonNumber ?: "none"} · E${episode.episodeNumber ?: "none"}"
        }
        episode.episodeNumber != null -> "E${episode.episodeNumber ?: "none"}"
        else -> ""
    }
    return if (episodePrefix.isNotBlank()) "$episodePrefix · ${episode.showTitle}" else episode.showTitle
}

@Composable
private fun TvEpisodeDrawerBadges(episode: NewEpisodeCardItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val duration = episode.durationMinutes
        if (duration != null && duration > 0) {
            Box(
                modifier = Modifier
                    .clip(AvalonTheme.shapes.micro)
                    .background(Color.White.copy(alpha = BADGE_BG_ALPHA))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                AvalonText(
                    text = stringResource(Res.string.player_duration_mins_single_fmt, duration),
                    style = AvalonTheme.typography.microCaption,
                    color = Color.White.copy(alpha = DURATION_TEXT_ALPHA)
                )
            }
        }
        val voteAvg = episode.voteAverage
        if (voteAvg != null && voteAvg > 0.0) {
            TvDrawerVoteBadge(voteAverage = voteAvg)
        }
        if (episode.isWatched) {
            TvDrawerWatchedBadge()
        }
    }
}

@Composable
private fun TvDrawerVoteBadge(voteAverage: Double) {
    val formattedRating = ((voteAverage * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_FACTOR.toDouble()).toString()
    val starColor = Color(STAR_GOLD_HEX)
    Row(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(Color.White.copy(alpha = BADGE_BG_ALPHA))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = starColor,
            modifier = Modifier.size(12.dp)
        )
        AvalonText(
            text = formattedRating,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Bold,
            color = starColor
        )
    }
}

@Composable
private fun TvDrawerWatchedBadge() {
    val greenColor = Color(WATCHED_GREEN_HEX)
    Row(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(greenColor.copy(alpha = WATCHED_BG_ALPHA))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Check,
            contentDescription = null,
            tint = greenColor,
            modifier = Modifier.size(12.dp)
        )
        AvalonText(
            text = stringResource(Res.string.details_seasons_completed),
            style = AvalonTheme.typography.monoTech,
            fontWeight = FontWeight.SemiBold,
            color = greenColor
        )
    }
}

private fun LazyListScope.tvEpisodePrimaryActions(
    episode: NewEpisodeCardItem,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit
) {
    episode.playAction?.let { playAction ->
        item(key = "action_play_episode") {
            AvalonTvDrawerItem(
                title = stringResource(Res.string.episodes_notifications_watch_episode),
                icon = Lucide.Play,
                onClick = { onDismiss(); onAction(playAction) }
            )
        }
    }
    episode.markWatchedAction?.let { markWatchedAction ->
        item(key = "action_toggle_watched") {
            val res = if (episode.isWatched) {
                Res.string.details_episodes_unmark_watched
            } else {
                Res.string.episodes_notifications_mark_watched
            }
            AvalonTvDrawerItem(
                title = stringResource(res),
                icon = if (episode.isWatched) Lucide.EyeOff else Lucide.CheckCheck,
                isSelected = episode.isWatched,
                onClick = { onAction(markWatchedAction) }
            )
        }
    }
}

private fun LazyListScope.tvEpisodeSecondaryActions(
    episode: NewEpisodeCardItem,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit,
    onOpenRating: () -> Unit
) {
    item(key = "action_rate_episode") {
        val userRating = episode.userRating
        val hasRating = userRating != null && userRating > 0
        val ratingTitle = if (hasRating) {
            stringResource(Res.string.details_rating_my, userRating)
        } else {
            stringResource(Res.string.details_rating_rate)
        }
        AvalonTvDrawerItem(ratingTitle, icon = Lucide.Star, isSelected = hasRating, onClick = onOpenRating)
    }
    episode.openDetailsAction?.let { openDetailsAction ->
        item(key = "action_open_details") {
            AvalonTvDrawerItem(
                title = stringResource(Res.string.episodes_notifications_about_show),
                icon = Lucide.ChevronRight,
                onClick = { onDismiss(); onAction(openDetailsAction) }
            )
        }
    }
}

@Composable
private fun TvEpisodeOverviewBlock(overview: String?) {
    val overviewScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var isTextFocused by remember { mutableStateOf(false) }
    val bgAlpha = if (isTextFocused) OVERVIEW_BG_FOCUSED_ALPHA else OVERVIEW_BG_DEFAULT_ALPHA
    val borderColor = if (isTextFocused) AvalonTheme.colors.primary else Color.White.copy(alpha = BADGE_BG_ALPHA)
    val shape = AvalonTheme.shapes.media

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = bgAlpha))
            .border(width = 1.dp, color = borderColor, shape = shape)
            .onFocusChanged { isTextFocused = it.isFocused }
            .onKeyEvent { event -> handleOverviewKeyScroll(event, overviewScrollState, coroutineScope) }
            .focusable()
            .verticalScroll(overviewScrollState)
            .padding(16.dp)
    ) {
        AvalonText(
            text = overview?.takeIf { it.isNotBlank() }
                ?: stringResource(Res.string.details_seasons_no_desc),
            style = AvalonTheme.typography.bodySynopsis,
            color = Color.White.copy(alpha = OVERVIEW_TEXT_ALPHA)
        )
    }
}

private fun handleOverviewKeyScroll(
    event: KeyEvent,
    scrollState: androidx.compose.foundation.ScrollState,
    coroutineScope: CoroutineScope
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val delta = when (event.key) {
        Key.DirectionDown -> if (scrollState.canScrollForward) OVERVIEW_SCROLL_STEP_PX else null
        Key.DirectionUp -> if (scrollState.canScrollBackward) -OVERVIEW_SCROLL_STEP_PX else null
        else -> null
    }
    return if (delta != null) {
        coroutineScope.launch { scrollState.animateScrollBy(delta) }
        true
    } else {
        false
    }
}
