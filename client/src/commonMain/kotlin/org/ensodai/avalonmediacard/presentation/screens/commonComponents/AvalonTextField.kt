package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val DEFAULT_HEIGHT_DP = 64
private const val DEFAULT_CORNER_DP = 24
private const val COMPACT_HEIGHT_THRESHOLD_DP = 56
private const val COMPACT_H_PADDING_DP = 14
private const val STANDARD_H_PADDING_DP = 20
private const val COMPACT_SPACING_DP = 10
private const val STANDARD_SPACING_DP = 16
private const val COMPACT_CLEAR_BTN_DP = 28
private const val STANDARD_CLEAR_BTN_DP = 36
private const val COMPACT_CLEAR_ICON_DP = 16
private const val STANDARD_CLEAR_ICON_DP = 20
private const val CLEAR_HOVER_SCALE = 1.05f

@Suppress("LongParameterList")
@Composable
fun AvalonTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    initialFocus: Boolean = false,
    placeholder: String = "",
    leadingIcon: @Composable (() -> Unit)? = null,
    isPassword: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    showClearButton: Boolean = true,
    fontSize: TextUnit = TextUnit.Unspecified,
    height: Dp = DEFAULT_HEIGHT_DP.dp,
    shape: Shape = RoundedCornerShape(DEFAULT_CORNER_DP.dp)
) {
    val effectiveRequester = focusRequester ?: remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isCompact = height < COMPACT_HEIGHT_THRESHOLD_DP.dp
    val colors = AvalonTheme.colors
    val borderColor by animateColorAsState(
        targetValue = if (isFocused || isHovered) colors.borderStrong else colors.borderSubtle,
        label = "TextFieldBorder"
    )

    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(colors.bgElevated)
            .border(AvalonTheme.elevation.borderWidth, borderColor, shape)
            .pointerHoverIcon(PointerIcon.Text)
            .clickable(interactionSource = interactionSource, indication = null) {
                effectiveRequester.requestFocus()
            }
            .padding(horizontal = if (isCompact) COMPACT_H_PADDING_DP.dp else STANDARD_H_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            if (isCompact) COMPACT_SPACING_DP.dp else STANDARD_SPACING_DP.dp
        )
    ) {
        AvalonTextFieldContent(
            value, onValueChange, effectiveRequester, initialFocus, placeholder, fontSize,
            singleLine, showClearButton, isCompact, leadingIcon, isPassword,
            keyboardOptions, keyboardActions, onFocusedChange = { isFocused = it }
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun RowScope.AvalonTextFieldContent(
    value: String,
    onValueChange: (String) -> Unit,
    effectiveRequester: FocusRequester,
    initialFocus: Boolean,
    placeholder: String,
    fontSize: TextUnit,
    singleLine: Boolean,
    showClearButton: Boolean,
    isCompact: Boolean,
    leadingIcon: @Composable (() -> Unit)?,
    isPassword: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    onFocusedChange: (Boolean) -> Unit
) {
    leadingIcon?.invoke()
    TextFieldBasicInput(
        value, onValueChange, effectiveRequester, initialFocus, placeholder, fontSize,
        singleLine, isPassword, keyboardOptions, keyboardActions, onFocusedChange
    )
    if (showClearButton && value.isNotEmpty()) {
        TextFieldClearButton(isCompact = isCompact) {
            onValueChange("")
            effectiveRequester.requestFocus()
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun RowScope.TextFieldBasicInput(
    value: String,
    onValueChange: (String) -> Unit,
    effectiveRequester: FocusRequester,
    initialFocus: Boolean,
    placeholder: String,
    fontSize: TextUnit,
    singleLine: Boolean,
    isPassword: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    onFocusedChange: (Boolean) -> Unit
) {
    val colors = AvalonTheme.colors
    val focusManager = LocalFocusManager.current
    val resolvedSize = if (fontSize != TextUnit.Unspecified) fontSize else AvalonTheme.typography.pageTitle.fontSize
    val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = onValueChange)
    val textStyle = TextStyle(color = colors.textPrimary, fontSize = resolvedSize, fontWeight = FontWeight.Medium)
    val fieldModifier = Modifier
        .weight(1f)
        .pointerHoverIcon(PointerIcon.Text)
        .focusRequester(effectiveRequester)
        .initialFocus(effectiveRequester, enabled = initialFocus)
        .onFocusChanged { onFocusedChange(it.isFocused) }
        .onPreviewKeyEvent { event -> handleTextFieldKeyEvent(event, textFieldState.text.toString(), focusManager) }
    val decorator = TextFieldDecorator { innerTextField ->
        TextFieldPlaceholderBox(textFieldState.text.toString(), placeholder, fontSize, innerTextField)
    }
    val onKeyboardAction = buildKeyboardActionCallback(keyboardActions)
    if (isPassword) {
        BasicSecureTextField(
            state = textFieldState,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.accentPrimary),
            modifier = fieldModifier,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            decorator = decorator
        )
    } else {
        BasicTextField(
            state = textFieldState,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.accentPrimary),
            modifier = fieldModifier,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            decorator = decorator
        )
    }
}

@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit
) = rememberTextFieldState(initialText = value).also { textFieldState ->
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestValue by rememberUpdatedState(value)
    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != latestValue) {
                latestOnValueChange(current)
            }
        }
    }
}

