package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.watch_party_btn_submit_create
import avalonmediacard.client.generated.resources.watch_party_default_room_title
import avalonmediacard.client.generated.resources.watch_party_room_title_label
import avalonmediacard.client.generated.resources.watch_party_step_setup
import avalonmediacard.client.generated.resources.watch_party_title_format
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

private val ErrorRed = Color(0xFFFF5252)

@Composable
fun WatchPartySetupTv(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    val initialFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { initialFocusRequester.safeRequestFocus() }

    Box(modifier = modifier.fillMaxSize().background(AvalonTheme.colors.bgCanvas)) {
        SetupBackButton(
            onClick = { actions.onSetStep(WatchPartyStep.ENTRY) },
            modifier = Modifier.align(Alignment.TopStart)
        )
        SetupCardContainer(
            state = state,
            actions = actions,
            initialFocusRequester = initialFocusRequester,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
private fun SetupCardContainer(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    initialFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val defaultTitle = if (state.mediaTitle.isNotBlank()) {
        stringResource(Res.string.watch_party_title_format, state.mediaTitle)
    } else {
        stringResource(Res.string.watch_party_default_room_title)
    }
    Box(
        modifier = modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(28.dp)
    ) {
        SetupCardFormColumn(state, actions, defaultTitle, initialFocusRequester)
    }
}

@Composable
private fun SetupCardFormColumn(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    defaultTitle: String,
    initialFocusRequester: FocusRequester
) {
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val canCreate = state.selectedSourceId != null && !state.isCreatingRoom
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SetupHeader(state.mediaTitle)
        RoomTitleInputField(
            value = state.roomTitleInput,
            placeholder = defaultTitle,
            onValueChange = actions.onRoomTitleChanged,
            focusManager = focusManager
        )
        ControlModeSelector(state.controlMode, actions.onControlModeChanged)
        SourceSelectionSection(state, actions, initialFocusRequester)
        state.createError?.let { error ->
            AvalonText(text = error, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ErrorRed)
        }
        CreateRoomSubmitButton(canCreate, state.isCreatingRoom, initialFocusRequester) {
            actions.onCreateRoom()
        }
    }
}

@Composable
private fun SetupBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(start = 32.dp, top = 28.dp)
            .size(48.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.1f,
                shape = CircleShape,
                activeBorderColor = Color.White,
                onClick = onClick
            )
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.ArrowLeft,
            contentDescription = stringResource(Res.string.common_close),
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SetupHeader(mediaTitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvalonText(
            text = stringResource(Res.string.watch_party_step_setup),
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        if (mediaTitle.isNotBlank()) {
            AvalonText(
                text = mediaTitle,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoomTitleInputField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    focusManager: FocusManager
) {
    var isFieldFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isFieldFocused) WatchPartyPurple else Color.White.copy(alpha = 0.15f)
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AvalonText(
            text = stringResource(Res.string.watch_party_room_title_label),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.75f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoomTitleBasicField(
                value = value,
                placeholder = placeholder,
                onValueChange = onValueChange,
                onFocusChange = { isFieldFocused = it },
                focusManager = focusManager,
                modifier = Modifier.weight(1f)
            )
            if (value.isNotEmpty()) {
                RoomTitleClearButton(onClick = { onValueChange("") })
            }
        }
    }
}

@Composable
private fun RoomTitleBasicField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    focusManager: FocusManager,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = TextStyle(fontSize = 14.sp, color = Color.White),
        cursorBrush = SolidColor(WatchPartyPurple),
        modifier = modifier
            .onFocusChanged { onFocusChange(it.isFocused) }
            .onPreviewKeyEvent { handleTitleFieldKeyNavigation(it, focusManager) },
        singleLine = true,
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    AvalonText(text = placeholder, color = Color.White.copy(alpha = 0.4f), fontSize = 14.sp)
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun RoomTitleClearButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(Lucide.X, "Clear", tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

private fun handleTitleFieldKeyNavigation(
    event: KeyEvent,
    focusManager: FocusManager
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionDown, Key.Enter, Key.NumPadEnter, Key.Tab -> {
            focusManager.moveFocus(FocusDirection.Down)
            true
        }
        Key.DirectionUp -> {
            focusManager.moveFocus(FocusDirection.Up)
            true
        }
        else -> false
    }
}

@Composable
private fun CreateRoomSubmitButton(
    canCreate: Boolean,
    isCreatingRoom: Boolean,
    initialFocusRequester: FocusRequester,
    onClick: () -> Unit
) {
    val focusModifier =
        if (canCreate) Modifier.focusRequester(initialFocusRequester) else Modifier
    Row(
        modifier = focusModifier
            .fillMaxWidth()
            .height(54.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.03f,
                shape = RoundedCornerShape(16.dp),
                activeBorderColor = Color.White,
                clickEnabled = canCreate,
                onClick = { if (canCreate) onClick() }
            )
            .clip(RoundedCornerShape(16.dp))
            .background(if (canCreate) WatchPartyPurple else Color.White.copy(alpha = 0.12f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isCreatingRoom) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.5.dp
            )
        } else {
            AvalonText(
                text = stringResource(Res.string.watch_party_btn_submit_create),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (canCreate) Color.White else Color.White.copy(alpha = 0.4f)
            )
        }
    }
}

