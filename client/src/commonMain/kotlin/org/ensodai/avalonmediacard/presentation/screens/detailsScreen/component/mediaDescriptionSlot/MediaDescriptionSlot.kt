package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaDescriptionSlot

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard

private const val DESCRIPTION_SKELETON_PLACEHOLDER =
    "Loading description... This placeholder is used for skeleton layout sizing."

@Composable
fun MediaDescriptionSlot(
    modifier: Modifier = Modifier,
    state: SlotUiState<SlotData.Text>?
) {
    if (state == null) return
    when {
        state.hasError && state.error != null -> {
            SlotErrorCard(
                message = state.error,
                retryAction = state.retryAction,
                onAction = null,
                modifier = modifier
            )
        }
        state.data != null || state.isInitialLoading -> {
            val data = state.data ?: SlotData.Text(content = DESCRIPTION_SKELETON_PLACEHOLDER)
            MediaDescriptionSlotContent(
                component = data,
                isLoading = state.isInitialLoading,
                modifier = modifier
            )
        }
    }
}
