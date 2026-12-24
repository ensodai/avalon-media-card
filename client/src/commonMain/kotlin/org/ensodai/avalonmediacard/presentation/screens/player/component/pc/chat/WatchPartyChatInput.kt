package org.ensodai.avalonmediacard.presentation.screens.player.component.pc.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_chat_input_placeholder
import avalonmediacard.client.generated.resources.watch_party_chat_send
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Send
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSyncedTextFieldState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

/**
 * Строка ввода сообщения в чат совместного просмотра.
 */
@Composable
fun WatchPartyChatInput(
    text: String,
    onTextChanged: (String) -> Unit,
    onInputFocusChanged: (Boolean) -> Unit,
    onSendMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatInputTextField(
            text = text,
            onTextChanged = onTextChanged,
            onInputFocusChanged = onInputFocusChanged,
            onSendMessage = onSendMessage,
            focusManager = focusManager
        )
        Spacer(modifier = Modifier.width(8.dp))
        ChatSendButton(canSend = text.isNotBlank(), onSendMessage = onSendMessage)
    }
}

@Composable
private fun RowScope.ChatInputTextField(
    text: String,
    onTextChanged: (String) -> Unit,
    onInputFocusChanged: (Boolean) -> Unit,
    onSendMessage: () -> Unit,
    focusManager: FocusManager
) {
    Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.CenterStart
    ) {
        if (text.isEmpty()) {
            AvalonText(
                text = stringResource(Res.string.watch_party_chat_input_placeholder),
                color = Color.White.copy(alpha = 0.40f),
                fontSize = 13.sp
            )
        }
        val textFieldState = rememberSyncedTextFieldState(value = text, onValueChange = onTextChanged)
        BasicTextField(
            state = textFieldState,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            cursorBrush = SolidColor(AvalonTheme.colors.accentPrimary),
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            onKeyboardAction = { onSendMessage() },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { onInputFocusChanged(it.isFocused) }
                .onPreviewKeyEvent { handleChatInputKeyEvent(it, onSendMessage, focusManager) }
        )
    }
}

@Composable
private fun ChatSendButton(
    canSend: Boolean,
    onSendMessage: () -> Unit
) {
    val colors = AvalonTheme.colors
    val activeBorderColor = if (canSend) colors.borderFocus else colors.borderSubtle
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (canSend) colors.accentPrimary else colors.bgElevated)
            .tvAndWebHoverEffect(
                scaleTarget = 1.15f,
                shape = CircleShape,
                activeBorderColor = activeBorderColor,
                activeBorderWidth = AvalonTheme.elevation.borderWidth,
                defaultBorderColor = Color.Transparent,
                defaultBorderWidth = 0.dp,
                clickEnabled = canSend,
                onClick = onSendMessage
            )
            .pointerHoverIcon(
                if (canSend) PointerIcon.Hand else PointerIcon.Default,
                overrideDescendants = true
            ),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Send,
            contentDescription = stringResource(Res.string.watch_party_chat_send),
            tint = if (canSend) Color.Black else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(15.dp)
        )
    }
}

private fun handleChatInputKeyEvent(
    keyEvent: KeyEvent,
    onSendMessage: () -> Unit,
    focusManager: FocusManager
): Boolean {
    if (keyEvent.type != KeyEventType.KeyDown) return false
    return when (keyEvent.key) {
        Key.Enter -> {
            onSendMessage()
            true
        }
        Key.Escape -> {
            focusManager.clearFocus()
            true
        }
        else -> false
    }
}
