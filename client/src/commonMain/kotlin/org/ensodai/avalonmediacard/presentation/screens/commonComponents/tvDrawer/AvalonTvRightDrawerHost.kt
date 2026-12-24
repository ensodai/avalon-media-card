package org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvFocusManagerProvider

private const val DEFAULT_DRAWER_WIDTH_DP = 380
private const val SCRIM_ALPHA = 0.72f
internal const val DRAWER_ENTER_DURATION_MS = 280
internal const val DRAWER_EXIT_DURATION_MS = 250

/**
 * Главный хост выезжающей правой ТВ-шторки.
 * Располагается на верхнем уровне экрана (например, в корне MainAppContent).
 */
@Composable
fun AvalonTvRightDrawerHost(
    state: TvDrawerNavigator = LocalTvDrawerNavigator.current,
    drawerWidth: Dp = DEFAULT_DRAWER_WIDTH_DP.dp,
    content: @Composable () -> Unit
) {
    val drawerTransition = remember { MutableTransitionState(false) }
    drawerTransition.targetState = state.isOpen
    val showPopup = drawerTransition.currentState || drawerTransition.targetState
    val contentFocusRequester = LocalContentFocusRequester.current
    var activeCallerFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var lastDisplayedScreen by remember { mutableStateOf<TvDrawerScreen?>(null) }

    if (state.currentScreen != null) {
        lastDisplayedScreen = state.currentScreen
    }
    val screenToDisplay = state.currentScreen ?: lastDisplayedScreen

    DrawerSyncEffects(
        state = state,
        showPopup = showPopup,
        activeCallerFocusRequester = activeCallerFocusRequester,
        contentFocusRequester = contentFocusRequester,
        onClearScreen = { lastDisplayedScreen = null },
        onUpdateCaller = { activeCallerFocusRequester = it }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (showPopup) {
            TvDrawerPopupOverlay(
                state = state,
                drawerTransition = drawerTransition,
                drawerWidth = drawerWidth,
                screenToDisplay = screenToDisplay
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun DrawerSyncEffects(
    state: TvDrawerNavigator,
    showPopup: Boolean,
    activeCallerFocusRequester: FocusRequester?,
    contentFocusRequester: FocusRequester,
    onClearScreen: () -> Unit,
    onUpdateCaller: (FocusRequester) -> Unit
) {
    LaunchedEffect(showPopup) {
        if (!showPopup) onClearScreen()
    }
    LaunchedEffect(state.isOpen, state.callerFocusRequester, state.currentScreen) {
        if (state.isOpen) {
            val caller = resolveOpenCallerFocusRequester(state)
            if (caller != null) onUpdateCaller(caller)
        }
    }
    LaunchedEffect(state.isOpen) {
        if (!state.isOpen) {
            resolveCloseCallerFocusRequester(state, activeCallerFocusRequester, contentFocusRequester)
                .safeRequestFocus().let { }
        }
    }
}

private fun resolveOpenCallerFocusRequester(state: TvDrawerNavigator): FocusRequester? =
    state.callerFocusRequester
        ?: state.currentScreen?.callerFocusRequester
        ?: state.lastCallerFocusRequester

private fun resolveCloseCallerFocusRequester(
    state: TvDrawerNavigator,
    activeCallerFocusRequester: FocusRequester?,
    contentFocusRequester: FocusRequester
): FocusRequester =
    state.callerFocusRequester
        ?: state.lastCallerFocusRequester
        ?: activeCallerFocusRequester
        ?: state.currentScreen?.callerFocusRequester
        ?: contentFocusRequester

@Composable
private fun TvDrawerPopupOverlay(
    state: TvDrawerNavigator,
    drawerTransition: MutableTransitionState<Boolean>,
    drawerWidth: Dp,
    screenToDisplay: TvDrawerScreen?
) {
    val drawerRootRequester = remember { FocusRequester() }
    val onDismiss = { state.dismissCurrent() }

    Popup(
        alignment = Alignment.TopStart,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = state.isOpen,
            dismissOnClickOutside = false,
            clippingEnabled = false
        )
    ) {
        TvFocusManagerProvider {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(drawerRootRequester)
                    .focusProperties {
                        onExit = {
                            if (requestedFocusDirection == FocusDirection.Left) onDismiss()
                            cancelFocusChange()
                        }
                    }
                    .focusGroup()
            ) {
                TvDrawerScrim(isOpen = state.isOpen, onDismiss = onDismiss)
                TvDrawerAnimatedContainer(state, drawerTransition, drawerWidth, screenToDisplay, onDismiss)
            }
        }
    }
}

@Composable
private fun TvDrawerScrim(isOpen: Boolean, onDismiss: () -> Unit) {
    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(animationSpec = tween(durationMillis = DRAWER_ENTER_DURATION_MS, easing = LinearEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = DRAWER_EXIT_DURATION_MS, easing = LinearEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AvalonTheme.colors.bgPureCinema.copy(alpha = SCRIM_ALPHA))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
        )
    }
}

@Composable
private fun BoxScope.TvDrawerAnimatedContainer(
    state: TvDrawerNavigator,
    drawerTransition: MutableTransitionState<Boolean>,
    drawerWidth: Dp,
    screenToDisplay: TvDrawerScreen?,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visibleState = drawerTransition,
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = DRAWER_ENTER_DURATION_MS, easing = FastOutSlowInEasing),
            initialOffsetX = { it }
        ),
        exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = DRAWER_EXIT_DURATION_MS, easing = FastOutSlowInEasing),
            targetOffsetX = { it }
        ),
        modifier = Modifier.align(Alignment.CenterEnd)
    ) {
        TvDrawerPanelSurface(
            state = state,
            drawerWidth = drawerWidth,
            screenToDisplay = screenToDisplay,
            onDismiss = onDismiss
        )
    }
}
