package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus

private val logger = AppLogging.logger("FocusTracker")

val LocalContentFocusRequester = compositionLocalOf { FocusRequester() }

/**
 * Real-time element focus state tracking and logging.
 */
fun Modifier.logFocus(tag: String): Modifier = this.onFocusChanged { state ->
    if (state.isFocused) {
        logger.d { "[FOCUS] '$tag' -> FOCUSED (isFocused=true)" }
    } else if (state.hasFocus) {
        logger.d { "[FOCUS] '$tag' -> HAS_FOCUS_CHILD (hasFocus=true)" }
    } else {
        logger.d { "[FOCUS] '$tag' -> LOST_FOCUS" }
    }
}

/**
 * Automatic initial focus acquisition when mounting a screen on TV.
 * Executed once on the first layout pass ([Modifier.onPlaced]).
 */
fun Modifier.initialFocus(
    focusRequester: FocusRequester?,
    enabled: Boolean = true
): Modifier = composed {
    if (focusRequester == null || !enabled) return@composed this

    var hasRequested by rememberSaveable { mutableStateOf(false) }
    val deviceTarget = LocalDeviceTarget.current
    val shouldFocus = deviceTarget.isTv || !deviceTarget.isTouch

    if (shouldFocus) {
        this
            .focusRequester(focusRequester)
            .onPlaced {
                if (!hasRequested) {
                    hasRequested = true
                    logger.d { "[INITIAL_FOCUS] Requesting initial focus" }
                    focusRequester.safeRequestFocus().let { }
                }
            }
    } else {
        this
    }
}

/**
 * Topological Focus Domain.
 * Isolates a screen zone (sidebar, content, overlay) and manages focus entry/exit:
 * - On exit (`onExit`): saves active child via [FocusRequester.saveFocusedChild].
 * - On entry (`onEnter`): restores active child via [FocusRequester.restoreFocusedChild],
 *   or directs focus to [fallbackRequester] if none was saved.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.focusDomain(
    domainRequester: FocusRequester,
    fallbackRequester: FocusRequester? = null,
    trapFocus: Boolean = false
): Modifier = this
    .focusRequester(domainRequester)
    .focusProperties {
        onEnter = {
            logger.d { "[FOCUS_DOMAIN] onEnter -> attempting restoreFocusedChild()..." }
            val isRestored = domainRequester.restoreFocusedChild()
            logger.d { "[FOCUS_DOMAIN] restoreFocusedChild() = $isRestored" }
            if (!isRestored && fallbackRequester != null) {
                logger.d { "[FOCUS_DOMAIN] falling back to fallbackRequester.requestFocus()" }
                fallbackRequester.requestFocus()
            }
        }
        onExit = {
            logger.d { "[FOCUS_DOMAIN] onExit -> saving active child..." }
            val isSaved = domainRequester.saveFocusedChild()
            logger.d { "[FOCUS_DOMAIN] saveFocusedChild() = $isSaved" }
            if (trapFocus) {
                logger.d { "[FOCUS_DOMAIN] onExit -> trapFocus=true, cancelling focus exit" }
                cancelFocusChange()
            }
        }
    }
    .focusGroup()

/**
 * Sidebar (Navigation Rail) focus domain.
 * When focus attempts to exit right, directs focus directly to [contentRequester],
 * bypassing blind 2D search.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.navigationDomain(
    sidebarRequester: FocusRequester,
    contentRequester: FocusRequester
): Modifier = this
    .focusRequester(sidebarRequester)
    .onKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
            logger.d { "[NAV_DOMAIN] Key.DirectionRight -> directing to contentRequester" }
            contentRequester.safeRequestFocus().let { }
            true
        } else {
            false
        }
    }
    .focusProperties {
        right = contentRequester
        onExit = {
            logger.d { "[NAV_DOMAIN] onExit requestedFocusDirection=$requestedFocusDirection" }
            if (requestedFocusDirection == FocusDirection.Right) {
                logger.d { "[NAV_DOMAIN] exit right -> directing to contentRequester" }
                contentRequester.requestFocus()
                cancelFocusChange()
            }
        }
    }
    .focusGroup()
