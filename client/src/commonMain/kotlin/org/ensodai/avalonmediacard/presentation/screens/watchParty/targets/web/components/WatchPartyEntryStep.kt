package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_active_rooms_title
import avalonmediacard.client.generated.resources.watch_party_btn_create_room
import avalonmediacard.client.generated.resources.watch_party_btn_join
import avalonmediacard.client.generated.resources.watch_party_btn_join_playback
import avalonmediacard.client.generated.resources.watch_party_enter_pin_hint
import avalonmediacard.client.generated.resources.watch_party_live_badge
import avalonmediacard.client.generated.resources.watch_party_online_in_lobby
import avalonmediacard.client.generated.resources.watch_party_online_watching
import avalonmediacard.client.generated.resources.watch_party_participants_label
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.Uuid

private const val PIN_LENGTH = 6
private const val LIVE_ROW_BG_ALPHA = 0.08f
private const val LIVE_BADGE_BG_ALPHA = 0.2f
private const val LIVE_BADGE_BORDER_ALPHA = 0.4f
private val EntryErrorColor = Color(0xFFFF5252)
private val EntryLiveGreen = Color(0xFF4CAF50)
private val EntryLiveLightGreen = Color(0xFF81C784)
private val EntryJoinPurple = Color(0xFF6C63FF)

@Composable
fun WatchPartyEntryStep(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.mediaKey != null) {
            CreateRoomEntryCard(onClick = { actions.onSetStep(WatchPartyStep.SETUP) })
        }
        PinJoinEntryCard(
            pinInput = state.pinInput,
            isJoining = state.isJoining,
            joinError = state.joinError,
            onPinChanged = actions.onPinChanged,
            onJoinByPin = actions.onJoinByPin
        )
        if (state.mediaKey != null && state.savedRooms.isNotEmpty()) {
            SavedRoomsSection(savedRooms = state.savedRooms, onJoinById = actions.onJoinById)
        }
    }
}

@Composable
private fun CreateRoomEntryCard(onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    AvalonSurface(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = shapes.container,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
        role = AvalonInteractiveRole.Card,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvalonIcon(Lucide.Plus, null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                AvalonText(
                    text = stringResource(Res.string.watch_party_btn_create_room),
                    style = AvalonTheme.typography.uiLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            }
            AvalonIcon(Lucide.ArrowRight, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PinJoinEntryCard(
    pinInput: String,
    isJoining: Boolean,
    joinError: String?,
    onPinChanged: (String) -> Unit,
    onJoinByPin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_enter_pin_hint),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.75f)
        )
        PinJoinInputRow(
            pinInput = pinInput,
            isJoining = isJoining,
            onPinChanged = onPinChanged,
            onJoinByPin = onJoinByPin
        )
        joinError?.let { error -> AvalonText(text = error, fontSize = 12.sp, color = EntryErrorColor) }
    }
}

@Composable
private fun PinJoinInputRow(
    pinInput: String,
    isJoining: Boolean,
    onPinChanged: (String) -> Unit,
    onJoinByPin: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonTextField(
            value = pinInput,
            onValueChange = onPinChanged,
            placeholder = "------",
            modifier = Modifier.weight(1f)
        )
        AvalonButton(
            text = stringResource(Res.string.watch_party_btn_join),
            variant = AvalonButtonVariant.Primary,
            size = AvalonButtonSize.Standard,
            enabled = pinInput.length == PIN_LENGTH && !isJoining,
            isLoading = isJoining,
            onClick = onJoinByPin
        )
    }
}

@Composable
private fun SavedRoomsSection(
    savedRooms: List<WatchRoomSummaryDto>,
    onJoinById: (Uuid) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_active_rooms_title),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.75f)
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(savedRooms) { room ->
                SavedRoomRowItem(room = room, onClick = { onJoinById(room.id.value) })
            }
        }
    }
}

@Composable
private fun SavedRoomRowItem(room: WatchRoomSummaryDto, onClick: () -> Unit) {
    val rowBg = if (room.isPlaying) {
        EntryLiveGreen.copy(alpha = LIVE_ROW_BG_ALPHA)
    } else {
        Color.White.copy(alpha = 0.04f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SavedRoomTitleRow(title = room.title, isPlaying = room.isPlaying)
            AvalonText(
                text = resolveSavedRoomParticipantsLabel(room),
                fontSize = 12.sp,
                color = if (room.isPlaying) EntryLiveLightGreen else Color.White.copy(alpha = 0.6f)
            )
        }
        AvalonText(
            text = stringResource(
                if (room.isPlaying) Res.string.watch_party_btn_join_playback else Res.string.watch_party_btn_join
            ),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (room.isPlaying) EntryLiveGreen else EntryJoinPurple
        )
    }
}

@Composable
private fun SavedRoomTitleRow(title: String, isPlaying: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AvalonText(text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        if (isPlaying) {
            val badgeShape = RoundedCornerShape(4.dp)
            Box(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(EntryLiveGreen.copy(alpha = LIVE_BADGE_BG_ALPHA))
                    .border(1.dp, EntryLiveGreen.copy(alpha = LIVE_BADGE_BORDER_ALPHA), badgeShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                AvalonText(
                    text = stringResource(Res.string.watch_party_live_badge),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = EntryLiveGreen
                )
            }
        }
    }
}

@Composable
private fun resolveSavedRoomParticipantsLabel(room: WatchRoomSummaryDto): String = when {
    room.isPlaying && room.onlineParticipantsCount > 0 ->
        stringResource(Res.string.watch_party_online_watching, room.onlineParticipantsCount)
    room.onlineParticipantsCount > 0 ->
        stringResource(Res.string.watch_party_online_in_lobby, room.onlineParticipantsCount)
    else ->
        stringResource(Res.string.watch_party_participants_label, room.participantsCount)
}

