package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_episodes_count_1
import avalonmediacard.client.generated.resources.episodes_notifications_episodes_count_few
import avalonmediacard.client.generated.resources.episodes_notifications_episodes_count_many
import avalonmediacard.client.generated.resources.episodes_notifications_new_count
import avalonmediacard.client.generated.resources.episodes_notifications_season_prefix
import avalonmediacard.client.generated.resources.episodes_notifications_seasons_prefix
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val PLURAL_MOD_10 = 10
private const val PLURAL_MOD_100 = 100
private const val PLURAL_TEEN_START = 11
private const val PLURAL_TEEN_END = 19
private const val PLURAL_FEW_MAX = 4

@Composable
private fun formatEpisodeCount(count: Int): String {
    val mod10 = count % PLURAL_MOD_10
    val mod100 = count % PLURAL_MOD_100
    val res = when {
        mod100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> Res.string.episodes_notifications_episodes_count_many
        mod10 == 1 -> Res.string.episodes_notifications_episodes_count_1
        mod10 in 2..PLURAL_FEW_MAX -> Res.string.episodes_notifications_episodes_count_few
        else -> Res.string.episodes_notifications_episodes_count_many
    }
    return stringResource(res, count)
}

@Composable
fun ShowGroupCard(
    showTitle: String,
    showPosterUrl: String?,
    episodes: List<NewEpisodeCardItem>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardWidth = if (LocalDeviceTarget.current.isTv) 320.dp else 290.dp
    val openDetailsAction = episodes.firstOrNull { it.openDetailsAction != null }?.openDetailsAction

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        ShowGroupHeader(
            showTitle = showTitle,
            showPosterUrl = showPosterUrl,
            seasons = episodes.mapNotNull { it.seasonNumber }.distinct().sorted(),
            episodeCount = episodes.size,
            newCount = episodes.count { it.isNew },
            onHeaderClick = openDetailsAction?.let { act -> { onAction(act) } }
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items = episodes, key = { it.id }) { episode ->
                EpisodeCard(item = episode, onAction = onAction, modifier = Modifier.width(cardWidth))
            }
        }
    }
}

@Composable
private fun ShowGroupHeader(
    showTitle: String,
    showPosterUrl: String?,
    seasons: List<Int>,
    episodeCount: Int,
    newCount: Int,
    onHeaderClick: (() -> Unit)?
) {
    var isShowHovered by remember { mutableStateOf(false) }
    val isClickable = onHeaderClick != null

    Row(
        modifier = Modifier
            .clip(AvalonTheme.shapes.control)
            .pointerHoverIcon(if (isClickable) PointerIcon.Hand else PointerIcon.Default)
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                shape = AvalonTheme.shapes.control,
                activeBorderWidth = 0.dp,
                activeBorderColor = Color.Transparent,
                defaultBorderWidth = 0.dp,
                clickEnabled = isClickable,
                focusEnabled = isClickable,
                onClick = onHeaderClick,
                onStateChange = { isShowHovered = it }
            )
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShowGroupMiniPoster(showPosterUrl = showPosterUrl, showTitle = showTitle)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            ShowGroupTitleRow(showTitle = showTitle, isHovered = isShowHovered, hasDetails = isClickable)
            Spacer(modifier = Modifier.height(3.dp))
            ShowGroupMetaRow(seasons = seasons, episodeCount = episodeCount, newCount = newCount)
        }
    }
}

@Composable
private fun ShowGroupMiniPoster(
    showPosterUrl: String?,
    showTitle: String
) {
    Box(
        modifier = Modifier
            .width(36.dp)
            .height(52.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(AvalonTheme.colors.bgSurface)
    ) {
        ShimmerImage(
            model = showPosterUrl,
            contentDescription = showTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
private fun ShowGroupTitleRow(
    showTitle: String,
    isHovered: Boolean,
    hasDetails: Boolean
) {
    val colors = AvalonTheme.colors
    val titleColor = if (isHovered && hasDetails) colors.accentPrimary else colors.textPrimary
    val chevronTint = if (isHovered) colors.accentPrimary else colors.textMuted

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonText(
            text = showTitle,
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (hasDetails) {
            AvalonIcon(
                imageVector = Lucide.ChevronRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ShowGroupMetaRow(
    seasons: List<Int>,
    episodeCount: Int,
    newCount: Int
) {
    val seasonLabel = formatShowSeasonLabel(seasons)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvalonText(
            text = "$seasonLabel${formatEpisodeCount(episodeCount)}",
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
        if (newCount > 0) {
            AvalonText("·", color = AvalonTheme.colors.textMuted, style = AvalonTheme.typography.metadata)
            AvalonText(
                text = stringResource(Res.string.episodes_notifications_new_count, newCount),
                color = AvalonTheme.colors.statusLive,
                style = AvalonTheme.typography.monoTech,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun formatShowSeasonLabel(seasons: List<Int>): String = when {
    seasons.isEmpty() -> ""
    seasons.size == 1 -> stringResource(Res.string.episodes_notifications_season_prefix, seasons.first())
    else -> stringResource(Res.string.episodes_notifications_seasons_prefix, seasons.joinToString(", "))
}
