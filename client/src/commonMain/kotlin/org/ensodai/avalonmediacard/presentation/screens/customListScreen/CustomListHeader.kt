package org.ensodai.avalonmediacard.presentation.screens.customListScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_cancel
import avalonmediacard.client.generated.resources.common_save
import avalonmediacard.client.generated.resources.custom_list_edit
import avalonmediacard.client.generated.resources.custom_list_icon_picker
import avalonmediacard.client.generated.resources.custom_list_name_min_length
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.CustomListIcons
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSyncedTextFieldState
import org.jetbrains.compose.resources.stringResource

private const val MIN_CUSTOM_LIST_NAME_LENGTH = 3
private const val HEADER_BOTTOM_PADDING_DP = 16
private const val HEADER_ICON_SIZE_DP = 26
private const val ACTION_BUTTON_SIZE_DP = 36
private const val ACTION_ICON_SIZE_DP = 18
private const val SPACING_SM_DP = 8
private const val INPUT_PADDING_H_DP = 12
private const val INPUT_PADDING_V_DP = 8
private const val INPUT_MIN_WIDTH_DP = 200
private const val INPUT_MAX_WIDTH_DP = 420
private const val SUBTLE_BORDER_WIDTH_DP = 1

private data class ListEditorCallbacks(
    val onNameChange: (String) -> Unit,
    val onIconSelect: (String?) -> Unit,
    val onSave: () -> Unit,
    val onCancel: () -> Unit
)

@Composable
internal fun CustomListHeader(
    title: String,
    iconName: String?,
    onSave: (name: String, iconName: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var isEditing by remember { mutableStateOf(false) }
    var draftName by remember(title, isEditing) { mutableStateOf(title) }
    var draftIconName by remember(iconName, isEditing) { mutableStateOf(iconName) }

    val handleSave = {
        val trimmed = draftName.trim()
        if (trimmed.length >= MIN_CUSTOM_LIST_NAME_LENGTH) {
            onSave(trimmed, draftIconName)
            isEditing = false
        }
    }

    Box(modifier = modifier.fillMaxWidth().padding(bottom = HEADER_BOTTOM_PADDING_DP.dp)) {
        if (isEditing) {
            CustomListInlineEditor(
                draftName = draftName,
                draftIconName = draftIconName,
                callbacks = ListEditorCallbacks(
                    onNameChange = { draftName = it },
                    onIconSelect = { draftIconName = it },
                    onSave = handleSave,
                    onCancel = { isEditing = false }
                )
            )
        } else {
            CustomListTitleRow(
                title = title,
                iconName = iconName,
                onEditClick = { isEditing = true }
            )
        }
    }
}

@Composable
private fun CustomListTitleRow(
    title: String,
    iconName: String?,
    onEditClick: () -> Unit
) {
    val icon = CustomListIcons.resolve(iconName)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SPACING_SM_DP.dp)
    ) {
        if (icon != null) {
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                tint = AvalonTheme.colors.textPrimary,
                modifier = Modifier.size(HEADER_ICON_SIZE_DP.dp)
            )
        }
        AvalonText(
            text = title,
            style = AvalonTheme.typography.pageTitle,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.textPrimary
        )
        HeaderIconActionButton(
            icon = Lucide.Pencil,
            contentDescription = stringResource(Res.string.custom_list_edit),
            tint = AvalonTheme.colors.textSecondary,
            enabled = true,
            onClick = onEditClick
        )
    }
}

@Composable
private fun CustomListInlineEditor(
    draftName: String,
    draftIconName: String?,
    callbacks: ListEditorCallbacks
) {
    val focusRequester = remember { FocusRequester() }
    val isValid = draftName.trim().length >= MIN_CUSTOM_LIST_NAME_LENGTH
    var isPickerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { focusRequester.safeRequestFocus().let { } }

    Column(verticalArrangement = Arrangement.spacedBy(SPACING_SM_DP.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SPACING_SM_DP.dp)
        ) {
            IconPickerTrigger(
                selectedIconName = draftIconName,
                expanded = isPickerOpen,
                onExpandedChange = { isPickerOpen = it },
                onSelectIcon = { chosen ->
                    callbacks.onIconSelect(chosen)
                    isPickerOpen = false
                }
            )
            CustomListNameField(draftName, isValid, focusRequester, callbacks)
            InlineEditorConfirmCancelButtons(isValid, callbacks.onSave, callbacks.onCancel)
        }
        if (!isValid) {
            AvalonText(
                text = stringResource(Res.string.custom_list_name_min_length),
                style = AvalonTheme.typography.microCaption,
                color = AvalonTheme.colors.statusDanger
            )
        }
    }
}

