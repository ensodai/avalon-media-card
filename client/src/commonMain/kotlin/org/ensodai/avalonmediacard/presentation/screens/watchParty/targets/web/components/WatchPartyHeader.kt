package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.presentation.utils.plainTextClipEntry
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.common_previous
import avalonmediacard.client.generated.resources.watch_party_step_setup
import avalonmediacard.client.generated.resources.watch_party_title
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Users
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.jetbrains.compose.resources.stringResource

private const val PIN_LENGTH = 6
private const val PIN_GROUP_SIZE = 3

@Composable
fun WatchPartyHeader(
    mediaTitle: String,
    step: WatchPartyStep,
    onBack: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    roomTitle: String = "",
    isHost: Boolean = false,
    joinPin: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (step == WatchPartyStep.LOBBY) {
            AvalonText(
                text = roomTitle.ifBlank { mediaTitle },
                style = AvalonTheme.typography.titleLarge,
                color = AvalonTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        } else {
            HeaderNonLobbyLeading(step = step, mediaTitle = mediaTitle, roomTitle = roomTitle, onBack = onBack)
        }
        HeaderRightControls(
            showPin = step == WatchPartyStep.LOBBY && isHost && !joinPin.isNullOrBlank(),
            joinPin = joinPin.orEmpty(),
            onClose = onClose
        )
    }
}

@Composable
private fun HeaderNonLobbyLeading(
    step: WatchPartyStep,
    mediaTitle: String,
    roomTitle: String,
    onBack: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (step == WatchPartyStep.SETUP) {
            AvalonIconButton(
                onClick = onBack,
                contentDescription = stringResource(Res.string.common_previous),
                variant = AvalonButtonVariant.Secondary,
                size = AvalonButtonSize.Compact
            ) {
                AvalonIcon(imageVector = Lucide.ArrowLeft, contentDescription = null)
            }
        } else {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(AvalonTheme.colors.bgElevated),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.Users,
                    contentDescription = null,
                    tint = AvalonTheme.colors.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HeaderTitles(step = step, mediaTitle = mediaTitle, roomTitle = roomTitle)
    }
}

@Composable
private fun HeaderTitles(step: WatchPartyStep, mediaTitle: String, roomTitle: String) {
    Column {
        AvalonText(
            text = when (step) {
                WatchPartyStep.ENTRY -> stringResource(Res.string.watch_party_title)
                WatchPartyStep.SETUP -> stringResource(Res.string.watch_party_step_setup)
                WatchPartyStep.LOBBY -> roomTitle.ifBlank { mediaTitle }
            },
            style = AvalonTheme.typography.titleLarge,
            color = AvalonTheme.colors.textPrimary
        )
        if (mediaTitle.isNotBlank()) {
            AvalonText(
                text = mediaTitle,
                style = AvalonTheme.typography.metadata,
                color = AvalonTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeaderRightControls(showPin: Boolean, joinPin: String, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showPin) {
            HeaderPinCopyButton(joinPin = joinPin)
        }
        AvalonIconButton(
            onClick = onClose,
            contentDescription = stringResource(Res.string.common_close),
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(imageVector = Lucide.X, contentDescription = null)
        }
    }
}

@Composable
private fun HeaderPinCopyButton(joinPin: String) {
    val colors = AvalonTheme.colors
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val formattedPin = if (joinPin.length == PIN_LENGTH) {
        "${joinPin.take(PIN_GROUP_SIZE)} ${joinPin.takeLast(PIN_GROUP_SIZE)}"
    } else {
        joinPin
    }
    AvalonButton(
        text = "PIN $formattedPin",
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Compact,
        trailingIcon = {
            AvalonIcon(
                imageVector = if (copied) Lucide.Check else Lucide.Copy,
                contentDescription = null,
                tint = if (copied) colors.statusLive else colors.textSecondary,
                modifier = Modifier.size(13.dp)
            )
        },
        onClick = {
            scope.launch {
                clipboard.setClipEntry(plainTextClipEntry(joinPin))
                copied = true
            }
        }
    )
}

