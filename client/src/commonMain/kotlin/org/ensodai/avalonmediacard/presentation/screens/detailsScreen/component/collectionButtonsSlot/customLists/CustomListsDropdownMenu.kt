package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.collectionButtonsSlot.customLists

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_cancel
import avalonmediacard.client.generated.resources.common_save
import avalonmediacard.client.generated.resources.details_custom_list_create
import avalonmediacard.client.generated.resources.details_custom_list_name_placeholder
import avalonmediacard.client.generated.resources.media_untitled
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ButtonItem
import org.ensodai.avalonmediacard.contract.slot.CustomListItem
import org.ensodai.avalonmediacard.contract.slot.withParameter
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.CustomListIcons
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSyncedTextFieldState
import org.jetbrains.compose.resources.stringResource

/**
 * Выпадающее меню кастомных списков для Desktop/Web/Mobile интерфейса (мышь/тач).
 */
@Composable
fun CustomListsDropdownMenu(
    expanded: Boolean,
    button: ButtonItem,
    onDismissRequest: () -> Unit,
    onAction: (Action) -> Unit
) {
    var isCreatingList by remember { mutableStateOf(false) }
    var listName by remember { mutableStateOf("") }
    val density = LocalDensity.current

    val submitNewList = {
        val trimmed = listName.trim()
        if (trimmed.isNotBlank()) {
            button.createListActionTemplate?.let { onAction(it.withParameter("listName", trimmed)) }
            isCreatingList = false
            listName = ""
        }
    }

    AvalonDropdownMenu(
        expanded = expanded,
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, with(density) { 56.dp.roundToPx() }),
        onDismissRequest = {
            isCreatingList = false
            listName = ""
            onDismissRequest()
        },
        width = 300.dp
    ) {
        CustomListsItemsColumn(customLists = button.customLists, onAction = onAction)
        if (button.createListActionTemplate != null) {
            CustomListsCreateSection(
                hasLists = button.customLists?.isNotEmpty() == true,
                isCreatingList = isCreatingList,
                listName = listName,
                onListNameChange = { listName = it },
                onStartCreating = { isCreatingList = true },
                onCancelCreating = {
                    isCreatingList = false
                    listName = ""
                },
                onSubmit = submitNewList
            )
        }
    }
}

@Composable
private fun CustomListsItemsColumn(
    customLists: List<CustomListItem>?,
    onAction: (Action) -> Unit
) {
    Column(
        modifier = Modifier
            .heightIn(max = 240.dp)
            .verticalScroll(rememberScrollState())
    ) {
        customLists?.forEach { list ->
            CustomListDropdownRow(list = list, onClick = { onAction(list.toggleAction) })
        }
    }
}

@Composable
private fun CustomListDropdownRow(
    list: CustomListItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                onClick = onClick,
                surfaceColors = AvalonSurfaceColors(hover = Color.White.copy(alpha = 0.05f))
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        CustomListDropdownLabel(list = list, modifier = Modifier.weight(1f))
        if (list.isAdded) {
            AvalonIcon(
                imageVector = Lucide.Check,
                contentDescription = "Added",
                tint = AvalonTheme.colors.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CustomListDropdownLabel(
    list: CustomListItem,
    modifier: Modifier = Modifier
) {
    val listIcon = CustomListIcons.resolve(list.iconName)
    val textColor = if (list.isAdded) Color.White else Color.White.copy(alpha = 0.8f)
    val iconColor = if (list.isAdded) Color.White else Color.White.copy(alpha = 0.7f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        if (listIcon != null) {
            AvalonIcon(
                imageVector = listIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        AvalonText(
            text = list.name.ifBlank { stringResource(Res.string.media_untitled) },
            color = textColor,
            style = AvalonTheme.typography.uiLabel,
            fontWeight = if (list.isAdded) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun CustomListsCreateSection(
    hasLists: Boolean,
    isCreatingList: Boolean,
    listName: String,
    onListNameChange: (String) -> Unit,
    onStartCreating: () -> Unit,
    onCancelCreating: () -> Unit,
    onSubmit: () -> Unit
) {
    if (hasLists) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.1f))
                .padding(vertical = 4.dp)
        )
    }
    if (isCreatingList) {
        CreateListInlineInput(
            listName = listName,
            onListNameChange = onListNameChange,
            onCancel = onCancelCreating,
            onSubmit = onSubmit
        )
    } else {
        CreateListTriggerRow(onClick = onStartCreating)
    }
}

@Composable
private fun CreateListInlineInput(
    listName: String,
    onListNameChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    var isInputFocused by remember { mutableStateOf(false) }
    val canSave = listName.trim().isNotBlank()

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CreateListTextField(
            listName = listName,
            isInputFocused = isInputFocused,
            focusRequester = focusRequester,
            onFocusChange = { isInputFocused = it },
            onListNameChange = onListNameChange,
            onSubmit = onSubmit,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        CreateListInlineActionIcons(
            canSave = canSave,
            onSubmit = onSubmit,
            onCancel = onCancel
        )
    }
}

@Composable
private fun CreateListInlineActionIcons(
    canSave: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit
) {
    AvalonIcon(
        imageVector = Lucide.Check,
        contentDescription = stringResource(Res.string.common_save),
        tint = if (canSave) AvalonTheme.colors.primary else Color.White.copy(alpha = 0.3f),
        modifier = Modifier
            .size(24.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.control,
                onClick = onSubmit,
                enabled = canSave
            )
    )
    Spacer(modifier = Modifier.width(8.dp))
    AvalonIcon(
        imageVector = Lucide.X,
        contentDescription = stringResource(Res.string.common_cancel),
        tint = Color.White.copy(alpha = 0.5f),
        modifier = Modifier
            .size(24.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.control,
                onClick = onCancel
            )
    )
}

@Composable
private fun CreateListTextField(
    listName: String,
    isInputFocused: Boolean,
    focusRequester: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onListNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isInputFocused) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.08f)
    val borderColor = if (isInputFocused) AvalonTheme.colors.primary else Color.Transparent

    val textFieldState = rememberSyncedTextFieldState(value = listName, onValueChange = onListNameChange)
    BasicTextField(
        state = textFieldState,
        textStyle = AvalonTheme.typography.uiLabel.copy(color = Color.White),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(AvalonTheme.colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        onKeyboardAction = { onSubmit() },
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .onPreviewKeyEvent { event ->
                val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (isEnter && event.type == KeyEventType.KeyDown) {
                    onSubmit()
                    true
                } else {
                    false
                }
            }
            .background(color = bgColor, shape = AvalonTheme.shapes.segmentThumb)
            .border(width = 1.dp, color = borderColor, shape = AvalonTheme.shapes.segmentThumb)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        decorator = TextFieldDecorator { innerTextField ->
            if (textFieldState.text.isEmpty()) {
                AvalonText(
                    stringResource(Res.string.details_custom_list_name_placeholder),
                    color = Color.White.copy(alpha = 0.5f),
                    style = AvalonTheme.typography.uiLabel
                )
            }
            innerTextField()
        }
    )
}

@Composable
private fun CreateListTriggerRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                onClick = onClick,
                surfaceColors = AvalonSurfaceColors(hover = Color.White.copy(alpha = 0.05f))
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.Plus,
            contentDescription = stringResource(Res.string.details_custom_list_create),
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        AvalonText(
            text = stringResource(Res.string.details_custom_list_create),
            color = Color.White.copy(alpha = 0.7f),
            style = AvalonTheme.typography.uiLabel
        )
    }
}
