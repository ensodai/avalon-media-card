package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_users_btn_create_account
import avalonmediacard.client.generated.resources.admin_users_btn_hide_form
import avalonmediacard.client.generated.resources.admin_users_btn_new_user
import avalonmediacard.client.generated.resources.admin_users_count_summary
import avalonmediacard.client.generated.resources.admin_users_create_title
import avalonmediacard.client.generated.resources.admin_users_not_found
import avalonmediacard.client.generated.resources.admin_users_placeholder_password
import avalonmediacard.client.generated.resources.admin_users_placeholder_username
import avalonmediacard.client.generated.resources.admin_users_title
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.User
import com.composables.icons.lucide.UserPlus
import org.ensodai.avalonmediacard.contract.admin.UserDto
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonButton
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonTextField
import org.jetbrains.compose.resources.stringResource

private const val HEADER_BG_ALPHA = 0.2f
private const val HEADER_BORDER_ALPHA = 0.3f
private const val FORM_BG_ALPHA = 0.25f
private const val FORM_BORDER_ALPHA = 0.4f

@Composable
fun AdminUsersTab(
    state: AdminViewState,
    actions: AdminActions
) {
    var isCreateUserExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { actions.loadUsers() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            AdminUsersHeaderBar(
                users = state.users,
                isCreateExpanded = isCreateUserExpanded,
                onToggleCreate = {
                    isCreateUserExpanded = !isCreateUserExpanded
                    if (!isCreateUserExpanded) actions.clearMessages()
                }
            )
        }
        item {
            AnimatedVisibility(visible = isCreateUserExpanded, enter = fadeIn(), exit = fadeOut()) {
                CreateUserFormCard(state = state, actions = actions)
            }
        }
        adminUsersListItems(state = state, actions = actions)
    }
}

private fun LazyListScope.adminUsersListItems(state: AdminViewState, actions: AdminActions) {
    when {
        state.isUsersLoading -> item {
            UsersListStatusBox { AvalonCircularProgressIndicator(color = AvalonTheme.colors.primary) }
        }
        state.usersError != null -> item {
            UsersListStatusBox { AvalonText(state.usersError, color = AvalonTheme.colors.error, fontSize = 15.sp) }
        }
        state.users.isEmpty() -> item {
            UsersListStatusBox {
                AvalonText(
                    stringResource(Res.string.admin_users_not_found),
                    color = AvalonTheme.colors.onSurfaceVariant,
                    fontSize = 15.sp
                )
            }
        }
        else -> items(state.users, key = { it.id.value.toString() }) { user ->
            AdminUserRowCard(user = user, state = state, actions = actions)
        }
    }
}

@Composable
private fun AdminUsersHeaderBar(users: List<UserDto>, isCreateExpanded: Boolean, onToggleCreate: () -> Unit) {
    val adminCount = users.count { it.role == UserRole.ADMIN }
    val btnRes = if (isCreateExpanded) Res.string.admin_users_btn_hide_form else Res.string.admin_users_btn_new_user
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = HEADER_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = HEADER_BORDER_ALPHA), shape)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            AvalonText(
                text = stringResource(Res.string.admin_users_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            AvalonText(
                text = stringResource(
                    Res.string.admin_users_count_summary,
                    users.size,
                    adminCount,
                    users.size - adminCount
                ),
                fontSize = 13.sp,
                color = AvalonTheme.colors.onSurfaceVariant
            )
        }
        AvalonButton(text = stringResource(btnRes), onClick = onToggleCreate, modifier = Modifier.height(44.dp))
    }
}

@Composable
private fun CreateUserFormCard(state: AdminViewState, actions: AdminActions) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = FORM_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.primary.copy(alpha = FORM_BORDER_ALPHA), shape)
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AvalonIcon(Lucide.UserPlus, null, tint = AvalonTheme.colors.primary, modifier = Modifier.size(24.dp))
            AvalonText(
                text = stringResource(Res.string.admin_users_create_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        CreateUserInputFields(state, actions)
        CreateUserFeedbackMessages(error = state.error, successMessage = state.successMessage)
        Spacer(modifier = Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            AvalonButton(
                text = stringResource(Res.string.admin_users_btn_create_account),
                onClick = actions.onCreateUserClicked,
                isLoading = state.isLoading,
                modifier = Modifier.width(220.dp)
            )
        }
    }
}

@Composable
private fun CreateUserFeedbackMessages(error: String?, successMessage: String?) {
    error?.let {
        Spacer(modifier = Modifier.height(12.dp))
        AvalonText(it, color = AvalonTheme.colors.error, fontSize = 14.sp)
    }
    successMessage?.let {
        Spacer(modifier = Modifier.height(12.dp))
        AvalonText(it, color = AvalonTheme.colors.primary, fontSize = 14.sp)
    }
}

@Composable
private fun CreateUserInputFields(state: AdminViewState, actions: AdminActions) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        AvalonTextField(
            value = state.usernameInput,
            onValueChange = actions.onUsernameChanged,
            placeholder = stringResource(Res.string.admin_users_placeholder_username),
            leadingIcon = {
                AvalonIcon(
                    Lucide.User,
                    null,
                    tint = AvalonTheme.colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )
        AvalonTextField(
            value = state.passwordInput,
            onValueChange = actions.onPasswordChanged,
            placeholder = stringResource(Res.string.admin_users_placeholder_password),
            visualTransformation = PasswordVisualTransformation(),
            leadingIcon = {
                AvalonIcon(
                    Lucide.Lock,
                    null,
                    tint = AvalonTheme.colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun UsersListStatusBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
        content()
    }
}
