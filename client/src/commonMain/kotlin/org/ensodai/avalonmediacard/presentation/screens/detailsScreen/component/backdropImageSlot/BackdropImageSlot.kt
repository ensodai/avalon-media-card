package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.backdropImageSlot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.components.CinematicBackdropImage
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard

@Composable
fun BackdropImageSlot(
    modifier: Modifier = Modifier,
    state: SlotUiState<SlotData.Header>?
) {
    if (state == null) return
    if (state.hasError && state.error != null) {
        SlotErrorCard(
            message = state.error,
            retryAction = state.retryAction,
            onAction = null,
            modifier = modifier
        )
        return
    }

    val imageUrl = state.data?.let { it.backgroundUrl ?: it.posterUrl } ?: return
    CinematicBackdropImage(
        model = imageUrl,
        contentDescription = null,
        alignment = Alignment.Center,
        modifier = modifier.fillMaxSize()
    )
}
