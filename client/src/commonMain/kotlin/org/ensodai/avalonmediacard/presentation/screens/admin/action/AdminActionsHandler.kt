package org.ensodai.avalonmediacard.presentation.screens.admin.action

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_msg_error_change_role
import avalonmediacard.client.generated.resources.admin_msg_error_delete_user
import avalonmediacard.client.generated.resources.admin_msg_error_load_users
import avalonmediacard.client.generated.resources.admin_msg_error_reset_password
import avalonmediacard.client.generated.resources.admin_msg_error_update_status
import avalonmediacard.client.generated.resources.admin_msg_fill_all_fields
import avalonmediacard.client.generated.resources.admin_msg_password_reset_success
import avalonmediacard.client.generated.resources.admin_msg_unknown_error
import avalonmediacard.client.generated.resources.admin_msg_user_created
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.domain.model.PasswordRaw
import org.ensodai.avalonmediacard.domain.model.Username
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.AddUserUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.DeleteUserUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetUsersUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ResetUserPasswordUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateUserRoleUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateUserStatusUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel
import org.ensodai.avalonmediacard.presentation.screens.admin.model.AdminTab
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

fun AdminViewModel.onTabSelected(tab: AdminTab) {
    updateViewState { it.copy(selectedTab = tab, error = null, successMessage = null) }
}

fun AdminViewModel.onUsernameChanged(username: String) {
    updateViewState { it.copy(usernameInput = username, error = null, successMessage = null) }
}

fun AdminViewModel.onPasswordChanged(password: String) {
    updateViewState { it.copy(passwordInput = password, error = null, successMessage = null) }
}

fun AdminViewModel.clearMessages() {
    updateViewState { it.copy(error = null, successMessage = null) }
}

fun AdminViewModel.onCreateUserClicked(addUserUseCase: AddUserUseCase) {
    val state = viewState.value
    if (state.usernameInput.isBlank() || state.passwordInput.isBlank()) {
        viewModelScope.launch {
            val msg = getString(Res.string.admin_msg_fill_all_fields)
            updateViewState { it.copy(error = msg) }
        }
        return
    }
    updateViewState { it.copy(isLoading = true, error = null, successMessage = null) }

    viewModelScope.launch {
        addUserUseCase(
            username = Username(state.usernameInput),
            passwordRaw = PasswordRaw(state.passwordInput),
            role = UserRole.USER
        ).fold(
            onSuccess = {
                val msg = getString(Res.string.admin_msg_user_created, state.usernameInput)
                updateViewState { current ->
                    current.copy(
                        isLoading = false,
                        successMessage = msg,
                        usernameInput = "",
                        passwordInput = ""
                    )
                }
            },
            onFailure = { exception ->
                val fallback = getString(Res.string.admin_msg_unknown_error)
                updateViewState { current ->
                    current.copy(
                        isLoading = false,
                        error = exception.message ?: fallback
                    )
                }
            }
        )
    }
}

fun AdminViewModel.loadUsers(getUsersUseCase: GetUsersUseCase) {
    updateViewState { it.copy(isUsersLoading = true, usersError = null) }
    viewModelScope.launch {
        getUsersUseCase().fold(
            onSuccess = { users ->
                updateViewState { it.copy(isUsersLoading = false, users = users) }
            },
            onFailure = { exception ->
                val fallback = getString(Res.string.admin_msg_error_load_users)
                updateViewState { current ->
                    current.copy(
                        isUsersLoading = false,
                        usersError = exception.message ?: fallback
                    )
                }
            }
        )
    }
}

fun AdminViewModel.onUserStatusChange(
    userId: UserId,
    status: UserStatus,
    updateUserStatusUseCase: UpdateUserStatusUseCase,
    getUsersUseCase: GetUsersUseCase
) {
    runUserListMutation(getUsersUseCase, Res.string.admin_msg_error_update_status) {
        updateUserStatusUseCase(userId, status)
    }
}

fun AdminViewModel.onUserRoleChange(
    userId: UserId,
    role: UserRole,
    updateUserRoleUseCase: UpdateUserRoleUseCase,
    getUsersUseCase: GetUsersUseCase
) {
    runUserListMutation(getUsersUseCase, Res.string.admin_msg_error_change_role) {
        updateUserRoleUseCase(userId, role)
    }
}

fun AdminViewModel.onDeleteUser(
    userId: UserId,
    deleteUserUseCase: DeleteUserUseCase,
    getUsersUseCase: GetUsersUseCase
) {
    runUserListMutation(getUsersUseCase, Res.string.admin_msg_error_delete_user) {
        deleteUserUseCase(userId)
    }
}

fun AdminViewModel.onResetUserPassword(
    userId: UserId,
    newPasswordRaw: String,
    resetUserPasswordUseCase: ResetUserPasswordUseCase
) {
    viewModelScope.launch {
        resetUserPasswordUseCase(userId, PasswordRaw(newPasswordRaw)).fold(
            onSuccess = {
                val msg = getString(Res.string.admin_msg_password_reset_success, newPasswordRaw)
                updateViewState { current -> current.copy(successMessage = msg, error = null) }
            },
            onFailure = { exception ->
                val fallback = getString(Res.string.admin_msg_error_reset_password)
                updateViewState { it.copy(usersError = exception.message ?: fallback) }
            }
        )
    }
}

private fun AdminViewModel.runUserListMutation(
    getUsersUseCase: GetUsersUseCase,
    errorFallbackRes: StringResource,
    mutation: suspend () -> Result<Unit>
) {
    viewModelScope.launch {
        mutation().fold(
            onSuccess = { loadUsers(getUsersUseCase) },
            onFailure = { exception ->
                val fallback = getString(errorFallbackRes)
                updateViewState { it.copy(usersError = exception.message ?: fallback) }
            }
        )
    }
}
