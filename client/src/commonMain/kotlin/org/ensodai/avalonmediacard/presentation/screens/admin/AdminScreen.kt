package org.ensodai.avalonmediacard.presentation.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_subtitle
import avalonmediacard.client.generated.resources.admin_title
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Users
import com.composables.icons.lucide.Wrench
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonScrollableTabRow
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminIntegrationsTab
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminSystemTab
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminUsersTab
import org.ensodai.avalonmediacard.presentation.screens.admin.model.AdminTab
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun AdminScreen(
    viewModel: AdminViewModel = koinInject()
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions

    Box(
        modifier = Modifier.fillMaxSize().background(AvalonTheme.colors.bgCanvas),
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
            style = AvalonTheme.typography.pageTitle,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        AvalonText(
            text = stringResource(Res.string.admin_subtitle),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
        Spacer(modifier = Modifier.height(20.dp))
        AvalonScrollableTabRow(
            items = AdminTab.entries,
            selectedItem = selectedTab,
            onItemSelected = onTabSelected,
            leadingIcon = { tab ->
                AvalonIcon(
                    imageVector = adminTabIcon(tab),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            itemLabel = { tab ->
                AvalonText(
                    text = stringResource(tab.titleRes),
                    style = AvalonTheme.typography.uiLabel
                )
            }
        )
    }
}

private fun adminTabIcon(tab: AdminTab): ImageVector = when (tab) {
    AdminTab.USERS -> Lucide.Users
    AdminTab.INTEGRATIONS -> Lucide.Wrench
    AdminTab.SYSTEM -> Lucide.Settings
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
