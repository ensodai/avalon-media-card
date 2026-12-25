package org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.dashboard_hero_next_slide
import avalonmediacard.client.generated.resources.dashboard_hero_prev_slide
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.LocalSidebarInset
import org.ensodai.avalonmediacard.presentation.ambient.AmbientScreenAnchor
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.logFocus
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val logger = AppLogging.logger("HeroBanner")

private const val HERO_BANNER_HEIGHT_DP = 480
private const val AUTO_SCROLL_INTERVAL_MS = 5000L
private const val NAV_BUTTON_SIZE_DP = 40
private const val NAV_ICON_SIZE_DP = 20
private const val NAV_SIDE_PADDING_DP = 20
private const val NAV_BG_ALPHA = 0.85f
private const val INDICATOR_PADDING_DP = 32
private const val INDICATOR_SPACING_DP = 6
private const val INDICATOR_HEIGHT_DP = 6
private const val INDICATOR_ACTIVE_WIDTH_DP = 20

@Composable
fun HeroBannerWidget(
    state: SlotUiState<SlotData.Hero>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    scrollOffsetProvider: () -> Float = { 0f }
) {
    val isLoadingSkeleton = state.isLoading && state.data == null
    if (isLoadingSkeleton) {
        HeroBannerSkeleton(modifier = modifier)
    } else {
        val data = state.data
        if (data != null && data.items.isNotEmpty()) {
            HeroBannerContent(
                data = data,
                items = data.items,
                onAction = onAction,
                scrollOffsetProvider = scrollOffsetProvider,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun HeroBannerContent(
    data: SlotData.Hero,
    items: List<MovieCarouselItem>,
    onAction: (Action) -> Unit,
    scrollOffsetProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = 0) { Int.MAX_VALUE }
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val activeItem = items[pagerState.currentPage % items.size]

    AmbientScreenAnchor(activeItem.backdropUrl ?: activeItem.posterUrl)
    HeroAutoScrollEffect(
        pagerState = pagerState,
        itemCount = items.size,
        isUserInteracting = isHovered || isFocused
    )

    HeroBannerPagerBox(
        data = data,
        pagerState = pagerState,
        scope = scope,
        onAction = onAction,
        scrollOffsetProvider = scrollOffsetProvider,
        modifier = modifier
    )
}

@Composable
private fun HeroBannerPagerBox(
    data: SlotData.Hero,
    pagerState: PagerState,
    scope: CoroutineScope,
    onAction: (Action) -> Unit,
    scrollOffsetProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val items = data.items
    Box(
        modifier = modifier
            .heroBannerBoxModifier(items = items, pagerState = pagerState, scope = scope, onAction = onAction)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val currentItem = items[page % items.size]
            HeroPagerSlide(
                title = data.title,
                subtitle = data.subtitle,
                item = currentItem,
                scrollOffsetProvider = scrollOffsetProvider
            )
        }
        HeroBannerNavigation(itemCount = items.size, pagerState = pagerState, scope = scope)
        HeroPageIndicators(itemCount = items.size, currentPage = pagerState.currentPage)
    }
}

private fun Modifier.heroBannerBoxModifier(
    items: List<MovieCarouselItem>,
    pagerState: PagerState,
    scope: CoroutineScope,
    onAction: (Action) -> Unit
): Modifier = this
    .fillMaxWidth()
    .height(HERO_BANNER_HEIGHT_DP.dp)
    .clipToBounds()
    .onKeyEvent { event -> handleHeroKeyEvent(event, pagerState, scope) }
    .logFocus("HeroBannerWidget")
    .avalonInteractive(
        role = AvalonInteractiveRole.Card,
        shape = RectangleShape,
        showFocusRing = false,
        surfaceColors = AvalonSurfaceColors(
            default = Color.Transparent,
            hover = Color.Transparent,
            pressed = Color.Transparent
        ),
        onClick = {
            val currentItem = items[pagerState.currentPage % items.size]
            onAction(ActionNavigate(Screen.Details(currentItem.key)))
        }
    )

@Composable
private fun HeroAutoScrollEffect(
    pagerState: PagerState,
    itemCount: Int,
    isUserInteracting: Boolean
) {
    LaunchedEffect(pagerState, isUserInteracting) {
        if (!isUserInteracting && itemCount > 1) {
            while (true) {
                delay(AUTO_SCROLL_INTERVAL_MS.milliseconds)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }
}

private fun handleHeroKeyEvent(
    event: KeyEvent,
    pagerState: PagerState,
    scope: CoroutineScope
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    logger.d { "⌨️ [HERO_KEY] key=${event.key}" }
    return when (event.key) {
        Key.DirectionRight -> {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            true
        }

        Key.DirectionLeft if pagerState.currentPage > 0 -> {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
            true
        }

        else -> false
    }
}

@Composable
private fun BoxScope.HeroBannerNavigation(
    itemCount: Int,
    pagerState: PagerState,
    scope: CoroutineScope
) {
    val isTv = LocalDeviceTarget.current.isTv
    if (isTv || itemCount <= 1) return
    val sidebarInset = LocalSidebarInset.current

    if (pagerState.currentPage > 0) {
        HeroNavigationButton(
            icon = Lucide.ChevronLeft,
            contentDescription = stringResource(Res.string.dashboard_hero_prev_slide),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = sidebarInset + NAV_SIDE_PADDING_DP.dp),
            onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }
        )
    }
    HeroNavigationButton(
        icon = Lucide.ChevronRight,
        contentDescription = stringResource(Res.string.dashboard_hero_next_slide),
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = NAV_SIDE_PADDING_DP.dp),
        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }
    )
}

@Composable
private fun HeroNavigationButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(NAV_BUTTON_SIZE_DP.dp)
            .clip(CircleShape)
            .background(AvalonTheme.colors.bgOverlay.copy(alpha = NAV_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.borderStrong, CircleShape)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                showFocusRing = false,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = AvalonTheme.colors.textPrimary,
            modifier = Modifier.size(NAV_ICON_SIZE_DP.dp)
        )
    }
}

@Composable
private fun BoxScope.HeroPageIndicators(
    itemCount: Int,
    currentPage: Int
) {
    if (itemCount <= 1) return
    val currentActualIndex = currentPage % itemCount
    Row(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = INDICATOR_PADDING_DP.dp, bottom = INDICATOR_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(INDICATOR_SPACING_DP.dp)
    ) {
        repeat(itemCount) { index ->
            val isSelected = index == currentActualIndex
            Box(
                modifier = Modifier
                    .height(INDICATOR_HEIGHT_DP.dp)
                    .width(if (isSelected) INDICATOR_ACTIVE_WIDTH_DP.dp else INDICATOR_HEIGHT_DP.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) AvalonTheme.colors.textPrimary else AvalonTheme.colors.borderStrong
                    )
            )
        }
    }
}
