package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val DEFAULT_SCRIM_ALPHA = 0.72f
private const val DRAWER_SLIDE_IN_MS = 280
private const val DRAWER_FADE_IN_MS = 200
private const val DRAWER_SLIDE_OUT_MS = 240
private const val DRAWER_FADE_OUT_MS = 180
private const val MAX_DIALOG_WIDTH_DP = 640
private const val TV_DRAWER_WIDTH_DP = 380
private const val DESKTOP_DRAWER_WIDTH_DP = 420

/**
 * Universal (0, 0) provider for fullscreen modal surfaces.
 */
object AvalonFullscreenPopupPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset.Zero
}

/**
 * Canonical Modal Dialog container for «Obsidian Cinema».
 */
@Composable
fun AvalonDialog(
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    callerFocusRequester: FocusRequester? = null,
    initialFocusRequester: FocusRequester? = null,
    dismissOnClickOutside: Boolean = true,
    scrimColor: Color = AvalonTheme.colors.bgPureCinema.copy(alpha = DEFAULT_SCRIM_ALPHA),
    content: @Composable BoxScope.() -> Unit
) {
    if (!isOpen) return

    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val modalContainerRequester = remember { FocusRequester() }

    ModalOverlayScaffold(
        onDismissRequest = onDismissRequest,
        callerFocusRequester = callerFocusRequester,
        initialFocusRequester = initialFocusRequester,
        fallbackFocusRequester = modalContainerRequester,
        dismissOnClickOutside = dismissOnClickOutside,
        scrimColor = scrimColor,
        contentAlignment = Alignment.Center
    ) { safeDismiss ->
        DialogSurfaceContainer(
            modifier = modifier.modalContainerFocusTrap(modalContainerRequester, initialFocusRequester),
            title = title,
            subtitle = subtitle,
            onClose = safeDismiss,
            content = content
        )
    }
}

