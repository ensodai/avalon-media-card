package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val WEB_GRADIENT_STOP_MID = 0.3f
private const val WEB_GRADIENT_STOP_DEEP = 0.6f
private const val WEB_GRADIENT_ALPHA_MID = 0.2f
private const val WEB_GRADIENT_ALPHA_DEEP = 0.7f

@Composable
internal fun TvActionsAndStatusColumn(
    slots: MediaDetailsSlotContent,
    buttonsFocusRequester: FocusRequester,
    headerFocusState: MutableState<Boolean>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.Top) {
        Row(
            modifier = Modifier
                .focusRequester(buttonsFocusRequester)
                .focusGroup()
                .onFocusChanged { if (it.hasFocus) headerFocusState.value = true }
                .padding(start = 32.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            slots.playButtons()
            slots.collectionButtons()
        }
        TvSecondaryActionsBlock(slots = slots, onFocusBody = { headerFocusState.value = false })
    }
}

@Composable
private fun TvSecondaryActionsBlock(
    slots: MediaDetailsSlotContent,
    onFocusBody: () -> Unit
) {
    Column(modifier = Modifier.onFocusChanged { if (it.hasFocus) onFocusBody() }) {
        Box(modifier = Modifier.focusGroup()) { slots.continueWatching() }
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.focusGroup()) { slots.mediaSources() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .padding(top = 16.dp)
                .focusGroup(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            slots.statusAndRating()
            slots.syncStatus()
        }
    }
}

@Composable
internal fun WebHeroGradientScrim() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        WEB_GRADIENT_STOP_MID to Color.Black.copy(alpha = WEB_GRADIENT_ALPHA_MID),
                        WEB_GRADIENT_STOP_DEEP to Color.Black.copy(alpha = WEB_GRADIENT_ALPHA_DEEP),
                        1.0f to Color.Black
                    )
                )
            )
    )
}

@Composable
internal fun WebHeroBottomInfo(slots: MediaDetailsSlotContent) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 32.dp, end = 32.dp, bottom = 40.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            slots.title()
            slots.metadata()
            slots.criticsRatings()
            Row(
                modifier = Modifier.focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                slots.playButtons()
                slots.collectionButtons()
            }
        }
    }
}

@Composable
internal fun ColumnScope.MediaDetailsFooterSlots(slots: MediaDetailsSlotContent) {
    Spacer(modifier = Modifier.height(24.dp))
    Box(modifier = Modifier.focusGroup()) { slots.cast() }
    Spacer(modifier = Modifier.height(24.dp))
    Box(modifier = Modifier.focusGroup()) { slots.tvSeasons() }
    Spacer(modifier = Modifier.height(24.dp))
    Box(modifier = Modifier.focusGroup()) { slots.comments() }
    Spacer(modifier = Modifier.height(24.dp))
    Box(modifier = Modifier.focusGroup()) { slots.carousels() }
    Spacer(modifier = Modifier.height(24.dp))
    slots.otherContent(this)
}
