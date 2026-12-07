package org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonGradients
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.logFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val logger = AppLogging.logger("HeroBanner")

@Composable
fun HeroBannerWidget(
    state: SlotUiState<SlotData.Hero>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    scrollOffsetProvider: () -> Float = { 0f }
) {
    if (state.isLoading && state.data == null) {
        HeroBannerSkeleton(modifier = modifier)
        return
    }

    val data = state.data ?: return
    val items = data.items
    if (items.isEmpty()) return

    val initialPage = 0
    val pagerState = rememberPagerState(initialPage = initialPage) { 
        if (items.isNotEmpty()) Int.MAX_VALUE else 0 
    }
    val scope = rememberCoroutineScope()

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isUserInteracting = isHovered || isFocused

    LaunchedEffect(pagerState, isUserInteracting) {
        if (!isUserInteracting && items.size > 1) {
            while (true) {
                delay(5000L.milliseconds)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(480.dp)
            .clipToBounds()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    logger.d { "⌨️ [HERO_KEY] key=${event.key}" }
                    when (event.key) {
                        Key.DirectionRight -> {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            true
                        }
                        Key.DirectionLeft -> {
                            if (pagerState.currentPage > 0) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                } else false
            }
            .logFocus("HeroBannerWidget")
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                activeBorderWidth = 0.dp,
                activeBorderColor = Color.Transparent,
                shape = RoundedCornerShape(0.dp),
                onClick = {
                    val currentItem = items[pagerState.currentPage % items.size]
                    onAction(ActionNavigate(Screen.Details(currentItem.key)))
                }
            )
    ) {
        
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            if (items.isEmpty()) return@HorizontalPager
            val actualIndex = page % items.size
            val currentItem = items[actualIndex]

            val itemInteractionSource = remember { MutableInteractionSource() }
            val isItemHovered by itemInteractionSource.collectIsHoveredAsState()
            val isItemFocused by itemInteractionSource.collectIsFocusedAsState()
            val isItemHighlighted = isItemHovered || isItemFocused

            val imageScale by animateFloatAsState(
                targetValue = if (isItemHighlighted) 1.04f else 1.0f,
                label = "Hero Image Scale"
            )

            Box(modifier = Modifier.fillMaxSize()) {
                ShimmerImage(
                    model = currentItem.backdropUrl ?: currentItem.posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = imageScale
                            scaleY = imageScale
                            translationY = scrollOffsetProvider() * 0.15f
                        }
                )

                // Двухслойный градиент: мягкое растворение снизу в холст + деликатная левая виньетка под текст
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.45f to Color.Transparent,
                                    0.82f to AvalonTheme.colors.bgCanvas.copy(alpha = 0.85f),
                                    1.0f to AvalonTheme.colors.bgCanvas
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to AvalonTheme.colors.bgCanvas.copy(alpha = 0.70f),
                                    0.45f to AvalonTheme.colors.bgCanvas.copy(alpha = 0.30f),
                                    0.75f to Color.Transparent
                                )
                            )
                        )
                )

                // Информационный блок текущего фильма
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 32.dp, end = 120.dp, bottom = 32.dp)
                        .fillMaxWidth(0.70f)
                ) {
                    AvalonText(
                        text = data.title,
                        color = AvalonTheme.colors.textSecondary,
                        style = AvalonTheme.typography.uiLabel
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    AvalonText(
                        text = currentItem.title,
                        color = AvalonTheme.colors.textPrimary,
                        style = AvalonTheme.typography.displayHero
                    )
                    data.subtitle?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        AvalonText(
                            text = it,
                            color = AvalonTheme.colors.textSecondary,
                            style = AvalonTheme.typography.bodySynopsis,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    AvalonButton(
                        text = stringResource(Res.string.details_btn_watch_online),
                        variant = AvalonButtonVariant.Primary,
                        size = AvalonButtonSize.Standard,
                        leadingIcon = {
                            AvalonIcon(
                                imageVector = Lucide.Play,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = AvalonTheme.colors.bgCanvas
                            )
                        },
                        onClick = {
                            onAction(ActionNavigate(Screen.Details(currentItem.key)))
                        }
                    )
                }
            }
        }

        val isTv = LocalDeviceTarget.current.isTv

        // Кнопка навигации ВЛЕВО (<)
        if (!isTv && items.size > 1 && pagerState.currentPage > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.bgOverlay.copy(alpha = 0.85f))
                    .border(1.dp, AvalonTheme.colors.borderStrong, CircleShape)
                    .tvAndWebHoverEffect(
                        scaleTarget = 1.0f,
                        activeBorderColor = Color.Transparent,
                        shape = CircleShape,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.ChevronLeft,
                    contentDescription = stringResource(Res.string.dashboard_hero_prev_slide),
                    tint = AvalonTheme.colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Кнопка навигации ВПРАВО (>)
        if (!isTv && items.size > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 20.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.bgOverlay.copy(alpha = 0.85f))
                    .border(1.dp, AvalonTheme.colors.borderStrong, CircleShape)
                    .tvAndWebHoverEffect(
                        scaleTarget = 1.0f,
                        activeBorderColor = Color.Transparent,
                        shape = CircleShape,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.ChevronRight,
                    contentDescription = stringResource(Res.string.dashboard_hero_next_slide),
                    tint = AvalonTheme.colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Индикаторы страниц (точки / полоски)
        if (items.size > 1) {
            val currentActualIndex = pagerState.currentPage % items.size
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(items.size) { index ->
                    val isSelected = index == currentActualIndex
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (isSelected) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) AvalonTheme.colors.textPrimary
                                else AvalonTheme.colors.borderStrong
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBannerSkeleton(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(480.dp)
            .clipToBounds()
    ) {
        // Фоновый шиммер бэкдропа
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(0.dp))
        )

        // Темный кинематографичный градиент снизу
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.5f to Color.Black.copy(alpha = 0.4f),
                            0.85f to Color.Black.copy(alpha = 0.85f),
                            1.0f to Color.Black
                        )
                    )
                )
        )

        // Скелетон инфо-блока (категория, заголовок, описание)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 32.dp, end = 120.dp, bottom = 40.dp)
                .fillMaxWidth(0.75f)
        ) {
            // Категория / Бейдж
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(14.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Название фильма (крупный блок)
            Box(
                modifier = Modifier
                    .width(360.dp)
                    .height(36.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(6.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
            // Описание
            Box(
                modifier = Modifier
                    .width(480.dp)
                    .height(16.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
            )
        }
    }
}
