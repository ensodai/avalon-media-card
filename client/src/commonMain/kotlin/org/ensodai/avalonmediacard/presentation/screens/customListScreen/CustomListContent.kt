package org.ensodai.avalonmediacard.presentation.screens.customListScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.mediaGridSlot.MediaGridSlot
import org.ensodai.avalonmediacard.presentation.screens.customListScreen.viewState.CustomListViewState

private const val CONTENT_PADDING_DP = 16
private const val TITLE_FONT_SP = 24

@Composable
fun CustomListContent(
    title: String,
    state: CustomListViewState,
    onAction: (Action) -> Unit,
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
            AvalonText(
                text = title,
                fontSize = TITLE_FONT_SP.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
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
