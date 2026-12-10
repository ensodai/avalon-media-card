package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_new_count
import avalonmediacard.client.generated.resources.episodes_notifications_rollup_subtitle
import avalonmediacard.client.generated.resources.episodes_notifications_to_show
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MissedShowRollupItem
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val POSTER_ASPECT_RATIO = 2f / 3f

@Composable
fun MissedShowRollupCard(
    rollup: MissedShowRollupItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val targetAction = rollup.openDetailsAction
        ?: rollup.continueAction
        ?: ActionNavigate(Screen.Details(rollup.mediaKey))
    val colors = AvalonTheme.colors

    AvalonSurface(
        shape = AvalonTheme.shapes.container,
        color = colors.bgSurface,
        border = BorderStroke(1.dp, colors.borderSubtle),
        role = AvalonInteractiveRole.Card,
        onClick = { onAction(targetAction) },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RollupPoster(posterUrl = rollup.showPosterUrl, showTitle = rollup.showTitle)
            Spacer(modifier = Modifier.width(14.dp))
            RollupDetails(
                rollup = rollup,
                modifier = Modifier
                    .weight(1f)
                    .height(108.dp)
            )
        }
    }
}

@Composable
private fun RollupPoster(
    posterUrl: String?,
    showTitle: String
) {
    Box(
        modifier = Modifier
            .width(72.dp)
            .aspectRatio(POSTER_ASPECT_RATIO)
            .clip(AvalonTheme.shapes.media)
            .background(AvalonTheme.colors.bgCanvas)
    ) {
        ShimmerImage(
            model = posterUrl,
            contentDescription = showTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun RollupDetails(
    rollup: MissedShowRollupItem,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        RollupHeaderMetadata(rollup = rollup)

        AvalonText(
            text = stringResource(
                Res.string.episodes_notifications_rollup_subtitle,
                rollup.startSeason,
                rollup.startEpisode
            ),
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        RollupFooterHint()
    }
}

@Composable
private fun RollupHeaderMetadata(rollup: MissedShowRollupItem) {
    val colors = AvalonTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvalonText(
            text = rollup.showTitle,
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.episodes_notifications_new_count, rollup.missedEpisodesCount),
                color = colors.statusLive,
                style = AvalonTheme.typography.monoTech,
                fontWeight = FontWeight.SemiBold
            )
            AvalonText(text = "·", color = colors.textMuted, style = AvalonTheme.typography.metadata)
            AvalonText(
                text = formatRollupRange(rollup),
                color = colors.textSecondary,
                style = AvalonTheme.typography.metadata
            )
        }
    }
}

private fun formatRollupRange(rollup: MissedShowRollupItem): String =
    if (rollup.startSeason == rollup.endSeason) {
        "S${rollup.startSeason} · E${rollup.startEpisode}–E${rollup.endEpisode}"
    } else {
        "S${rollup.startSeason}E${rollup.startEpisode} – S${rollup.endSeason}E${rollup.endEpisode}"
    }

@Composable
private fun RollupFooterHint() {
    val secondaryColor = AvalonTheme.colors.textSecondary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_to_show),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.Medium,
            color = secondaryColor
        )
        AvalonIcon(
            imageVector = Lucide.ChevronRight,
            contentDescription = null,
            tint = secondaryColor,
            modifier = Modifier.size(14.dp)
        )
    }
}

