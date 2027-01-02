package org.ensodai.avalonmediacard.presentation.screens.player.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_osd_audio_fmt
import avalonmediacard.client.generated.resources.player_osd_subtitles_fmt
import avalonmediacard.client.generated.resources.player_osd_subtitles_off
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.VolumeX
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerOsdKind
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerOsdToast
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val OSD_TOAST_DURATION_MS = 2200L

@Composable
internal fun BoxScope.PlayerOsdToastOverlay(toast: PlayerOsdToast?) {
    var visibleToast by remember { mutableStateOf<PlayerOsdToast?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(toast?.id) {
        if (toast == null) {
            isVisible = false
            return@LaunchedEffect
        }
        visibleToast = toast
        isVisible = true
        delay(OSD_TOAST_DURATION_MS.milliseconds)
        isVisible = false
    }

    val active = visibleToast
    AnimatedVisibility(
        visible = isVisible && active != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 76.dp)
    ) {
        if (active != null) {
            PlayerOsdToastChip(active)
        }
    }
}

@Composable
private fun PlayerOsdToastChip(toast: PlayerOsdToast) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val icon = when (toast.kind) {
        PlayerOsdKind.AUDIO -> Lucide.Languages
        PlayerOsdKind.SUBTITLE -> Lucide.Captions
        PlayerOsdKind.SUBTITLE_OFF -> Lucide.VolumeX
    }
    val text = when (toast.kind) {
        PlayerOsdKind.AUDIO -> stringResource(Res.string.player_osd_audio_fmt, toast.label)
        PlayerOsdKind.SUBTITLE -> stringResource(Res.string.player_osd_subtitles_fmt, toast.label)
        PlayerOsdKind.SUBTITLE_OFF -> stringResource(Res.string.player_osd_subtitles_off)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .background(colors.bgOverlay, shapes.control)
            .border(1.dp, colors.borderStrong, shapes.control)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentPrimary,
            modifier = Modifier.size(18.dp)
        )
        AvalonText(
            text = text,
            color = colors.textPrimary,
            style = AvalonTheme.typography.labelLarge
        )
    }
}
