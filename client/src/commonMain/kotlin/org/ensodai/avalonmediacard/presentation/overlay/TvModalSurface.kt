package org.ensodai.avalonmediacard.presentation.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvFocusManagerProvider

private const val DEFAULT_SCRIM_ALPHA = 0.85f

/**
 * Универсальный провайдер нулевого смещения для полноэкранных попапов.
 * Гарантирует абсолютную привязку к (0,0) экрана вне зависимости от координат вызывающего элемента.
 */
val FullscreenPopupPositionProvider = object : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset.Zero
}

/**
 * Локальный провайдер функции безопасного закрытия текущего модального окна.
 * Автоматически восстанавливает фокус на вызывающий элемент перед вызовом onDismissRequest.
 */
val LocalModalDismiss = compositionLocalOf<() -> Unit> { { } }

/**
 * Единый архитектурный хост модальных поверхностей и диалогов на TV и Web.
 */
@Suppress("LongParameterList")
@Composable
fun TvModalSurface(
    modifier: Modifier = Modifier,
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
    callerFocusRequester: FocusRequester? = null,
    initialFocusRequester: FocusRequester? = null,
    scrimColor: Color = Color.Black.copy(alpha = DEFAULT_SCRIM_ALPHA),
    contentAlignment: Alignment = Alignment.Center,
    dismissOnClickOutside: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    if (!isOpen) return

    val contentFocusRequester = LocalContentFocusRequester.current
    val safeDismiss: () -> Unit = {
        val targetRequester = callerFocusRequester ?: contentFocusRequester
        targetRequester.safeRequestFocus().let { }
        onDismissRequest()
    }

    DisposableEffect(Unit) {
        onDispose {
            val targetRequester = callerFocusRequester ?: contentFocusRequester
            targetRequester.safeRequestFocus().let { }
        }
    }

    Popup(
        popupPositionProvider = FullscreenPopupPositionProvider,
        properties = PopupProperties(
            focusable = true,
            dismissOnClickOutside = false,
            clippingEnabled = false
        ),
        onDismissRequest = safeDismiss
    ) {
        TvModalPopupBody(
            modifier = modifier,
            initialFocusRequester = initialFocusRequester,
            scrimColor = scrimColor,
            contentAlignment = contentAlignment,
            dismissOnClickOutside = dismissOnClickOutside,
            onSafeDismiss = safeDismiss,
            content = content
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvModalPopupBody(
    modifier: Modifier,
    initialFocusRequester: FocusRequester?,
    scrimColor: Color,
    contentAlignment: Alignment,
    dismissOnClickOutside: Boolean,
    onSafeDismiss: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    TvFocusManagerProvider {
        CompositionLocalProvider(LocalModalDismiss provides onSafeDismiss) {
            val modalContainerRequester = remember { FocusRequester() }
            TvModalScrimBox(
                scrimColor = scrimColor,
                contentAlignment = contentAlignment,
                dismissOnClickOutside = dismissOnClickOutside,
                onSafeDismiss = onSafeDismiss
            ) {
                TvModalContentBox(
                    modifier = modifier,
                    modalContainerRequester = modalContainerRequester,
                    initialFocusRequester = initialFocusRequester,
                    content = content
                )
            }
            LaunchedEffect(Unit) {
                val target = initialFocusRequester ?: modalContainerRequester
                target.safeRequestFocus().let { }
            }
        }
    }
}

@Composable
private fun TvModalScrimBox(
    scrimColor: Color,
    contentAlignment: Alignment,
    dismissOnClickOutside: Boolean,
    onSafeDismiss: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .onPreviewKeyEvent { event -> handleModalDismissKey(event, onSafeDismiss) }
            .pointerInput(dismissOnClickOutside) {
                detectTapGestures {
                    if (dismissOnClickOutside) {
                        onSafeDismiss()
                    }
                }
            },
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
private fun TvModalContentBox(
    modifier: Modifier,
    modalContainerRequester: FocusRequester,
    initialFocusRequester: FocusRequester?,
    content: @Composable BoxScope.() -> Unit
) {
    val restorerModifier = if (initialFocusRequester != null) {
        Modifier.focusRestorer(initialFocusRequester)
    } else {
        Modifier.focusRestorer()
    }
    Box(
        modifier = modifier
            // Защита от прокликивания на scrim из тела контента без захвата фокуса
            .pointerInput(Unit) { detectTapGestures { } }
            .focusRequester(modalContainerRequester)
            .focusProperties { onExit = { cancelFocusChange() } }
            .then(restorerModifier)
            .focusGroup(),
        content = content
    )
}

private fun handleModalDismissKey(event: KeyEvent, onSafeDismiss: () -> Unit): Boolean {
    val isDismissKey = event.key == Key.Back || event.key == Key.Escape
    return if (event.type == KeyEventType.KeyDown && isDismissKey) {
        onSafeDismiss()
        true
    } else {
        false
    }
}
