package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_action_more_details
import avalonmediacard.client.generated.resources.ai_recommendations_action_rerun_with_edits
import avalonmediacard.client.generated.resources.ai_recommendations_delete_session
import avalonmediacard.client.generated.resources.ai_recommendations_red_thread_title
import avalonmediacard.client.generated.resources.ai_recommendations_session_header_meta_fmt
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Trash2
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSlotCategory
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
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toLabelRes
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toMediaTypeLabelRes
import org.jetbrains.compose.resources.stringResource

private const val SLOT_ANIM_DURATION_MS = 220
private const val SLOT_ANIM_STAGGER_MS = 40L
private const val SLOT_ANIM_MAX_STAGGER_INDEX = 10
private const val SLOT_START_OFFSET_PX = 20f
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val RATING_SCALE = 10.0
private const val RED_THREAD_MAX_WIDTH_DP = 640

@Composable
fun AiEditorialSessionHeader(
    session: AiRecommendationSessionDto,
    onEditRequest: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val targetLabel = stringResource(session.targetMediaType.toLabelRes())
    val dateText = formatSessionShortDate(session.createdAtEpochMs)
    val metaText = stringResource(
        Res.string.ai_recommendations_session_header_meta_fmt,
        targetLabel,
        session.cards.size,
        dateText
    )

    Column(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AvalonText(
                    text = session.title,
                    style = AvalonTheme.typography.pageTitle,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                AvalonText(text = metaText, style = AvalonTheme.typography.metadata, color = colors.textMuted)
            }
            SessionActionButtons(onEditRequest = onEditRequest, onDelete = onDelete)
        }
        if (!session.redThreadSummary.isNullOrBlank()) {
            EditorialRedThreadLead(summary = session.redThreadSummary.orEmpty())
        }
    }
}

@Composable
private fun SessionActionButtons(onEditRequest: () -> Unit, onDelete: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_action_rerun_with_edits),
            onClick = onEditRequest,
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Compact,
            leadingIcon = { AvalonIcon(Lucide.RotateCcw, null, modifier = Modifier.size(14.dp)) }
        )
        AvalonIconButton(
            onClick = onDelete,
            contentDescription = stringResource(Res.string.ai_recommendations_delete_session),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.Trash2, null, modifier = Modifier.size(16.dp), tint = colors.statusDanger)
        }
    }
}

@Composable
private fun EditorialRedThreadLead(summary: String) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.widthIn(max = RED_THREAD_MAX_WIDTH_DP.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(colors.accentPrimary))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_red_thread_title),
                style = AvalonTheme.typography.microCaption,
                color = colors.textMuted
            )
            AvalonText(
                text = summary,
                style = AvalonTheme.typography.bodyLarge,
                color = colors.textBody
            )
        }
    }
}

@Composable
fun AiPosterRecommendationCard(
    card: AiRecommendationCardDto,
    index: Int,
    animateEntrance: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val progressValue = rememberSlotEntranceProgress(card.tmdbId, index, animateEntrance)
    val posterBorder = if (isSelected) {
        BorderStroke(1.5.dp, colors.accentPrimary)
    } else {
        BorderStroke(1.dp, colors.mediaHairline)
    }

    AvalonSurface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progressValue
                translationY = (1f - progressValue) * SLOT_START_OFFSET_PX
            },
        shape = AvalonTheme.shapes.media,
        color = colors.bgCanvas,
        hoverColor = colors.bgSurface,
        pressedColor = colors.bgElevated,
        onClick = onClick,
        role = AvalonInteractiveRole.Card
    ) {
        Column(
            modifier = Modifier.padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AiPosterFrame(posterPath = card.posterPath, title = card.title, border = posterBorder)
            AiPosterCardTextBlock(card = card, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun AiPosterFrame(posterPath: String?, title: String, border: BorderStroke) {
    val model = resolveAiPosterProxyUrl(posterPath, AiPosterSize.LARGE)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(POSTER_ASPECT_RATIO)
            .clip(AvalonTheme.shapes.media)
            .border(border, AvalonTheme.shapes.media)
            .background(AvalonTheme.colors.bgSurface)
    ) {
        ShimmerImage(
            model = model,
            contentDescription = title,
            modifier = Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun AiPosterCardTextBlock(card: AiRecommendationCardDto, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SlotCategoryDotLine(category = card.slotCategory)
        AvalonText(
            text = card.title,
            style = AvalonTheme.typography.cardTitle,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        AiPosterMetaLine(card = card)
        AvalonText(
            text = card.hookBadge,
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_action_more_details),
                style = AvalonTheme.typography.microCaption,
                color = colors.textMuted
            )
            AvalonIcon(Lucide.ArrowRight, null, modifier = Modifier.size(11.dp), tint = colors.textMuted)
        }
    }
}

@Composable
internal fun SlotCategoryDotLine(category: AiRecommendationSlotCategory) {
    val colors = AvalonTheme.colors
    val dotColor: Color = when (category) {
        AiRecommendationSlotCategory.EXACT_NERVE_HIT -> colors.accentGold
        AiRecommendationSlotCategory.HIDDEN_GEM_CLASSIC -> colors.statusLive
        AiRecommendationSlotCategory.LATERAL_GENRE_SHIFT -> colors.accentWatchPartyLight
        AiRecommendationSlotCategory.CLEVER_INVERSION -> colors.statusWarn
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(dotColor))
        AvalonText(
            text = stringResource(category.toLabelRes()),
            style = AvalonTheme.typography.microCaption,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun AiPosterMetaLine(card: AiRecommendationCardDto) {
    val colors = AvalonTheme.colors
    val typeText = stringResource(card.mediaType.toMediaTypeLabelRes())
    val ratingText = ((card.voteAverage * RATING_SCALE).roundToInt() / RATING_SCALE).toString()
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(Lucide.Star, null, modifier = Modifier.size(12.dp), tint = colors.accentGold)
        AvalonText(text = ratingText, style = AvalonTheme.typography.metadata, color = colors.textPrimary)
        AvalonText(
            text = "· ${card.releaseYear} · $typeText",
            style = AvalonTheme.typography.metadata,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun rememberSlotEntranceProgress(
    tmdbId: Int,
    index: Int,
    animateEntrance: Boolean
): Float {
    val progress = remember(tmdbId) {
        Animatable(if (animateEntrance) 0f else 1f)
    }
    LaunchedEffect(tmdbId, animateEntrance) {
        if (animateEntrance) {
            delay(index.coerceAtMost(SLOT_ANIM_MAX_STAGGER_INDEX) * SLOT_ANIM_STAGGER_MS)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = SLOT_ANIM_DURATION_MS, easing = FastOutSlowInEasing)
            )
        }
    }
    return progress.value
}
