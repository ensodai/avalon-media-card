package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_episodes_mark_watched
import avalonmediacard.client.generated.resources.details_episodes_play
import avalonmediacard.client.generated.resources.details_episodes_unmark_watched
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.overlay.TvModalSurface
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val DIALOG_SCRIM_ALPHA = 0.72f
private const val ITEM_HOVER_SCALE = 1.02f

@Composable
internal fun TvEpisodeActionsDialog(
    targetEpisode: EpisodeItem?,
    callerFocusRequester: FocusRequester? = null,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit
) {
    val colors = AvalonTheme.colors
    TvModalSurface(
        isOpen = targetEpisode != null,
        onDismissRequest = onDismiss,
        callerFocusRequester = callerFocusRequester,
        scrimColor = colors.bgPureCinema.copy(alpha = DIALOG_SCRIM_ALPHA)
    ) {
        if (targetEpisode != null) {
            TvEpisodeActionsDialogContent(
                targetEpisode = targetEpisode,
                onDismiss = onDismiss,
                onAction = onAction
            )
        }
    }
}

@Composable
private fun TvEpisodeActionsDialogContent(
    targetEpisode: EpisodeItem,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Column(
        modifier = Modifier
            .width(380.dp)
            .clip(shapes.container)
            .background(colors.bgOverlay)
            .border(1.dp, colors.borderOverlay, shapes.container)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonText(
            text = "${targetEpisode.episodeNumber}. ${targetEpisode.name}",
            style = AvalonTheme.typography.cardTitle,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        TvEpisodeActionsList(
            targetEpisode = targetEpisode,
            onDismiss = onDismiss,
            onAction = onAction
        )
    }
}

@Composable
private fun TvEpisodeActionsList(
    targetEpisode: EpisodeItem,
    onDismiss: () -> Unit,
    onAction: (Action) -> Unit
) {
    val colors = AvalonTheme.colors
    val watchLabel = if (targetEpisode.isWatched) {
        stringResource(Res.string.details_episodes_unmark_watched)
    } else {
        stringResource(Res.string.details_episodes_mark_watched)
    }
    TvActionItem(
        icon = Lucide.Play,
        label = stringResource(Res.string.details_episodes_play),
        iconTint = colors.accentPrimary,
        onClick = {
            targetEpisode.playAction?.let(onAction)
            onDismiss()
        }
    )
    TvActionItem(
        icon = if (targetEpisode.isWatched) Lucide.EyeOff else Lucide.CheckCheck,
        label = watchLabel,
        iconTint = if (targetEpisode.isWatched) colors.textSecondary else colors.statusLive,
        onClick = {
            targetEpisode.toggleWatchedAction?.let(onAction)
            onDismiss()
        }
    )
}

@Composable
internal fun TvActionItem(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val typography = AvalonTheme.typography

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvAndWebHoverEffect(
                scaleTarget = ITEM_HOVER_SCALE,
                activeBorderWidth = 1.5.dp,
                activeBorderColor = colors.accentPrimary,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = colors.borderSubtle,
                shape = shapes.control,
                tiltEnabled = false,
                onClick = onClick
            )
            .background(colors.bgElevated, shapes.control)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        AvalonText(
            text = label,
            style = typography.uiLabel,
            color = colors.textPrimary
        )
    }
}
