package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val WIDE_ASPECT_RATIO = 16f / 9f

/**
 * 1. Catalog Poster Card (2:3 ratio).
 */
@Composable
fun AvalonPosterCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeOverlay: (@Composable BoxScope.() -> Unit)? = null,
    artwork: @Composable BoxScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.media // 12.dp

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(POSTER_ASPECT_RATIO)
                .avalonInteractive(
                    role = AvalonInteractiveRole.MediaPoster,
                    shape = shape,
                    surfaceColors = AvalonSurfaceColors(default = colors.bgSurface),
                    onClick = onClick
                )
        ) {
            artwork()
            badgeOverlay?.invoke(this)
        }
        Spacer(Modifier.height(AvalonTheme.spacing.space8))
        BasicText(
            text = title,
            style = AvalonTheme.typography.cardTitle.copy(color = colors.textPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = subtitle,
                style = AvalonTheme.typography.metadata.copy(color = colors.textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 2. Episode Card (16:9 ratio) with progress bar and monospace timecode.
 */
@Composable
fun AvalonEpisodeCard(
    title: String,
    episodeCode: String,
    durationText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    subtitle: String? = null,
    artwork: @Composable BoxScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.media // 12.dp

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(WIDE_ASPECT_RATIO)
                .avalonInteractive(
                    role = AvalonInteractiveRole.MediaWide,
                    shape = shape,
                    surfaceColors = AvalonSurfaceColors(default = colors.bgSurface),
                    onClick = onClick
                )
        ) {
            artwork()
            EpisodeDurationBadge(
                durationText = durationText,
                hasProgress = progress != null,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
            if (progress != null) {
                EpisodeProgressTrack(
                    progress = progress,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
        Spacer(Modifier.height(AvalonTheme.spacing.space8))
        EpisodeCardLabels(title = "$episodeCode · $title", subtitle = subtitle)
    }
}

@Composable
private fun EpisodeCardLabels(title: String, subtitle: String?) {
    val colors = AvalonTheme.colors
    BasicText(
        text = title,
        style = AvalonTheme.typography.cardTitle.copy(color = colors.textPrimary),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        BasicText(
            text = subtitle,
            style = AvalonTheme.typography.metadata.copy(color = colors.textSecondary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpisodeDurationBadge(
    durationText: String,
    hasProgress: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Box(
        modifier = modifier
            .padding(end = 8.dp, bottom = if (hasProgress) 12.dp else 8.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(colors.bgCanvas.copy(alpha = 0.84f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        BasicText(
            text = durationText,
            style = AvalonTheme.typography.monoTech.copy(color = colors.textPrimary),
            maxLines = 1
        )
    }
}

@Composable
private fun EpisodeProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .height(3.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(colors.chartTrack.copy(alpha = 0.85f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(3.dp)
                .background(colors.accentPrimary)
        )
    }
}

/**
 * 3. Bento Card container (16dp).
 */
@Composable
fun AvalonBentoCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    trailingHeader: (@Composable () -> Unit)? = null,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AvalonTheme.colors

    AvalonBentoCard(
        modifier = modifier,
        contentPadding = contentPadding
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (icon != null) {
                    icon()
                    Spacer(Modifier.width(8.dp))
                }
                BasicText(
                    text = title,
                    style = AvalonTheme.typography.bentoTitle.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingHeader != null) {
                Spacer(Modifier.width(16.dp))
                trailingHeader()
            }
        }
        Spacer(Modifier.height(AvalonTheme.spacing.space16))
        content()
    }
}

/**
 * Bento container without predefined header.
 */
@Composable
fun AvalonBentoCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.container // 16.dp

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.bgSurface)
            .border(AvalonTheme.elevation.borderWidth, colors.borderSubtle, shape)
            .padding(contentPadding)
    ) {
        content()
    }
}
