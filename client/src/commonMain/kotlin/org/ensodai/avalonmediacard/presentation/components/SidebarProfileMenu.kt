package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.nav_admin_panel
import avalonmediacard.client.generated.resources.nav_external_integrations
import avalonmediacard.client.generated.resources.nav_logout
import avalonmediacard.client.generated.resources.nav_profile
import avalonmediacard.client.generated.resources.nav_settings
import avalonmediacard.client.generated.resources.nav_upload_plugin
import com.composables.icons.lucide.LogOut
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Wrench
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.data.selectAndUploadPlugin
import org.ensodai.avalonmediacard.designsystem.components.AvalonPopupAnchorSide
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSideAnchorPopupPositionProvider
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerEffect
import org.jetbrains.compose.resources.stringResource

private data class ProfileMenuEntry(
    val title: String,
    val icon: ImageVector,
    val isDanger: Boolean = false,
    val onClick: () -> Unit
)

@Composable
internal fun SidebarProfileSection(
    isExpanded: Boolean,
    isFocusable: Boolean,
    isMenuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    userRole: UserRole?,
    focusManager: FocusManager,
    onSettingsClick: (() -> Unit)?,
    onIntegrationsClick: (() -> Unit)?,
    onAdminClick: (() -> Unit)?,
    onUploadFinished: (Boolean, String) -> Unit,
    onLogout: (() -> Unit)?
) {
    val isTv = LocalDeviceTarget.current.isTv
    val entries = buildProfileMenuEntries(
        userRole = userRole,
        includeLogout = !isTv || onLogout != null,
        onDismiss = { onMenuExpandedChange(false) },
        focusManager = focusManager,
        onSettingsClick = onSettingsClick,
        onIntegrationsClick = onIntegrationsClick,
        onAdminClick = onAdminClick,
        onUploadFinished = onUploadFinished,
        onLogout = onLogout
    )

    Box {
        SidebarActionItem(
            title = stringResource(Res.string.nav_profile),
            icon = Lucide.User,
            isExpanded = isExpanded,
            isFocusable = isFocusable,
            onClick = { onMenuExpandedChange(true) }
        )
        if (!isTv) {
            SidebarProfileDropdown(
                expanded = isMenuExpanded,
                entries = entries,
                onDismiss = { onMenuExpandedChange(false) }
            )
        } else if (isMenuExpanded) {
            SidebarProfileTvDrawer(
                entries = entries,
                onDismiss = { onMenuExpandedChange(false) }
            )
        }
    }
}

@Composable
private fun SidebarProfileDropdown(
    expanded: Boolean,
    entries: List<ProfileMenuEntry>,
    onDismiss: () -> Unit
) {
    val positionProvider = rememberSideAnchorPopupPositionProvider(preferredSide = AvalonPopupAnchorSide.RIGHT)
    AvalonDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        popupPositionProvider = positionProvider,
        width = 250.dp
    ) {
        entries.forEach { entry ->
            val tint = if (entry.isDanger) AvalonTheme.colors.statusDanger else Color.Unspecified
            AvalonDropdownMenuItem(
                text = entry.title,
                icon = entry.icon,
                textColor = tint,
                iconColor = tint,
                onClick = entry.onClick
            )
        }
    }
}

@Composable
private fun SidebarProfileTvDrawer(
    entries: List<ProfileMenuEntry>,
    onDismiss: () -> Unit
) {
    TvDrawerEffect(
        title = stringResource(Res.string.nav_profile),
        icon = Lucide.User,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(entries, key = { it.title }) { entry ->
                AvalonTvDrawerItem(title = entry.title, icon = entry.icon, onClick = entry.onClick)
            }
        }
    }
}

@Composable
private fun buildProfileMenuEntries(
    userRole: UserRole?,
    includeLogout: Boolean,
    onDismiss: () -> Unit,
    focusManager: FocusManager,
    onSettingsClick: (() -> Unit)?,
    onIntegrationsClick: (() -> Unit)?,
    onAdminClick: (() -> Unit)?,
    onUploadFinished: (Boolean, String) -> Unit,
    onLogout: (() -> Unit)?
): List<ProfileMenuEntry> {
    val entries = mutableListOf(
        navEntry(stringResource(Res.string.nav_settings), Lucide.Settings, onDismiss, focusManager, onSettingsClick),
        navEntry(
            stringResource(Res.string.nav_external_integrations),
            Lucide.Wrench,
            onDismiss,
            focusManager,
            onIntegrationsClick
        )
    )
    if (userRole == UserRole.ADMIN) {
        entries.add(
            navEntry(stringResource(Res.string.nav_admin_panel), Lucide.Shield, onDismiss, focusManager, onAdminClick)
        )
    }
    entries.add(
        ProfileMenuEntry(
            title = stringResource(Res.string.nav_upload_plugin),
            icon = Lucide.Plus,
            onClick = { onDismiss(); selectAndUploadPlugin(onUploadFinished) }
        )
    )
    if (includeLogout) {
        entries.add(
            ProfileMenuEntry(
                title = stringResource(Res.string.nav_logout),
                icon = Lucide.LogOut,
                isDanger = true,
                onClick = { onDismiss(); onLogout?.invoke() }
            )
        )
    }
    return entries
}

private fun navEntry(
    title: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    focusManager: FocusManager,
    navigate: (() -> Unit)?
): ProfileMenuEntry = ProfileMenuEntry(
    title = title,
    icon = icon,
    onClick = {
        onDismiss()
        navigate?.invoke()
        focusManager.moveFocus(FocusDirection.Right)
    }
)
