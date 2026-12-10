package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

private const val SKELETON_COLUMNS = 3
private const val SKELETON_ROWS = 2
private const val ASPECT_16 = 16f
private const val ASPECT_9 = 9f
private const val PLACEHOLDER_TITLE_FRACTION = 0.75f
private const val PLACEHOLDER_META_FRACTION = 0.40f
private const val PLACEHOLDER_DESC_LONG_FRACTION = 0.95f
private const val PLACEHOLDER_DESC_SHORT_FRACTION = 0.60f

@Composable
internal fun WebEpisodesGridSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(SKELETON_ROWS) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(SKELETON_COLUMNS) {
                    Box(modifier = Modifier.weight(1f)) { WebEpisodeGridSkeletonCard() }
                }
            }
        }
    }
}

@Composable
private fun WebEpisodeGridSkeletonCard(modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val topRounded = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(1.dp, colors.borderSubtle, shapes.media)
            .background(colors.bgSurface, shapes.media)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ASPECT_16 / ASPECT_9)
                .clip(topRounded)
                .shimmerPlaceholder(true, topRounded)
        )
        Column(
            modifier = Modifier.fillMaxWidth().height(112.dp).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBar(widthFraction = PLACEHOLDER_TITLE_FRACTION, heightDp = 16)
                SkeletonBar(widthFraction = PLACEHOLDER_META_FRACTION, heightDp = 12)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonBar(widthFraction = PLACEHOLDER_DESC_LONG_FRACTION, heightDp = 10)
                SkeletonBar(widthFraction = PLACEHOLDER_DESC_SHORT_FRACTION, heightDp = 10)
            }
        }
    }
}

@Composable
private fun SkeletonBar(widthFraction: Float, heightDp: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(heightDp.dp)
            .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
    )
}
