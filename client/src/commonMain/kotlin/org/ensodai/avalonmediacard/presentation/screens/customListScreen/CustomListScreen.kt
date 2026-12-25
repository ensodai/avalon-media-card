package org.ensodai.avalonmediacard.presentation.screens.customListScreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.ensodai.avalonmediacard.contract.slot.UpdateCustomListCommand
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.presentation.core.SduiCoordinator
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun CustomListScreen(
    screen: Screen.CustomList,
    liveTitle: String = screen.title,
    liveIconName: String? = null,
    expectedItemsCount: Int? = null,
    viewModel: CustomListViewModel = koinViewModel(key = screen.listId.toString()) { parametersOf(screen) }
) {
    val state by viewModel.viewState.collectAsState()

    SduiCoordinator(viewModel) { dispatch ->
        CustomListContent(
            title = liveTitle,
            iconName = liveIconName,
            state = state,
            onAction = dispatch,
            onUpdateList = { name, iconName ->
                dispatch(UpdateCustomListCommand(listId = screen.listId, name = name, iconName = iconName))
            },
            expectedItemsCount = expectedItemsCount
        )
    }
}
