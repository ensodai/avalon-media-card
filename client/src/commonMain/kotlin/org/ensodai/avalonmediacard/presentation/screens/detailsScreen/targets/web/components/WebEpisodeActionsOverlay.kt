package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_dialog_mark_watched
import avalonmediacard.client.generated.resources.episodes_dialog_watched
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val RATING_POPUP_OFFSET_Y = -50

@Composable
internal fun BoxScope.WebEpisodeActionPillOverlay(
    episode: EpisodeItem,
    isControlsVisible: Boolean,
    isRatingPopupOpen: Boolean,
    onOpenRatingPopup: () -> Unit,
    onDismissRatingPopup: () -> Unit,
    onToggleWatch: () -> Unit,
    onRate: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    AnimatedVisibility(
        visible = isControlsVisible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .shadow(8.dp, CircleShape)
                .background(colors.bgOverlay.copy(alpha = 0.88f), CircleShape)
                .border(1.dp, colors.borderOverlay, CircleShape)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            WatchPillButton(isWatched = episode.isWatched, onClick = onToggleWatch)
            Box(Modifier.width(1.dp).height(14.dp).background(colors.borderSubtle))
            RatingPillButton(
                userRating = episode.userRating,
                isRatingPopupOpen = isRatingPopupOpen,
                onOpenPopup = onOpenRatingPopup,
                onDismissPopup = onDismissRatingPopup,
                onRate = onRate
            )
        }
    }
}

@Composable
private fun WatchPillButton(isWatched: Boolean, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    var isHovered by remember { mutableStateOf(false) }
    val tint = if (isWatched) colors.statusLive else if (isHovered) colors.textPrimary else colors.textSecondary
    val hoverBg by animateColorAsState(
        targetValue = when {
            !isHovered -> Color.Transparent
            isWatched -> colors.statusLive.copy(alpha = 0.20f)
            else -> colors.stateLayerHover
        },
        label = "WatchHoverBg"
    )

    val watchLabelRes = if (isWatched) Res.string.episodes_dialog_watched else Res.string.episodes_dialog_mark_watched
    Box(
        modifier = Modifier.size(28.dp).clip(CircleShape).background(hoverBg).pointerHoverIcon(PointerIcon.Hand)
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                shape = CircleShape,
                activeBorderColor = Color.Transparent,
                defaultBorderColor = Color.Transparent,
                tiltEnabled = false,
                onStateChange = { isHovered = it },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = if (isWatched) Lucide.CheckCheck else Lucide.Eye,
            contentDescription = stringResource(watchLabelRes),
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun RatingPillButton(
    userRating: Int?,
    isRatingPopupOpen: Boolean,
    onOpenPopup: () -> Unit,
    onDismissPopup: () -> Unit,
    onRate: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    var isHovered by remember { mutableStateOf(false) }
    val hasRating = userRating != null && userRating > 0
    val hoverBg by animateColorAsState(
        targetValue = if (isHovered) colors.accentGold.copy(alpha = 0.16f) else Color.Transparent,
        label = "RatingHoverBg"
    )

    Box(contentAlignment = Alignment.Center) {
        RatingPillRowContent(userRating, hasRating, isHovered, hoverBg, { isHovered = it }, onOpenPopup)
        if (isRatingPopupOpen) {
            EpisodeRatingPopup(
                currentRating = userRating,
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, RATING_POPUP_OFFSET_Y),
                onDismiss = onDismissPopup,
                onRate = onRate
            )
        }
    }
}

@Composable
private fun RatingPillRowContent(
    userRating: Int?,
    hasRating: Boolean,
    isHovered: Boolean,
    hoverBg: Color,
    onHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .height(28.dp)
            .then(if (hasRating) Modifier.padding(horizontal = 7.dp) else Modifier.size(28.dp))
            .clip(CircleShape)
            .background(hoverBg)
            .pointerHoverIcon(PointerIcon.Hand)
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                shape = CircleShape,
                activeBorderColor = Color.Transparent,
                defaultBorderColor = Color.Transparent,
                tiltEnabled = false,
                onStateChange = onHoverChange,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = if (hasRating) "${userRating ?: "none"}" else null,
            tint = if (hasRating || isHovered) colors.accentGold else colors.textSecondary,
            modifier = Modifier.size(15.dp)
        )
        if (hasRating) {
            Spacer(modifier = Modifier.width(3.dp))
            AvalonText(
                text = "${userRating ?: "none"}",
                style = AvalonTheme.typography.microCaption,
                fontWeight = FontWeight.SemiBold,
                color = colors.accentGold
            )
        }
    }
}
