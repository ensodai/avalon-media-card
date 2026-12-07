package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Crown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.formatSourceProviderTitle
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

@Composable
fun WatchPartySetupStep(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    val defaultTitle = if (state.mediaTitle.isNotBlank()) {
        stringResource(Res.string.watch_party_title_format, state.mediaTitle)
    } else {
        stringResource(Res.string.watch_party_default_room_title)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Поле названия
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AvalonText(
                text = stringResource(Res.string.watch_party_room_title_label),
                style = AvalonTheme.typography.metadata,
                color = AvalonTheme.colors.textSecondary
            )
            AvalonTextField(
                value = state.roomTitleInput,
                onValueChange = actions.onRoomTitleChanged,
                placeholder = defaultTitle,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Режим управления (каноничный сплит-пилл без фиолетовых цветов и эмодзи)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AvalonText(
                text = stringResource(Res.string.watch_party_control_mode_label),
                style = AvalonTheme.typography.metadata,
                color = AvalonTheme.colors.textSecondary
            )

            AvalonSegmentedControl(
                items = listOf(WatchRoomControlMode.HOST_ONLY, WatchRoomControlMode.DEMOCRATIC),
                selectedItem = state.controlMode,
                onItemSelected = { mode -> actions.onControlModeChanged(mode) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { mode ->
                    AvalonIcon(
                        imageVector = if (mode == WatchRoomControlMode.HOST_ONLY) Lucide.Crown else Lucide.Users,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                },
                itemLabel = { mode ->
                    AvalonText(
                        text = when (mode) {
                            WatchRoomControlMode.HOST_ONLY -> stringResource(Res.string.watch_party_control_mode_host)
                            WatchRoomControlMode.DEMOCRATIC -> stringResource(Res.string.watch_party_control_mode_democratic)
                        },
                        style = AvalonTheme.typography.uiLabel,
                        fontSize = 13.sp
                    )
                }
            )
        }

        // Блок выбора и проверки источника
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.watch_party_source_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )

            if (state.selectedSourceId == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AvalonText(
                        text = stringResource(Res.string.watch_party_source_select_hint),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                    AvalonButton(
                        text = if (state.isSelectingSource) {
                            stringResource(Res.string.watch_party_source_close_selector)
                        } else {
                            stringResource(Res.string.watch_party_source_select_hint)
                        },
                        variant = AvalonButtonVariant.Primary,
                        size = AvalonButtonSize.Compact,
                        onClick = { actions.onToggleSelectSource(!state.isSelectingSource) }
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AvalonText(
                            text = state.selectedSourceName ?: stringResource(Res.string.watch_party_source_selected),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        state.selectedSourceType?.let { sType ->
                            AvalonText(
                                text = formatSourceProviderTitle(sType) ?: sType.uppercase(),
                                style = AvalonTheme.typography.monoTech,
                                fontWeight = FontWeight.SemiBold,
                                color = AvalonTheme.colors.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Кнопка или бейдж проверки источника
                        if (state.isSourceVerified) {
                            Row(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF4CAF50).copy(alpha = 0.2f))
                                    .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { actions.onTestSource() }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AvalonIcon(
                                    imageVector = Lucide.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50),
                                    modifier = Modifier.size(14.dp)
                                )
                                AvalonText(
                                    text = stringResource(Res.string.watch_party_source_verified),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF4CAF50)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFFF9800).copy(alpha = 0.2f))
                                    .border(1.dp, Color(0xFFFF9800).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { actions.onTestSource() }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AvalonIcon(
                                    imageVector = Lucide.Play,
                                    contentDescription = null,
                                    tint = Color(0xFFFFB74D),
                                    modifier = Modifier.size(13.dp)
                                )
                                AvalonText(
                                    text = stringResource(Res.string.watch_party_source_test),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFFFB74D)
                                )
                            }
                        }

                        // Кнопка изменить / закрыть селектор
                        AvalonButton(
                            text = if (state.isSelectingSource) {
                                stringResource(Res.string.watch_party_source_close_selector)
                            } else {
                                stringResource(Res.string.watch_party_source_change)
                            },
                            variant = if (state.isSelectingSource) AvalonButtonVariant.Primary else AvalonButtonVariant.Secondary,
                            size = AvalonButtonSize.Compact,
                            onClick = { actions.onToggleSelectSource(!state.isSelectingSource) }
                        )
                    }
                }
            }
        }

        if (state.createError != null) {
            AvalonText(
                text = state.createError,
                fontSize = 12.sp,
                color = Color(0xFFFF5252)
            )
        }

        // Кнопка создания
        val canCreate = state.selectedSourceId != null && !state.isCreatingRoom
        AvalonButton(
            text = stringResource(Res.string.watch_party_btn_submit_create),
            variant = AvalonButtonVariant.Primary,
            size = AvalonButtonSize.Standard,
            enabled = canCreate,
            isLoading = state.isCreatingRoom,
            modifier = Modifier.fillMaxWidth(),
            onClick = actions.onCreateRoom
        )
    }
}
