package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.jetbrains.compose.resources.stringResource

@Composable
private fun formatEpisodeCount(count: Int): String {
    val mod10 = count % 10
    val mod100 = count % 100
    val res = when {
        mod100 in 11..19 -> Res.string.episodes_notifications_episodes_count_many
        mod10 == 1 -> Res.string.episodes_notifications_episodes_count_1
        mod10 in 2..4 -> Res.string.episodes_notifications_episodes_count_few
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
    val isTv = LocalDeviceTarget.current.isTv
    val cardWidth = if (isTv) 320.dp else 290.dp

    val openDetailsAction = episodes.firstOrNull { it.openDetailsAction != null }?.openDetailsAction
    val seasons = episodes.mapNotNull { it.seasonNumber }.distinct().sorted()
    val newCount = episodes.count { it.isNew }

    val showInteractionSource = remember { MutableInteractionSource() }
    val isShowHovered by showInteractionSource.collectIsHoveredAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        // 1. Шапка сериала: кликабельные мини-постер и заголовок единым интерактивным блоком
        Row(
            modifier = Modifier
                .clip(AvalonTheme.shapes.control)
                .hoverable(showInteractionSource)
                .pointerHoverIcon(if (openDetailsAction != null) PointerIcon.Hand else PointerIcon.Default)
                .clickable(
                    interactionSource = showInteractionSource,
                    indication = null,
                    enabled = openDetailsAction != null
                ) {
                    openDetailsAction?.let(onAction)
                }
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Мини-постер (36x52dp)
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

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AvalonText(
                        text = showTitle,
                        style = AvalonTheme.typography.cardTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isShowHovered && openDetailsAction != null) AvalonTheme.colors.accentPrimary else AvalonTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (openDetailsAction != null) {
                        AvalonIcon(
                            imageVector = Lucide.ChevronRight,
                            contentDescription = null,
                            tint = if (isShowHovered) AvalonTheme.colors.accentPrimary else AvalonTheme.colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val seasonLabel = when {
                        seasons.isEmpty() -> ""
                        seasons.size == 1 -> stringResource(Res.string.episodes_notifications_season_prefix, seasons.first())
                        else -> stringResource(Res.string.episodes_notifications_seasons_prefix, seasons.joinToString(", "))
                    }
                    val countText = "$seasonLabel${formatEpisodeCount(episodes.size)}"

                    AvalonText(
                        text = countText,
                        style = AvalonTheme.typography.metadata,
                        color = AvalonTheme.colors.textSecondary
                    )

                    if (newCount > 0) {
                        AvalonText(
                            text = "·",
                            color = AvalonTheme.colors.textMuted,
                            style = AvalonTheme.typography.metadata
                        )
                        AvalonText(
                            text = stringResource(Res.string.episodes_notifications_new_count, newCount),
                            color = AvalonTheme.colors.statusLive,
                            style = AvalonTheme.typography.monoTech,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Горизонтальный список серий прямо на холсте
        LazyRow(
            contentPadding = PaddingValues(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = episodes,
                key = { it.id }
            ) { episode ->
                EpisodeCard(
                    item = episode,
                    onAction = onAction,
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}
