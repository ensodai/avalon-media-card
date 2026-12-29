package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.commentsSlot

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard

private const val DEFAULT_COMMENTS_HORIZONTAL_PADDING_DP = 40

@Composable
fun CommentsSlot(
    state: SlotUiState<SlotData.Comments>?,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DEFAULT_COMMENTS_HORIZONTAL_PADDING_DP.dp
) {
    if (state == null) return
    if (state.hasError && state.error != null) {
        SlotErrorCard(
            message = state.error,
            retryAction = state.retryAction,
            onAction = onAction,
            modifier = modifier
        )
        return
    }
    val data = state.data ?: SlotData.Comments(state.placeholderTitle, emptyList())
    CommentsSlotContent(
        component = data.copy(title = data.title.ifBlank { state.placeholderTitle }),
        isLoading = state.isInitialLoading,
        onAction = onAction,
        modifier = modifier,
        horizontalPadding = horizontalPadding
    )
}
