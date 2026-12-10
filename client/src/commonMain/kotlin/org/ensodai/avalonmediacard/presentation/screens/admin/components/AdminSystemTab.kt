package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_manage
import avalonmediacard.client.generated.resources.admin_plugin_proxy_subtitle
import avalonmediacard.client.generated.resources.admin_plugin_proxy_title
import avalonmediacard.client.generated.resources.admin_system_btn_flush_feed
import avalonmediacard.client.generated.resources.admin_system_btn_flush_media
import avalonmediacard.client.generated.resources.admin_system_btn_flush_tmdb
import avalonmediacard.client.generated.resources.admin_system_btn_refresh
import avalonmediacard.client.generated.resources.admin_system_btn_reload_plugins
import avalonmediacard.client.generated.resources.admin_system_maintenance_desc
import avalonmediacard.client.generated.resources.admin_system_maintenance_title
import avalonmediacard.client.generated.resources.admin_system_subtitle
import avalonmediacard.client.generated.resources.admin_system_title
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonButton
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val CARD_BG_ALPHA = 0.2f
private const val CARD_BORDER_ALPHA = 0.3f
private const val REFRESH_BG_ALPHA = 0.6f
private const val ACTION_MSG_BG_ALPHA = 0.1f
private const val ACTION_MSG_BORDER_ALPHA = 0.3f

@Composable
fun AdminSystemTab(
    state: AdminViewState,
    actions: AdminActions
) {
    LaunchedEffect(Unit) {
        actions.loadSystemInfo()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        AdminSystemBanner(isLoading = state.isSystemLoading, onRefresh = actions.loadSystemInfo)
        AdminServerStatusCard(info = state.systemInfo)
        AdminMetricsGridCard(info = state.systemInfo)
        AdminMaintenanceCard(state = state, actions = actions)
        AdminPluginProxiesCard(onManageClick = actions.onOpenPluginProxiesDialog)
        Spacer(modifier = Modifier.height(16.dp))
    }

    PluginProxyDialog(state = state, actions = actions)
}

@Composable
private fun AdminSystemBanner(isLoading: Boolean, onRefresh: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = CARD_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA), shape)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            AvalonText(
                text = stringResource(Res.string.admin_system_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            AvalonText(
                text = stringResource(Res.string.admin_system_subtitle),
                fontSize = 13.sp,
                color = AvalonTheme.colors.onSurfaceVariant
            )
        }
        RefreshSystemButton(isLoading = isLoading, onClick = onRefresh)
    }
}

@Composable
private fun RefreshSystemButton(isLoading: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(AvalonTheme.colors.surface.copy(alpha = REFRESH_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA), shape)
            .tvAndWebHoverEffect(shape = shape)
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = AvalonTheme.colors.primary
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AvalonIcon(
                    imageVector = Lucide.RefreshCw,
                    contentDescription = stringResource(Res.string.admin_system_btn_refresh),
                    tint = AvalonTheme.colors.primary,
                    modifier = Modifier.size(16.dp)
                )
                AvalonText(
                    text = stringResource(Res.string.admin_system_btn_refresh),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = AvalonTheme.colors.onSurface
                )
            }
        }
    }
}

@Composable
private fun AdminMaintenanceCard(state: AdminViewState, actions: AdminActions) {
    AdminSystemCardContainer {
        AdminSystemCardHeader(Lucide.HardDrive, stringResource(Res.string.admin_system_maintenance_title))
        AvalonText(
            text = stringResource(Res.string.admin_system_maintenance_desc),
            fontSize = 13.sp,
            color = AvalonTheme.colors.onSurfaceVariant
        )
        state.systemActionMessage?.let { SystemActionMessageBanner(it) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AvalonButton(
                text = stringResource(Res.string.admin_system_btn_flush_tmdb),
                onClick = { actions.onClearDiscoverCache() },
                modifier = Modifier.weight(1f)
            )
            AvalonButton(
                text = stringResource(Res.string.admin_system_btn_flush_feed),
                onClick = { actions.onClearFeedCache() },
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AvalonButton(
                text = stringResource(Res.string.admin_system_btn_flush_media),
                onClick = { actions.onClearMediaCache() },
                modifier = Modifier.weight(1f)
            )
            AvalonButton(
                text = stringResource(Res.string.admin_system_btn_reload_plugins),
                onClick = { actions.onReloadPlugins() },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SystemActionMessageBanner(message: String) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.primary.copy(alpha = ACTION_MSG_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.primary.copy(alpha = ACTION_MSG_BORDER_ALPHA), shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AvalonIcon(Lucide.Check, null, tint = AvalonTheme.colors.primary, modifier = Modifier.size(18.dp))
        AvalonText(message, color = AvalonTheme.colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AdminPluginProxiesCard(onManageClick: () -> Unit) {
    AdminSystemCardContainer {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvalonIcon(Lucide.Globe, null, tint = AvalonTheme.colors.primary, modifier = Modifier.size(24.dp))
                Column {
                    AvalonText(
                        text = stringResource(Res.string.admin_plugin_proxy_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AvalonTheme.colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    AvalonText(
                        text = stringResource(Res.string.admin_plugin_proxy_subtitle),
                        fontSize = 13.sp,
                        color = AvalonTheme.colors.onSurfaceVariant
                    )
                }
            }
            AvalonButton(text = stringResource(Res.string.admin_plugin_proxy_btn_manage), onClick = onManageClick)
        }
    }
}

@Composable
internal fun AdminSystemCardContainer(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = CARD_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA), shape)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
internal fun AdminSystemCardHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AvalonIcon(icon, null, tint = AvalonTheme.colors.primary, modifier = Modifier.size(24.dp))
        AvalonText(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AvalonTheme.colors.onSurface)
    }
}
