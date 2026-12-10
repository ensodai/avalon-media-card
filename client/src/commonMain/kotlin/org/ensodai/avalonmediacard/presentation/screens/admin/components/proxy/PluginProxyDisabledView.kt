package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_disable
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_saving
import avalonmediacard.client.generated.resources.admin_plugin_proxy_disabled_desc
import avalonmediacard.client.generated.resources.admin_plugin_proxy_disabled_title
import avalonmediacard.client.generated.resources.admin_plugin_proxy_pending_disable_desc
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldAlert
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonDefaults
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DANGER_BG_ALPHA = 0.15f
private const val DIRECT_BG_ALPHA = 0.5f
private const val DIRECT_ICON_ALPHA = 0.7f

@Composable
fun PluginProxyDisabledView(
    selectedPlugin: PluginProxySettingDto,
    isSaving: Boolean,
    onDisableAndSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedPlugin.isEnabled) {
        PendingDisableProxyView(isSaving = isSaving, onDisableAndSave = onDisableAndSave, modifier = modifier)
    } else {
        AlreadyDisabledProxyView(modifier = modifier)
    }
}

@Composable
private fun PendingDisableProxyView(
    isSaving: Boolean,
    onDisableAndSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val dangerColor = colors.statusDanger
    val buttonLabelRes = if (isSaving) {
        Res.string.admin_plugin_proxy_btn_saving
    } else {
        Res.string.admin_plugin_proxy_btn_disable
    }
    val dangerColors = AvalonButtonDefaults.colors(AvalonButtonVariant.Primary).copy(
        surface = AvalonSurfaceColors(dangerColor, dangerColor, dangerColor),
        contentColor = colors.onAccentPrimary,
        iconColor = colors.onAccentPrimary
    )
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        DisabledProxyDescription(
            icon = Lucide.ShieldAlert,
            bgColor = dangerColor.copy(alpha = DANGER_BG_ALPHA),
            tintColor = dangerColor,
            descriptionRes = Res.string.admin_plugin_proxy_pending_disable_desc
        )
        Spacer(modifier = Modifier.height(20.dp))
        AvalonButton(
            text = stringResource(buttonLabelRes),
            onClick = onDisableAndSave,
            variant = AvalonButtonVariant.Primary,
            isLoading = isSaving,
            colors = dangerColors
        )
    }
}

@Composable
private fun AlreadyDisabledProxyView(modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        DisabledProxyDescription(
            icon = Lucide.Globe,
            bgColor = colors.bgElevated.copy(alpha = DIRECT_BG_ALPHA),
            tintColor = colors.textSecondary.copy(alpha = DIRECT_ICON_ALPHA),
            descriptionRes = Res.string.admin_plugin_proxy_disabled_desc
        )
    }
}

@Composable
private fun DisabledProxyDescription(
    icon: ImageVector,
    bgColor: Color,
    tintColor: Color,
    descriptionRes: StringResource
) {
    val colors = AvalonTheme.colors
    DisabledProxyIconBadge(icon = icon, bgColor = bgColor, tintColor = tintColor)
    Spacer(modifier = Modifier.height(12.dp))
    AvalonText(
        text = stringResource(Res.string.admin_plugin_proxy_disabled_title),
        style = AvalonTheme.typography.cardTitle,
        fontWeight = FontWeight.Bold,
        color = colors.textPrimary
    )
    Spacer(modifier = Modifier.height(4.dp))
    AvalonText(
        text = stringResource(descriptionRes),
        style = AvalonTheme.typography.metadata,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun DisabledProxyIconBadge(icon: ImageVector, bgColor: Color, tintColor: Color) {
    Box(
        modifier = Modifier.size(48.dp).clip(AvalonTheme.shapes.circle).background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(imageVector = icon, contentDescription = null, tint = tintColor, modifier = Modifier.size(24.dp))
    }
}
