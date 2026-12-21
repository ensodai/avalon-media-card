package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_anchor_links_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_delete_session
import avalonmediacard.client.generated.resources.ai_recommendations_fresh_twist_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_red_thread_title
import avalonmediacard.client.generated.resources.ai_recommendations_session_subtitle_fmt
import avalonmediacard.client.generated.resources.common_collapse
import avalonmediacard.client.generated.resources.common_expand
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Trash2
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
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
private const val SLOT_ANIM_STAGGER_MS = 45L
private const val SLOT_ANIM_MAX_STAGGER_INDEX = 10
private const val SLOT_START_OFFSET_PX = 28f
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val TMDB_POSTER_PREFIX = "https://image.tmdb.org/t/p/w342"
private const val RATING_SCALE = 10.0

@Composable
fun AiSessionHeaderCard(
    session: AiRecommendationSessionDto,
    onToggleCollapsed: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.container,
        color = colors.bgSurface,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, colors.borderSubtle),
        onClick = onToggleCollapsed,
        role = AvalonInteractiveRole.Control
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AiSessionHeaderRow(session = session, onToggleCollapsed = onToggleCollapsed, onDelete = onDelete)
            if (!session.isCollapsed && !session.redThreadSummary.isNullOrBlank()) {
                AiSessionRedThreadBlock(summary = session.redThreadSummary.orEmpty())
            }
        }
    }
}

@Composable
private fun AiSessionHeaderRow(
    session: AiRecommendationSessionDto,
    onToggleCollapsed: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AvalonTheme.colors
    val targetLabel = stringResource(session.targetMediaType.toLabelRes())
    val subtitleRes = Res.string.ai_recommendations_session_subtitle_fmt
    val baseSubtitle = stringResource(subtitleRes, targetLabel, session.cards.size, session.inputItems.size)
    val subtitle = if (session.status != AiRecommendationSessionStatus.COMPLETED) {
        "$baseSubtitle · ${stringResource(session.status.toLabelRes())}"
    } else {
        baseSubtitle
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AvalonText(
                text = session.title,
                style = AvalonTheme.typography.sectionTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AvalonText(text = subtitle, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
        }
        AiSessionHeaderActions(
            isCollapsed = session.isCollapsed,
            onToggleCollapsed = onToggleCollapsed,
            onDelete = onDelete
        )
    }
}

@Composable
private fun AiSessionHeaderActions(
    isCollapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AvalonTheme.colors
    val toggleDesc = stringResource(if (isCollapsed) Res.string.common_expand else Res.string.common_collapse)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        AvalonIconButton(
            onClick = onToggleCollapsed,
            contentDescription = toggleDesc,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(
                imageVector = if (isCollapsed) Lucide.ChevronDown else Lucide.ChevronUp,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colors.textSecondary
            )
        }
        AvalonIconButton(
            onClick = onDelete,
            contentDescription = stringResource(Res.string.ai_recommendations_delete_session),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(
                imageVector = Lucide.Trash2,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colors.textSecondary
            )
        }
    }
}

@Composable
private fun AiSessionRedThreadBlock(summary: String) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AvalonTheme.shapes.media)
            .background(colors.bgElevated)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.width(2.dp).height(40.dp).background(colors.accentPrimary))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_red_thread_title),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
            AvalonText(text = summary, style = AvalonTheme.typography.bodyMedium, color = colors.textSecondary)
        }
    }
}

@Composable
fun AiRecommendationSlotCard(
    card: AiRecommendationCardDto,
    index: Int,
    animateEntrance: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val progressValue = rememberSlotEntranceProgress(
        tmdbId = card.tmdbId,
        index = index,
        animateEntrance = animateEntrance
    )
    AvalonSurface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progressValue
                translationY = (1f - progressValue) * SLOT_START_OFFSET_PX
            },
        shape = AvalonTheme.shapes.container,
        color = colors.bgSurface,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, colors.borderSubtle),
        onClick = onClick,
        role = AvalonInteractiveRole.Card
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            AiSlotPoster(posterPath = card.posterPath, title = card.title)
            AiSlotBody(card = card, modifier = Modifier.weight(1f))
        }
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

@Composable
private fun AiSlotPoster(posterPath: String?, title: String) {
    val model = posterPath?.let { path ->
        if (path.startsWith("http")) path else "$TMDB_POSTER_PREFIX$path"
    }
    ShimmerImage(
        model = model,
        contentDescription = title,
        modifier = Modifier
            .width(108.dp)
            .aspectRatio(POSTER_ASPECT_RATIO)
            .clip(AvalonTheme.shapes.media),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun AiSlotBody(card: AiRecommendationCardDto, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    val slotLabel = stringResource(card.slotCategory.toLabelRes())
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonText(text = slotLabel, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
        AvalonText(
            text = card.title,
            style = AvalonTheme.typography.sectionTitle,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        AiSlotMetaLine(card = card)
        AvalonText(text = card.hookBadge, style = AvalonTheme.typography.uiLabel, color = colors.textPrimary)
        AvalonText(text = card.whyItFits, style = AvalonTheme.typography.bodyMedium, color = colors.textSecondary)
        AiSlotExtraMetadata(card = card)
    }
}

@Composable
private fun AiSlotExtraMetadata(card: AiRecommendationCardDto) {
    val colors = AvalonTheme.colors
    if (card.freshTwist.isNotBlank()) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_fresh_twist_fmt, card.freshTwist),
            style = AvalonTheme.typography.metadata,
            color = colors.textMuted
        )
    }
    if (card.anchorInputTitles.isNotEmpty()) {
        Spacer(modifier = Modifier.height(2.dp))
        AvalonText(
            text = stringResource(
                Res.string.ai_recommendations_anchor_links_fmt,
                card.anchorInputTitles.joinToString(", ")
            ),
            style = AvalonTheme.typography.metadata,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AiSlotMetaLine(card: AiRecommendationCardDto) {
    val colors = AvalonTheme.colors
    val typeText = stringResource(card.mediaType.toMediaTypeLabelRes())
    val ratingText = ((card.voteAverage * RATING_SCALE).roundToInt() / RATING_SCALE).toString()
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = colors.accentGold
        )
        AvalonText(text = ratingText, style = AvalonTheme.typography.metadata, color = colors.textPrimary)
        AvalonText(
            text = "· ${card.releaseYear} · $typeText · ${card.originalTitle}",
            style = AvalonTheme.typography.metadata,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
