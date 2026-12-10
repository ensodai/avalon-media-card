package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.update_banner_btn_update
import avalonmediacard.client.generated.resources.update_banner_click_to_apply
import avalonmediacard.client.generated.resources.update_banner_title
import avalonmediacard.client.generated.resources.update_banner_version_ready
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.core.AppUpdateManager
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val BANNER_OUTER_PADDING_DP = 16
private const val BANNER_CORNER_DP = 16
private const val BORDER_ALPHA = 0.5f
private const val SURFACE_ALPHA = 0.95f
private const val ICON_BG_ALPHA = 0.2f
private const val ROW_PADDING_H_DP = 16
private const val ROW_PADDING_V_DP = 12
private const val ROW_SPACING_DP = 14
private const val ICON_BOX_SIZE_DP = 36
private const val ICON_SIZE_DP = 20
private const val TITLE_FONT_SP = 14
private const val SUBTITLE_FONT_SP = 12
private const val ACTION_SPACER_DP = 8
private const val BUTTON_CORNER_DP = 10
private const val BUTTON_PADDING_H_DP = 16
private const val BUTTON_PADDING_V_DP = 8
private const val BUTTON_ICON_SIZE_DP = 16
private const val BUTTON_TEXT_SPACER_DP = 6
private const val BUTTON_TEXT_SP = 13
private const val CLOSE_BUTTON_SIZE_DP = 28
private const val CLOSE_ICON_SIZE_DP = 18

@Composable
fun UpdateBannerOverlay(
    updateManager: AppUpdateManager,
    modifier: Modifier = Modifier
) {
    val isUpdateAvailable by updateManager.isUpdateAvailable.collectAsState()
    val versionName by updateManager.newVersionName.collectAsState()

    AnimatedVisibility(
        visible = isUpdateAvailable,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = BANNER_OUTER_PADDING_DP.dp,
                    start = BANNER_OUTER_PADDING_DP.dp,
                    end = BANNER_OUTER_PADDING_DP.dp
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            UpdateBannerSurface(
                versionName = versionName,
                onApplyUpdate = { updateManager.applyUpdate() },
                onDismissUpdate = { updateManager.dismissUpdate() }
            )
        }
    }
}

@Composable
private fun UpdateBannerSurface(
    versionName: String?,
    onApplyUpdate: () -> Unit,
    onDismissUpdate: () -> Unit
) {
    val surfaceShape = RoundedCornerShape(BANNER_CORNER_DP.dp)
    AvalonSurface(
        modifier = Modifier
            .clip(surfaceShape)
            .border(1.dp, AvalonTheme.colors.primary.copy(alpha = BORDER_ALPHA), surfaceShape),
        color = AvalonTheme.colors.surface.copy(alpha = SURFACE_ALPHA)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ROW_PADDING_H_DP.dp, vertical = ROW_PADDING_V_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ROW_SPACING_DP.dp)
        ) {
            UpdateBannerIcon()
            UpdateBannerInfoText(versionName = versionName)
            Spacer(modifier = Modifier.width(ACTION_SPACER_DP.dp))
            UpdateBannerApplyButton(onClick = onApplyUpdate)
            AvalonIconButton(
                onClick = onDismissUpdate,
                modifier = Modifier.size(CLOSE_BUTTON_SIZE_DP.dp)
            ) {
                AvalonIcon(
                    imageVector = Lucide.X,
                    contentDescription = stringResource(Res.string.common_close),
                    modifier = Modifier.size(CLOSE_ICON_SIZE_DP.dp),
                    tint = AvalonTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UpdateBannerIcon() {
    Box(
        modifier = Modifier
            .size(ICON_BOX_SIZE_DP.dp)
            .clip(CircleShape)
            .background(AvalonTheme.colors.primary.copy(alpha = ICON_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Sparkles,
            contentDescription = null,
            modifier = Modifier.size(ICON_SIZE_DP.dp),
            tint = AvalonTheme.colors.primary
        )
    }
}

@Composable
private fun UpdateBannerInfoText(versionName: String?) {
    val subtitle = if (!versionName.isNullOrBlank()) {
        stringResource(Res.string.update_banner_version_ready, versionName)
    } else {
        stringResource(Res.string.update_banner_click_to_apply)
    }
    Column {
        AvalonText(
            text = stringResource(Res.string.update_banner_title),
            fontSize = TITLE_FONT_SP.sp,
            fontWeight = FontWeight.SemiBold,
            color = AvalonTheme.colors.onSurface
        )
        AvalonText(
            text = subtitle,
            fontSize = SUBTITLE_FONT_SP.sp,
            color = AvalonTheme.colors.onSurfaceVariant
        )
    }
}

@Composable
private fun UpdateBannerApplyButton(onClick: () -> Unit) {
    AvalonButton(
        onClick = onClick,
        shape = RoundedCornerShape(BUTTON_CORNER_DP.dp),
        contentPadding = PaddingValues(horizontal = BUTTON_PADDING_H_DP.dp, vertical = BUTTON_PADDING_V_DP.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.RefreshCw,
            contentDescription = null,
            modifier = Modifier.size(BUTTON_ICON_SIZE_DP.dp)
        )
        Spacer(modifier = Modifier.width(BUTTON_TEXT_SPACER_DP.dp))
        AvalonText(text = stringResource(Res.string.update_banner_btn_update), fontSize = BUTTON_TEXT_SP.sp)
    }
}
