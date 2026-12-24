package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.presentation.utils.plainTextClipEntry
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_pin_copied
import avalonmediacard.client.generated.resources.watch_party_pin_copy
import avalonmediacard.client.generated.resources.watch_party_pin_label
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val PIN_GROUP_SIZE = 3
private const val PIN_BORDER_ALPHA = 0.4f
private const val COPY_HOVER_SCALE = 1.05f

@Composable
fun WatchPartyPinCard(
    pin: String,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val elevation = AvalonTheme.elevation
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.container)
            .background(colors.bgElevated)
            .border(elevation.borderWidth, colors.borderFocus.copy(alpha = PIN_BORDER_ALPHA), shapes.container)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        PinCardLabelAndCode(pin = pin)
        PinCopyButton(
            copied = copied,
            onCopy = {
                scope.launch {
                    clipboard.setClipEntry(plainTextClipEntry(pin))
                    copied = true
                }
            }
        )
    }
}

@Composable
private fun PinCardLabelAndCode(pin: String) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
    Column {
        AvalonText(
            text = stringResource(Res.string.watch_party_pin_label).uppercase(),
            style = typography.microCaption,
            color = colors.textSecondary
        )
        AvalonText(
            text = "${pin.take(PIN_GROUP_SIZE)} ${pin.takeLast(PIN_GROUP_SIZE)}",
            style = typography.kpiTile,
            color = colors.accentPrimary
        )
    }
}

@Composable
private fun PinCopyButton(copied: Boolean, onCopy: () -> Unit) {
    val colors = AvalonTheme.colors
    val copyBtnShape = AvalonTheme.shapes.control
    val labelRes = if (copied) Res.string.watch_party_pin_copied else Res.string.watch_party_pin_copy

    Row(
        modifier = Modifier
            .height(38.dp)
            .tvAndWebHoverEffect(
                scaleTarget = COPY_HOVER_SCALE,
                shape = copyBtnShape,
                activeBorderColor = colors.borderFocus,
                onClick = onCopy
            )
            .background(colors.bgSurface, copyBtnShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AvalonIcon(
            imageVector = if (copied) Lucide.Check else Lucide.Copy,
            contentDescription = null,
            tint = if (copied) colors.statusLive else colors.textPrimary,
            modifier = Modifier.size(14.dp)
        )
        AvalonText(
            text = stringResource(labelRes),
            style = AvalonTheme.typography.uiLabel,
            color = colors.textPrimary
        )
    }
}

