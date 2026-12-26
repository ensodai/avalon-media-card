package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_collapse
import avalonmediacard.client.generated.resources.watch_party_participants_header
import avalonmediacard.client.generated.resources.watch_rooms_history_empty
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonDivider
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.participants.ParticipantPlayerItem
import org.jetbrains.compose.resources.stringResource

private const val PARTICIPANTS_ACCENT_BLUE = 0xFF64B5F6
private const val ONLINE_BADGE_BG_GREEN = 0xFF4CAF50
private const val ONLINE_BADGE_TEXT_GREEN = 0xFF81C784
private const val PANEL_BG_EXPANDED_ALPHA = 0.70f
private const val PANEL_BG_COLLAPSED_ALPHA = 0.65f
private const val PANEL_BORDER_EXPANDED_ALPHA = 0.10f
private const val PANEL_BORDER_COLLAPSED_ALPHA = 0.08f
private const val ICON_CIRCLE_BG_ALPHA = 0.18f
private const val BADGE_BG_ALPHA = 0.20f

@Composable
fun WatchPartyParticipantsPanel(
    participants: List<WatchRoomParticipantDto>,
    currentUserId: String?,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    isLocalBuffering: Boolean = false,
    headerFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val onlineCount = remember(participants) { participants.count { it.isOnline } }
    val panelShape = if (isExpanded) RoundedCornerShape(20.dp) else RoundedCornerShape(22.dp)
    val panelBg = Color.Black.copy(alpha = if (isExpanded) PANEL_BG_EXPANDED_ALPHA else PANEL_BG_COLLAPSED_ALPHA)
    val borderAlpha = if (isExpanded) PANEL_BORDER_EXPANDED_ALPHA else PANEL_BORDER_COLLAPSED_ALPHA

    val animSpec = spring<androidx.compose.ui.unit.IntSize>(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = Spring.DampingRatioNoBouncy
    )
    Box(
        modifier = modifier
            .widthIn(max = 280.dp)
            .animateContentSize(animSpec)
            .clip(panelShape)
            .background(panelBg)
            .border(1.dp, Color.White.copy(alpha = borderAlpha), panelShape)
    ) {
        Column(modifier = Modifier.widthIn(max = 280.dp)) {
            ParticipantsPanelHeader(isExpanded, onlineCount, headerFocusRequester, onToggleExpanded)
            ParticipantsExpandedList(isExpanded, participants, currentUserId, isLocalBuffering)
        }
    }
}

@Composable
private fun ParticipantsPanelHeader(
    isExpanded: Boolean,
    onlineCount: Int,
    headerFocusRequester: FocusRequester?,
    onToggleExpanded: () -> Unit
) {
    val arrangement = if (isExpanded) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp)
    val verticalPadding = if (isExpanded) 10.dp else 9.dp
    Row(
        modifier = Modifier
            .participantsHeaderModifier(isExpanded, headerFocusRequester, onToggleExpanded)
            .padding(horizontal = 14.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = arrangement
    ) {
        if (isExpanded) {
            ExpandedParticipantsHeaderContent(onlineCount = onlineCount)
        } else {
            CollapsedParticipantsPillContent(onlineCount = onlineCount)
        }
    }
}

private fun Modifier.participantsHeaderModifier(
    isExpanded: Boolean,
    headerFocusRequester: FocusRequester?,
    onToggleExpanded: () -> Unit
): Modifier {
    val headerShape = if (isExpanded) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    } else {
        RoundedCornerShape(22.dp)
    }
    val widthMod = if (isExpanded) Modifier.width(280.dp) else Modifier.wrapContentWidth()
    val focusMod = headerFocusRequester?.let(Modifier::focusRequester) ?: Modifier
    val role = if (isExpanded) AvalonInteractiveRole.Row else AvalonInteractiveRole.Control
    return this
        .then(widthMod)
        .then(focusMod)
        .avalonInteractive(role = role, shape = headerShape, onClick = onToggleExpanded)
        .pointerHoverIcon(PointerIcon.Hand, overrideDescendants = true)
}

@Composable
private fun RowScope.ExpandedParticipantsHeaderContent(onlineCount: Int) {
    val accentBlue = Color(PARTICIPANTS_ACCENT_BLUE)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f, fill = false)
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(accentBlue.copy(alpha = ICON_CIRCLE_BG_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(Lucide.Users, contentDescription = null, tint = accentBlue, modifier = Modifier.size(13.dp))
        }
        AvalonText(
            text = stringResource(Res.string.watch_party_participants_header),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(ONLINE_BADGE_BG_GREEN).copy(alpha = BADGE_BG_ALPHA))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            AvalonText(
                text = onlineCount.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(ONLINE_BADGE_TEXT_GREEN)
            )
        }
    }
    AvalonIcon(
        imageVector = Lucide.ChevronUp,
        contentDescription = stringResource(Res.string.common_collapse),
        tint = Color.White.copy(alpha = 0.60f),
        modifier = Modifier.size(16.dp)
    )
}

@Composable
private fun CollapsedParticipantsPillContent(onlineCount: Int) {
    val accentBlue = Color(PARTICIPANTS_ACCENT_BLUE)
    AvalonIcon(
        imageVector = Lucide.Users,
        contentDescription = stringResource(Res.string.watch_party_participants_header),
        tint = accentBlue,
        modifier = Modifier.size(17.dp)
    )
    if (onlineCount > 0) {
        AvalonText(
            text = onlineCount.toString(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentBlue
        )
    }
}

@Composable
private fun ParticipantsExpandedList(
    isExpanded: Boolean,
    participants: List<WatchRoomParticipantDto>,
    currentUserId: String?,
    isLocalBuffering: Boolean
) {
    AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(modifier = Modifier.width(280.dp)) {
            AvalonDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)
            if (participants.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                    AvalonText(
                        text = stringResource(Res.string.watch_rooms_history_empty),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = participants, key = { it.userId.toString() }) { participant ->
                        ParticipantPlayerItem(
                            participant = participant,
                            isCurrentUser = participant.userId.toString() == currentUserId,
                            isLocalBuffering = isLocalBuffering
                        )
                    }
                }
            }
        }
    }
}
