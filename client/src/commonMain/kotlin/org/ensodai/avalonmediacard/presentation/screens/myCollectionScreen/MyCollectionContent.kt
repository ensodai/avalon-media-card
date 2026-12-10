package org.ensodai.avalonmediacard.presentation.screens.myCollectionScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.my_collection_favorites
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.mediaGridSlot.MediaGridSlot
import org.ensodai.avalonmediacard.presentation.screens.myCollectionScreen.viewState.MyCollectionViewState
import org.jetbrains.compose.resources.stringResource

private const val CONTENT_PADDING_DP = 16

@Composable
fun MyCollectionContent(
    state: MyCollectionViewState,
    onAction: (Action) -> Unit,
    expectedItemsCount: Int? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.bgCanvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = CONTENT_PADDING_DP.dp)
                .padding(top = CONTENT_PADDING_DP.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.my_collection_favorites),
                style = AvalonTheme.typography.titleLarge,
                color = AvalonTheme.colors.textPrimary,
                modifier = Modifier.padding(bottom = CONTENT_PADDING_DP.dp)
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
