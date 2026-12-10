package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.Uuid

private const val STATUS_FROZEN_RED_HEX = 0xFFEF4444
private const val STATUS_ACTIVE_GREEN_HEX = 0xFF10B981
private const val FREEZE_AMBER_HEX = 0xFFF59E0B
private const val ROW_BG_ALPHA = 0.2f
private const val ROW_BORDER_ALPHA = 0.3f
private const val AVATAR_BORDER_ALPHA = 0.6f
private const val BADGE_BG_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.4f
private const val ACTION_BG_ALPHA = 0.35f
private const val ACTION_BORDER_ALPHA = 0.25f

@Composable
internal fun AdminUserRowCard(user: UserDto, state: AdminViewState, actions: AdminActions) {
    val isAdmin = user.role == UserRole.ADMIN
    val isFrozen = user.status == UserStatus.FROZEN
    val isCurrentUser = (user.id.value.toString() == state.currentUserId) ||
        (state.currentUsername != null && user.username.equals(state.currentUsername, ignoreCase = true))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = ROW_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = ROW_BORDER_ALPHA), RoundedCornerShape(16.dp))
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
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = AvalonTheme.colors.onSurface
                )
                if (isCurrentUser) CurrentUserBadge()
            }
            AdminUserBadgesRow(user.role.name, user.status.name, isAdmin, isFrozen)
        }
    }
}

@Composable
private fun UserAvatarBadge(isAdmin: Boolean) {
    val avatarBg = if (isAdmin) {
        AvalonTheme.colors.primary.copy(alpha = ROW_BG_ALPHA)
    } else {
        AvalonTheme.colors.surfaceVariant
    }
    val avatarBorder = if (isAdmin) {
        AvalonTheme.colors.primary.copy(alpha = AVATAR_BORDER_ALPHA)
    } else {
        AvalonTheme.colors.outlineVariant.copy(alpha = ROW_BORDER_ALPHA)
    }
    val avatarTint = if (isAdmin) AvalonTheme.colors.primary else AvalonTheme.colors.onSurfaceVariant
    Box(
        modifier = Modifier.size(46.dp).clip(CircleShape).background(avatarBg).border(1.dp, avatarBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val icon = if (isAdmin) Lucide.ShieldCheck else Lucide.User
        AvalonIcon(icon, null, tint = avatarTint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun CurrentUserBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AvalonTheme.colors.primary.copy(alpha = ROW_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.primary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.admin_users_you_badge),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.primary
        )
    }
}

@Composable
private fun AdminUserBadgesRow(roleName: String, statusName: String, isAdmin: Boolean, isFrozen: Boolean) {
    val roleBg = if (isAdmin) {
        AvalonTheme.colors.primary.copy(alpha = BADGE_BG_ALPHA)
    } else {
        AvalonTheme.colors.surfaceVariant.copy(alpha = 0.5f)
    }
    val roleBorder = if (isAdmin) {
        AvalonTheme.colors.primary.copy(alpha = BADGE_BORDER_ALPHA)
    } else {
        AvalonTheme.colors.outlineVariant.copy(alpha = ROW_BORDER_ALPHA)
    }
    val roleColor = if (isAdmin) AvalonTheme.colors.primary else AvalonTheme.colors.onSurfaceVariant
    val statusColor = Color(if (isFrozen) STATUS_FROZEN_RED_HEX else STATUS_ACTIVE_GREEN_HEX)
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
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        AvalonText(text = text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color)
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
            val frozenColor = Color(STATUS_FROZEN_RED_HEX)
            AdminActionButton(
                text = stringResource(Res.string.admin_users_btn_delete),
                icon = Lucide.Trash2,
                tint = frozenColor,
                activeBorderColor = frozenColor,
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
    val roleLabelRes = if (isAdmin) Res.string.admin_users_make_user else Res.string.admin_users_make_admin
    AdminActionButton(
        text = stringResource(roleLabelRes),
        icon = if (isAdmin) Lucide.ShieldAlert else Lucide.ShieldCheck,
        onClick = { actions.onUserRoleChange(user.id, if (isAdmin) UserRole.USER else UserRole.ADMIN) }
    )
    val statusLabelRes = if (isFrozen) Res.string.admin_users_unfreeze else Res.string.admin_users_freeze
    AdminActionButton(
        text = stringResource(statusLabelRes),
        icon = if (isFrozen) Lucide.Check else Lucide.Lock,
        tint = Color(if (isFrozen) STATUS_ACTIVE_GREEN_HEX else FREEZE_AMBER_HEX),
        onClick = { actions.onUserStatusChange(user.id, if (isFrozen) UserStatus.ACTIVE else UserStatus.FROZEN) }
    )
}

@Suppress("LongParameterList")
@Composable
private fun AdminActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color = AvalonTheme.colors.onSurface,
    containerColor: Color = AvalonTheme.colors.surfaceVariant.copy(alpha = ACTION_BG_ALPHA),
    activeBorderColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .height(40.dp)
            .tvAndWebHoverEffect(
                shape = shape,
                clickEnabled = true,
                onClick = onClick,
                activeBorderColor = activeBorderColor,
                activeBorderWidth = 1.5.dp
            )
            .clip(shape)
            .background(containerColor)
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = ACTION_BORDER_ALPHA), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AvalonIcon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        AvalonText(text = text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = tint)
    }
}
