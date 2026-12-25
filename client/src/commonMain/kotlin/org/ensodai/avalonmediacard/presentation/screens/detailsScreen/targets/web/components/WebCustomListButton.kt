package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_cancel
import avalonmediacard.client.generated.resources.common_save
import avalonmediacard.client.generated.resources.details_custom_list_create
import avalonmediacard.client.generated.resources.details_custom_list_name_placeholder
import avalonmediacard.client.generated.resources.details_custom_lists
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ButtonItem
import org.ensodai.avalonmediacard.contract.slot.CustomListItem
import org.ensodai.avalonmediacard.contract.slot.withParameter
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSyncedTextFieldState
import org.jetbrains.compose.resources.stringResource

private const val SCROLLABLE_LIST_THRESHOLD = 5
private const val MAX_LIST_HEIGHT_DP = 260
private const val INPUT_FOCUSED_ALPHA = 0.12f
private const val INPUT_DEFAULT_ALPHA = 0.08f
private const val DIVIDER_ALPHA = 0.1f
private const val HINT_ALPHA = 0.5f

@Composable
internal fun WebCustomListButton(
    button: ButtonItem,
    onAction: (Action) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var isCreatingList by remember { mutableStateOf(false) }
    var listName by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val submitNewList = {
        if (listName.isNotBlank()) {
            button.createListActionTemplate?.let { template ->
                onAction(template.withParameter("listName", listName))
            }
            isCreatingList = false
            listName = ""
        }
    }

    LaunchedEffect(isCreatingList) {
        if (isCreatingList) { focusRequester.safeRequestFocus().let { } }
    }

    Box {
        CustomListTriggerButton(onClick = { expanded = true })
        if (expanded) {
            CustomListDropdownContent(
                button = button,
                isCreatingList = isCreatingList,
                listName = listName,
                focusRequester = focusRequester,
                onListNameChange = { listName = it },
                onStartCreate = { isCreatingList = true },
                onCancelCreate = { isCreatingList = false; listName = "" },
                onSubmitCreate = submitNewList,
                onAction = onAction,
                onDismiss = { expanded = false; isCreatingList = false; listName = "" }
            )
        }
    }
}

@Composable
private fun CustomListTriggerButton(onClick: () -> Unit) {
    AvalonButton(
        onClick = onClick,
        text = stringResource(Res.string.details_custom_lists),
        leadingIcon = { AvalonIcon(Lucide.Plus, contentDescription = null, modifier = Modifier.size(16.dp)) },
        trailingIcon = {
            AvalonIcon(
                imageVector = Lucide.ChevronDown,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = AvalonTheme.colors.textMuted
            )
        },
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Standard
    )
}

@Composable
private fun CustomListDropdownContent(
    button: ButtonItem,
    isCreatingList: Boolean,
    listName: String,
    focusRequester: FocusRequester,
    onListNameChange: (String) -> Unit,
    onStartCreate: () -> Unit,
    onCancelCreate: () -> Unit,
    onSubmitCreate: () -> Unit,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    val lists = button.customLists.orEmpty()
    val listModifier = if (lists.size > SCROLLABLE_LIST_THRESHOLD) {
        Modifier.heightIn(max = MAX_LIST_HEIGHT_DP.dp).verticalScroll(rememberScrollState())
    } else {
        Modifier
    }
    AvalonDropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        width = 300.dp
    ) {
        Column(modifier = listModifier) {
            lists.forEach { list ->
                CustomListOptionRow(list = list, onClick = { onAction(list.toggleAction) })
            }
        }
        if (button.createListActionTemplate != null) {
            if (button.customLists?.isNotEmpty() == true) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(AvalonTheme.colors.textPrimary.copy(alpha = DIVIDER_ALPHA))
                )
            }
            if (isCreatingList) {
                CustomListCreateInputRow(listName, focusRequester, onListNameChange, onSubmitCreate, onCancelCreate)
            } else {
                CustomListCreateTriggerRow(onClick = onStartCreate)
            }
        }
    }
}

