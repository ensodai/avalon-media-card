package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.common_delete
import avalonmediacard.client.generated.resources.watch_party_btn_join
import avalonmediacard.client.generated.resources.watch_party_enter_pin_hint
import avalonmediacard.client.generated.resources.watch_rooms_btn_connect
import com.composables.icons.lucide.Delete
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

private const val PIN_LENGTH = 6

private val KeyToDigitMap: Map<Key, String> = mapOf(
    Key.Zero to "0", Key.NumPad0 to "0",
    Key.One to "1", Key.NumPad1 to "1",
    Key.Two to "2", Key.NumPad2 to "2",
    Key.Three to "3", Key.NumPad3 to "3",
    Key.Four to "4", Key.NumPad4 to "4",
    Key.Five to "5", Key.NumPad5 to "5",
    Key.Six to "6", Key.NumPad6 to "6",
    Key.Seven to "7", Key.NumPad7 to "7",
    Key.Eight to "8", Key.NumPad8 to "8",
    Key.Nine to "9", Key.NumPad9 to "9"
)

private val NumpadRows = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("C", "0", "DEL")
)

@Composable
fun WatchPartyPinEntryTv(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    val firstButtonFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstButtonFocusRequester.safeRequestFocus().let { } }

    val onAppendDigit: (String) -> Unit = { digit ->
        if (state.pinInput.length < PIN_LENGTH) actions.onPinChanged(state.pinInput + digit)
    }
    val onDeleteDigit: () -> Unit = {
        if (state.pinInput.isNotEmpty()) actions.onPinChanged(state.pinInput.dropLast(1))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.bgCanvas)
            .onKeyEvent { event ->
                handlePinKeyEvent(event, state, actions, onAppendDigit, onDeleteDigit)
            }
    ) {
        PinEntryCloseButton(onClose = actions.onClose)
        PinEntryCard(
            state = state,
            firstButtonFocusRequester = firstButtonFocusRequester,
            onKeySymbolClick = { symbol ->
                when (symbol) {
                    "C" -> actions.onPinChanged("")
                    "DEL" -> onDeleteDigit()
                    else -> onAppendDigit(symbol)
                }
            },
            onJoinClick = actions.onJoinByPin,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

private fun handlePinKeyEvent(
    event: KeyEvent,
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    onAppendDigit: (String) -> Unit,
    onDeleteDigit: () -> Unit
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val digit = KeyToDigitMap[event.key]
    return when {
        digit != null -> {
            onAppendDigit(digit)
            true
        }
        event.key == Key.Backspace || event.key == Key.Delete -> {
            onDeleteDigit()
            true
        }
        (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
            state.pinInput.length == PIN_LENGTH && !state.isJoining -> {
            actions.onJoinByPin()
            true
        }
        else -> false
    }
}

@Composable
private fun PinEntryCloseButton(onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 32.dp, top = 28.dp)
            .size(46.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                onClick = onClose
            )
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.X,
            contentDescription = stringResource(Res.string.common_close),
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun PinEntryCard(
    state: WatchPartyViewState,
    firstButtonFocusRequester: FocusRequester,
    onKeySymbolClick: (String) -> Unit,
    onJoinClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = AvalonTheme.shapes.container
    Column(
        modifier = modifier
            .width(480.dp)
            .clip(cardShape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape)
            .padding(horizontal = 32.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PinEntryHeader()
        PinDigitsRow(pinInput = state.pinInput)
        state.joinError?.let { error ->
            AvalonText(
                text = error,
                style = AvalonTheme.typography.metadata,
                color = AvalonTheme.colors.statusDanger,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        PinNumpadGrid(firstButtonFocusRequester = firstButtonFocusRequester, onKeySymbolClick = onKeySymbolClick)
        PinJoinButton(
            isJoinEnabled = state.pinInput.length == PIN_LENGTH && !state.isJoining,
            isJoining = state.isJoining,
            onClick = onJoinClick
        )
    }
}

@Composable
private fun PinEntryHeader() {
    AvalonText(
        text = stringResource(Res.string.watch_rooms_btn_connect),
        style = AvalonTheme.typography.pageTitle,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        textAlign = TextAlign.Center
    )
    AvalonText(
        text = stringResource(Res.string.watch_party_enter_pin_hint),
        style = AvalonTheme.typography.uiLabel,
        fontWeight = FontWeight.Medium,
        color = Color.White.copy(alpha = 0.65f),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun PinDigitsRow(pinInput: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until PIN_LENGTH) {
            PinDigitCell(
                digitChar = pinInput.getOrNull(i),
                isActiveCell = (i == pinInput.length) && pinInput.length < PIN_LENGTH
            )
        }
    }
}

@Composable
private fun PinDigitCell(digitChar: Char?, isActiveCell: Boolean) {
    val cellShape = AvalonTheme.shapes.control
    val borderColor = when {
        isActiveCell -> AvalonTheme.colors.accentPrimary
        digitChar != null -> Color.White.copy(alpha = 0.4f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val borderWidth = if (isActiveCell) {
        AvalonTheme.elevation.focusBorderWidth
    } else {
        AvalonTheme.elevation.borderWidth
    }
    Box(
        modifier = Modifier
            .size(54.dp, 62.dp)
            .clip(cellShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(borderWidth, borderColor, cellShape),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = digitChar?.toString() ?: "•",
            style = if (digitChar != null) AvalonTheme.typography.kpiTile else AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.Bold,
            color = if (digitChar != null) Color.White else Color.White.copy(alpha = 0.25f)
        )
    }
}

@Composable
private fun PinNumpadGrid(
    firstButtonFocusRequester: FocusRequester,
    onKeySymbolClick: (String) -> Unit
) {
    Column(
        modifier = Modifier.width(320.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NumpadRows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEachIndexed { colIndex, keySymbol ->
                    val focusMod = if (rowIndex == 0 && colIndex == 0) {
                        Modifier.focusRequester(firstButtonFocusRequester)
                    } else {
                        Modifier
                    }
                    PinNumpadButton(
                        keySymbol = keySymbol,
                        onClick = { onKeySymbolClick(keySymbol) },
                        modifier = focusMod.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PinNumpadButton(
    keySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numpadShape = AvalonTheme.shapes.control
    val isActionKey = keySymbol == "C" || keySymbol == "DEL"
    val bgAlpha = if (isActionKey) 0.05f else 0.09f
    Box(
        modifier = modifier
            .height(48.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = numpadShape,
                baseBorder = BorderStroke(AvalonTheme.elevation.borderWidth, AvalonTheme.colors.borderSubtle),
                onClick = onClick
            )
            .background(Color.White.copy(alpha = bgAlpha), numpadShape),
        contentAlignment = Alignment.Center
    ) {
        PinNumpadKeyContent(keySymbol = keySymbol, isActionKey = isActionKey)
    }
}

@Composable
private fun PinNumpadKeyContent(keySymbol: String, isActionKey: Boolean) {
    if (keySymbol == "DEL") {
        AvalonIcon(
            imageVector = Lucide.Delete,
            contentDescription = stringResource(Res.string.common_delete),
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp)
        )
        return
    }
    val style = if (isActionKey) AvalonTheme.typography.uiLabel else AvalonTheme.typography.cardTitle
    val weight = if (isActionKey) FontWeight.SemiBold else FontWeight.Bold
    val color = if (isActionKey) Color.White.copy(alpha = 0.7f) else Color.White
    AvalonText(text = keySymbol, style = style, fontWeight = weight, color = color)
}

@Composable
private fun PinJoinButton(
    isJoinEnabled: Boolean,
    isJoining: Boolean,
    onClick: () -> Unit
) {
    val joinShape = AvalonTheme.shapes.control
    Box(
        modifier = Modifier
            .width(320.dp)
            .height(52.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = joinShape,
                enabled = isJoinEnabled,
                onClick = onClick
            )
            .background(
                if (isJoinEnabled) AvalonTheme.colors.textPrimary else AvalonTheme.colors.bgElevated,
                joinShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isJoining) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = Color.Black
            )
        } else {
            AvalonText(
                text = stringResource(Res.string.watch_party_btn_join),
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.Bold,
                color = if (isJoinEnabled) Color.Black else Color.White.copy(alpha = 0.35f)
            )
        }
    }
}

