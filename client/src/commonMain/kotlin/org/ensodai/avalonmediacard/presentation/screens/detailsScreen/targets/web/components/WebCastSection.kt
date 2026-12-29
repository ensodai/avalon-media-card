package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_cast_title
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
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.AvalonPlaceholderTransition
import org.ensodai.avalonmediacard.presentation.components.AvalonSectionHeader
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone
import org.jetbrains.compose.resources.stringResource

private const val WEB_CAST_SKELETON_COUNT = 7
private const val WEB_CAST_FORWARD_STEP = 3
private const val WEB_ACTOR_CAPTION_RESERVE_DP = 38

@Composable
fun WebCastSection(
    castData: SlotData.Cast?,
    placeholderTitle: String = "",
    isLoading: Boolean = false,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isLoading && (castData == null || castData.members.isEmpty())) return

    val scrollState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { scrollState.canScrollBackward } }
    val resolvedTitle = castData?.title.orEmpty()
        .ifBlank { placeholderTitle }
        .ifBlank { stringResource(Res.string.details_cast_title) }

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        AvalonSectionHeader(
            title = resolvedTitle,
            isLoading = isLoading,
            modifier = Modifier.padding(bottom = AvalonTheme.spacing.space16)
        )
        Box(
            modifier = Modifier.fillMaxWidth().hoverable(interactionSource),
            contentAlignment = Alignment.Center
        ) {
            WebCastLazyRow(castData, isLoading, scrollState, onAction)
            WebCastNavArrows(
                canScrollBackward = canScrollBackward && !isLoading,
                canScrollForward = canScrollForward && !isLoading,
                isHovered = isHovered,
                scrollState = scrollState,
                coroutineScope = coroutineScope
            )
        }
    }
}

@Composable
private fun WebCastLazyRow(
    castData: SlotData.Cast?,
    isLoading: Boolean,
    scrollState: LazyListState,
    onAction: (Action) -> Unit
) {
    val members = castData?.members.orEmpty()
    AvalonPlaceholderTransition(
        isLoading = isLoading,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(WEB_CAST_SKELETON_COUNT) { WebActorSkeletonCard() }
            }
        }
    ) {
        LazyRow(
            state = scrollState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(members, key = { it.key.id }) { member ->
                WebActorCard(member = member, onAction = onAction)
            }
        }
    }
}

@Composable
private fun BoxScope.WebCastNavArrows(
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    isHovered: Boolean,
    scrollState: LazyListState,
    coroutineScope: CoroutineScope
) {
    if (canScrollBackward) {
        CarouselNavigationZone(isRight = false, isVisible = isHovered) {
            coroutineScope.launch {
                val visibleCount = scrollState.layoutInfo.visibleItemsInfo.count()
                val itemsToScroll = (visibleCount - 1).coerceAtLeast(1)
                val targetIndex = (scrollState.firstVisibleItemIndex - itemsToScroll).coerceAtLeast(0)
                scrollState.animateScrollToItem(targetIndex)
            }
        }
    }
    if (canScrollForward) {
        CarouselNavigationZone(isRight = true, isVisible = isHovered) {
            coroutineScope.launch {
                val totalItems = scrollState.layoutInfo.totalItemsCount
                if (totalItems == 0) return@launch
                val targetIndex = minOf(scrollState.firstVisibleItemIndex + WEB_CAST_FORWARD_STEP, totalItems - 1)
                scrollState.animateScrollToItem(targetIndex)
            }
        }
    }
}

@Composable
private fun WebActorCard(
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
                    alignment = Alignment.TopCenter,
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
private fun WebActorSkeletonCard(avatarSize: Dp = 64.dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(avatarSize + 48.dp)
            .padding(AvalonTheme.spacing.space8)
    ) {
        Box(modifier = Modifier.size(avatarSize).shimmerPlaceholder(true, CircleShape))
        Spacer(Modifier.height(WEB_ACTOR_CAPTION_RESERVE_DP.dp))
    }
}
