package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_about_movie
import avalonmediacard.client.generated.resources.episodes_notifications_mark_watched
import avalonmediacard.client.generated.resources.episodes_notifications_movie_premiere
import avalonmediacard.client.generated.resources.episodes_notifications_watch_episode
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.formatReleaseDate
import org.jetbrains.compose.resources.stringResource

private const val CARD_BG_ALPHA = 0.2f
private const val CARD_BORDER_ALPHA = 0.3f
private const val TV_HOVER_SCALE = 1.04f
private const val SECONDARY_BG_ALPHA = 0.6f
private const val OVERVIEW_MAX_LINES = 3

/**
 * ТВ-карточка премьеры фильма: широкий 16:9 баннер с D-Pad фокусом и кнопками действий.
 * Фон и стиль согласованы с остальными карточками системы (surfaceVariant).
 */
@Composable
fun TvMovieNotificationCard(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedDate = formatReleaseDate(item.airDate)
    var isPosterFocused by remember { mutableStateOf(false) }
    val cardShape = AvalonTheme.shapes.container

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = CARD_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA), cardShape)
            .padding(14.dp)
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvMoviePreviewBox(item, isPosterFocused, { isPosterFocused = it }, onAction)
        Spacer(modifier = Modifier.width(18.dp))
        TvMovieDetailsColumn(item, formattedDate, onAction, Modifier.weight(1f).fillMaxWidth())
    }
}

@Composable
private fun TvMovieDetailsColumn(
    item: NewEpisodeCardItem,
    formattedDate: String?,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val openDetailsAction = item.openDetailsAction
    val premiereFallback = stringResource(Res.string.episodes_notifications_movie_premiere)
    val tagText = item.episodeTitle?.ifBlank { null } ?: premiereFallback

    Column(modifier = modifier, verticalArrangement = Arrangement.SpaceBetween) {
        Column {
            TvMovieTitleRow(item.showTitle, formattedDate, openDetailsAction != null) {
                openDetailsAction?.let(onAction)
            }
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = tagText,
                style = AvalonTheme.typography.microCaption,
                fontWeight = FontWeight.SemiBold,
                color = AvalonTheme.colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            item.overview?.takeIf { it.isNotBlank() }?.let { TvMovieOverviewText(it) }
        }
        Spacer(modifier = Modifier.height(14.dp))
        TvMovieActionRow(item = item, onAction = onAction)
    }
}

@Composable
private fun TvMovieOverviewText(overview: String) {
    Spacer(modifier = Modifier.height(6.dp))
    AvalonText(
        text = overview,
        style = AvalonTheme.typography.metadata,
        color = AvalonTheme.colors.onSurfaceVariant,
        maxLines = OVERVIEW_MAX_LINES,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun TvMovieTitleRow(
    title: String,
    formattedDate: String?,
    canOpenDetails: Boolean,
    onOpenDetails: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                shape = AvalonTheme.shapes.micro,
                activeBorderWidth = 0.dp,
                activeBorderColor = Color.Transparent,
                defaultBorderWidth = 0.dp,
                clickEnabled = canOpenDetails,
                focusEnabled = canOpenDetails,
                onClick = if (canOpenDetails) onOpenDetails else null
            )
        )
        if (formattedDate != null) {
            AvalonText(
                text = formattedDate,
                style = AvalonTheme.typography.microCaption,
                color = AvalonTheme.colors.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun TvMovieActionRow(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item.playAction?.let { TvMoviePrimaryButton { onAction(it) } }
        item.markWatchedAction?.let {
            TvMovieSecondaryButton(
                label = stringResource(Res.string.episodes_notifications_mark_watched),
                leadingIcon = Lucide.Check,
                trailingIcon = null,
                onClick = { onAction(it) }
            )
        }
        item.openDetailsAction?.let {
            TvMovieSecondaryButton(
                label = stringResource(Res.string.episodes_notifications_about_movie),
                leadingIcon = null,
                trailingIcon = Lucide.ChevronRight,
                onClick = { onAction(it) }
            )
        }
    }
}

@Composable
private fun TvMoviePrimaryButton(onClick: () -> Unit) {
    val shape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = TV_HOVER_SCALE,
                activeBorderWidth = 2.dp,
                activeBorderColor = Color.White,
                defaultBorderWidth = 0.dp,
                shape = shape,
                tiltEnabled = false,
                onClick = onClick
            )
            .clip(shape)
            .background(AvalonTheme.colors.primary)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Play,
            contentDescription = null,
            tint = AvalonTheme.colors.onPrimary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_watch_episode),
            color = AvalonTheme.colors.onPrimary,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TvMovieSecondaryButton(
    label: String,
    leadingIcon: ImageVector?,
    trailingIcon: ImageVector?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.tvMovieSecondaryStyle(onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            AvalonIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = AvalonTheme.colors.onSurface,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        AvalonText(
            text = label,
            color = AvalonTheme.colors.onSurface,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(5.dp))
            AvalonIcon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = AvalonTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun Modifier.tvMovieSecondaryStyle(onClick: () -> Unit): Modifier {
    val shape = AvalonTheme.shapes.segmentThumb
    return this
        .tvAndWebHoverEffect(
            scaleTarget = TV_HOVER_SCALE,
            activeBorderWidth = 1.5.dp,
            activeBorderColor = AvalonTheme.colors.primary,
            defaultBorderWidth = 1.dp,
            defaultBorderColor = AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA),
            shape = shape,
            tiltEnabled = false,
            onClick = onClick
        )
        .clip(shape)
        .background(AvalonTheme.colors.surface.copy(alpha = SECONDARY_BG_ALPHA))
        .padding(horizontal = 12.dp, vertical = 8.dp)
}
