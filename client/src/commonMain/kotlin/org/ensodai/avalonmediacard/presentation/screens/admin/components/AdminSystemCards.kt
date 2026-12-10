package org.ensodai.avalonmediacard.presentation.screens.admin.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_system_db_label
import avalonmediacard.client.generated.resources.admin_system_metric_feed_cache
import avalonmediacard.client.generated.resources.admin_system_metric_feed_cache_sub
import avalonmediacard.client.generated.resources.admin_system_metric_media_cache
import avalonmediacard.client.generated.resources.admin_system_metric_media_cache_sub
import avalonmediacard.client.generated.resources.admin_system_metric_plugins
import avalonmediacard.client.generated.resources.admin_system_metric_plugins_sub
import avalonmediacard.client.generated.resources.admin_system_metric_tmdb_cache
import avalonmediacard.client.generated.resources.admin_system_metric_tmdb_cache_sub
import avalonmediacard.client.generated.resources.admin_system_metric_users
import avalonmediacard.client.generated.resources.admin_system_metric_users_sub
import avalonmediacard.client.generated.resources.admin_system_metrics_title
import avalonmediacard.client.generated.resources.admin_system_runtime_label
import avalonmediacard.client.generated.resources.admin_system_server_status
import avalonmediacard.client.generated.resources.admin_system_status_label
import avalonmediacard.client.generated.resources.admin_system_uptime_label
import avalonmediacard.client.generated.resources.admin_uptime_days_fmt
import avalonmediacard.client.generated.resources.admin_uptime_hours_fmt
import avalonmediacard.client.generated.resources.admin_uptime_mins_fmt
import avalonmediacard.client.generated.resources.admin_uptime_secs_fmt
import avalonmediacard.client.generated.resources.common_loading
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Puzzle
import com.composables.icons.lucide.Server
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.admin.ServerSystemInfoDto
import org.ensodai.avalonmediacard.core.AppVersion
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val ONLINE_GREEN_HEX = 0xFF10B981
private const val SUBCARD_BG_ALPHA = 0.5f
private const val SUBCARD_BORDER_ALPHA = 0.2f
private const val SUBTITLE_ALPHA = 0.8f
private const val SECONDS_PER_DAY = 86400
private const val SECONDS_PER_HOUR = 3600
private const val SECONDS_PER_MINUTE = 60

@Composable
internal fun AdminServerStatusCard(info: ServerSystemInfoDto?) {
    AdminSystemCardContainer {
        AdminSystemCardHeader(Lucide.Server, stringResource(Res.string.admin_system_server_status))
        val shape = RoundedCornerShape(12.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(AvalonTheme.colors.surface.copy(alpha = SUBCARD_BG_ALPHA))
                .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = SUBCARD_BORDER_ALPHA), shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ServerStatusOnlineRow()
            ServerStatusPrimaryRows(info)
            ServerStatusRuntimeRows(info)
        }
    }
}

@Composable
private fun ServerStatusPrimaryRows(info: ServerSystemInfoDto?) {
    ServerStatusInfoRow(
        label = stringResource(Res.string.admin_system_uptime_label),
        value = info?.let { formatUptime(it.uptimeSeconds) } ?: stringResource(Res.string.common_loading)
    )
    ServerStatusInfoRow(
        label = "Core Version",
        value = info?.coreVersion ?: "Avalon Media Card Core",
        valueColor = AvalonTheme.colors.primary,
        fontWeight = FontWeight.SemiBold
    )
    ServerStatusInfoRow(
        label = "Client Version",
        value = AppVersion.displayVersion,
        valueColor = AvalonTheme.colors.primary,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ServerStatusRuntimeRows(info: ServerSystemInfoDto?) {
    ServerStatusInfoRow(
        label = stringResource(Res.string.admin_system_db_label),
        value = info?.databaseType ?: "SQLite"
    )
    ServerStatusInfoRow(
        label = stringResource(Res.string.admin_system_runtime_label),
        value = if (info != null) "${info.osName} • Java ${info.javaVersion}" else "...",
        valueColor = AvalonTheme.colors.onSurfaceVariant,
        fontWeight = FontWeight.Normal
    )
}

@Composable
private fun ServerStatusOnlineRow() {
    val onlineColor = Color(ONLINE_GREEN_HEX)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.admin_system_status_label),
            fontSize = 14.sp,
            color = AvalonTheme.colors.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(onlineColor))
            AvalonText(text = "Online", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onlineColor)
        }
    }
}

