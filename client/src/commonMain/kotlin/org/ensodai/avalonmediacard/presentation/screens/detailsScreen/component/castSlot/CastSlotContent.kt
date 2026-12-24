package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.castSlot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.CastMemberItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonPersonCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvHorizontalFocusProvider

private const val CAST_SKELETON_COUNT = 6
private const val CAST_HORIZONTAL_PADDING_DP = 40
private const val CAST_ITEM_SPACING_DP = 16
private const val CAST_TV_ITEM_SPACING_DP = 20

@Composable
fun CastSlotContent(
    component: SlotData.Cast,
    isLoading: Boolean,
    onAction: (Action) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (component.members.isEmpty() && !isLoading) return

    val scrollState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { scrollState.canScrollBackward } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        AvalonText(
            text = component.title,
            style = AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.SemiBold,
            color = if (isLoading) Color.Transparent else AvalonTheme.colors.onSurface,
            modifier = Modifier
                .padding(horizontal = 40.dp, vertical = 4.dp)
                .shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CastCarouselRow(
                component = component,
                isLoading = isLoading,
                scrollState = scrollState,
                onAction = onAction
            )
            CastCarouselNavArrows(
                canScrollBackward = canScrollBackward && !isLoading,
                canScrollForward = canScrollForward && !isLoading,
                scrollState = scrollState,
                coroutineScope = coroutineScope
            )
        }
    }
}

@Composable
private fun CastCarouselRow(
    component: SlotData.Cast,
    isLoading: Boolean,
    scrollState: LazyListState,
    onAction: (Action) -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val lazyRowContent: @Composable () -> Unit = {
        LazyRow(
            state = scrollState,
            horizontalArrangement = Arrangement.spacedBy(
                if (isTv) CAST_TV_ITEM_SPACING_DP.dp else CAST_ITEM_SPACING_DP.dp
            ),
            contentPadding = PaddingValues(horizontal = CAST_HORIZONTAL_PADDING_DP.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                items(CAST_SKELETON_COUNT) { ActorSkeletonCard() }
            } else {
                items(component.members, key = { it.key.id }) { member ->
                    ActorCard(member = member, onAction = onAction)
                }
            }
        }
    }

    if (isTv) {
        TvHorizontalFocusProvider(startPadding = CAST_HORIZONTAL_PADDING_DP.dp) {
            lazyRowContent()
        }
    } else {
        lazyRowContent()
    }
}

@Composable
private fun BoxScope.CastCarouselNavArrows(
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    scrollState: LazyListState,
    coroutineScope: CoroutineScope
) {
    val rightOverlayWidthPx = with(LocalDensity.current) { 80.dp.toPx() }

    if (canScrollBackward) {
        CarouselNavigationZone(isRight = false) {
            coroutineScope.launch { scrollCastBackward(scrollState, rightOverlayWidthPx) }
        }
    }
    if (canScrollForward) {
        CarouselNavigationZone(isRight = true) {
            coroutineScope.launch { scrollCastForward(scrollState, rightOverlayWidthPx) }
        }
    }
}

private suspend fun scrollCastBackward(scrollState: LazyListState, overlayWidthPx: Float) {
    val layoutInfo = scrollState.layoutInfo
    val visibleRightEdge = layoutInfo.viewportEndOffset - overlayWidthPx
    val visibleItemsCount = layoutInfo.visibleItemsInfo.count { it.offset < visibleRightEdge }
    val itemsToScroll = (visibleItemsCount - 1).coerceAtLeast(1)
    val targetIndex = (scrollState.firstVisibleItemIndex - itemsToScroll).coerceAtLeast(0)
    scrollState.animateScrollToItem(targetIndex)
}

private suspend fun scrollCastForward(scrollState: LazyListState, overlayWidthPx: Float) {
    val layoutInfo = scrollState.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems == 0) return
    val visibleRightEdge = layoutInfo.viewportEndOffset - overlayWidthPx
    val targetItem = layoutInfo.visibleItemsInfo.lastOrNull { it.offset < visibleRightEdge }
    val calculatedIndex = targetItem?.index ?: (scrollState.firstVisibleItemIndex + 1)
    val targetIndex = maxOf(scrollState.firstVisibleItemIndex + 1, calculatedIndex)
        .coerceAtMost(totalItems - 1)
    scrollState.animateScrollToItem(targetIndex)
}

@Composable
private fun ActorCard(
    member: CastMemberItem,
    onAction: (Action) -> Unit
) {
    val photo = member.profileUrl?.takeIf { it.isNotBlank() && it != "placeholder" }

    AvalonPersonCard(
        name = member.name,
        role = member.character.orEmpty(),
        avatarSize = 64.dp,
        onClick = {
            onAction(ActionNavigate(Screen.Person(key = member.key, personName = member.name)))
        },
        avatarContent = if (photo != null) {
            {
                ShimmerImage(
                    model = photo,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    errorIcon = Lucide.User,
                    errorIconTint = AvalonTheme.colors.textMuted
                )
            }
        } else {
            null
        }
    )
}

@Composable
private fun ActorSkeletonCard(avatarSize: Dp = 64.dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(avatarSize + 48.dp)
            .padding(AvalonTheme.spacing.space8)
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .shimmerPlaceholder(true, CircleShape)
        )
        Spacer(Modifier.height(AvalonTheme.spacing.space8))
        Box(
            modifier = Modifier
                .width(avatarSize + 16.dp)
                .height(14.dp)
                .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(avatarSize)
                .height(12.dp)
                .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
        )
    }
}
