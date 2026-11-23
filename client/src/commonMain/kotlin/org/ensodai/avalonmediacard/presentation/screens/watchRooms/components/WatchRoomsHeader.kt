package org.ensodai.avalonmediacard.presentation.screens.watchRooms.components

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.KeyRound
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

@Composable
fun WatchRoomsHeader(
    onJoinByPin: () -> Unit,
    modifier: Modifier = Modifier,
    buttonFocusRequester: FocusRequester? = null,
    titleFontSize: TextUnit = 28.sp,
    subtitleFontSize: TextUnit = 14.sp
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AvalonText(
                text = stringResource(Res.string.watch_rooms_title),
                style = AvalonTheme.typography.pageTitle,
                fontSize = titleFontSize,
                fontWeight = FontWeight.SemiBold,
                color = AvalonTheme.colors.textPrimary
            )
            AvalonText(
                text = stringResource(Res.string.watch_rooms_subtitle),
                style = AvalonTheme.typography.metadata,
                fontSize = subtitleFontSize,
                color = AvalonTheme.colors.textSecondary
            )
        }

        // Кнопка: Войти по коду
        Box(
            modifier = Modifier
                .then(if (buttonFocusRequester != null) Modifier.focusRequester(buttonFocusRequester) else Modifier)
                .height(38.dp)
                .background(AvalonTheme.colors.bgElevated, AvalonTheme.shapes.control)
                .tvAndWebHoverEffect(
                    scaleTarget = 1.03f,
                    webHoverScale = 1.0f,
                    shape = AvalonTheme.shapes.control,
                    defaultBorderWidth = 1.dp,
                    defaultBorderColor = AvalonTheme.colors.borderSubtle,
                    webHoverBorderWidth = 1.dp,
                    webHoverBorderColor = AvalonTheme.colors.borderStrong,
                    activeBorderWidth = 2.dp,
                    activeBorderColor = AvalonTheme.colors.accentPrimary,
                    onClick = onJoinByPin
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvalonIcon(
                    imageVector = Lucide.KeyRound,
                    contentDescription = null,
                    tint = AvalonTheme.colors.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                AvalonText(
                    text = stringResource(Res.string.watch_rooms_btn_connect),
                    style = AvalonTheme.typography.uiLabel,
                    fontWeight = FontWeight.Medium,
                    color = AvalonTheme.colors.textPrimary
                )
            }
        }
    }
}
