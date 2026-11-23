package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.MissedShowRollupItem
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

@Composable
fun MissedShowRollupCard(
    rollup: MissedShowRollupItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val continueAction = rollup.continueAction
    val openDetailsAction = rollup.openDetailsAction

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isHighlighted = isFocused || isHovered

    val cardScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.01f else 1.0f,
        label = "RollupCardScale"
    )

    val cardBorderColor by animateColorAsState(
        targetValue = if (isHighlighted) AvalonTheme.colors.borderStrong else AvalonTheme.colors.borderSubtle,
        label = "RollupCardBorder"
    )

    AvalonCard(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isHighlighted) {
                AvalonTheme.colors.bgElevated
            } else {
                AvalonTheme.colors.bgSurface
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .scale(cardScale)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) AvalonTheme.colors.accentPrimary else cardBorderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Постер тайтла
            Box(
                modifier = Modifier
                    .width(60.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AvalonTheme.colors.bgCanvas)
            ) {
                ShimmerImage(
                    model = rollup.showPosterUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Текстовый блок
            Column(
                modifier = Modifier.weight(1f)
            ) {
                AvalonText(
                    text = rollup.showTitle,
                    style = AvalonTheme.typography.cardTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = AvalonTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                AvalonText(
                    text = stringResource(
                        Res.string.episodes_notifications_rollup_info,
                        rollup.missedEpisodesCount,
                        rollup.startSeason,
                        rollup.startEpisode,
                        rollup.endSeason,
                        rollup.endEpisode
                    ),
                    style = AvalonTheme.typography.metadata,
                    color = AvalonTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Кнопки
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (continueAction != null) {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .tvAndWebHoverEffect(
                                scaleTarget = 1.0f,
                                shape = AvalonTheme.shapes.control,
                                activeBorderColor = AvalonTheme.colors.accentPrimary,
                                activeBorderWidth = 2.dp,
                                onClick = { onAction(continueAction) }
                            )
                            .clip(AvalonTheme.shapes.control)
                            .background(AvalonTheme.colors.accentPrimary)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AvalonIcon(
                                imageVector = Lucide.Play,
                                contentDescription = null,
                                tint = AvalonTheme.colors.bgCanvas,
                                modifier = Modifier.size(14.dp)
                            )
                            AvalonText(
                                text = stringResource(
                                    Res.string.episodes_notifications_rollup_start,
                                    rollup.startSeason,
                                    rollup.startEpisode
                                ),
                                style = AvalonTheme.typography.uiLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AvalonTheme.colors.bgCanvas
                            )
                        }
                    }
                }

                if (openDetailsAction != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .tvAndWebHoverEffect(
                                scaleTarget = 1.0f,
                                shape = AvalonTheme.shapes.control,
                                defaultBorderWidth = 1.dp,
                                defaultBorderColor = AvalonTheme.colors.borderSubtle,
                                webHoverBorderWidth = 1.dp,
                                webHoverBorderColor = AvalonTheme.colors.borderStrong,
                                activeBorderWidth = 2.dp,
                                activeBorderColor = AvalonTheme.colors.accentPrimary,
                                onClick = { onAction(openDetailsAction) }
                            )
                            .clip(AvalonTheme.shapes.control)
                            .background(AvalonTheme.colors.bgElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        AvalonIcon(
                            imageVector = Lucide.Info,
                            contentDescription = stringResource(Res.string.episodes_notifications_about_show),
                            tint = AvalonTheme.colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
