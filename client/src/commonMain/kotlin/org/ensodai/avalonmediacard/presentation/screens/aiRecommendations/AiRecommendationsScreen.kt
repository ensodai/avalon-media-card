package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_back_to_list
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiBottomLaunchDock
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiCardDetailDrawerOverlay
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiEditorialSessionHeader
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiPosterRecommendationCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiRecommendationsBuilderCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiRunProgressCard
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiSessionsSidebarColumn
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiSettingsDialog
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.AiUnfinishedSessionView
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val TWO_COLUMN_BREAKPOINT = 840.dp
private val SIDEBAR_WIDTH = 276.dp
private val STAGE_MAX_WIDTH = 1040.dp
private val STAGE_PADDING_H = 36.dp
private val STAGE_PADDING_V = 28.dp
private val COMPOSER_MAX_WIDTH = 920.dp
private val POSTER_GRID_MIN_WIDTH = 200.dp

@Composable
fun AiRecommendationsScreen(viewModel: AiRecommendationsViewModel = koinInject()) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions
    val selectedSession = rememberSelectedSession(state.sessions, state.activeSessionId)
    var isNewPickMode by remember(state.sessions.isEmpty(), state.justCompletedSessionId) {
        mutableStateOf(state.sessions.isEmpty())
    }
    var showMobileList by remember { mutableStateOf(false) }
    var selectedCardIndex by remember { mutableStateOf<Int?>(null) }
    val openComposer: () -> Unit = {
        isNewPickMode = true
        showMobileList = false
        selectedCardIndex = null
    }
    val rerunWithEdits: (AiRecommendationSessionDto) -> Unit = { session ->
        actions.onRestoreSession(session)
        openComposer()
    }
    Box(modifier = Modifier.fillMaxSize()) {
        AiWorkspaceLayout(
            state, selectedSession, isNewPickMode || state.sessions.isEmpty(), showMobileList, selectedCardIndex,
            openComposer,
            { sessionId ->
                isNewPickMode = false
                showMobileList = false
                selectedCardIndex = null
                actions.onSelectSession(sessionId)
            },
            { showMobileList = true }, { selectedCardIndex = it }, rerunWithEdits, actions
        )
        DetailDrawerHost(
            cards = if (!isNewPickMode) selectedSession?.cards.orEmpty() else emptyList(),
            selectedCardIndex = selectedCardIndex,
            onSelectIndex = { selectedCardIndex = it }
        )
    }
    AiSettingsDialog(editor = state.settingsEditor, settingsState = state.settingsState, actions = actions)
}

@Composable
private fun rememberSelectedSession(
    sessions: List<AiRecommendationSessionDto>,
    activeSessionId: String?
): AiRecommendationSessionDto? = remember(sessions, activeSessionId) {
    sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
}

@Composable
private fun DetailDrawerHost(
    cards: List<AiRecommendationCardDto>,
    selectedCardIndex: Int?,
    onSelectIndex: (Int?) -> Unit
) {
    val navigation = LocalNavigation.current
    AiCardDetailDrawerOverlay(
        cards = cards,
        selectedIndex = selectedCardIndex,
        onSelectIndex = { onSelectIndex(it) },
        onDismiss = { onSelectIndex(null) },
        onOpenCard = { card ->
            val key = MediaKey(MediaProvider.Tmdb, card.mediaType, card.tmdbId.toString())
            navigation.navigateTo(Screen.Details(key))
        }
    )
}

@Composable
private fun AiWorkspaceLayout(
    state: AiRecommendationsUiState,
    selectedSession: AiRecommendationSessionDto?,
    isNewPickMode: Boolean,
    showMobileList: Boolean,
    selectedCardIndex: Int?,
    onNewPick: () -> Unit,
    onSelectSession: (String) -> Unit,
    onShowMobileList: () -> Unit,
    onSelectCard: (Int) -> Unit,
    onRerunWithEdits: (AiRecommendationSessionDto) -> Unit,
    actions: AiRecommendationsActions
) {
    val hasEffectiveKey = state.settingsState?.hasEffectiveKey == true
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= TWO_COLUMN_BREAKPOINT
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                AiSessionsSidebarColumn(
                    state.sessions, selectedSession?.id, isNewPickMode, state.isRunning, hasEffectiveKey,
                    onNewPick, onSelectSession, actions.onOpenSettings, Modifier.width(SIDEBAR_WIDTH)
                )
                Box(Modifier.width(1.dp).fillMaxHeight().background(AvalonTheme.colors.borderSubtle))
                AiRightStage(
                    state, selectedSession, isNewPickMode, selectedCardIndex, false,
                    onShowMobileList, onSelectCard, onRerunWithEdits, actions, Modifier.weight(1f)
                )
            }
        } else if (showMobileList) {
            AiSessionsSidebarColumn(
                state.sessions, selectedSession?.id, isNewPickMode, state.isRunning, hasEffectiveKey,
                onNewPick, onSelectSession, actions.onOpenSettings, Modifier.fillMaxSize()
            )
        } else {
            AiRightStage(
                state, selectedSession, isNewPickMode, selectedCardIndex, true,
                onShowMobileList, onSelectCard, onRerunWithEdits, actions, Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun AiRightStage(
    state: AiRecommendationsUiState,
    selectedSession: AiRecommendationSessionDto?,
    isNewPickMode: Boolean,
    selectedCardIndex: Int?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSelectCard: (Int) -> Unit,
    onRerunWithEdits: (AiRecommendationSessionDto) -> Unit,
    actions: AiRecommendationsActions,
    modifier: Modifier = Modifier
) {
    val isUnfinished = selectedSession != null &&
        (selectedSession.status == AiRecommendationSessionStatus.FAILED || selectedSession.cards.isEmpty())
    Column(modifier = modifier.fillMaxHeight().background(AvalonTheme.colors.bgCanvas)) {
        if (showBackButton) {
            BackToListBar(onBack = onBack)
        }
        when {
            state.runProgress != null -> RunningStage(state, actions.onCancelRun)
            isNewPickMode -> NewPickStage(state, actions)
            selectedSession != null && isUnfinished -> UnfinishedStage(selectedSession, onRerunWithEdits, actions)
            selectedSession != null -> CompletedSessionStage(
                selectedSession, selectedSession.id == state.justCompletedSessionId,
                selectedCardIndex, { onRerunWithEdits(selectedSession) },
                { actions.onDeleteSession(selectedSession.id) }, onSelectCard
            )
            else -> NewPickStage(state, actions)
        }
    }
}

@Composable
private fun BackToListBar(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_back_to_list),
            onClick = onBack,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact,
            leadingIcon = { AvalonIcon(Lucide.ArrowLeft, null, modifier = Modifier.size(16.dp)) }
        )
    }
}

