package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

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
        // Кнопка: Создать новую комнату (только при наличии привязанного медиа)
        if (state.mediaKey != null) {
            val colors = AvalonTheme.colors
            val shapes = AvalonTheme.shapes

            AvalonSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = shapes.container,
                color = colors.bgElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
                role = AvalonInteractiveRole.Card,
                onClick = { actions.onSetStep(WatchPartyStep.SETUP) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AvalonIcon(
                            imageVector = Lucide.Plus,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        AvalonText(
                            text = stringResource(Res.string.watch_party_btn_create_room),
                            style = AvalonTheme.typography.uiLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                    AvalonIcon(
                        imageVector = Lucide.ArrowRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Карточка: Войти по PIN-коду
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvalonTextField(
                    value = state.pinInput,
                    onValueChange = actions.onPinChanged,
                    placeholder = "------",
                    modifier = Modifier.weight(1f)
                )

                AvalonButton(
                    text = stringResource(Res.string.watch_party_btn_join),
                    variant = AvalonButtonVariant.Primary,
                    size = AvalonButtonSize.Standard,
                    enabled = state.pinInput.length == 6 && !state.isJoining,
                    isLoading = state.isJoining,
                    onClick = actions.onJoinByPin
                )
            }

            if (state.joinError != null) {
                AvalonText(
                    text = state.joinError,
                    fontSize = 12.sp,
                    color = Color(0xFFFF5252)
                )
            }
        }

        // Секция: Активные комнаты тайтла
        if (state.mediaKey != null && state.savedRooms.isNotEmpty()) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.savedRooms) { room ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (room.isPlaying) Color(0xFF4CAF50).copy(alpha = 0.08f)
                                    else Color.White.copy(alpha = 0.04f)
                                )
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { actions.onJoinById(room.id.value) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AvalonText(
                                        text = room.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    if (room.isPlaying) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xFF4CAF50).copy(alpha = 0.2f))
                                                .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            AvalonText(
                                                text = stringResource(Res.string.watch_party_live_badge),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF4CAF50)
                                            )
                                        }
                                    }
                                }

                                val participantsLabel = if (room.isPlaying && room.onlineParticipantsCount > 0) {
                                    stringResource(Res.string.watch_party_online_watching, room.onlineParticipantsCount)
                                } else if (room.onlineParticipantsCount > 0) {
                                    stringResource(Res.string.watch_party_online_in_lobby, room.onlineParticipantsCount)
                                } else {
                                    stringResource(Res.string.watch_party_participants_label, room.participantsCount)
                                }

                                AvalonText(
                                    text = participantsLabel,
                                    fontSize = 12.sp,
                                    color = if (room.isPlaying) Color(0xFF81C784) else Color.White.copy(alpha = 0.6f)
                                )
                            }
                            AvalonText(
                                text = if (room.isPlaying) stringResource(Res.string.watch_party_btn_join_playback)
                                else stringResource(Res.string.watch_party_btn_join),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (room.isPlaying) Color(0xFF4CAF50) else Color(0xFF6C63FF)
                            )
                        }
                    }
                }
            }
        }
    }
}
