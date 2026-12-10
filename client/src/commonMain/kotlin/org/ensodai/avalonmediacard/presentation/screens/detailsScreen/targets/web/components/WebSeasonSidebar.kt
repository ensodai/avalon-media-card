package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SKELETON_SEASON_ITEMS = 5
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
    val seasonRes = resolveRussianPluralRes(
        count = seasonsCount,
        single = Res.string.details_seasons_count_single_fmt,
        few = Res.string.details_seasons_count_few_fmt,
        many = Res.string.details_seasons_count_many_fmt
    )
    val episodeRes = resolveRussianPluralRes(
        count = totalEpisodes,
        single = Res.string.details_episodes_count_single_fmt,
        few = Res.string.details_episodes_count_few_fmt,
        many = Res.string.details_episodes_count_many_fmt
    )
    val seasonCountText = stringResource(seasonRes, seasonsCount)
    val episodesText = if (totalEpisodes > 0) " · " + stringResource(episodeRes, totalEpisodes) else ""
    val specialsText = if (showSpecialsTag) " · " + stringResource(Res.string.details_seasons_specials) else ""

    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(AvalonTheme.colors.bgElevated)
            .border(1.dp, AvalonTheme.colors.borderSubtle, AvalonTheme.shapes.micro)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        AvalonText(
            text = "$seasonCountText$episodesText$specialsText",
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
    }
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

@Composable
internal fun WebSeasonSidebarColumn(
    seasons: List<SeasonItem>,
    selectedSeasonNumber: Int,
    hasActiveEpisodes: Boolean,
    isLoading: Boolean,
    scrollState: LazyListState,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxHeight()) {
        if (isLoading && seasons.isEmpty()) {
            repeat(SKELETON_SEASON_ITEMS) {
                Box(Modifier.fillMaxWidth().height(40.dp).shimmerPlaceholder(true, AvalonTheme.shapes.control))
            }
            return@Column
        }
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = scrollState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items = seasons, key = { it.id.ifBlank { "season_${it.seasonNumber}" } }) { season ->
                    val isSelected = season.seasonNumber == selectedSeasonNumber
                    WebSeasonSidebarItem(
                        season = season,
                        isSelected = isSelected,
                        onClick = { if (!isSelected || !hasActiveEpisodes) season.selectAction?.let(onAction) }
                    )
                }
            }
            if (scrollState.canScrollBackward) {
                EdgeFadeOverlay(true, Modifier.fillMaxWidth().height(16.dp).align(Alignment.TopCenter))
            }
            if (scrollState.canScrollForward) {
                EdgeFadeOverlay(false, Modifier.fillMaxWidth().height(20.dp).align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun EdgeFadeOverlay(topToBottom: Boolean, modifier: Modifier = Modifier) {
    val bgColor = AvalonTheme.colors.bgCanvas
    val colors = if (topToBottom) listOf(bgColor, Color.Transparent) else listOf(Color.Transparent, bgColor)
    Box(modifier = modifier.background(Brush.verticalGradient(colors = colors)))
}

@Composable
private fun WebSeasonSidebarItem(
    season: SeasonItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val surfaceColors = seasonSurfaceColors(isSelected)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.NavItem,
                shape = AvalonTheme.shapes.control,
                surfaceColors = surfaceColors,
                onClick = onClick
            )
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(20.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                    .background(colors.accentPrimary)
            )
        }
        SeasonSidebarItemContent(season = season, isSelected = isSelected)
    }
}

@Composable
private fun seasonSurfaceColors(isSelected: Boolean): AvalonSurfaceColors {
    val colors = AvalonTheme.colors
    return if (isSelected) {
        AvalonSurfaceColors(default = colors.bgElevated, hover = colors.bgElevated, pressed = colors.bgElevated)
    } else {
        AvalonSurfaceColors(default = Color.Transparent, hover = colors.bgSurface, pressed = colors.bgElevated)
    }
}

@Composable
private fun SeasonSidebarItemContent(season: SeasonItem, isSelected: Boolean) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            SeasonStatusIcon(season = season)
            AvalonText(
                text = getSeasonDisplayName(season),
                color = if (isSelected) colors.textPrimary else colors.textSecondary,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (season.episodeCount > 0) {
            SeasonEpisodeCountBadge(count = season.episodeCount, isSelected = isSelected)
        }
    }
}

@Composable
private fun SeasonStatusIcon(season: SeasonItem) {
    val colors = AvalonTheme.colors
    when {
        season.isFullyWatched -> AvalonIcon(
            imageVector = Lucide.CheckCheck,
            contentDescription = stringResource(Res.string.details_seasons_completed),
            tint = colors.statusLive,
            modifier = Modifier.size(15.dp)
        )
        season.isWatching -> AvalonIcon(
            imageVector = Lucide.Eye,
            contentDescription = stringResource(Res.string.details_seasons_watching),
            tint = colors.accentPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun SeasonEpisodeCountBadge(count: Int, isSelected: Boolean) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(if (isSelected) colors.bgSurface else Color.Transparent)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = "$count",
            color = if (isSelected) colors.textPrimary else colors.textSecondary.copy(alpha = MUTED_COUNT_ALPHA),
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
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
