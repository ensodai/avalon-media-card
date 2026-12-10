package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_seasons_header
import avalonmediacard.client.generated.resources.details_seasons_mark_btn
import avalonmediacard.client.generated.resources.details_seasons_specials
import avalonmediacard.client.generated.resources.details_seasons_unmark_btn
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val HEADER_BUTTON_HOVER_SCALE = 1.04f
private const val WATCHED_BORDER_ALPHA = 0.4f
private const val WATCHED_BG_ALPHA = 0.15f

internal data class TvSeasonsStats(
    val hasSeasons: Boolean,
    val seasonsCount: Int,
    val totalEpisodes: Int,
    val showSpecialsSuffix: Boolean
)

internal data class TvSeasonsHeaderCallbacks(
    val onHeaderFocus: (() -> Unit)?,
    val onOpenSeasonDrawer: () -> Unit,
    val onAction: (Action) -> Unit
)

@Composable
internal fun TvSeasonsHeader(
    isLoading: Boolean,
    stats: TvSeasonsStats,
    selectedSeason: SeasonItem?,
    seasonButtonFocusRequester: FocusRequester,
    callbacks: TvSeasonsHeaderCallbacks
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.hasFocus) callbacks.onHeaderFocus?.invoke() }
            .padding(horizontal = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.details_seasons_header),
                style = AvalonTheme.typography.sectionTitle,
                color = AvalonTheme.colors.textPrimary
            )
            if (!isLoading && stats.hasSeasons) {
                SeasonCountBadge(stats = stats)
            }
        }
        if (!isLoading && selectedSeason != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SeasonPickerButton(
                    selectedSeason = selectedSeason,
                    focusRequester = seasonButtonFocusRequester,
                    onClick = callbacks.onOpenSeasonDrawer
                )
                MarkSeasonWatchedButton(
                    selectedSeason = selectedSeason,
                    onAction = callbacks.onAction
                )
            }
        }
    }
}

@Composable
private fun SeasonCountBadge(stats: TvSeasonsStats) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val seasonCountText = stringResource(getPluralSeasonRes(stats.seasonsCount), stats.seasonsCount)
    val episodesText = if (stats.totalEpisodes > 0) {
        " • " + stringResource(getPluralEpisodeRes(stats.totalEpisodes), stats.totalEpisodes)
    } else {
        ""
    }
    val specialsText = if (stats.showSpecialsSuffix) {
        " • " + stringResource(Res.string.details_seasons_specials)
    } else {
        ""
    }

    Box(
        modifier = Modifier
            .clip(shapes.micro)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderSubtle, shapes.micro)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        AvalonText(
            text = "$seasonCountText$episodesText$specialsText",
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun SeasonPickerButton(
    selectedSeason: SeasonItem,
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Row(
        modifier = Modifier
            .height(44.dp)
            .focusRequester(focusRequester)
            .tvAndWebHoverEffect(
                scaleTarget = HEADER_BUTTON_HOVER_SCALE,
                activeBorderWidth = 2.dp,
                activeBorderColor = colors.accentPrimary,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = colors.borderSubtle,
                shape = shapes.control,
                tiltEnabled = false,
                onClick = onClick
            )
            .background(colors.bgElevated, shapes.control)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvalonText(
            text = getSeasonDisplayName(selectedSeason),
            style = AvalonTheme.typography.uiLabel,
            color = colors.textPrimary
        )
        AvalonIcon(
            imageVector = Lucide.ChevronDown,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun MarkSeasonWatchedButton(
    selectedSeason: SeasonItem,
    onAction: (Action) -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val isFullyWatched = selectedSeason.isFullyWatched
    val contentColor = if (isFullyWatched) colors.statusLive else colors.textPrimary
    val defaultBorderColor =
        if (isFullyWatched) colors.statusLive.copy(alpha = WATCHED_BORDER_ALPHA) else colors.borderSubtle
    val bgColor =
        if (isFullyWatched) colors.statusLive.copy(alpha = WATCHED_BG_ALPHA) else colors.bgElevated

    Row(
        modifier = Modifier
            .height(44.dp)
            .tvAndWebHoverEffect(
                scaleTarget = HEADER_BUTTON_HOVER_SCALE,
                activeBorderWidth = 2.dp,
                activeBorderColor = if (isFullyWatched) colors.statusLive else colors.borderStrong,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = defaultBorderColor,
                shape = shapes.control,
                tiltEnabled = false,
                onClick = { selectedSeason.markWatchedAction?.let(onAction) }
            )
            .background(bgColor, shapes.control)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MarkSeasonWatchedContent(isFullyWatched = isFullyWatched, contentColor = contentColor)
    }
}

@Composable
private fun MarkSeasonWatchedContent(
    isFullyWatched: Boolean,
    contentColor: androidx.compose.ui.graphics.Color
) {
    val labelRes =
        if (isFullyWatched) Res.string.details_seasons_unmark_btn else Res.string.details_seasons_mark_btn
    AvalonIcon(
        imageVector = if (isFullyWatched) Lucide.CheckCheck else Lucide.Eye,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(16.dp)
    )
    AvalonText(
        text = stringResource(labelRes),
        style = AvalonTheme.typography.labelSmall,
        color = contentColor
    )
}
