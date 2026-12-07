package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun WatchPartyLobbyBottomBar(
    isHost: Boolean,
    isStartingPlayback: Boolean,
    readyCount: Int,
    totalCount: Int,
    onStartPlayback: () -> Unit,
    onLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val typography = AvalonTheme.typography

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Кнопка "Покинуть"
        AvalonButton(
            text = stringResource(Res.string.watch_party_btn_leave),
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Standard,
            onClick = onLeaveRoom
        )

        // Главная кнопка старта для хоста
        if (isHost) {
            val startText = if (totalCount > 0) {
                "${stringResource(Res.string.watch_party_btn_start_playback)} ($readyCount/$totalCount)"
            } else {
                stringResource(Res.string.watch_party_btn_start_playback)
            }
            AvalonButton(
                text = startText,
                variant = AvalonButtonVariant.Primary,
                size = AvalonButtonSize.Standard,
                isLoading = isStartingPlayback,
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    AvalonIcon(
                        imageVector = Lucide.Play,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = onStartPlayback
            )
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(shapes.control)
                    .background(colors.bgElevated),
                contentAlignment = Alignment.Center
            ) {
                AvalonText(
                    text = if (totalCount > 0) {
                        "${stringResource(Res.string.watch_party_waiting_host)} ($readyCount/$totalCount)"
                    } else {
                        stringResource(Res.string.watch_party_waiting_host)
                    },
                    style = typography.uiLabel,
                    color = colors.textSecondary
                )
            }
        }
    }
}
