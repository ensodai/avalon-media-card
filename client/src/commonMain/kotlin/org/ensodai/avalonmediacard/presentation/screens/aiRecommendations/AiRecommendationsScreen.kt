package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_history_title
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiRecommendationSlotCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiRecommendationsBuilderCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiRecommendationsHeader
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiRunProgressCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiSessionHeaderCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiSettingsDialog
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val CONTENT_MAX_WIDTH = 1120.dp
private val MIN_HORIZONTAL_PADDING = 32.dp
private val VERTICAL_CONTENT_PADDING = 24.dp

@Composable
fun AiRecommendationsScreen(
    viewModel: AiRecommendationsViewModel = koinInject()
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions
    val navigation = LocalNavigation.current

    AiRecommendationsGridContent(
        state = state,
        actions = actions,
        onOpenCard = { card ->
            val key = MediaKey(
                provider = MediaProvider.Tmdb,
                type = card.mediaType,
                id = card.tmdbId.toString()
            )
            navigation.navigateTo(Screen.Details(key))
        }
    )

    AiSettingsDialog(
        editor = state.settingsEditor,
        settingsState = state.settingsState,
        actions = actions
    )
}

@Composable
private fun AiRecommendationsGridContent(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions,
    onOpenCard: (AiRecommendationCardDto) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val horizontalPadding = ((maxWidth - CONTENT_MAX_WIDTH) / 2).coerceAtLeast(MIN_HORIZONTAL_PADDING)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 440.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = VERTICAL_CONTENT_PADDING),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            aiPreambleItems(state = state, actions = actions)
            aiSessionsItems(state = state, actions = actions, onOpenCard = onOpenCard)
        }
    }
}

private fun LazyGridScope.aiPreambleItems(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions
) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        AiRecommendationsHeader(
            hasEffectiveKey = state.settingsState?.hasEffectiveKey == true,
            isUsingAdminShared = state.settingsState?.isUsingAdminSharedKey == true,
            onOpenSettings = actions.onOpenSettings
        )
    }
    item(span = { GridItemSpan(maxLineSpan) }) {
        AiRecommendationsBuilderCard(state = state, actions = actions)
    }
    state.runProgress?.let { progress ->
        item(span = { GridItemSpan(maxLineSpan) }) {
            AiRunProgressCard(progress = progress, onCancel = actions.onCancelRun)
        }
    }
    state.runError?.let { errorText ->
        item(span = { GridItemSpan(maxLineSpan) }) { AiErrorBanner(message = errorText) }
    }
}

private fun LazyGridScope.aiSessionsItems(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions,
    onOpenCard: (AiRecommendationCardDto) -> Unit
) {
    if (state.sessions.isNotEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_history_title),
                style = AvalonTheme.typography.sectionTitle,
                color = AvalonTheme.colors.textPrimary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
    state.sessions.forEach { session ->
        aiSessionItems(
            session = session,
            animateThisSession = session.id == state.justCompletedSessionId,
            actions = actions,
            onOpenCard = onOpenCard
        )
    }
}

private fun LazyGridScope.aiSessionItems(
    session: AiRecommendationSessionDto,
    animateThisSession: Boolean,
    actions: AiRecommendationsActions,
    onOpenCard: (AiRecommendationCardDto) -> Unit
) {
    item(key = "session_header_${session.id}", span = { GridItemSpan(maxLineSpan) }) {
        AiSessionHeaderCard(
            session = session,
            onToggleCollapsed = { actions.onToggleSessionCollapsed(session.id, !session.isCollapsed) },
            onDelete = { actions.onDeleteSession(session.id) }
        )
    }
    if (!session.isCollapsed && session.cards.isNotEmpty()) {
        itemsIndexed(
            items = session.cards,
            key = { _, card -> "${session.id}_${card.mediaType.name}_${card.tmdbId}" }
        ) { index, card ->
            AiRecommendationSlotCard(
                card = card,
                index = index,
                animateEntrance = animateThisSession,
                onClick = { onOpenCard(card) }
            )
        }
    }
}

@Composable
private fun AiErrorBanner(message: String) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.media,
        color = colors.bgSurface,
        border = BorderStroke(1.dp, colors.statusDanger)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(AvalonTheme.shapes.circle)
                    .background(colors.statusDanger)
            )
            AvalonText(
                text = message,
                style = AvalonTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
        }
    }
}
