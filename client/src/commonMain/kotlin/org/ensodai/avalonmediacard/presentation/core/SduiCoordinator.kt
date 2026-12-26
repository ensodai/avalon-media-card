package org.ensodai.avalonmediacard.presentation.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.ActionOpenUrl
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.ui.navigation.Navigation
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonSnackbarHost
import org.ensodai.avalonmediacard.designsystem.components.AvalonSnackbarHostState
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching

private val logger = AppLogging.logger("SduiCoordinator")

val LocalExecutingAction = compositionLocalOf<Action?> { null }

/**
 * Координатор для Server-Driven UI экранов.
 * Вьюмодель просто возвращает [ActionResult], а этот компонент решает, как его показать на экране.
 */
@Composable
fun SduiCoordinator(
    viewModel: SduiViewModel<*>,
    content: @Composable (dispatch: (Action) -> Unit) -> Unit
) {
    val navigation = LocalNavigation.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val executingActionState = remember { mutableStateOf<Action?>(null) }
    val snackbarHostState = remember { AvalonSnackbarHostState() }

    val dispatch = remember(navigation, uriHandler, viewModel, scope, snackbarHostState) {
        { action: Action ->
            dispatchSduiAction(
                action = action,
                viewModel = viewModel,
                navigation = navigation,
                uriHandler = uriHandler,
                scope = scope,
                snackbarHostState = snackbarHostState,
                executingActionState = executingActionState
            )
        }
    }

    CompositionLocalProvider(LocalExecutingAction provides executingActionState.value) {
        Box(modifier = Modifier.fillMaxSize()) {
            content(dispatch)
            AvalonSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Suppress("LongParameterList")
private fun dispatchSduiAction(
    action: Action,
    viewModel: SduiViewModel<*>,
    navigation: Navigation,
    uriHandler: UriHandler,
    scope: CoroutineScope,
    snackbarHostState: AvalonSnackbarHostState,
    executingActionState: MutableState<Action?>
) {
    if (action is ServerAction) {
        scope.launch {
            executeSduiServerAction(
                action = action,
                viewModel = viewModel,
                navigation = navigation,
                uriHandler = uriHandler,
                scope = scope,
                snackbarHostState = snackbarHostState,
                executingActionState = executingActionState
            )
        }
    } else {
        handleClientAction(action, viewModel, navigation, uriHandler)
    }
}

private fun handleClientAction(
    action: Action,
    viewModel: SduiViewModel<*>,
    navigation: Navigation,
    uriHandler: UriHandler
) {
    when (action) {
        is ActionNavigate -> navigation.navigateTo(action.screen)
        is ActionOpenUrl -> uriHandler.openUri(action.url)
        is ActionPreparePlayer -> {
            if (!viewModel.handleLocalAction(action)) {
                navigation.navigateTo(Screen.Details(action.key))
            }
        }
        else -> { viewModel.handleLocalAction(action).let { } }
    }
}

@Suppress("LongParameterList")
private suspend fun executeSduiServerAction(
    action: ServerAction,
    viewModel: SduiViewModel<*>,
    navigation: Navigation,
    uriHandler: UriHandler,
    scope: CoroutineScope,
    snackbarHostState: AvalonSnackbarHostState,
    executingActionState: MutableState<Action?>
) {
    executingActionState.value = action
    try {
        suspendRunCatching {
            val result = viewModel.executeServerAction(action)
            handleActionResult(result, viewModel, navigation, uriHandler, scope, snackbarHostState)
        }.onFailure { e ->
            logger.w(e) { "Failed to execute SDUI server action: $action" }
            snackbarHostState.showSnackbar(e.message ?: "Action failed")
        }
    } finally {
        if (executingActionState.value == action) {
            executingActionState.value = null
        }
    }
}

@Suppress("LongParameterList")
private fun handleActionResult(
    result: ActionResult,
    viewModel: SduiViewModel<*>,
    navigation: Navigation,
    uriHandler: UriHandler,
    scope: CoroutineScope,
    snackbarHostState: AvalonSnackbarHostState
) {
    when (result) {
        is ActionResult.Navigate -> navigation.navigateTo(result.screen)
        is ActionResult.ExecuteAction ->
            handleClientAction(result.action, viewModel, navigation, uriHandler)
        is ActionResult.ShowNotification ->
            scope.launch { snackbarHostState.showSnackbar(result.message) }
        is ActionResult.Error ->
            scope.launch { snackbarHostState.showSnackbar(result.message) }
        is ActionResult.SuccessSlotUpdate,
        ActionResult.NoOp -> Unit
    }
}