@Composable
private fun NewPickStage(state: AiRecommendationsUiState, actions: AiRecommendationsActions) {
    val hasEffectiveKey = state.settingsState?.hasEffectiveKey == true
    val showDock = state.selectedItems.isNotEmpty()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 64.dp, bottom = if (showDock) 96.dp else STAGE_PADDING_V),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            AiRecommendationsBuilderCard(
                state = state,
                actions = actions,
                horizontalPadding = STAGE_PADDING_H,
                contentMaxWidth = COMPOSER_MAX_WIDTH
            )
            state.runError?.let {
                Box(modifier = Modifier.padding(horizontal = STAGE_PADDING_H)) { AiErrorBanner(message = it) }
            }
        }
        AnimatedVisibility(
            visible = showDock,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            AiBottomLaunchDock(state = state, hasEffectiveKey = hasEffectiveKey, actions = actions)
        }
    }
}

@Composable
private fun RunningStage(state: AiRecommendationsUiState, onCancel: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = STAGE_PADDING_H, vertical = STAGE_PADDING_V),
        contentAlignment = Alignment.TopCenter
    ) {
        state.runProgress?.let { progress ->
            AiRunProgressCard(progress, onCancel, Modifier.widthIn(max = COMPOSER_MAX_WIDTH))
        }
    }
}

@Composable
private fun UnfinishedStage(
    session: AiRecommendationSessionDto,
    onRerunWithEdits: (AiRecommendationSessionDto) -> Unit,
    actions: AiRecommendationsActions
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = STAGE_PADDING_H, vertical = STAGE_PADDING_V),
        contentAlignment = Alignment.TopCenter
    ) {
        AiUnfinishedSessionView(
            session = session,
            onRetry = { actions.onRetrySession(session) },
            onRerunWithEdits = { onRerunWithEdits(session) },
            onDelete = { actions.onDeleteSession(session.id) },
            modifier = Modifier.widthIn(max = COMPOSER_MAX_WIDTH)
        )
    }
}

@Composable
private fun CompletedSessionStage(
    session: AiRecommendationSessionDto,
    animateEntrance: Boolean,
    selectedCardIndex: Int?,
    onRerunWithEdits: () -> Unit,
    onDelete: () -> Unit,
    onSelectCard: (Int) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val horizontalPadding = ((maxWidth - STAGE_MAX_WIDTH) / 2).coerceAtLeast(STAGE_PADDING_H)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = POSTER_GRID_MIN_WIDTH),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = STAGE_PADDING_V),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item(key = "editorial_header_${session.id}", span = { GridItemSpan(maxLineSpan) }) {
                AiEditorialSessionHeader(session = session, onEditRequest = onRerunWithEdits, onDelete = onDelete)
            }
            itemsIndexed(
                items = session.cards,
                key = { _, card -> "${session.id}_${card.mediaType.name}_${card.tmdbId}" }
            ) { index, card ->
                AiPosterRecommendationCard(
                    card = card,
                    index = index,
                    animateEntrance = animateEntrance,
                    isSelected = index == selectedCardIndex,
                    onClick = { onSelectCard(index) }
                )
            }
        }
    }
}

@Composable
private fun AiErrorBanner(message: String) {
    val colors = AvalonTheme.colors
    AvalonSurface(modifier = Modifier.fillMaxWidth(), shape = AvalonTheme.shapes.media, color = colors.bgSurface) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(colors.statusDanger))
            AvalonText(text = message, style = AvalonTheme.typography.bodyMedium, color = colors.textPrimary)
        }
    }
}
