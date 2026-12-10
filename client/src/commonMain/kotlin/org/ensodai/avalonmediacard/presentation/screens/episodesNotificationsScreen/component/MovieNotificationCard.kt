package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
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
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val OVERVIEW_ALPHA = 0.85f
private const val OVERVIEW_MAX_LINES = 3

@Composable
fun MovieNotificationCard(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedDate = formatReleaseDate(item.airDate)
    val isTv = LocalDeviceTarget.current.isTv
    var isPosterHovered by remember { mutableStateOf(false) }
    val playOverlayAlpha by animateFloatAsState(
        targetValue = if (isPosterHovered && item.playAction != null) 1f else 0f,
        label = "MoviePlayOverlayAlpha"
    )
    val cardShape = AvalonTheme.shapes.container

    AvalonCard(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = AvalonTheme.colors.bgSurface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AvalonTheme.colors.borderSubtle, cardShape)
            .clip(cardShape)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MoviePreviewThumbnail(item, formattedDate, isTv, playOverlayAlpha, { isPosterHovered = it }, onAction)
            Spacer(modifier = Modifier.width(16.dp))
            MovieDetailsColumn(item, formattedDate, onAction, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun MovieDetailsColumn(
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
            MovieTitleHeader(item.showTitle, formattedDate, openDetailsAction != null) {
                openDetailsAction?.let(onAction)
            }
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = tagText,
                style = AvalonTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = AvalonTheme.colors.primary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            item.overview?.takeIf { it.isNotBlank() }?.let { MovieOverviewText(it) }
        }
        Spacer(modifier = Modifier.height(14.dp))
        MovieActionButtons(item = item, onAction = onAction)
    }
}

@Composable
private fun MovieOverviewText(overview: String) {
    Spacer(modifier = Modifier.height(6.dp))
    AvalonText(
        text = overview,
        style = AvalonTheme.typography.bodySmall.copy(
            color = AvalonTheme.colors.onSurfaceVariant.copy(alpha = OVERVIEW_ALPHA)
        ),
        maxLines = OVERVIEW_MAX_LINES,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MovieTitleHeader(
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
            style = AvalonTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .pointerHoverIcon(if (canOpenDetails) PointerIcon.Hand else PointerIcon.Default)
                .tvAndWebHoverEffect(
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
                style = AvalonTheme.typography.labelSmall.copy(color = AvalonTheme.colors.onSurfaceVariant)
            )
        }
    }
}

@Composable
private fun MovieActionButtons(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item.playAction?.let { MoviePlayActionButton { onAction(it) } }
        item.markWatchedAction?.let {
            MovieSecondaryButton(
                label = stringResource(Res.string.episodes_notifications_mark_watched),
                leadingIcon = Lucide.Check,
                trailingIcon = null,
                onClick = { onAction(it) }
            )
        }
        item.openDetailsAction?.let {
            MovieSecondaryButton(
                label = stringResource(Res.string.episodes_notifications_about_movie),
                leadingIcon = null,
                trailingIcon = Lucide.ChevronRight,
                onClick = { onAction(it) }
            )
        }
    }
}

@Composable
private fun MoviePlayActionButton(onClick: () -> Unit) {
    val accentColor = AvalonTheme.colors.accentPrimary
    val canvasColor = AvalonTheme.colors.bgCanvas
    Row(
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                shape = AvalonTheme.shapes.control,
                activeBorderWidth = 2.dp,
                activeBorderColor = accentColor,
                tiltEnabled = false,
                onClick = onClick
            )
            .clip(AvalonTheme.shapes.control)
            .background(accentColor)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonIcon(Lucide.Play, contentDescription = null, tint = canvasColor, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_watch_episode),
            style = AvalonTheme.typography.microCaption,
            color = canvasColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MovieSecondaryButton(
    label: String,
    leadingIcon: ImageVector?,
    trailingIcon: ImageVector?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.movieSecondaryButtonModifier(onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            AvalonIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = AvalonTheme.colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        AvalonText(
            text = label,
            style = AvalonTheme.typography.microCaption,
            color = AvalonTheme.colors.textPrimary,
            fontWeight = FontWeight.Medium
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(4.dp))
            AvalonIcon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = AvalonTheme.colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun Modifier.movieSecondaryButtonModifier(onClick: () -> Unit): Modifier = this
    .tvAndWebHoverEffect(
        scaleTarget = 1.0f,
        shape = AvalonTheme.shapes.control,
        defaultBorderWidth = 1.dp,
        defaultBorderColor = AvalonTheme.colors.borderSubtle,
        webHoverBorderWidth = 1.dp,
        webHoverBorderColor = AvalonTheme.colors.borderStrong,
        activeBorderWidth = 2.dp,
        activeBorderColor = AvalonTheme.colors.accentPrimary,
        tiltEnabled = false,
        onClick = onClick
    )
    .clip(AvalonTheme.shapes.control)
    .background(AvalonTheme.colors.bgElevated)
    .padding(horizontal = 12.dp, vertical = 7.dp)
