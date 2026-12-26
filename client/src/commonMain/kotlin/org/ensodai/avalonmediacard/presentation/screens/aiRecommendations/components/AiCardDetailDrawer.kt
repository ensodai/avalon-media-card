package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_action_open_details
import avalonmediacard.client.generated.resources.ai_recommendations_badge_spoiler_free
import avalonmediacard.client.generated.resources.ai_recommendations_next_card
import avalonmediacard.client.generated.resources.ai_recommendations_prev_card
import avalonmediacard.client.generated.resources.ai_recommendations_section_anchors
import avalonmediacard.client.generated.resources.ai_recommendations_section_fresh_twist
import avalonmediacard.client.generated.resources.ai_recommendations_section_why_fits
import avalonmediacard.client.generated.resources.common_close
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val DRAWER_MAX_WIDTH_DP = 460
private const val DRAWER_POSTER_WIDTH_DP = 104
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val SCRIM_ALPHA = 0.55f

@Composable
fun AiCardDetailDrawerOverlay(
    cards: List<AiRecommendationCardDto>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
    onOpenCard: (AiRecommendationCardDto) -> Unit
) {
    val activeCard = selectedIndex?.let(cards::getOrNull)
    val isOpen = activeCard != null

    DrawerScrim(visible = isOpen, onDismiss = onDismiss)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        AnimatedVisibility(visible = isOpen, enter = slideInHorizontally { it }, exit = slideOutHorizontally { it }) {
            if (activeCard != null) {
                DetailDrawerPanel(
                    card = activeCard,
                    selectedIndex = selectedIndex,
                    totalCount = cards.size,
                    onPrev = { onSelectIndex((selectedIndex - 1).coerceAtLeast(0)) },
                    onNext = { onSelectIndex((selectedIndex + 1).coerceAtMost(cards.lastIndex)) },
                    onDismiss = onDismiss,
                    onOpen = { onOpenCard(activeCard) }
                )
            }
        }
    }
}

@Composable
private fun DrawerScrim(visible: Boolean, onDismiss: () -> Unit) {
    val scrimColor = AvalonTheme.colors.bgPureCinema.copy(alpha = SCRIM_ALPHA)
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        AvalonSurface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = scrimColor,
            hoverColor = scrimColor,
            pressedColor = scrimColor,
            onClick = onDismiss,
            role = AvalonInteractiveRole.Row
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun DetailDrawerPanel(
    card: AiRecommendationCardDto,
    selectedIndex: Int,
    totalCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxHeight().widthIn(max = DRAWER_MAX_WIDTH_DP.dp).fillMaxWidth(),
        shape = RectangleShape,
        color = colors.bgOverlay,
        border = BorderStroke(1.dp, colors.borderOverlay)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            DrawerTopBar(selectedIndex, totalCount, onPrev, onNext, onDismiss)
            DrawerHeroSection(card = card, onOpen = onOpen)
            DetailTextSection(stringResource(Res.string.ai_recommendations_section_why_fits), card.whyItFits)
            if (card.freshTwist.isNotBlank()) FreshTwistBlock(text = card.freshTwist)
            if (card.anchorInputTitles.isNotEmpty()) AnchorTitlesSection(titles = card.anchorInputTitles)
        }
    }
}

@Composable
private fun DrawerTopBar(
    selectedIndex: Int,
    totalCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DrawerNavControls(selectedIndex, totalCount, onPrev, onNext)
        AvalonIconButton(
            onClick = onDismiss,
            contentDescription = stringResource(Res.string.common_close),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.X, null, modifier = Modifier.size(18.dp), tint = AvalonTheme.colors.textSecondary)
        }
    }
}

@Composable
private fun DrawerNavControls(selectedIndex: Int, totalCount: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        AvalonIconButton(
            onClick = onPrev,
            contentDescription = stringResource(Res.string.ai_recommendations_prev_card),
            enabled = selectedIndex > 0,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.ArrowLeft, null, modifier = Modifier.size(16.dp), tint = colors.textSecondary)
        }
        AvalonText(
            text = "${selectedIndex + 1} / $totalCount",
            style = AvalonTheme.typography.metadata,
            color = colors.textMuted
        )
        AvalonIconButton(
            onClick = onNext,
            contentDescription = stringResource(Res.string.ai_recommendations_next_card),
            enabled = selectedIndex < totalCount - 1,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.ArrowRight, null, modifier = Modifier.size(16.dp), tint = colors.textSecondary)
        }
    }
}

@Composable
private fun DrawerHeroSection(card: AiRecommendationCardDto, onOpen: () -> Unit) {
    val model = resolveAiPosterProxyUrl(card.posterPath, AiPosterSize.MEDIUM)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            ShimmerImage(
                model = model,
                contentDescription = card.title,
                modifier = Modifier
                    .width(DRAWER_POSTER_WIDTH_DP.dp)
                    .aspectRatio(POSTER_ASPECT_RATIO)
                    .clip(AvalonTheme.shapes.media),
                contentScale = ContentScale.Crop
            )
            DrawerTitleBlock(card = card, modifier = Modifier.weight(1f))
        }
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_action_open_details),
            onClick = onOpen,
            variant = AvalonButtonVariant.Primary,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DrawerTitleBlock(card: AiRecommendationCardDto, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SlotCategoryDotLine(category = card.slotCategory)
        AvalonText(
            text = card.title,
            style = AvalonTheme.typography.sectionTitle,
            color = colors.textPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (card.originalTitle.isNotBlank() && card.originalTitle != card.title) {
            AvalonText(
                text = card.originalTitle,
                style = AvalonTheme.typography.metadata,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        AiPosterMetaLine(card = card)
        SpoilerFreeBadge()
    }
}

@Composable
private fun SpoilerFreeBadge() {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.circle)
            .background(colors.bgElevated)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_badge_spoiler_free),
            style = AvalonTheme.typography.microCaption,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun DetailTextSection(label: String, text: String) {
    val colors = AvalonTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonText(text = label, style = AvalonTheme.typography.uiLabel, color = colors.textSecondary)
        AvalonText(text = text, style = AvalonTheme.typography.bodyLarge, color = colors.textBody)
    }
}

@Composable
private fun FreshTwistBlock(text: String) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.media,
        color = colors.bgElevated
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvalonIcon(Lucide.Sparkles, null, modifier = Modifier.size(14.dp), tint = colors.accentGold)
                AvalonText(
                    text = stringResource(Res.string.ai_recommendations_section_fresh_twist),
                    style = AvalonTheme.typography.uiLabel,
                    color = colors.textPrimary
                )
            }
            AvalonText(text = text, style = AvalonTheme.typography.bodyMedium, color = colors.textBody)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnchorTitlesSection(titles: List<String>) {
    val colors = AvalonTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_section_anchors),
            style = AvalonTheme.typography.uiLabel,
            color = colors.textSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            titles.forEach { title ->
                Box(
                    modifier = Modifier
                        .clip(AvalonTheme.shapes.control)
                        .background(colors.bgElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    AvalonText(text = title, style = AvalonTheme.typography.metadata, color = colors.textPrimary)
                }
            }
        }
    }
}
