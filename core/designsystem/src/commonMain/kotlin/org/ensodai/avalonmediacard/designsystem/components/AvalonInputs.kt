package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private val TEXT_FIELD_MIN_HEIGHT = 48.dp
private val TEXT_FIELD_CLEAR_SIZE = 24.dp
private const val SINGLE_LINE_MAX_LINES = 1

/**
 * 1. Foundation BasicTextField with Avalon Obsidian Cinema design tokens.
 */
@Composable
fun AvalonTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String? = null,
    shape: Shape = AvalonTheme.shapes.control, // 10.dp
    focusRequester: FocusRequester? = null,
    isPassword: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val internalRequester = remember { FocusRequester() }
    val effectiveRequester = focusRequester ?: internalRequester
    var isFocused by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        AvalonTextFieldRow(
            shape = shape,
            enabled = enabled,
            isError = isError,
            isFocused = isFocused,
            focusRequester = effectiveRequester
        ) {
            leadingIcon?.invoke()
            AvalonTextFieldInput(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                singleLine = singleLine,
                enabled = enabled,
                focusRequester = effectiveRequester,
                onFocusChanged = { isFocused = it },
                isPassword = isPassword,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions
            )
            AvalonTextFieldTrailingSlot(
                value = value,
                enabled = enabled,
                trailingIcon = trailingIcon,
                onClear = { onValueChange("") }
            )
        }
        AvalonTextFieldErrorMessage(isError = isError, errorMessage = errorMessage)
    }
}

@Composable
private fun AvalonTextFieldRow(
    shape: Shape,
    enabled: Boolean,
    isError: Boolean,
    isFocused: Boolean,
    focusRequester: FocusRequester,
    content: @Composable RowScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val elevation = AvalonTheme.elevation
    val isTv = AvalonTheme.isTv
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.statusDanger
            isFocused && isTv -> colors.borderFocus
            isFocused -> colors.borderStrong
            else -> colors.borderSubtle
        },
        label = "InputBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused && isTv) elevation.focusBorderWidth else elevation.borderWidth,
        label = "InputBorderWidth"
    )
    val tapToFocusModifier = if (enabled) {
        Modifier.pointerInput(focusRequester) {
            detectTapGestures { focusRequester.requestFocus() }
        }
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TEXT_FIELD_MIN_HEIGHT)
            .clip(shape)
            .background(colors.bgElevated)
            .border(borderWidth, borderColor, shape)
            .then(tapToFocusModifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun AvalonTextFieldErrorMessage(isError: Boolean, errorMessage: String?) {
    if (!isError || errorMessage.isNullOrBlank()) return
    Spacer(Modifier.height(4.dp))
    BasicText(
        text = errorMessage,
        style = AvalonTheme.typography.metadata.copy(color = AvalonTheme.colors.statusDanger)
    )
}

@Composable
private fun RowScope.AvalonTextFieldInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    isPassword: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions
) {
    val colors = AvalonTheme.colors
    val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = onValueChange)
    val textStyle = AvalonTheme.typography.uiLabel.copy(color = if (enabled) colors.textPrimary else colors.textMuted)
    val fieldModifier = Modifier
        .weight(1f)
        .focusRequester(focusRequester)
        .onFocusChanged { onFocusChanged(it.isFocused) }
    val decorator = buildPlaceholderDecorator(
        isEmpty = textFieldState.text.isEmpty(),
        placeholder = placeholder,
        placeholderColor = colors.textSecondary,
        singleLine = singleLine
    )
    val onKeyboardAction = buildKeyboardActionHandler(keyboardActions)

    if (isPassword) {
        BasicSecureTextField(
            state = textFieldState,
            enabled = enabled,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.accentPrimary),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            modifier = fieldModifier,
            decorator = decorator
        )
    } else {
        BasicTextField(
            state = textFieldState,
            enabled = enabled,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.accentPrimary),
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            modifier = fieldModifier,
            decorator = decorator
        )
    }
}

