package org.ensodai.avalonmediacard.designsystem.interaction

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester

/**
 * Safely requests focus without crashing if the target node is not yet attached to composition.
 */
fun FocusRequester?.safeRequestFocus(): Boolean {
    if (this == null) return false
    return try {
        requestFocus()
        true
    } catch (_: IllegalStateException) {
        false
    }
}

/**
 * Safely moves focus without crashing if the target node hierarchy is detached.
 */
fun FocusManager.safeMoveFocus(focusDirection: FocusDirection): Boolean = try {
    moveFocus(focusDirection)
} catch (_: IllegalStateException) {
    false
}
