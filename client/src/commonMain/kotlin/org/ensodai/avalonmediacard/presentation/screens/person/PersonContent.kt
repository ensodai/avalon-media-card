package org.ensodai.avalonmediacard.presentation.screens.person

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.MovieCarousel
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget

@Composable
fun PersonContent(
    header: SduiSlot<SlotData.Header>?,
    bio: SduiSlot<SlotData.Text>?,
    credits: List<SduiSlot<SlotData.Carousel>>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val deviceTarget = LocalDeviceTarget.current
    val isMobile = !deviceTarget.isDesktop && !deviceTarget.isTablet && !deviceTarget.isTv

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.background)
    ) {
        PersonBody(
            isMobile = isMobile,
            header = header,
            bio = bio,
            credits = credits,
            onAction = onAction
        )
    }
}

@Composable
private fun PersonBody(
    isMobile: Boolean,
    header: SduiSlot<SlotData.Header>?,
    bio: SduiSlot<SlotData.Text>?,
    credits: List<SduiSlot<SlotData.Carousel>>,
    onAction: (Action) -> Unit
) {
    val scrollState = rememberScrollState()
    val bioState = bio?.state

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1320.dp)
                .fillMaxWidth()
                .padding(horizontal = if (isMobile) 16.dp else 40.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp),
            horizontalAlignment = Alignment.Start
        ) {
            PersonHeaderSlot(isMobile = isMobile, header = header)
            PersonBioSection(bioData = bioState?.data, isLoading = bioState?.isLoading == true)
            if (credits.isNotEmpty()) {
                PersonCreditsSection(credits = credits, onAction = onAction)
            }
        }
    }
}

@Composable
private fun PersonHeaderSlot(
    isMobile: Boolean,
    header: SduiSlot<SlotData.Header>?
) {
    val headerState = header?.state
    if (isMobile) {
        PersonHeaderMobile(
            headerData = headerState?.data,
            isLoading = headerState?.isLoading == true
        )
    } else {
        PersonHeaderDesktop(
            headerData = headerState?.data,
            isLoading = headerState?.isLoading == true
        )
    }
}

@Composable
private fun PersonCreditsSection(
    credits: List<SduiSlot<SlotData.Carousel>>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        credits.forEach { carousel ->
            MovieCarousel(
                state = carousel.state,
                onAction = onAction,
                horizontalPadding = 0.dp
            )
        }
    }
}