@Composable
private fun InlineEditorConfirmCancelButtons(
    isValid: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    HeaderIconActionButton(
        icon = Lucide.Check,
        contentDescription = stringResource(Res.string.common_save),
        tint = if (isValid) AvalonTheme.colors.accentPrimary else AvalonTheme.colors.textMuted,
        enabled = isValid,
        onClick = onSave
    )
    HeaderIconActionButton(
        icon = Lucide.X,
        contentDescription = stringResource(Res.string.common_cancel),
        tint = AvalonTheme.colors.textSecondary,
        enabled = true,
        onClick = onCancel
    )
}

@Composable
private fun CustomListNameField(
    value: String,
    isValid: Boolean,
    focusRequester: FocusRequester,
    callbacks: ListEditorCallbacks
) {
    var isFocused by remember { mutableStateOf(false) }
    val colors = AvalonTheme.colors
    val borderColor = when {
        !isValid -> colors.statusDanger
        isFocused -> colors.accentPrimary
        else -> colors.borderSubtle
    }
    val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = callbacks.onNameChange)

    BasicTextField(
        state = textFieldState,
        textStyle = AvalonTheme.typography.cardTitle.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.accentPrimary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        onKeyboardAction = { if (isValid) callbacks.onSave() },
        modifier = Modifier
            .widthIn(min = INPUT_MIN_WIDTH_DP.dp, max = INPUT_MAX_WIDTH_DP.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
            .onPreviewKeyEvent { event ->
                handleEditorKeyEvent(event.key, event.type, isValid, callbacks.onSave, callbacks.onCancel)
            }
            .background(color = colors.bgSurface, shape = AvalonTheme.shapes.control)
            .border(width = SUBTLE_BORDER_WIDTH_DP.dp, color = borderColor, shape = AvalonTheme.shapes.control)
            .padding(horizontal = INPUT_PADDING_H_DP.dp, vertical = INPUT_PADDING_V_DP.dp)
    )
}

private fun handleEditorKeyEvent(
    key: Key,
    type: KeyEventType,
    isValid: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit
): Boolean {
    if (type != KeyEventType.KeyDown) return false
    return when (key) {
        Key.Enter, Key.NumPadEnter -> {
            if (isValid) onSubmit()
            true
        }
        Key.Escape -> {
            onCancel()
            true
        }
        else -> false
    }
}

@Composable
private fun IconPickerTrigger(
    selectedIconName: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectIcon: (String?) -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val displayIcon = CustomListIcons.resolve(selectedIconName) ?: Lucide.List
    Box {
        HeaderIconActionButton(
            icon = displayIcon,
            contentDescription = stringResource(Res.string.custom_list_icon_picker),
            tint = if (selectedIconName != null) {
                AvalonTheme.colors.accentPrimary
            } else {
                AvalonTheme.colors.textSecondary
            },
            enabled = true,
            onClick = { onExpandedChange(true) }
        )
        if (!isTv) {
            CustomListIconPickerDropdown(
                expanded = expanded,
                selectedIconName = selectedIconName,
                onDismiss = { onExpandedChange(false) },
                onSelectIcon = onSelectIcon
            )
        } else if (expanded) {
            CustomListIconPickerTvDrawer(
                selectedIconName = selectedIconName,
                onDismiss = { onExpandedChange(false) },
                onSelectIcon = onSelectIcon
            )
        }
    }
}

@Composable
private fun HeaderIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .size(ACTION_BUTTON_SIZE_DP.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.control,
                onClick = onClick,
                enabled = enabled,
                surfaceColors = AvalonSurfaceColors(
                    default = Color.Transparent,
                    hover = colors.bgElevated
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(ACTION_ICON_SIZE_DP.dp)
        )
    }
}
