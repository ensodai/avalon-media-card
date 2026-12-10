package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget

private const val SKELETON_EPISODE_COUNT = 3
private const val SKELETON_CONTAINER_ALPHA = 0.2f
private const val SKELETON_OUTLINE_ALPHA = 0.3f
private const val SKELETON_CARD_BG_HEX = 0xFF141418
private const val SKELETON_CARD_BORDER_ALPHA = 0.08f
private const val EPISODE_THUMB_ASPECT_RATIO = 16f / 9f
private const val SKELETON_TITLE_WIDTH_FRACTION = 0.7f

@Composable
fun ShowGroupCardSkeleton(
    modifier: Modifier = Modifier
) {
    val isTv = LocalDeviceTarget.current.isTv
    val cardWidth = if (isTv) 320.dp else 290.dp
    val containerShape = RoundedCornerShape(16.dp)

    AvalonCard(
        shape = containerShape,
        colors = CardDefaults.cardColors(
            containerColor = AvalonTheme.colors.surfaceVariant.copy(alpha = SKELETON_CONTAINER_ALPHA)
        ),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = AvalonTheme.colors.outlineVariant.copy(alpha = SKELETON_OUTLINE_ALPHA),
                shape = containerShape
            )
            .clip(containerShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            SkeletonShowHeader()
            Spacer(modifier = Modifier.height(10.dp))
            SkeletonEpisodeRow(cardWidth = cardWidth)
        }
    }
}

@Composable
private fun SkeletonShowHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SkeletonShowTitleGroup(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .width(90.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(8.dp))
        )
    }
}

@Composable
private fun SkeletonShowTitleGroup(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(6.dp))
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(6.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Box(
                modifier = Modifier
                    .width(180.dp)
                    .height(18.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(12.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun SkeletonEpisodeRow(cardWidth: Dp) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(SKELETON_EPISODE_COUNT) {
            SkeletonEpisodeCard(cardWidth = cardWidth)
        }
    }
}

@Composable
private fun SkeletonEpisodeCard(cardWidth: Dp) {
    val cardShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .width(cardWidth)
            .clip(cardShape)
            .background(Color(SKELETON_CARD_BG_HEX))
            .border(1.dp, Color.White.copy(alpha = SKELETON_CARD_BORDER_ALPHA), cardShape)
            .padding(10.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(EPISODE_THUMB_ASPECT_RATIO)
                    .clip(RoundedCornerShape(8.dp))
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(SKELETON_TITLE_WIDTH_FRACTION)
                    .height(14.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(11.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            SkeletonEpisodeActions()
        }
    }
}

@Composable
private fun SkeletonEpisodeActions() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(8.dp))
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(8.dp))
        )
    }
}