@Composable
private fun rememberSyncedTextFieldState(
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

private fun buildPlaceholderDecorator(
    isEmpty: Boolean,
    placeholder: String,
    placeholderColor: Color,
    singleLine: Boolean
): TextFieldDecorator = TextFieldDecorator { innerTextField ->
    Box(contentAlignment = Alignment.CenterStart) {
        if (isEmpty) {
            BasicText(
                text = placeholder,
                style = AvalonTheme.typography.uiLabel.copy(color = placeholderColor),
                maxLines = if (singleLine) SINGLE_LINE_MAX_LINES else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )
        }
        innerTextField()
    }
}

private fun buildKeyboardActionHandler(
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
private fun AvalonTextFieldTrailingSlot(
    value: String,
    enabled: Boolean,
    trailingIcon: (@Composable () -> Unit)?,
    onClear: () -> Unit
) {
    if (trailingIcon != null) {
        trailingIcon()
        return
    }
    if (value.isEmpty() || !enabled) {
        Spacer(modifier = Modifier.size(TEXT_FIELD_CLEAR_SIZE))
        return
    }
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .size(TEXT_FIELD_CLEAR_SIZE)
            .clip(CircleShape)
            .background(colors.bgSurface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClear
            )
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.X,
            contentDescription = "Clear",
            tint = colors.textSecondary,
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * 2. Star Rating (read-only or interactive) with accentGold stars.
 */
@Composable
fun AvalonStarRating(
    rating: Int,
    modifier: Modifier = Modifier,
    maxRating: Int = 5,
    starSize: Dp = 20.dp,
    showValueLabel: Boolean = false,
    onRatingSelected: ((Int) -> Unit)? = null
) {
    var hoveredRating by remember { mutableStateOf<Int?>(null) }
    val effectiveRating = hoveredRating ?: rating

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (i in 1..maxRating) {
            AvalonStarItem(
                index = i,
                isFilled = i <= effectiveRating,
                starSize = starSize,
                interactive = onRatingSelected != null,
                onHoverChange = { isHovered ->
                    hoveredRating = when {
                        isHovered -> i
                        hoveredRating == i -> null
                        else -> hoveredRating
                    }
                },
                onSelect = { onRatingSelected?.invoke(i) }
            )
        }
        if (showValueLabel) {
            StarRatingValueLabel(effectiveRating = effectiveRating)
        }
    }
}

@Composable
private fun StarRatingValueLabel(effectiveRating: Int) {
    val colors = AvalonTheme.colors
    Spacer(Modifier.width(8.dp))
    Box(modifier = Modifier.width(32.dp), contentAlignment = Alignment.CenterStart) {
        BasicText(
            text = if (effectiveRating > 0) "$effectiveRating" else "—",
            style = if (effectiveRating > 0) {
                AvalonTheme.typography.uiLabel.copy(
                    color = colors.accentGold,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                AvalonTheme.typography.uiLabel.copy(
                    color = colors.textMutedOnOverlay.copy(alpha = 0.70f)
                )
            }
        )
    }
}

@Composable
private fun AvalonStarItem(
    index: Int,
    isFilled: Boolean,
    starSize: Dp,
    interactive: Boolean,
    onHoverChange: (Boolean) -> Unit,
    onSelect: () -> Unit
) {
    val colors = AvalonTheme.colors
    val targetTint = if (isFilled) colors.accentGold else colors.textMutedOnOverlay.copy(alpha = 0.55f)
    val starTint by animateColorAsState(targetValue = targetTint, label = "star_tint_$index")

    val itemModifier = if (interactive) {
        Modifier
            .size(starSize + 6.dp)
            .clip(CircleShape)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                showFocusRing = AvalonTheme.isTv,
                surfaceColors = AvalonSurfaceColors(
                    default = Color.Transparent,
                    hover = colors.accentGold.copy(alpha = 0.15f),
                    pressed = colors.accentGold.copy(alpha = 0.25f)
                ),
                onStateChange = onHoverChange,
                onClick = onSelect
            )
    } else {
        Modifier.size(starSize)
    }

    Box(modifier = itemModifier, contentAlignment = Alignment.Center) {
        if (isFilled) {
            FilledStarGlyph(color = starTint, size = starSize)
        } else {
            AvalonIcon(
                imageVector = Lucide.Star,
                contentDescription = "Star $index",
                tint = starTint,
                modifier = Modifier.size(starSize)
            )
        }
    }
}