@Composable
private fun CustomListOptionRow(list: CustomListItem, onClick: () -> Unit) {
    val colors = AvalonTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                showFocusRing = AvalonTheme.isTv,
                onClick = onClick,
                surfaceColors = AvalonSurfaceColors(
                    default = Color.Transparent,
                    hover = colors.bgElevatedHover,
                    pressed = colors.bgElevatedPressed
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AvalonText(
            text = list.name,
            color = if (list.isAdded) colors.textPrimary else colors.textSecondary,
            style = AvalonTheme.typography.uiLabel,
            fontWeight = if (list.isAdded) FontWeight.SemiBold else FontWeight.Normal
        )
        if (list.isAdded) {
            AvalonIcon(
                imageVector = Lucide.Check,
                contentDescription = "Added",
                tint = colors.accentPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CustomListCreateInputRow(
    listName: String,
    focusRequester: FocusRequester,
    onListNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = AvalonTheme.colors
    var isInputFocused by remember { mutableStateOf(false) }
    val bgAlpha = if (isInputFocused) INPUT_FOCUSED_ALPHA else INPUT_DEFAULT_ALPHA
    val borderColor = if (isInputFocused) colors.accentPrimary else Color.Transparent

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val textFieldState = rememberSyncedTextFieldState(value = listName, onValueChange = onListNameChange)
        BasicTextField(
            state = textFieldState,
            textStyle = AvalonTheme.typography.uiLabel.copy(color = colors.textPrimary),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.accentPrimary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = { onSubmit() },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { isInputFocused = it.isFocused }
                .submitOnEnterKey(onSubmit)
                .background(colors.textPrimary.copy(alpha = bgAlpha), AvalonTheme.shapes.segmentThumb)
                .border(1.dp, borderColor, AvalonTheme.shapes.segmentThumb)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            decorator = TextFieldDecorator { innerTextField ->
                if (textFieldState.text.isEmpty()) {
                    AvalonText(
                        text = stringResource(Res.string.details_custom_list_name_placeholder),
                        color = colors.textMuted,
                        style = AvalonTheme.typography.uiLabel
                    )
                }
                innerTextField()
            }
        )
        Spacer(modifier = Modifier.width(8.dp))
        CreateListConfirmButtons(canSubmit = listName.isNotBlank(), onSubmit = onSubmit, onCancel = onCancel)
    }
}

private fun Modifier.submitOnEnterKey(onSubmit: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
    if (isEnter && event.type == KeyEventType.KeyDown) {
        onSubmit()
        true
    } else {
        false
    }
}

@Composable
private fun CreateListConfirmButtons(canSubmit: Boolean, onSubmit: () -> Unit, onCancel: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonIcon(
        imageVector = Lucide.Check,
        contentDescription = stringResource(Res.string.common_save),
        tint = if (canSubmit) colors.accentPrimary else colors.textMuted,
        modifier = Modifier
            .size(24.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.control,
                onClick = onSubmit,
                enabled = canSubmit
            )
    )
    Spacer(modifier = Modifier.width(8.dp))
    AvalonIcon(
        imageVector = Lucide.X,
        contentDescription = stringResource(Res.string.common_cancel),
        tint = colors.textPrimary.copy(alpha = HINT_ALPHA),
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
private fun CustomListCreateTriggerRow(onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    val tint = colors.textSecondary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                showFocusRing = AvalonTheme.isTv,
                onClick = onClick,
                surfaceColors = AvalonSurfaceColors(
                    default = Color.Transparent,
                    hover = colors.bgElevatedHover,
                    pressed = colors.bgElevatedPressed
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(Lucide.Plus, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(12.dp))
        AvalonText(
            text = stringResource(Res.string.details_custom_list_create),
            color = tint,
            style = AvalonTheme.typography.uiLabel
        )
    }
}
