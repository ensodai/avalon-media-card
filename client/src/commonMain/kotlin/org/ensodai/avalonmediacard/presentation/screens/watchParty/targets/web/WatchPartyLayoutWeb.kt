package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyEntryStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyHeader
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyLobbyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartySetupStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState

private const val SOURCES_COLUMN_WEIGHT = 1.25f
private val ExpandedMaxWidth = 1240.dp
private val LobbyMaxWidth = 880.dp
private val DefaultMaxWidth = 760.dp
private val SetupDividerHeight = 420.dp
private val LobbyDividerHeight = 460.dp

@Composable
fun WatchPartyLayoutWeb(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier,
    sourcesContent: (@Composable () -> Unit)? = null
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val isSourceStep = state.step == WatchPartyStep.SETUP || state.step == WatchPartyStep.LOBBY
    val isExpandedMode = isSourceStep && state.isSelectingSource && sourcesContent != null
    val targetMaxWidth by animateDpAsState(
        targetValue = resolveWebTargetMaxWidth(state.step, isExpandedMode),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
    )

    Box(
        modifier = modifier
            .widthIn(max = targetMaxWidth)
            .fillMaxWidth()
            .clip(shapes.container)
            .background(colors.bgSurface)
            .border(AvalonTheme.elevation.borderWidth, colors.borderSubtle, shapes.container)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .padding(28.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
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
            WatchPartyWebStepContent(state = state, actions = actions, sourcesContent = sourcesContent)
        }
    }
}

private fun resolveWebTargetMaxWidth(step: WatchPartyStep, isExpandedMode: Boolean): Dp = when {
    isExpandedMode -> ExpandedMaxWidth
    step == WatchPartyStep.LOBBY -> LobbyMaxWidth
    else -> DefaultMaxWidth
}

@Composable
private fun WatchPartyWebStepContent(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    sourcesContent: (@Composable () -> Unit)?
) {
    when (state.step) {
        WatchPartyStep.ENTRY -> WatchPartyEntryStep(state = state, actions = actions)
        WatchPartyStep.SETUP -> {
            if (state.isSelectingSource && sourcesContent != null) {
                WatchPartyWebSplitPane(
                    dividerHeight = SetupDividerHeight,
                    primaryContent = { WatchPartySetupStep(state = state, actions = actions) },
                    sourcesContent = sourcesContent
                )
            } else {
                WatchPartySetupStep(state = state, actions = actions)
            }
        }
        WatchPartyStep.LOBBY -> {
            if (state.isSelectingSource && sourcesContent != null) {
                WatchPartyWebSplitPane(
                    dividerHeight = LobbyDividerHeight,
                    primaryContent = { WatchPartyLobbyStep(state = state, actions = actions) },
                    sourcesContent = sourcesContent
                )
            } else {
                WatchPartyLobbyStep(state = state, actions = actions)
            }
        }
    }
}

@Composable
private fun WatchPartyWebSplitPane(
    dividerHeight: Dp,
    primaryContent: @Composable () -> Unit,
    sourcesContent: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.weight(1f)) { primaryContent() }
        Box(
            modifier = Modifier
                .width(AvalonTheme.elevation.borderWidth)
                .height(dividerHeight)
                .background(AvalonTheme.colors.borderSubtle)
        )
        Box(modifier = Modifier.weight(SOURCES_COLUMN_WEIGHT)) { sourcesContent() }
    }
}

