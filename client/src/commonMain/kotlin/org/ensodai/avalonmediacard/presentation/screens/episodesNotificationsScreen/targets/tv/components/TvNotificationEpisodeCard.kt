package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.formatReleaseDate
import kotlin.time.Duration.Companion.milliseconds

private const val LONG_PRESS_DELAY_MS = 500L
private const val CARD_HOVER_SCALE = 1.05f
private const val FOCUSED_BORDER_ALPHA = 0.3f
private const val DEFAULT_BORDER_ALPHA = 0.25f
private const val CARD_BG_ALPHA = 0.65f
private const val THUMB_ASPECT_RATIO = 16f / 9f
private const val PREFIX_UNFOCUSED_ALPHA = 0.8f
private const val TITLE_UNFOCUSED_ALPHA = 0.85f
private const val SKELETON_BG_ALPHA = 0.4f
private const val SKELETON_PREFIX_FRACTION = 0.5f
private const val SKELETON_TITLE_FRACTION = 0.8f

/**
 * ТВ-карточка серии: 16:9 превью, адаптивная ширина (250dp),
 * запуск по клику OK, вызов шторки по долгому нажатию OK или кнопке Menu/Info.
 * Фон и обводка согласованы с темой приложения.
 */
@Composable
fun TvNotificationEpisodeCard(
    item: NewEpisodeCardItem,
    isCurrentFocused: Boolean = false,
    onFocus: (() -> Unit)? = null,
    onClick: () -> Unit,
    onOptionsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val formattedDate = formatReleaseDate(item.airDate)

    Column(
        modifier = modifier.tvEpisodeCardContainer(
            isCurrentFocused = isCurrentFocused,
            onFocusStateChange = { active -> isFocused = active; if (active) onFocus?.invoke() },
            onClick = onClick,
            onOptionsClick = onOptionsClick
        )
    ) {
        TvEpisodePreview(item, isFocused, formattedDate, onOptionsClick != null)
        TvEpisodeCardMeta(item = item, isFocused = isFocused)
    }
}

@Composable
private fun Modifier.tvEpisodeCardContainer(
    isCurrentFocused: Boolean,
    onFocusStateChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onOptionsClick: (() -> Unit)?
): Modifier {
    val defaultBorderColor = if (isCurrentFocused) {
        Color.White.copy(alpha = FOCUSED_BORDER_ALPHA)
    } else {
        AvalonTheme.colors.outlineVariant.copy(alpha = DEFAULT_BORDER_ALPHA)
    }
    val cardShape = RoundedCornerShape(12.dp)
    return this
        .width(250.dp)
        .padding(vertical = 4.dp)
        .tvEpisodeCardKeyHandler(onClick = onClick, onOptionsClick = onOptionsClick)
        .tvAndWebHoverEffect(
            scaleTarget = CARD_HOVER_SCALE,
            activeBorderWidth = 2.dp,
            activeBorderColor = Color.White,
            defaultBorderWidth = 1.dp,
            defaultBorderColor = defaultBorderColor,
            shape = cardShape,
            tiltEnabled = false,
            clickEnabled = false,
            onStateChange = onFocusStateChange
        )
        .clip(cardShape)
        .background(AvalonTheme.colors.surface.copy(alpha = CARD_BG_ALPHA))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}

@Composable
private fun Modifier.tvEpisodeCardKeyHandler(
    onClick: () -> Unit,
    onOptionsClick: (() -> Unit)?
): Modifier {
    var isKeyDown by remember { mutableStateOf(false) }
    var isLongPressTriggered by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    return onPreviewKeyEvent { event ->
        val isDown = event.type == KeyEventType.KeyDown
        val isUp = event.type == KeyEventType.KeyUp
        when {
            isConfirmKey(event) && isDown -> handleConfirmKeyDown(
                isKeyDown = isKeyDown,
                onSetKeyDown = { isKeyDown = it },
                onSetLongPress = { isLongPressTriggered = it },
                coroutineScope = coroutineScope,
                isKeyStillDown = { isKeyDown },
                onOptionsClick = onOptionsClick
            )
            isConfirmKey(event) && isUp -> {
                isKeyDown = false
                if (!isLongPressTriggered) onClick()
                true
            }
            isOptionsKey(event) && isDown -> {
                onOptionsClick?.invoke()
                true
            }
            else -> false
        }
    }
}

private fun handleConfirmKeyDown(
    isKeyDown: Boolean,
    onSetKeyDown: (Boolean) -> Unit,
    onSetLongPress: (Boolean) -> Unit,
    coroutineScope: CoroutineScope,
    isKeyStillDown: () -> Boolean,
    onOptionsClick: (() -> Unit)?
): Boolean {
    if (!isKeyDown) {
        onSetKeyDown(true)
        onSetLongPress(false)
        coroutineScope.launch {
            delay(LONG_PRESS_DELAY_MS.milliseconds)
            if (isKeyStillDown()) {
                onSetLongPress(true)
                onOptionsClick?.invoke()
            }
        }
    }
    return true
}

private fun isConfirmKey(event: KeyEvent): Boolean =
    event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter

private fun isOptionsKey(event: KeyEvent): Boolean =
    event.key == Key.Menu || event.key == Key.Info

@Composable
private fun TvEpisodeCardMeta(
    item: NewEpisodeCardItem,
    isFocused: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        val episodePrefix = formatTvEpisodePrefix(item.seasonNumber, item.episodeNumber)
        val title = item.episodeTitle ?: item.showTitle

        if (episodePrefix.isNotBlank()) {
            AvalonText(
                text = episodePrefix,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.primary.copy(alpha = if (isFocused) 1f else PREFIX_UNFOCUSED_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
        AvalonText(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isFocused) Color.White else AvalonTheme.colors.onSurface.copy(alpha = TITLE_UNFOCUSED_ALPHA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatTvEpisodePrefix(seasonNumber: Int?, episodeNumber: Int?): String = when {
    seasonNumber != null && episodeNumber != null -> "S$seasonNumber · E$episodeNumber"
    episodeNumber != null -> "E$episodeNumber"
    else -> ""
}

@Composable
fun TvNotificationEpisodeCardSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(250.dp)
            .padding(vertical = 4.dp)
            .background(AvalonTheme.colors.surface.copy(alpha = SKELETON_BG_ALPHA), RoundedCornerShape(12.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(THUMB_ASPECT_RATIO)
                .shimmerPlaceholder(true, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .fillMaxWidth(SKELETON_PREFIX_FRACTION)
                .height(11.dp)
                .shimmerPlaceholder(true, RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .fillMaxWidth(SKELETON_TITLE_FRACTION)
                .height(13.dp)
                .shimmerPlaceholder(true, RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}
