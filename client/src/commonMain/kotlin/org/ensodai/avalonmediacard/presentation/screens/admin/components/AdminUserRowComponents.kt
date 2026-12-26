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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_users_btn_delete
import avalonmediacard.client.generated.resources.admin_users_btn_reset_password
import avalonmediacard.client.generated.resources.admin_users_freeze
import avalonmediacard.client.generated.resources.admin_users_make_admin
import avalonmediacard.client.generated.resources.admin_users_make_user
import avalonmediacard.client.generated.resources.admin_users_unfreeze
import avalonmediacard.client.generated.resources.admin_users_you_badge
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Key
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldAlert
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.admin.UserDto
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonDefaults
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.Uuid

private const val AVATAR_BG_ALPHA = 0.2f
private const val AVATAR_BORDER_ALPHA = 0.6f
private const val BADGE_BG_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.4f

@Composable
internal fun AdminUserRowCard(user: UserDto, state: AdminViewState, actions: AdminActions) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.container
    val isAdmin = user.role == UserRole.ADMIN
    val isFrozen = user.status == UserStatus.FROZEN
    val isCurrentUser = (user.id.value.toString() == state.currentUserId) ||
        (state.currentUsername != null && user.username.equals(state.currentUsername, ignoreCase = true))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.bgSurface)
            .border(1.dp, colors.borderSubtle, shape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AdminUserIdentityBlock(user = user, isAdmin = isAdmin, isFrozen = isFrozen, isCurrentUser = isCurrentUser)
        AdminUserActionsRow(
            user = user,
            isAdmin = isAdmin,
            isFrozen = isFrozen,
            isCurrentUser = isCurrentUser,
            actions = actions
        )
    }
}

@Composable
private fun AdminUserIdentityBlock(user: UserDto, isAdmin: Boolean, isFrozen: Boolean, isCurrentUser: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        UserAvatarBadge(isAdmin = isAdmin)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AvalonText(
                    text = user.username,
                    style = AvalonTheme.typography.cardTitle,
                    fontWeight = FontWeight.Bold,
                    color = AvalonTheme.colors.textPrimary
                )
                if (isCurrentUser) CurrentUserBadge()
            }
            AdminUserBadgesRow(user.role.name, user.status.name, isAdmin, isFrozen)
        }
    }
}

@Composable
private fun UserAvatarBadge(isAdmin: Boolean) {
    val colors = AvalonTheme.colors
    val circleShape = AvalonTheme.shapes.circle
    val avatarBg = if (isAdmin) colors.accentPrimary.copy(alpha = AVATAR_BG_ALPHA) else colors.bgElevated
    val avatarBorder = if (isAdmin) colors.accentPrimary.copy(alpha = AVATAR_BORDER_ALPHA) else colors.borderSubtle
    val avatarTint = if (isAdmin) colors.accentPrimary else colors.textSecondary
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(circleShape)
            .background(avatarBg)
            .border(1.dp, avatarBorder, circleShape),
        contentAlignment = Alignment.Center
    ) {
        val icon = if (isAdmin) Lucide.ShieldCheck else Lucide.User
        AvalonIcon(icon, null, tint = avatarTint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun CurrentUserBadge() {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .clip(shape)
            .background(colors.accentPrimary.copy(alpha = BADGE_BG_ALPHA))
            .border(1.dp, colors.accentPrimary.copy(alpha = BADGE_BORDER_ALPHA), shape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.admin_users_you_badge),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Bold,
            color = colors.accentPrimary
        )
    }
}

@Composable
private fun AdminUserBadgesRow(roleName: String, statusName: String, isAdmin: Boolean, isFrozen: Boolean) {
    val colors = AvalonTheme.colors
    val roleBg = if (isAdmin) colors.accentPrimary.copy(alpha = BADGE_BG_ALPHA) else colors.bgElevated
    val roleBorder = if (isAdmin) colors.accentPrimary.copy(alpha = BADGE_BORDER_ALPHA) else colors.borderSubtle
    val roleColor = if (isAdmin) colors.accentPrimary else colors.textSecondary
    val statusColor = if (isFrozen) colors.statusDanger else colors.statusLive
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        UserTagBadge(text = roleName, bg = roleBg, border = roleBorder, color = roleColor)
        UserTagBadge(
            text = statusName,
            bg = statusColor.copy(alpha = BADGE_BG_ALPHA),
            border = statusColor.copy(alpha = BADGE_BORDER_ALPHA),
            color = statusColor
        )
    }
}

@Composable
private fun UserTagBadge(text: String, bg: Color, border: Color, color: Color) {
    val shape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = text,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun AdminUserActionsRow(
    user: UserDto,
    isAdmin: Boolean,
    isFrozen: Boolean,
    isCurrentUser: Boolean,
    actions: AdminActions
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!isCurrentUser) {
            AdminUserRoleAndFreezeButtons(user, isAdmin, isFrozen, actions)
        }
        AdminActionButton(
            text = stringResource(Res.string.admin_users_btn_reset_password),
            icon = Lucide.Key,
            onClick = { actions.onResetUserPassword(user.id, Uuid.random().toString().substringBefore("-")) }
        )
        if (!isCurrentUser) {
            AdminActionButton(
                text = stringResource(Res.string.admin_users_btn_delete),
                icon = Lucide.Trash2,
                tint = AvalonTheme.colors.statusDanger,
                onClick = { actions.onDeleteUser(user.id) }
            )
        }
    }
}

@Composable
private fun AdminUserRoleAndFreezeButtons(
    user: UserDto,
    isAdmin: Boolean,
    isFrozen: Boolean,
    actions: AdminActions
) {
    RoleToggleButton(user = user, isAdmin = isAdmin, onRoleChange = actions.onUserRoleChange)
    FreezeToggleButton(user = user, isFrozen = isFrozen, onStatusChange = actions.onUserStatusChange)
}

@Composable
private fun RoleToggleButton(
    user: UserDto,
    isAdmin: Boolean,
    onRoleChange: (UserId, UserRole) -> Unit
) {
    val roleLabelRes = if (isAdmin) Res.string.admin_users_make_user else Res.string.admin_users_make_admin
    val targetRole = if (isAdmin) UserRole.USER else UserRole.ADMIN
    AdminActionButton(
        text = stringResource(roleLabelRes),
        icon = if (isAdmin) Lucide.ShieldAlert else Lucide.ShieldCheck,
        onClick = { onRoleChange(user.id, targetRole) }
    )
}

@Composable
private fun FreezeToggleButton(
    user: UserDto,
    isFrozen: Boolean,
    onStatusChange: (UserId, UserStatus) -> Unit
) {
    val colors = AvalonTheme.colors
    val statusLabelRes = if (isFrozen) Res.string.admin_users_unfreeze else Res.string.admin_users_freeze
    val targetStatus = if (isFrozen) UserStatus.ACTIVE else UserStatus.FROZEN
    AdminActionButton(
        text = stringResource(statusLabelRes),
        icon = if (isFrozen) Lucide.Check else Lucide.Lock,
        tint = if (isFrozen) colors.statusLive else colors.statusWarn,
        onClick = { onStatusChange(user.id, targetStatus) }
    )
}

@Composable
private fun AdminActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color = AvalonTheme.colors.textPrimary,
    modifier: Modifier = Modifier
) {
    val baseColors = AvalonButtonDefaults.colors(AvalonButtonVariant.Secondary)
    val buttonColors = baseColors.copy(contentColor = tint, iconColor = tint)
    AvalonButton(
        text = text,
        onClick = onClick,
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Compact,
        colors = buttonColors,
        leadingIcon = {
            AvalonIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        modifier = modifier
    )
}
