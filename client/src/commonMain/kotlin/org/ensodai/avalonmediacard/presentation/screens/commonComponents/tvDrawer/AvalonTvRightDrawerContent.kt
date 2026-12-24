package org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import kotlinx.coroutines.yield
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.safeMoveFocus
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val FADE_TRANSITION_MS = 220
private const val SLIDE_DIVISOR = 3
private const val PANEL_PADDING_H_DP = 20
private const val PANEL_PADDING_TOP_DP = 22
private const val HEADER_BOTTOM_PADDING_DP = 14
private const val HEADER_ICON_SIZE_DP = 28
private const val HEADER_ICON_SPACING_DP = 12
private const val CLOSE_ICON_SIZE_DP = 18
private const val CONTENT_TOP_SPACER_DP = 12

@Composable
internal fun TvDrawerPanelSurface(
    state: TvDrawerNavigator,
    drawerWidth: Dp,
    screenToDisplay: TvDrawerScreen?,
    onDismiss: () -> Unit
) {
    val borderOverlayColor = AvalonTheme.colors.borderOverlay
    val bgOverlayColor = AvalonTheme.colors.bgOverlay

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(drawerWidth)
            .clipToBounds()
            .background(bgOverlayColor)
            .drawWithContent {
                drawContent()
                drawLine(
                    color = borderOverlayColor,
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .onKeyEvent { event -> handleDrawerDismissKey(event, onDismiss) }
            .padding(start = PANEL_PADDING_H_DP.dp, top = PANEL_PADDING_TOP_DP.dp, end = PANEL_PADDING_H_DP.dp)
    ) {
        if (screenToDisplay != null) {
            TvDrawerAnimatedScreenContent(
                state = state,
                screenToDisplay = screenToDisplay,
                onDismiss = onDismiss
            )
        }
    }
}

private fun handleDrawerDismissKey(event: KeyEvent, onDismiss: () -> Unit): Boolean {
    val isBackOrEscape = event.key == Key.Back || event.key == Key.Escape
    return if (event.type == KeyEventType.KeyUp && isBackOrEscape) {
        onDismiss()
        true
    } else {
        false
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TvDrawerAnimatedScreenContent(
    state: TvDrawerNavigator,
    screenToDisplay: TvDrawerScreen,
    onDismiss: () -> Unit
) {
    AnimatedContent(
        targetState = screenToDisplay,
        transitionSpec = {
            val animSpec = tween<IntOffset>(durationMillis = DRAWER_ENTER_DURATION_MS, easing = FastOutSlowInEasing)
            val fadeSpec = tween<Float>(durationMillis = FADE_TRANSITION_MS)
            val direction = if (state.isMovingForward) 1 else -1
            val enter = slideInHorizontally(animSpec) { direction * (it / SLIDE_DIVISOR) } + fadeIn(fadeSpec)
            val exit = slideOutHorizontally(animSpec) { -direction * (it / SLIDE_DIVISOR) } + fadeOut(fadeSpec)
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        contentKey = { it.key },
        label = "TvDrawerTransition"
    ) { screen ->
        TvDrawerScreenPage(state = state, screen = screen, onDismiss = onDismiss)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TvDrawerScreenPage(
    state: TvDrawerNavigator,
    screen: TvDrawerScreen,
    onDismiss: () -> Unit
) {
    val screenFocusRequester = remember(screen.key) { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(screen.key) {
        yield()
        val target = screen.initialFocusRequester ?: screenFocusRequester
        if (!target.safeRequestFocus()) {
            val _ = focusManager.safeMoveFocus(FocusDirection.Enter)
        }
    }

    val restorerMod = screen.initialFocusRequester?.let { Modifier.focusRestorer(it) } ?: Modifier.focusRestorer()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(screenFocusRequester)
            .then(restorerMod)
            .focusGroup()
    ) {
        TvDrawerScreenHeader(screen = screen, onDismiss = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AvalonTheme.colors.borderSubtle)
        )
        Spacer(modifier = Modifier.height(CONTENT_TOP_SPACER_DP.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            screen.Content(navigator = state)
        }
    }
}

@Composable
private fun TvDrawerScreenHeader(screen: TvDrawerScreen, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = HEADER_BOTTOM_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        screen.icon?.let { icon ->
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                tint = AvalonTheme.colors.accentPrimary,
                modifier = Modifier.size(HEADER_ICON_SIZE_DP.dp)
            )
            Spacer(modifier = Modifier.width(HEADER_ICON_SPACING_DP.dp))
        }
        TvDrawerHeaderTitles(title = screen.title, subtitle = screen.subtitle, modifier = Modifier.weight(1f))
        if (!AvalonTheme.isTv) {
            AvalonIconButton(
                onClick = onDismiss,
                contentDescription = "Close",
                size = AvalonButtonSize.Compact,
                variant = AvalonButtonVariant.Ghost
            ) {
                AvalonIcon(
                    imageVector = Lucide.X,
                    contentDescription = null,
                    tint = AvalonTheme.colors.textSecondary,
                    modifier = Modifier.size(CLOSE_ICON_SIZE_DP.dp)
                )
            }
        }
    }
}

@Composable
private fun TvDrawerHeaderTitles(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        AvalonText(
            text = title,
            color = AvalonTheme.colors.textPrimary,
            style = AvalonTheme.typography.sectionTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        subtitle?.let { text ->
            AvalonText(
                text = text,
                color = AvalonTheme.colors.textSecondary,
                style = AvalonTheme.typography.metadata,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
