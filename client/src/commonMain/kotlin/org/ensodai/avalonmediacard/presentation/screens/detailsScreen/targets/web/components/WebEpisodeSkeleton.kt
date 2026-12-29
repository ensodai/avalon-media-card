package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

private const val SKELETON_COUNT = 4
private const val SKELETON_SPACING_DP = 18
private const val ASPECT_16 = 16f
private const val ASPECT_9 = 9f
private const val BODY_TOP_GAP_DP = 10

@Composable
internal fun WebEpisodesShelfSkeleton(
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(SKELETON_SPACING_DP.dp)
    ) {
        repeat(SKELETON_COUNT) {
            WebEpisodeShelfSkeletonCard(cardWidth = cardWidth)
        }
    }
}

@Composable
private fun WebEpisodeShelfSkeletonCard(cardWidth: Dp) {
    Column(modifier = Modifier.width(cardWidth)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ASPECT_16 / ASPECT_9)
                .shimmerPlaceholder(true, AvalonTheme.shapes.media)
        )
        Spacer(modifier = Modifier.height((BODY_TOP_GAP_DP + EPISODE_CARD_BODY_HEIGHT_DP).dp))
    }
}
