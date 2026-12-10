package org.ensodai.avalonmediacard.presentation.screens.watchRooms.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

private const val SKELETON_CARD_HEIGHT_DP = 210
private const val SKELETON_BG_ALPHA = 0.5f
private const val SKELETON_TITLE_WIDTH_FRACTION = 0.65f
private const val SKELETON_SUBTITLE_WIDTH_FRACTION = 0.40f
private const val SKELETON_AVATAR_OVERLAP_DP = -6
private const val SKELETON_AVATAR_COUNT = 3

/**
 * Типизированный скелетон карточки комнаты совместного просмотра.
 *
 * Точно повторяет геометрию [WatchRoomSummaryCard]:
 * - Высота: 210 dp
 * - Скругление: shapes.media
 * - Верхний ряд: плашка статуса (76.dp x 22.dp)
 * - Нижний блок: заголовок (0.65f x 18.dp), подзаголовок (0.40f x 14.dp), социальная строка с аватарками
 */
@Composable
fun WatchRoomSummaryCardSkeleton(
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val elevation = AvalonTheme.elevation

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SKELETON_CARD_HEIGHT_DP.dp)
            .clip(shapes.media)
            .background(colors.bgElevated.copy(alpha = SKELETON_BG_ALPHA))
            .border(width = elevation.borderWidth, color = colors.borderSubtle, shape = shapes.media)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            WatchRoomSkeletonHeaderRow()
            WatchRoomSkeletonBottomBlock()
        }
    }
}

@Composable
private fun WatchRoomSkeletonHeaderRow() {
    val shapes = AvalonTheme.shapes
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 22.dp)
                .clip(shapes.micro)
                .shimmerPlaceholder(isLoading = true, shape = shapes.micro)
        )
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 20.dp)
                .clip(shapes.micro)
                .shimmerPlaceholder(isLoading = true, shape = shapes.micro)
        )
    }
}

@Composable
private fun WatchRoomSkeletonBottomBlock() {
    val shapes = AvalonTheme.shapes
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_TITLE_WIDTH_FRACTION)
                .height(18.dp)
                .clip(shapes.micro)
                .shimmerPlaceholder(isLoading = true, shape = shapes.micro)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_SUBTITLE_WIDTH_FRACTION)
                .height(14.dp)
                .clip(shapes.micro)
                .shimmerPlaceholder(isLoading = true, shape = shapes.micro)
        )
        Spacer(modifier = Modifier.height(2.dp))
        WatchRoomSkeletonSocialRow()
    }
}

@Composable
private fun WatchRoomSkeletonSocialRow() {
    val shapes = AvalonTheme.shapes
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(SKELETON_AVATAR_OVERLAP_DP.dp)) {
            repeat(SKELETON_AVATAR_COUNT) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .shimmerPlaceholder(isLoading = true, shape = CircleShape)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(width = 60.dp, height = 12.dp)
                .clip(shapes.micro)
                .shimmerPlaceholder(isLoading = true, shape = shapes.micro)
        )
    }
}

