package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyEntryStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyHeader
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyLobbyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartySetupStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState

@Composable
fun WatchPartyLayoutWeb(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier,
    sourcesContent: (@Composable () -> Unit)? = null
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val elevation = AvalonTheme.elevation

    val isExpandedMode = (state.step == WatchPartyStep.SETUP || state.step == WatchPartyStep.LOBBY) && state.isSelectingSource && sourcesContent != null
    val targetMaxWidth by animateDpAsState(
        targetValue = if (isExpandedMode) 1240.dp else if (state.step == WatchPartyStep.LOBBY) 880.dp else 760.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
    )

    Box(
        modifier = modifier
            .widthIn(max = targetMaxWidth)
            .fillMaxWidth()
            .clip(shapes.container)
            .background(colors.bgSurface)
            .border(elevation.borderWidth, colors.borderSubtle, shapes.container)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .padding(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            val roomTitle = state.activeRoom?.title?.takeIf { it.isNotBlank() } ?: state.mediaTitle
            WatchPartyHeader(
                mediaTitle = state.mediaTitle,
                step = state.step,
                onBack = { actions.onSetStep(WatchPartyStep.ENTRY) },
                onClose = actions.onClose,
                roomTitle = roomTitle,
                isHost = state.isHost,
                joinPin = state.activeRoom?.joinPin
            )

            when (state.step) {
                WatchPartyStep.ENTRY -> WatchPartyEntryStep(state = state, actions = actions)
                WatchPartyStep.SETUP -> {
                    if (isExpandedMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                WatchPartySetupStep(state = state, actions = actions)
                            }
                            Box(
                                modifier = Modifier
                                    .width(elevation.borderWidth)
                                    .height(420.dp)
                                    .background(colors.borderSubtle)
                            )
                            Box(modifier = Modifier.weight(1.25f)) {
                                sourcesContent()
                            }
                        }
                    } else {
                        WatchPartySetupStep(state = state, actions = actions)
                    }
                }
                WatchPartyStep.LOBBY -> {
                    if (isExpandedMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                WatchPartyLobbyStep(state = state, actions = actions)
                            }
                            Box(
                                modifier = Modifier
                                    .width(elevation.borderWidth)
                                    .height(460.dp)
                                    .background(colors.borderSubtle)
                            )
                            Box(modifier = Modifier.weight(1.25f)) {
                                sourcesContent()
                            }
                        }
                    } else {
                        WatchPartyLobbyStep(state = state, actions = actions)
                    }
                }
            }
        }
    }
}
