package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect

private const val ACTIVE_GREEN_HEX = 0xFF10B981
private const val ITEM_HOVER_SCALE = 1.02f
private const val SELECTED_BG_ALPHA = 0.12f
private const val DEFAULT_BG_ALPHA = 0.2f
private const val BORDER_ALPHA = 0.25f
private const val BADGE_BG_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.35f
private const val INACTIVE_DOT_ALPHA = 0.5f
private const val SUBTITLE_ALPHA = 0.8f
private const val HOST_ALPHA = 0.85f

@Composable
fun PluginProxyListItem(
    plugin: PluginProxySettingDto,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val defaultBorder = AvalonTheme.colors.outlineVariant.copy(alpha = BORDER_ALPHA)
    val borderColor by animateColorAsState(if (isSelected) AvalonTheme.colors.primary else defaultBorder)
    val selectedBg = AvalonTheme.colors.primary.copy(alpha = SELECTED_BG_ALPHA)
    val defaultBg = AvalonTheme.colors.surfaceVariant.copy(alpha = DEFAULT_BG_ALPHA)
    val bgColor by animateColorAsState(if (isSelected) selectedBg else defaultBg)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .tvAndWebHoverEffect(
                scaleTarget = ITEM_HOVER_SCALE,
                shape = shape,
                clickEnabled = true,
                onClick = onClick,
                activeBorderColor = Color.White,
                activeBorderWidth = 1.5.dp
            )
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PluginProxyItemHeader(plugin)
        PluginProxyItemFooter(plugin)
    }
}

@Composable
private fun PluginProxyItemHeader(plugin: PluginProxySettingDto) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = plugin.pluginName,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onSurface,
            modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
        )
        if (plugin.isEnabled) {
            PluginProxyTypeBadge(plugin.type.name)
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.outlineVariant.copy(alpha = INACTIVE_DOT_ALPHA))
            )
        }
    }
}

@Composable
private fun PluginProxyTypeBadge(typeName: String) {
    val greenColor = Color(ACTIVE_GREEN_HEX)
    val badgeShape = RoundedCornerShape(6.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(badgeShape)
            .background(greenColor.copy(alpha = BADGE_BG_ALPHA))
            .border(1.dp, greenColor.copy(alpha = BADGE_BORDER_ALPHA), badgeShape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(greenColor))
        AvalonText(text = typeName, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = greenColor)
    }
}

@Composable
private fun PluginProxyItemFooter(plugin: PluginProxySettingDto) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = "ID: ${plugin.pluginId.value} • v${plugin.pluginVersion}",
            fontSize = 11.sp,
            color = AvalonTheme.colors.onSurfaceVariant.copy(alpha = SUBTITLE_ALPHA)
        )
        if (plugin.isEnabled && plugin.host.isNotBlank()) {
            AvalonText(
                text = "${plugin.host}:${plugin.port}",
                fontSize = 11.sp,
                color = Color(ACTIVE_GREEN_HEX).copy(alpha = HOST_ALPHA),
                fontWeight = FontWeight.Medium
            )
        }
    }
}
