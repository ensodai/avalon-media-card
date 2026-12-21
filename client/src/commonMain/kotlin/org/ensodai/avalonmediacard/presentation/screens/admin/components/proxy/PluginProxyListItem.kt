package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val SELECTED_BG_ALPHA = 0.12f
private const val DEFAULT_BG_ALPHA = 0.4f
private const val BADGE_BG_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.35f
private const val INACTIVE_DOT_ALPHA = 0.5f
private const val HOST_ALPHA = 0.85f

@Composable
fun PluginProxyListItem(
    plugin: PluginProxySettingDto,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.media
    val borderColor = if (isSelected) colors.accentPrimary else colors.borderSubtle
    val bgColor = if (isSelected) {
        colors.accentPrimary.copy(alpha = SELECTED_BG_ALPHA)
    } else {
        colors.bgElevated.copy(alpha = DEFAULT_BG_ALPHA)
    }

    AvalonSurface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PluginProxyItemHeader(plugin)
            PluginProxyItemFooter(plugin)
        }
    }
}

@Composable
private fun PluginProxyItemHeader(plugin: PluginProxySettingDto) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = plugin.pluginName,
            style = AvalonTheme.typography.uiLabel,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
        )
        if (plugin.isEnabled) {
            PluginProxyTypeBadge(plugin.type.name)
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(AvalonTheme.shapes.circle)
                    .background(colors.borderStrong.copy(alpha = INACTIVE_DOT_ALPHA))
            )
        }
    }
}

@Composable
private fun PluginProxyTypeBadge(typeName: String) {
    val greenColor = AvalonTheme.colors.statusLive
    val badgeShape = AvalonTheme.shapes.micro
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(badgeShape)
            .background(greenColor.copy(alpha = BADGE_BG_ALPHA))
            .border(1.dp, greenColor.copy(alpha = BADGE_BORDER_ALPHA), badgeShape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(greenColor))
        AvalonText(
            text = typeName,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Bold,
            color = greenColor
        )
    }
}

@Composable
private fun PluginProxyItemFooter(plugin: PluginProxySettingDto) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = "ID: ${plugin.pluginId.value} • v${plugin.pluginVersion}",
            style = AvalonTheme.typography.microCaption,
            color = colors.textMuted
        )
        if (plugin.isEnabled && plugin.host.isNotBlank()) {
            AvalonText(
                text = "${plugin.host}:${plugin.port}",
                style = AvalonTheme.typography.microCaption,
                color = colors.statusLive.copy(alpha = HOST_ALPHA),
                fontWeight = FontWeight.Medium
            )
        }
    }
}
