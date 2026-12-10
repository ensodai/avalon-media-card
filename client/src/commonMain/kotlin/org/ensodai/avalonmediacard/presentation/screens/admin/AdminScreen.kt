package org.ensodai.avalonmediacard.presentation.screens.admin

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_subtitle
import avalonmediacard.client.generated.resources.admin_title
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Users
import com.composables.icons.lucide.Wrench
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminIntegrationsTab
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminSystemTab
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminUsersTab
import org.ensodai.avalonmediacard.presentation.screens.admin.model.AdminTab
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val INACTIVE_TAB_BG_ALPHA = 0.3f
private const val INACTIVE_TAB_BORDER_ALPHA = 0.3f

@Composable
fun AdminScreen(
    viewModel: AdminViewModel = koinInject()
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions

    Box(
        modifier = Modifier.fillMaxSize().background(AvalonTheme.colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().widthIn(max = 1100.dp).fillMaxWidth()
        ) {
            AdminHeaderAndTabs(
                selectedTab = state.selectedTab,
                onTabSelected = actions.onTabSelected
            )
            AdminTabContent(
                state = state,
                actions = actions,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}

@Composable
private fun AdminHeaderAndTabs(
    selectedTab: AdminTab,
    onTabSelected: (AdminTab) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.admin_title),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        AvalonText(
            text = stringResource(Res.string.admin_subtitle),
            fontSize = 14.sp,
            color = AvalonTheme.colors.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminTab.entries.forEach { tab ->
                AdminTabPill(
                    tab = tab,
                    isSelected = selectedTab == tab,
                    onClick = { onTabSelected(tab) }
                )
            }
        }
    }
}

private fun adminTabIcon(tab: AdminTab): ImageVector = when (tab) {
    AdminTab.USERS -> Lucide.Users
    AdminTab.INTEGRATIONS -> Lucide.Wrench
    AdminTab.SYSTEM -> Lucide.Settings
}

@Composable
private fun AdminTabPill(tab: AdminTab, isSelected: Boolean, onClick: () -> Unit) {
    val inactiveBg = AvalonTheme.colors.surfaceVariant.copy(alpha = INACTIVE_TAB_BG_ALPHA)
    val inactiveBorder = AvalonTheme.colors.outlineVariant.copy(alpha = INACTIVE_TAB_BORDER_ALPHA)
    val containerColor by animateColorAsState(if (isSelected) AvalonTheme.colors.primary else inactiveBg)
    val contentColor by animateColorAsState(
        if (isSelected) AvalonTheme.colors.onPrimary else AvalonTheme.colors.onSurfaceVariant
    )
    val borderColor = if (isSelected) Color.Transparent else inactiveBorder
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .height(44.dp)
            .tvAndWebHoverEffect(
                shape = shape,
                clickEnabled = true,
                onClick = onClick,
                activeBorderColor = Color.White,
                activeBorderWidth = 1.5.dp
            )
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvalonIcon(adminTabIcon(tab), contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
        AvalonText(
            text = stringResource(tab.titleRes),
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor
        )
    }
}

@Composable
private fun AdminTabContent(
    state: AdminViewState,
    actions: AdminActions,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        when (state.selectedTab) {
            AdminTab.USERS -> AdminUsersTab(state, actions)
            AdminTab.INTEGRATIONS -> AdminIntegrationsTab(state, actions)
            AdminTab.SYSTEM -> AdminSystemTab(state, actions)
        }
    }
}
