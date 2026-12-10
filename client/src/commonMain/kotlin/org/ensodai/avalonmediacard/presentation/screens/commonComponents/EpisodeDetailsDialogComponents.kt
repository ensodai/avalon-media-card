package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_episodes_rate
import avalonmediacard.client.generated.resources.details_rating_my
import avalonmediacard.client.generated.resources.episodes_dialog_close
import avalonmediacard.client.generated.resources.episodes_dialog_mark_watched
import avalonmediacard.client.generated.resources.episodes_dialog_watch_episode
import avalonmediacard.client.generated.resources.episodes_dialog_watched
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val CLOSE_BUTTON_SIZE_DP = 34
private const val CLOSE_ICON_SIZE_DP = 16
private const val STILL_ASPECT_RATIO = 16f / 9f
private const val META_SPACING_DP = 10
private const val RATING_ROUND_FACTOR = 10
private const val RATING_ROUND_DIVISOR = 10.0
private const val RATING_ROW_SPACING_DP = 3
private const val RATING_STAR_SIZE_DP = 13
private const val ACTIONS_TOP_PADDING_DP = 8
private const val ACTIONS_SPACING_DP = 12
private const val ACTION_ICON_SIZE_DP = 18
private const val RATING_POPUP_OFFSET_Y = -60

@Composable
internal fun EpisodeDialogHeader(headerText: String?, onDismiss: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (headerText != null) {
            AvalonText(
                text = headerText,
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
        } else {
            Spacer(modifier = Modifier.width(1.dp))
        }
        AvalonIconButton(
            onClick = onDismiss,
            contentDescription = stringResource(Res.string.episodes_dialog_close),
            modifier = Modifier.size(CLOSE_BUTTON_SIZE_DP.dp)
        ) {
            AvalonIcon(
                imageVector = Lucide.X,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(CLOSE_ICON_SIZE_DP.dp)
            )
        }
    }
}

@Composable
internal fun EpisodeDialogStillImage(stillUrl: String?, title: String) {
    if (stillUrl.isNullOrEmpty() || stillUrl == "placeholder") return
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(STILL_ASPECT_RATIO)
            .clip(shapes.media)
            .background(colors.bgSurface)
    ) {
        ShimmerImage(
            model = stillUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
internal fun EpisodeDialogMetaRow(
    airDate: String?,
    durationMinutes: Int?,
    voteAverage: Double?
) {
    val colors = AvalonTheme.colors
    val hasDate = !airDate.isNullOrEmpty()
    val hasDuration = durationMinutes != null && durationMinutes > 0

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(META_SPACING_DP.dp)
    ) {
        if (hasDate) {
            AvalonText(
                text = formatHumanDate(airDate!!),
                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary
            )
        }
        if (hasDuration) {
            if (hasDate) EpisodeMetaSeparator()
            AvalonText(
                text = stringResource(Res.string.player_duration_mins_single_fmt, durationMinutes!!),
                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary
            )
        }
        if (voteAverage != null && voteAverage > 0.0) {
            if (hasDate || hasDuration) EpisodeMetaSeparator()
            EpisodeMetaRatingBadge(voteAverage = voteAverage)
        }
    }
}

@Composable
private fun EpisodeMetaSeparator() {
    AvalonText(
        text = "·",
        style = AvalonTheme.typography.metadata,
        color = AvalonTheme.colors.textSecondary
    )
}

@Composable
private fun EpisodeMetaRatingBadge(voteAverage: Double) {
    val colors = AvalonTheme.colors
    val formattedRating = ((voteAverage * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_DIVISOR).toString()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RATING_ROW_SPACING_DP.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = colors.accentGold,
            modifier = Modifier.size(RATING_STAR_SIZE_DP.dp)
        )
        AvalonText(
            text = formattedRating,
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun EpisodeDialogActionsRow(
    isWatched: Boolean,
    userRating: Int?,
    isRatingPopupOpen: Boolean,
    onOpenRatingPopup: () -> Unit,
    onDismissRatingPopup: () -> Unit,
    onPlay: (() -> Unit)?,
    onToggleWatch: (() -> Unit)?,
    onRate: ((Int) -> Unit)?
) {
    if (onPlay == null && onToggleWatch == null && onRate == null) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = ACTIONS_TOP_PADDING_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(ACTIONS_SPACING_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onPlay != null) EpisodePlayButton(onPlay = onPlay)
        if (onToggleWatch != null) EpisodeWatchToggleButton(isWatched = isWatched, onToggle = onToggleWatch)
        if (onRate != null) {
            EpisodeRateButtonWithPopup(
                userRating = userRating,
                isRatingPopupOpen = isRatingPopupOpen,
                onOpenPopup = onOpenRatingPopup,
                onDismissPopup = onDismissRatingPopup,
                onRate = onRate
            )
        }
    }
}

@Composable
private fun RowScope.EpisodePlayButton(onPlay: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonButton(
        text = stringResource(Res.string.episodes_dialog_watch_episode),
        onClick = onPlay,
        variant = AvalonButtonVariant.Primary,
        size = AvalonButtonSize.Standard,
        leadingIcon = {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = null,
                tint = colors.onAccentPrimary,
                modifier = Modifier.size(ACTION_ICON_SIZE_DP.dp)
            )
        },
        modifier = Modifier.weight(1f)
    )
}

@Composable
private fun RowScope.EpisodeWatchToggleButton(isWatched: Boolean, onToggle: () -> Unit) {
    val colors = AvalonTheme.colors
    val labelRes = if (isWatched) {
        Res.string.episodes_dialog_watched
    } else {
        Res.string.episodes_dialog_mark_watched
    }
    AvalonButton(
        text = stringResource(labelRes),
        onClick = onToggle,
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Standard,
        leadingIcon = {
            AvalonIcon(
                imageVector = if (isWatched) Lucide.CheckCheck else Lucide.Eye,
                contentDescription = null,
                tint = if (isWatched) colors.statusLive else colors.textPrimary,
                modifier = Modifier.size(ACTION_ICON_SIZE_DP.dp)
            )
        },
        modifier = Modifier.weight(1f)
    )
}

@Composable
private fun RowScope.EpisodeRateButtonWithPopup(
    userRating: Int?,
    isRatingPopupOpen: Boolean,
    onOpenPopup: () -> Unit,
    onDismissPopup: () -> Unit,
    onRate: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    val hasUserRating = userRating != null && userRating > 0
    val rateLabel = if (hasUserRating) {
        stringResource(Res.string.details_rating_my, userRating!!)
    } else {
        stringResource(Res.string.details_episodes_rate)
    }

    Box(modifier = Modifier.weight(1f)) {
        AvalonButton(
            text = rateLabel,
            onClick = onOpenPopup,
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Standard,
            leadingIcon = {
                AvalonIcon(
                    imageVector = Lucide.Star,
                    contentDescription = null,
                    tint = if (hasUserRating) colors.accentGold else colors.textSecondary,
                    modifier = Modifier.size(ACTION_ICON_SIZE_DP.dp)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (isRatingPopupOpen) {
            EpisodeRatingPopup(
                currentRating = userRating,
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, RATING_POPUP_OFFSET_Y),
                onDismiss = onDismissPopup,
                onRate = { onDismissPopup(); onRate(it) }
            )
        }
    }
}
