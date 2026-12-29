package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_episodes_count_few_fmt
import avalonmediacard.client.generated.resources.details_episodes_count_many_fmt
import avalonmediacard.client.generated.resources.details_episodes_count_single_fmt
import avalonmediacard.client.generated.resources.details_seasons_completed
import avalonmediacard.client.generated.resources.details_seasons_count_few_fmt
import avalonmediacard.client.generated.resources.details_seasons_count_many_fmt
import avalonmediacard.client.generated.resources.details_seasons_count_single_fmt
import avalonmediacard.client.generated.resources.details_seasons_mark_btn
import avalonmediacard.client.generated.resources.details_seasons_specials
import avalonmediacard.client.generated.resources.details_seasons_unmark_btn
import avalonmediacard.client.generated.resources.details_seasons_watching
import avalonmediacard.client.generated.resources.player_season_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.AvalonPlaceholderTransition
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SKELETON_SEASON_ITEMS = 5
private const val SKELETON_TAB_WIDTH_DP = 104
private const val SKELETON_TAB_HEIGHT_DP = 36
private const val TAB_SPACING_DP = 8
private const val TAB_PADDING_H_DP = 14
private const val TAB_PADDING_V_DP = 8
private const val TAB_ICON_GAP_DP = 7
private const val TAB_ICON_SIZE_DP = 15
private const val PLURAL_BASE_TEN = 10
private const val PLURAL_BASE_HUNDRED = 100
private const val PLURAL_TEEN_START = 11
private const val PLURAL_TEEN_END = 19
private const val PLURAL_FEW_START = 2
private const val PLURAL_FEW_END = 4
private const val MUTED_COUNT_ALPHA = 0.6f

