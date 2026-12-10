package org.ensodai.avalonmediacard.presentation.screens.integrations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.integrations_check
import avalonmediacard.client.generated.resources.integrations_checking
import avalonmediacard.client.generated.resources.integrations_connected
import avalonmediacard.client.generated.resources.integrations_details
import avalonmediacard.client.generated.resources.integrations_error
import avalonmediacard.client.generated.resources.integrations_not_connected
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SettingField
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.contract.slot.withParameter
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonColors
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.ButtonDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.LocalExecutingAction
import org.jetbrains.compose.resources.stringResource

private const val STATUS_SUCCESS_HEX = 0xFF4CAF50
private const val STATUS_ERROR_HEX = 0xFFFF5252
private const val BADGE_BG_ALPHA = 0.2f
private const val DISABLED_ALPHA = 0.5f
private const val FULL_ALPHA = 1f
private const val TEXT_FIELD_BG_ALPHA = 0.2f
private const val TEXT_FIELD_BORDER_ALPHA = 0.5f
private const val PLACEHOLDER_ALPHA = 0.5f
private const val INFO_LABEL_ALPHA = 0.7f
private const val INFO_DESC_ALPHA = 0.6f

@Composable
internal fun IntegrationStatusBadge(status: ValidationStatus) {
    val (statusText, badgeColors) = rememberStatusBadgeStyle(status)
    AvalonButton(
        onClick = {},
        colors = badgeColors,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.height(28.dp),
        enabled = false
    ) {
        AvalonText(text = statusText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun rememberStatusBadgeStyle(status: ValidationStatus): Pair<String, AvalonButtonColors> {
    val successColor = Color(STATUS_SUCCESS_HEX)
    val errorColor = AvalonTheme.colors.error
    return when (status) {
        ValidationStatus.Success -> stringResource(Res.string.integrations_connected) to
            ButtonDefaults.buttonColors(
                containerColor = successColor.copy(alpha = BADGE_BG_ALPHA),
                contentColor = successColor,
                disabledContainerColor = successColor.copy(alpha = BADGE_BG_ALPHA),
                disabledContentColor = successColor
            )
        ValidationStatus.Error -> stringResource(Res.string.integrations_error) to
            ButtonDefaults.buttonColors(
                containerColor = errorColor.copy(alpha = BADGE_BG_ALPHA),
                contentColor = errorColor,
                disabledContainerColor = errorColor.copy(alpha = BADGE_BG_ALPHA),
                disabledContentColor = errorColor
            )
        ValidationStatus.Pending -> stringResource(Res.string.integrations_checking) to
            ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.Gray)
        ValidationStatus.None -> stringResource(Res.string.integrations_not_connected) to
            ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.Gray)
    }
}

@Composable
internal fun IntegrationToggleRow(
    field: SettingField.Toggle,
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    onAction: (Action) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = field.label,
            color = Color.White,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f).padding(end = 16.dp)
        )
        AvalonSwitch(
            checked = value,
            onCheckedChange = { newValue ->
                onValueChange(newValue)
                field.onChangeAction?.let { action ->
                    onAction(action.withParameter(field.key, newValue.toString()))
                }
            }
        )
    }
}

@Composable
internal fun IntegrationTextFieldRow(
    field: SettingField.TextField,
    value: String,
    onValueChange: (String) -> Unit,
    onAction: (Action) -> Unit,
    allFields: List<SettingField.TextField> = emptyList(),
    textStates: Map<String, String> = emptyMap()
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AvalonText(
            text = field.label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IntegrationBasicTextField(field, value, onValueChange, Modifier.weight(1f))
            field.validateAction?.let { action ->
                Spacer(modifier = Modifier.width(12.dp))
                IntegrationValidateButton(
                    action = action,
                    enabled = field.isEnabled && value.isNotEmpty(),
                    allFields = allFields,
                    textStates = textStates,
                    onAction = onAction
                )
            }
        }
        IntegrationValidationMessage(status = field.validationStatus, message = field.validationMessage)
    }
}

@Composable
private fun IntegrationBasicTextField(
    field: SettingField.TextField,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val transformation = if (field.isSensitive) PasswordVisualTransformation() else VisualTransformation.None
    val shape = RoundedCornerShape(8.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = field.isEnabled,
        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
        cursorBrush = SolidColor(Color.White),
        visualTransformation = transformation,
        modifier = modifier
            .alpha(if (field.isEnabled) FULL_ALPHA else DISABLED_ALPHA)
            .background(Color.Black.copy(alpha = TEXT_FIELD_BG_ALPHA), shape)
            .border(1.dp, AvalonTheme.colors.outline.copy(alpha = TEXT_FIELD_BORDER_ALPHA), shape),
        decorationBox = { innerTextField ->
            IntegrationTextFieldDecoration(
                showPlaceholder = value.isEmpty() && !field.placeholder.isNullOrEmpty(),
                placeholder = field.placeholder.orEmpty(),
                innerTextField = innerTextField
            )
        }
    )
}

@Composable
private fun IntegrationTextFieldDecoration(
    showPlaceholder: Boolean,
    placeholder: String,
    innerTextField: @Composable () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (showPlaceholder) {
            AvalonText(text = placeholder, color = Color.White.copy(alpha = PLACEHOLDER_ALPHA), fontSize = 14.sp)
        }
        Box(modifier = Modifier.fillMaxWidth(), propagateMinConstraints = true) {
            innerTextField()
        }
    }
}

@Composable
private fun IntegrationValidateButton(
    action: Action,
    enabled: Boolean,
    allFields: List<SettingField.TextField>,
    textStates: Map<String, String>,
    onAction: (Action) -> Unit
) {
    val executingAction = LocalExecutingAction.current
    val isExecuting = executingAction != null && executingAction::class == action::class
    AvalonButton(
        onClick = {
            var enrichedAction = action
            allFields.forEach { f ->
                enrichedAction = enrichedAction.withParameter(f.key, textStates[f.key] ?: f.value)
            }
            onAction(enrichedAction)
        },
        enabled = enabled && !isExecuting,
        shape = RoundedCornerShape(8.dp)
    ) {
        if (isExecuting) {
            AvalonCircularProgressIndicator(
                color = AvalonTheme.colors.onPrimary,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
        } else {
            AvalonText(text = stringResource(Res.string.integrations_check), fontSize = 12.sp)
        }
    }
}

@Composable
private fun IntegrationValidationMessage(status: ValidationStatus, message: String?) {
    if (status == ValidationStatus.None || message.isNullOrEmpty()) return
    val color = when (status) {
        ValidationStatus.Success -> Color(STATUS_SUCCESS_HEX)
        ValidationStatus.Error -> Color(STATUS_ERROR_HEX)
        ValidationStatus.None, ValidationStatus.Pending -> Color.Gray.copy(alpha = PLACEHOLDER_ALPHA)
    }
    AvalonText(
        text = message,
        color = color,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
internal fun IntegrationInfoRow(
    field: SettingField.Info,
    onAction: (Action) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AvalonText(
            text = field.label,
            color = Color.White.copy(alpha = INFO_LABEL_ALPHA),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        AvalonText(
            text = field.description,
            color = Color.White.copy(alpha = INFO_DESC_ALPHA),
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        field.action?.let { action ->
            Spacer(modifier = Modifier.height(6.dp))
            AvalonText(
                text = field.actionLabel ?: stringResource(Res.string.integrations_details),
                color = AvalonTheme.colors.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onAction(action) }
            )
        }
    }
}
