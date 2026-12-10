package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager

private const val DEFAULT_PIVOT_FRACTION = 0.35f
private const val HORIZONTAL_PIVOT_FRACTION = 0.5f
private const val SAFE_VIEWPORT_FRACTION = 0.75f

@OptIn(ExperimentalFoundationApi::class)
class TvPivotBringIntoViewSpec(
    private val pivotFraction: Float = DEFAULT_PIVOT_FRACTION
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        val targetPivot = containerSize * pivotFraction
        val elementCenter = offset + (size / 2f)
        return elementCenter - targetPivot
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFocusManagerProvider(
    isTv: Boolean = LocalDeviceTarget.current.isTv,
    pivotFraction: Float = DEFAULT_PIVOT_FRACTION,
    content: @Composable () -> Unit
) {
    val deviceTarget = LocalDeviceTarget.current
    val focusManager = LocalFocusManager.current
    val shouldDispatchWebKeys = deviceTarget != DeviceTarget.ANDROID_TV && !deviceTarget.isTouch
    val keyModifier = if (shouldDispatchWebKeys) {
        Modifier.onKeyEvent { event -> handleDirectionalFocusKey(event, focusManager) }
    } else {
        Modifier
    }

    val wrappedContent = @Composable {
        Box(modifier = Modifier.fillMaxSize().then(keyModifier)) {
            content()
        }
    }

    if (isTv) {
        CompositionLocalProvider(
            LocalBringIntoViewSpec provides TvPivotBringIntoViewSpec(pivotFraction = pivotFraction),
            content = wrappedContent
        )
    } else {
        wrappedContent()
    }
}

private fun handleDirectionalFocusKey(event: KeyEvent, focusManager: FocusManager): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val direction = when (event.key) {
        Key.DirectionDown -> FocusDirection.Down
        Key.DirectionUp -> FocusDirection.Up
        Key.DirectionRight -> FocusDirection.Right
        Key.DirectionLeft -> FocusDirection.Left
        else -> null
    }
    return direction?.let { focusManager.moveFocus(it) } ?: false
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvHorizontalFocusProvider(
    pivotFraction: Float = HORIZONTAL_PIVOT_FRACTION,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides TvPivotBringIntoViewSpec(pivotFraction = pivotFraction),
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
class TvEdgeGatedBringIntoViewSpec(
    private val pivotFraction: Float = DEFAULT_PIVOT_FRACTION,
    private val safeViewportFraction: Float = SAFE_VIEWPORT_FRACTION
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        val safeThreshold = containerSize * safeViewportFraction
        if (offset >= 0f && (offset + size) <= safeThreshold) {
            return 0f
        }
        val targetPivot = containerSize * pivotFraction
        val elementCenter = offset + (size / 2f)
        return elementCenter - targetPivot
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvEdgeGatedFocusProvider(
    pivotFraction: Float = DEFAULT_PIVOT_FRACTION,
    safeViewportFraction: Float = SAFE_VIEWPORT_FRACTION,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides TvEdgeGatedBringIntoViewSpec(
            pivotFraction = pivotFraction,
            safeViewportFraction = safeViewportFraction
        ),
        content = content
    )
}