@Composable
private fun ServerStatusInfoRow(
    label: String,
    value: String,
    valueColor: Color = AvalonTheme.colors.onSurface,
    fontWeight: FontWeight = FontWeight.Medium
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(text = label, fontSize = 14.sp, color = AvalonTheme.colors.onSurfaceVariant)
        AvalonText(text = value, fontSize = 13.sp, fontWeight = fontWeight, color = valueColor)
    }
}

@Composable
internal fun AdminMetricsGridCard(info: ServerSystemInfoDto?) {
    AdminSystemCardContainer {
        AdminSystemCardHeader(Lucide.Layers, stringResource(Res.string.admin_system_metrics_title))
        AdminMetricsPrimaryRow(info)
        AdminMetricsSecondaryRow(info)
    }
}

@Composable
private fun AdminMetricsPrimaryRow(info: ServerSystemInfoDto?) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard(
            icon = Lucide.Users,
            title = stringResource(Res.string.admin_system_metric_users),
            value = info?.let { "${it.activeUsersCount} / ${it.totalUsersCount}" } ?: "—",
            subtitle = stringResource(Res.string.admin_system_metric_users_sub),
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            icon = Lucide.Puzzle,
            title = stringResource(Res.string.admin_system_metric_plugins),
            value = info?.loadedPluginsCount?.toString() ?: "—",
            subtitle = stringResource(Res.string.admin_system_metric_plugins_sub),
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            icon = Lucide.Sparkles,
            title = stringResource(Res.string.admin_system_metric_tmdb_cache),
            value = info?.cachedDiscoverQueriesCount?.toString() ?: "—",
            subtitle = stringResource(Res.string.admin_system_metric_tmdb_cache_sub),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AdminMetricsSecondaryRow(info: ServerSystemInfoDto?) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard(
            icon = Lucide.LayoutGrid,
            title = stringResource(Res.string.admin_system_metric_feed_cache),
            value = info?.cachedUserFeedsCount?.toString() ?: "—",
            subtitle = stringResource(Res.string.admin_system_metric_feed_cache_sub),
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            icon = Lucide.Film,
            title = stringResource(Res.string.admin_system_metric_media_cache),
            value = info?.cachedMediaCount?.toString() ?: "—",
            subtitle = stringResource(Res.string.admin_system_metric_media_cache_sub),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(AvalonTheme.colors.surface.copy(alpha = SUBCARD_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = SUBCARD_BORDER_ALPHA), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvalonIcon(icon, null, tint = AvalonTheme.colors.primary, modifier = Modifier.size(18.dp))
            AvalonText(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = AvalonTheme.colors.onSurfaceVariant
            )
        }
        AvalonText(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AvalonTheme.colors.onSurface)
        AvalonText(subtitle, fontSize = 11.sp, color = AvalonTheme.colors.onSurfaceVariant.copy(alpha = SUBTITLE_ALPHA))
    }
}

@Composable
private fun formatUptime(seconds: Long): String {
    val days = seconds / SECONDS_PER_DAY
    val hours = (seconds % SECONDS_PER_DAY) / SECONDS_PER_HOUR
    val mins = (seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val secs = seconds % SECONDS_PER_MINUTE
    return when {
        days > 0 -> stringResource(Res.string.admin_uptime_days_fmt, days, hours, mins)
        hours > 0 -> stringResource(Res.string.admin_uptime_hours_fmt, hours, mins, secs)
        mins > 0 -> stringResource(Res.string.admin_uptime_mins_fmt, mins, secs)
        else -> stringResource(Res.string.admin_uptime_secs_fmt, secs)
    }
}
