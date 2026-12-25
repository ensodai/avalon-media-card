package org.ensodai.avalonmediacard.presentation.screens.customListScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.mediaGridSlot.MediaGridSlot
import org.ensodai.avalonmediacard.presentation.screens.customListScreen.viewState.CustomListViewState

private const val CONTENT_PADDING_DP = 16

@Composable
fun CustomListContent(
    title: String,
    iconName: String?,
    state: CustomListViewState,
    onAction: (Action) -> Unit,
    onUpdateList: (name: String, iconName: String?) -> Unit,
    expectedItemsCount: Int? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = CONTENT_PADDING_DP.dp)
                .padding(top = CONTENT_PADDING_DP.dp)
        ) {
            CustomListHeader(
                title = title,
                iconName = iconName,
                onSave = onUpdateList
            )

            Column(modifier = Modifier.fillMaxSize()) {
                state.grids.forEach { slot ->
                    MediaGridSlot(
                        state = slot.state,
                        onAction = onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = CONTENT_PADDING_DP.dp),
                        expectedItemsCount = expectedItemsCount
                    )
                }
            }
        }
    }
}
