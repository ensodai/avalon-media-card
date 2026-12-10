package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_about_show
import avalonmediacard.client.generated.resources.episodes_notifications_rollup_info
import avalonmediacard.client.generated.resources.episodes_notifications_rollup_start
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.MissedShowRollupItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val CONTAINER_BG_ALPHA = 0.2f
private const val CONTAINER_BORDER_ALPHA = 0.3f
private const val BUTTON_HOVER_SCALE = 1.04f
private const val SECONDARY_BG_ALPHA = 0.6f

/**
 * ТВ-карточка свернутой пачки пропущенных серий (Smart Rollup) с D-Pad навигацией.
 * Фон и обводка согласованы с остальными карточками системы (surfaceVariant).
 */
@Composable
fun TvMissedRollupCard(
    rollup: MissedShowRollupItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = AvalonTheme.shapes.container
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = CONTAINER_BG_ALPHA))
            .border(
                width = 1.dp,
                color = AvalonTheme.colors.outlineVariant.copy(alpha = CONTAINER_BORDER_ALPHA),
                shape = cardShape
            )
            .padding(12.dp)
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvRollupPoster(posterUrl = rollup.showPosterUrl, showTitle = rollup.showTitle)
        Spacer(modifier = Modifier.width(14.dp))
        TvRollupDescription(rollup = rollup, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(14.dp))
        TvRollupActions(rollup = rollup, onAction = onAction)
    }
}

@Composable
private fun TvRollupPoster(
    posterUrl: String?,
    showTitle: String
) {
    Box(
        modifier = Modifier
            .width(56.dp)
            .aspectRatio(POSTER_ASPECT_RATIO)
            .clip(AvalonTheme.shapes.segmentThumb)
            .background(AvalonTheme.colors.surfaceVariant)
    ) {
        ShimmerImage(
            model = posterUrl,
            contentDescription = showTitle,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun TvRollupDescription(
    rollup: MissedShowRollupItem,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonIcon(
                imageVector = Lucide.Folder,
                contentDescription = null,
                tint = AvalonTheme.colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            AvalonText(
                text = rollup.showTitle,
                style = AvalonTheme.typography.cardTitle,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        AvalonText(
            text = stringResource(
                Res.string.episodes_notifications_rollup_info,
                rollup.missedEpisodesCount,
                rollup.startSeason,
                rollup.startEpisode,
                rollup.endSeason,
                rollup.endEpisode
            ),
            style = AvalonTheme.typography.microCaption,
            color = AvalonTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvRollupActions(
    rollup: MissedShowRollupItem,
    onAction: (Action) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rollup.continueAction?.let { continueAction ->
            TvRollupContinueButton(
                startSeason = rollup.startSeason,
                startEpisode = rollup.startEpisode,
                onClick = { onAction(continueAction) }
            )
        }
        rollup.openDetailsAction?.let { openDetailsAction ->
            TvRollupDetailsButton(onClick = { onAction(openDetailsAction) })
        }
    }
}

@Composable
private fun TvRollupContinueButton(
    startSeason: Int,
    startEpisode: Int,
    onClick: () -> Unit
) {
    val shape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = BUTTON_HOVER_SCALE,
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
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_rollup_start, startSeason, startEpisode),
            color = AvalonTheme.colors.onPrimary,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TvRollupDetailsButton(onClick: () -> Unit) {
    val shape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = BUTTON_HOVER_SCALE,
                activeBorderWidth = 1.5.dp,
                activeBorderColor = AvalonTheme.colors.primary,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = AvalonTheme.colors.outlineVariant.copy(alpha = CONTAINER_BORDER_ALPHA),
                shape = shape,
                tiltEnabled = false,
                onClick = onClick
            )
            .clip(shape)
            .background(AvalonTheme.colors.surface.copy(alpha = SECONDARY_BG_ALPHA))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_about_show),
            color = AvalonTheme.colors.onSurface,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.width(4.dp))
        AvalonIcon(
            imageVector = Lucide.ChevronRight,
            contentDescription = null,
            tint = AvalonTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
    }
}
