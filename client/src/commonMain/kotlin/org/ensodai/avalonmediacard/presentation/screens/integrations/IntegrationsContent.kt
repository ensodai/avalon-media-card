package org.ensodai.avalonmediacard.presentation.screens.integrations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.integrations_subtitle
import avalonmediacard.client.generated.resources.integrations_title
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.integrations.viewState.IntegrationsViewState
import org.jetbrains.compose.resources.stringResource

@Composable
fun IntegrationsContent(
    state: IntegrationsViewState,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = modifier.fillMaxSize().background(AvalonTheme.colors.bgCanvas),
        contentPadding = PaddingValues(AvalonTheme.spacing.space24),
        horizontalArrangement = Arrangement.spacedBy(AvalonTheme.spacing.space16),
        verticalArrangement = Arrangement.spacedBy(AvalonTheme.spacing.space16)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { IntegrationsHeader() }
        items(state.settingsGroups, key = { it.nodeId }) { groupSlot ->
            IntegrationCard(state = groupSlot.state, onAction = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun IntegrationsHeader() {
    Column {
        AvalonText(
            text = stringResource(Res.string.integrations_title),
            style = AvalonTheme.typography.pageTitle,
            color = AvalonTheme.colors.textPrimary
        )
        Spacer(modifier = Modifier.height(AvalonTheme.spacing.space8))
        AvalonText(
            text = stringResource(Res.string.integrations_subtitle),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textSecondary
        )
        Spacer(modifier = Modifier.height(AvalonTheme.spacing.space24))
    }
}