private fun buildKeyboardActionCallback(
    keyboardActions: KeyboardActions
): (performDefaultAction: () -> Unit) -> Unit = { performDefaultAction ->
    val action = keyboardActions.onDone ?: keyboardActions.onSearch ?: keyboardActions.onGo
        ?: keyboardActions.onSend ?: keyboardActions.onNext
    if (action != null) {
        action.invoke(object : KeyboardActionScope {
            override fun defaultKeyboardAction(imeAction: ImeAction) {
                performDefaultAction()
            }
        })
    } else {
        performDefaultAction()
    }
}

@Composable
private fun TextFieldPlaceholderBox(
    value: String,
    placeholder: String,
    fontSize: TextUnit,
    innerTextField: @Composable () -> Unit
) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) {
            val baseStyle = AvalonTheme.typography.pageTitle
            AvalonText(
                text = placeholder,
                color = AvalonTheme.colors.textSecondary,
                style = if (fontSize != TextUnit.Unspecified) baseStyle.copy(fontSize = fontSize) else baseStyle,
                fontWeight = FontWeight.Medium
            )
        }
        innerTextField()
    }
}

private fun handleTextFieldKeyEvent(
    event: KeyEvent,
    value: String,
    focusManager: FocusManager
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionDown, Key.Enter, Key.NumPadEnter, Key.Tab ->
            focusManager.moveFocus(FocusDirection.Down)
        Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
        Key.DirectionLeft ->
            if (value.isEmpty()) focusManager.moveFocus(FocusDirection.Left) else false
        else -> false
    }
}

@Composable
private fun TextFieldClearButton(isCompact: Boolean, onClear: () -> Unit) {
    val colors = AvalonTheme.colors
    val clearBtnSize = if (isCompact) COMPACT_CLEAR_BTN_DP.dp else STANDARD_CLEAR_BTN_DP.dp
    val clearIconSize = if (isCompact) COMPACT_CLEAR_ICON_DP.dp else STANDARD_CLEAR_ICON_DP.dp
    Box(
        modifier = Modifier
            .size(clearBtnSize)
            .pointerHoverIcon(PointerIcon.Hand)
            .tvAndWebHoverEffect(
                shape = CircleShape,
                scaleTarget = CLEAR_HOVER_SCALE,
                webHoverScale = 1.0f,
                clickEnabled = true,
                onClick = onClear,
                activeBorderColor = colors.borderStrong,
                activeBorderWidth = 1.dp
            )
            .clip(CircleShape)
            .background(colors.bgSurface),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            Lucide.X,
            contentDescription = "Clear",
            tint = colors.textSecondary,
            modifier = Modifier.size(clearIconSize)
        )
    }
}