@Composable
internal fun WebSeasonsMetadataBadge(
    seasonsCount: Int,
    totalEpisodes: Int,
    showSpecialsTag: Boolean
) {
    val badgeText = buildSeasonsMetadataText(seasonsCount, totalEpisodes, showSpecialsTag)
    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(AvalonTheme.colors.bgElevated)
            .border(1.dp, AvalonTheme.colors.borderSubtle, AvalonTheme.shapes.micro)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        AvalonText(
            text = badgeText,
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
private fun buildSeasonsMetadataText(
    seasonsCount: Int,
    totalEpisodes: Int,
    showSpecialsTag: Boolean
): String {
    val seasonRes = resolveRussianPluralRes(
        count = seasonsCount,
        single = Res.string.details_seasons_count_single_fmt,
        few = Res.string.details_seasons_count_few_fmt,
        many = Res.string.details_seasons_count_many_fmt
    )
    val parts = buildList {
        add(stringResource(seasonRes, seasonsCount))
        if (totalEpisodes > 0) {
            val episodeRes = resolveRussianPluralRes(
                count = totalEpisodes,
                single = Res.string.details_episodes_count_single_fmt,
                few = Res.string.details_episodes_count_few_fmt,
                many = Res.string.details_episodes_count_many_fmt
            )
            add(stringResource(episodeRes, totalEpisodes))
        }
        if (showSpecialsTag) add(stringResource(Res.string.details_seasons_specials))
    }
    return parts.joinToString(" · ")
}

@Composable
internal fun WebMarkSeasonButton(
    season: SeasonItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val isWatched = season.isFullyWatched
    val labelRes = if (isWatched) Res.string.details_seasons_unmark_btn else Res.string.details_seasons_mark_btn
    AvalonButton(
        text = stringResource(labelRes),
        leadingIcon = {
            AvalonIcon(
                imageVector = if (isWatched) Lucide.CheckCheck else Lucide.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        onClick = { season.markWatchedAction?.let(onAction) },
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Compact,
        modifier = modifier
    )
}

internal data class WebSeasonsTabState(
    val seasons: List<SeasonItem>,
    val selectedSeasonNumber: Int,
    val hasActiveEpisodes: Boolean,
    val isLoading: Boolean
)

@Composable
internal fun WebSeasonsTabRow(
    tabState: WebSeasonsTabState,
    scrollState: LazyListState,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val showSkeleton = tabState.isLoading && tabState.seasons.isEmpty()
    AvalonPlaceholderTransition(
        isLoading = showSkeleton,
        modifier = modifier.fillMaxWidth(),
        placeholder = { WebSeasonsTabSkeletonRow() }
    ) {
        WebSeasonsTabLazyRow(tabState = tabState, scrollState = scrollState, onAction = onAction)
    }
}

@Composable
private fun WebSeasonsTabSkeletonRow() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(TAB_SPACING_DP.dp)
    ) {
        repeat(SKELETON_SEASON_ITEMS) {
            Box(
                Modifier
                    .width(SKELETON_TAB_WIDTH_DP.dp)
                    .height(SKELETON_TAB_HEIGHT_DP.dp)
                    .shimmerPlaceholder(true, AvalonTheme.shapes.control)
            )
        }
    }
}

@Composable
private fun WebSeasonsTabLazyRow(
    tabState: WebSeasonsTabState,
    scrollState: LazyListState,
    onAction: (Action) -> Unit
) {
    LazyRow(
        state = scrollState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(TAB_SPACING_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(items = tabState.seasons, key = { it.id.ifBlank { "season_${it.seasonNumber}" } }) { season ->
            val isSelected = season.seasonNumber == tabState.selectedSeasonNumber
            WebSeasonTabChip(
                season = season,
                isSelected = isSelected,
                onClick = {
                    if (!isSelected || !tabState.hasActiveEpisodes) {
                        season.selectAction?.let(onAction)
                    }
                }
            )
        }
    }
}

@Composable
private fun WebSeasonTabChip(
    season: SeasonItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    var isActive by remember { mutableStateOf(false) }
    val surfaceColors = if (isSelected) {
        AvalonSurfaceColors(
            default = colors.bgElevatedHover,
            hover = colors.bgElevatedHover,
            pressed = colors.bgElevatedPressed
        )
    } else {
        AvalonSurfaceColors(
            default = Color.Transparent,
            hover = colors.bgElevated,
            pressed = colors.bgElevatedHover
        )
    }
    val border = if (isSelected) BorderStroke(1.dp, colors.borderStrong) else null

    Box(
        modifier = Modifier.avalonInteractive(
            role = AvalonInteractiveRole.Control,
            shape = AvalonTheme.shapes.control,
            surfaceColors = surfaceColors,
            baseBorder = border,
            onStateChange = { isActive = it },
            onClick = onClick
        )
    ) {
        SeasonTabChipContent(season = season, isHighlighted = isSelected || isActive, isSelected = isSelected)
    }
}

@Composable
private fun SeasonTabChipContent(season: SeasonItem, isHighlighted: Boolean, isSelected: Boolean) {
    val colors = AvalonTheme.colors
    val titleColor = if (isHighlighted) colors.textPrimary else colors.textSecondary
    val titleWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
    Row(
        modifier = Modifier.padding(horizontal = TAB_PADDING_H_DP.dp, vertical = TAB_PADDING_V_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TAB_ICON_GAP_DP.dp)
    ) {
        SeasonStatusIcon(season = season)
        AvalonText(
            text = getSeasonDisplayName(season),
            color = titleColor,
            style = AvalonTheme.typography.metadata,
            fontWeight = titleWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (season.episodeCount > 0) {
            SeasonTabCountText(count = season.episodeCount, isSelected = isSelected)
        }
    }
}

@Composable
private fun SeasonTabCountText(count: Int, isSelected: Boolean) {
    val colors = AvalonTheme.colors
    AvalonText(
        text = "$count",
        color = if (isSelected) colors.textSecondary else colors.textSecondary.copy(alpha = MUTED_COUNT_ALPHA),
        style = AvalonTheme.typography.microCaption,
        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
    )
}

@Composable
private fun SeasonStatusIcon(season: SeasonItem) {
    val colors = AvalonTheme.colors
    when {
        season.isFullyWatched -> AvalonIcon(
            imageVector = Lucide.CheckCheck,
            contentDescription = stringResource(Res.string.details_seasons_completed),
            tint = colors.statusLive,
            modifier = Modifier.size(TAB_ICON_SIZE_DP.dp)
        )
        season.isWatching -> AvalonIcon(
            imageVector = Lucide.Eye,
            contentDescription = stringResource(Res.string.details_seasons_watching),
            tint = colors.accentPrimary,
            modifier = Modifier.size(TAB_ICON_SIZE_DP.dp)
        )
    }
}

private fun resolveRussianPluralRes(
    count: Int,
    single: StringResource,
    few: StringResource,
    many: StringResource
): StringResource {
    val mod10 = count % PLURAL_BASE_TEN
    val mod100 = count % PLURAL_BASE_HUNDRED
    return when {
        mod100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> many
        mod10 == 1 -> single
        mod10 in PLURAL_FEW_START..PLURAL_FEW_END -> few
        else -> many
    }
}

@Composable
private fun getSeasonDisplayName(season: SeasonItem): String {
    return if (season.seasonNumber == 0) {
        stringResource(Res.string.details_seasons_specials)
    } else {
        stringResource(Res.string.player_season_fmt, season.seasonNumber)
    }
}
