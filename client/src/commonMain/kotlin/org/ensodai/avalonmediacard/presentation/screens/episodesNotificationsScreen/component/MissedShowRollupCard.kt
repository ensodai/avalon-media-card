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
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.MediaKey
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
    val shapes = AvalonTheme.shapes

    AvalonSurface(
        shape = shapes.container, // канонические 16.dp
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
            // Постер тайтла (2:3 пропорция, 72x108dp, скругление media 12dp)
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(2f / 3f)
                    .clip(shapes.media)
                    .background(colors.bgCanvas)
            ) {
                ShimmerImage(
                    model = rollup.showPosterUrl,
                    contentDescription = rollup.showTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Правая колонка: Название, бейджи, инфо-строка и хинт перехода
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(108.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AvalonText(
                        text = rollup.showTitle,
                        style = AvalonTheme.typography.cardTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Метаданные: кол-во новых + диапазон серий чистой строкой через интерпункт (DESIGN.md 4.4)
                    val rangeText = if (rollup.startSeason == rollup.endSeason) {
                        "S${rollup.startSeason} · E${rollup.startEpisode}–E${rollup.endEpisode}"
                    } else {
                        "S${rollup.startSeason}E${rollup.startEpisode} – S${rollup.endSeason}E${rollup.endEpisode}"
                    }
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
                        AvalonText(
                            text = "·",
                            color = colors.textMuted,
                            style = AvalonTheme.typography.metadata
                        )
                        AvalonText(
                            text = rangeText,
                            color = colors.textSecondary,
                            style = AvalonTheme.typography.metadata
                        )
                    }
                }

                // Инфо-строка где остановились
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

                // Нижний хинт перехода к сериалу
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AvalonText(
                        text = stringResource(Res.string.episodes_notifications_to_show),
                        style = AvalonTheme.typography.metadata,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary
                    )
                    AvalonIcon(
                        imageVector = Lucide.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