@Composable
private fun DialogSurfaceContainer(
    modifier: Modifier,
    title: String?,
    subtitle: String?,
    onClose: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Box(
        modifier = modifier
            .widthIn(max = MAX_DIALOG_WIDTH_DP.dp)
            .fillMaxWidth()
            .clip(shapes.container)
            .background(colors.bgOverlay)
            .border(1.dp, colors.borderOverlay, shapes.container)
            .drawWithContent {
                drawContent()
                drawLine(
                    color = colors.borderOverlayHighlight,
                    start = Offset(16.dp.toPx(), 1.dp.toPx()),
                    end = Offset(size.width - 16.dp.toPx(), 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (title != null) {
                ModalOverlayHeader(title = title, subtitle = subtitle, icon = null, onClose = onClose)
            }
            Box(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/**
 * Canonical Right Slide-over Drawer for «Obsidian Cinema».
 */
@Composable
fun AvalonRightDrawer(
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = if (AvalonTheme.isTv) TV_DRAWER_WIDTH_DP.dp else DESKTOP_DRAWER_WIDTH_DP.dp,
    title: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    callerFocusRequester: FocusRequester? = null,
    initialFocusRequester: FocusRequester? = null,
    content: @Composable BoxScope.() -> Unit
) {
    if (!isOpen) return

    val colors = AvalonTheme.colors
    val drawerRootRequester = remember { FocusRequester() }

    ModalOverlayScaffold(
        onDismissRequest = onDismissRequest,
        callerFocusRequester = callerFocusRequester,
        initialFocusRequester = initialFocusRequester,
        fallbackFocusRequester = drawerRootRequester,
        dismissOnClickOutside = true,
        scrimColor = colors.bgPureCinema.copy(alpha = DEFAULT_SCRIM_ALPHA),
        contentAlignment = Alignment.CenterEnd
    ) { safeDismiss ->
        DrawerAnimatedPanel(
            modifier = modifier
                .width(width)
                .fillMaxHeight()
                .modalContainerFocusTrap(drawerRootRequester, initialFocusRequester),
            title = title,
            subtitle = subtitle,
            icon = icon,
            onClose = safeDismiss,
            content = content
        )
    }
}

@Composable
private fun DrawerAnimatedPanel(
    modifier: Modifier,
    title: String?,
    subtitle: String?,
    icon: ImageVector?,
    onClose: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    AnimatedVisibility(
        visible = true,
        enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(DRAWER_SLIDE_IN_MS)) +
            fadeIn(tween(DRAWER_FADE_IN_MS)),
        exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(DRAWER_SLIDE_OUT_MS)) +
            fadeOut(tween(DRAWER_FADE_OUT_MS))
    ) {
        Box(
            modifier = modifier
                .background(colors.bgOverlay)
                .border(1.dp, colors.borderOverlay)
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (title != null) {
                    ModalOverlayHeader(title = title, subtitle = subtitle, icon = icon, onClose = onClose)
                    AvalonDivider(modifier = Modifier.padding(bottom = 16.dp))
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), content = content)
            }
        }
    }
}

@Composable
private fun ModalOverlayScaffold(
    onDismissRequest: () -> Unit,
    callerFocusRequester: FocusRequester?,
    initialFocusRequester: FocusRequester?,
    fallbackFocusRequester: FocusRequester,
    dismissOnClickOutside: Boolean,
    scrimColor: Color,
    contentAlignment: Alignment,
    body: @Composable BoxScope.(safeDismiss: () -> Unit) -> Unit
) {
    val safeDismiss: () -> Unit = {
        callerFocusRequester.safeRequestFocus()
        onDismissRequest()
    }

    DisposableEffect(Unit) {
        onDispose { callerFocusRequester.safeRequestFocus() }
    }

    Popup(
        popupPositionProvider = AvalonFullscreenPopupPositionProvider,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = false, clippingEnabled = false),
        onDismissRequest = safeDismiss
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .overlayBackdropScrim(scrimColor, dismissOnClickOutside, safeDismiss),
            contentAlignment = contentAlignment
        ) {
            body(safeDismiss)
            LaunchedEffect(Unit) { (initialFocusRequester ?: fallbackFocusRequester).safeRequestFocus() }
        }
    }
}

private fun Modifier.overlayBackdropScrim(
    scrimColor: Color,
    dismissOnClickOutside: Boolean,
    onDismiss: () -> Unit
): Modifier = this
    .background(scrimColor)
    .onPreviewKeyEvent { event ->
        val isBackKey = event.key == Key.Back || event.key == Key.Escape
        if (event.type == KeyEventType.KeyDown && isBackKey) {
            onDismiss()
            true
        } else {
            false
        }
    }
    .pointerInput(dismissOnClickOutside) {
        detectTapGestures { if (dismissOnClickOutside) onDismiss() }
    }

@Composable
private fun ModalOverlayHeader(
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    onClose: () -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        OverlayTitleBlock(title = title, subtitle = subtitle, modifier = Modifier.weight(1f))
        AvalonIconButton(onClick = onClose, contentDescription = "Close", modifier = Modifier.size(36.dp)) {
            AvalonIcon(
                imageVector = Lucide.X,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colors.textSecondary
            )
        }
    }
}

@Composable
private fun OverlayTitleBlock(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Column(modifier = modifier) {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.sectionTitle,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = subtitle,
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun Modifier.modalContainerFocusTrap(
    rootRequester: FocusRequester,
    initialFocusRequester: FocusRequester?
): Modifier = this
    .pointerInput(Unit) { detectTapGestures { } }
    .focusRequester(rootRequester)
    .focusProperties { onExit = { cancelFocusChange() } }
    .then(
        if (initialFocusRequester != null) {
            Modifier.focusRestorer(initialFocusRequester)
        } else {
            Modifier.focusRestorer()
        }
    )
    .focusGroup()
