package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.ambient.AmbientTvFocusSource
import kotlin.time.Duration.Companion.milliseconds

private const val STAGGER_MODULO = 20
private const val STAGGER_STEP_MS = 40L
private const val ENTRANCE_ANIM_MS = 500
private const val HIDDEN_OFFSET_DP = 20
private const val OUTER_PADDING_DP = 4
private const val INNER_PADDING_DP = 8
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val BADGE_PADDING_DP = 8
private const val BADGE_SPACING_DP = 4
private const val BADGE_END_ALPHA = 0.85f
private const val BADGE_H_PADDING_DP = 6
private const val BADGE_V_PADDING_DP = 2
private const val TITLE_HEIGHT_DP = 36

@Composable
fun MediaGridCard(
    item: MovieCarouselItem,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    index: Int = 0
) {
    val (animAlpha, animOffsetY) = rememberMediaCardEntrance(isLoading = isLoading, index = index)
    var isFocused by remember { mutableStateOf(false) }

    AmbientTvFocusSource(item.posterUrl ?: item.backdropUrl, isFocused = isFocused && !isLoading)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = animAlpha
                translationY = animOffsetY.toPx()
            }
            .padding(OUTER_PADDING_DP.dp)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .avalonInteractive(
                role = AvalonInteractiveRole.MediaPoster,
                shape = AvalonTheme.shapes.media,
                enabled = !isLoading,
                onClick = { onAction(createMediaCardAction(item)) }
            )
            .padding(INNER_PADDING_DP.dp)
    ) {
        MediaGridPosterBox(item = item, isLoading = isLoading)
        Spacer(modifier = Modifier.height(AvalonTheme.spacing.space8))
        AvalonText(
            text = if (isLoading) "" else item.title,
            style = AvalonTheme.typography.cardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (isLoading) Color.Transparent else AvalonTheme.colors.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .height(TITLE_HEIGHT_DP.dp)
                .shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
        )
    }
}

@Composable
private fun rememberMediaCardEntrance(
    isLoading: Boolean,
    index: Int
): Pair<Float, androidx.compose.ui.unit.Dp> {
    var isVisible by rememberSaveable { mutableStateOf(isLoading) }
    LaunchedEffect(isLoading) {
        if (!isLoading) {
            delay(((index % STAGGER_MODULO) * STAGGER_STEP_MS).milliseconds)
            isVisible = true
        }
    }
    val animAlpha by animateFloatAsState(
        targetValue = if (isVisible || isLoading) 1f else 0f,
        animationSpec = tween(ENTRANCE_ANIM_MS)
    )
    val animOffsetY by animateDpAsState(
        targetValue = if (isVisible || isLoading) 0.dp else HIDDEN_OFFSET_DP.dp,
        animationSpec = tween(ENTRANCE_ANIM_MS)
    )
    return animAlpha to animOffsetY
}

private fun createMediaCardAction(item: MovieCarouselItem): Action =
    if (item.key.type == EntityType.PERSON) {
        ActionNavigate(Screen.Person(key = item.key, personName = item.title))
    } else {
        ActionNavigate(Screen.Details(key = item.key))
    }

@Composable
private fun MediaGridPosterBox(
    item: MovieCarouselItem,
    isLoading: Boolean
) {
    val shapes = AvalonTheme.shapes
    Box {
        val posterModifier = Modifier
            .fillMaxWidth()
            .aspectRatio(POSTER_ASPECT_RATIO)
            .clip(shapes.media)
            .shimmerPlaceholder(isLoading, shapes.media)

        if (!isLoading) {
            ShimmerImage(
                model = item.posterUrl.takeIf { !it.isNullOrEmpty() && it != "placeholder" },
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = posterModifier,
                shape = shapes.media
            )
        } else {
            Box(modifier = posterModifier, contentAlignment = Alignment.Center) {}
        }

        if (!isLoading && item.badges.isNotEmpty()) {
            MediaGridBadgesRow(badges = item.badges)
        }
    }
}

@Composable
private fun BoxScope.MediaGridBadgesRow(badges: List<String>) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val elevation = AvalonTheme.elevation
    val typography = AvalonTheme.typography
    Row(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(BADGE_PADDING_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(BADGE_SPACING_DP.dp)
    ) {
        badges.forEach { badge ->
            Box(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.statusDanger,
                                colors.statusDanger.copy(alpha = BADGE_END_ALPHA)
                            )
                        ),
                        shapes.micro
                    )
                    .border(elevation.borderWidth, colors.borderSubtle, shapes.micro)
                    .padding(horizontal = BADGE_H_PADDING_DP.dp, vertical = BADGE_V_PADDING_DP.dp)
            ) {
                AvalonText(
                    text = badge.uppercase(),
                    color = colors.textPrimary,
                    style = typography.microCaption
                )
            }
        }
    }
}
