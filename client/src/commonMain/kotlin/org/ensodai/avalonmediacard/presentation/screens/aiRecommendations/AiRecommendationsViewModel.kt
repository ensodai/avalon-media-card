package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_critic_summary_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_grounding_stats_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_run_connection_error
import avalonmediacard.client.generated.resources.ai_recommendations_run_starting_detail
import avalonmediacard.client.generated.resources.ai_recommendations_run_starting_title
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationProgressEvent
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.contract.model.StartAiRecommendationRequest
import org.ensodai.avalonmediacard.domain.model.AiSessionId
import org.ensodai.avalonmediacard.domain.model.AiSourceId
import org.ensodai.avalonmediacard.domain.model.SearchQuery
import org.ensodai.avalonmediacard.domain.repository.AiRecommendationsRepository
import org.ensodai.avalonmediacard.presentation.core.mvi.BaseViewModel
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsSettingsHandler
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.buildEditorFromSettings
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRunProgressUiState
import org.jetbrains.compose.resources.getString
import org.koin.core.annotation.Factory

private const val SEARCH_DEBOUNCE_MS = 350L
private const val MIN_SEARCH_LENGTH = 2

@Factory
class AiRecommendationsViewModel(
    private val repository: AiRecommendationsRepository
) : BaseViewModel<AiRecommendationsUiState, AiRecommendationsActions>(
    initialState = AiRecommendationsUiState()
) {
    private var searchJob: Job? = null
    private var runJob: Job? = null

    private val settingsHandler = AiRecommendationsSettingsHandler(
        repository = repository,
        scope = viewModelScope,
        readState = { viewState.value },
        updateState = { transform -> updateViewState(transform) }
    )

    override val actions = AiRecommendationsActions(
        onSelectMode = { mode -> updateViewState { it.copy(selectionMode = mode) } },
        onSelectSource = ::selectSource,
        onSearchQueryChange = ::onSearchQueryChange,
        onToggleItem = ::toggleItem,
        onClearSelectedItems = { updateViewState { it.copy(selectedItems = emptyList(), selectedSourceId = null) } },
        onSelectTargetMediaType = { target -> updateViewState { it.copy(targetMediaType = target) } },
        onUserNoteChange = { note -> updateViewState { it.copy(userNote = note) } },
        onToggleIncludeRemakes = { enabled -> updateViewState { it.copy(includeRemakeOriginals = enabled) } },
        onStartRun = ::startRun,
        onCancelRun = ::cancelRun,
        onSelectSession = { sessionId -> updateViewState { it.copy(activeSessionId = sessionId) } },
        onRestoreSession = ::restoreSession,
        onRetrySession = { session ->
            restoreSession(session)
            startRun()
        },
        onToggleSessionCollapsed = ::toggleSessionCollapsed,
        onDeleteSession = ::deleteSession,
        onOpenSettings = settingsHandler::openSettings,
        onCloseSettings = settingsHandler::closeSettings,
        onSelectSettingsTab = settingsHandler::selectTab,
        onChangeProvider = settingsHandler::changeProvider,
        onChangeApiKey = { value -> settingsHandler.setApiKey(value, clear = false) },
        onClearApiKey = { settingsHandler.setApiKey("", clear = true) },
        onChangeVertexLocation = settingsHandler::changeVertexLocation,
        onChangeShareWithUsers = { share ->
            updateViewState { it.copy(settingsEditor = it.settingsEditor.copy(adminShareWithUsers = share)) }
        },
        onChangeModels = settingsHandler::changeModels,
        onResetDefaultModels = settingsHandler::resetDefaultModels,
        onSaveSettings = settingsHandler::saveSettings,
        onTestConnection = settingsHandler::testConnection
    )

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            updateViewState { it.copy(isInitialLoading = true) }
            suspendRunCatching {
                val settings = repository.getAiSettings()
                val sources = repository.getInputSources()
                val sessions = repository.getRecommendationSessions()
                val runningSession = sessions.firstOrNull { it.status == AiRecommendationSessionStatus.RUNNING }
                updateViewState { state ->
                    val defaultActiveId = state.activeSessionId
                        ?.takeIf { id -> sessions.any { it.id == id } }
                        ?: sessions.firstOrNull {
                            it.status == AiRecommendationSessionStatus.COMPLETED && it.cards.isNotEmpty()
                        }?.id
                    state.copy(
                        isInitialLoading = false,
                        settingsState = settings,
                        inputSources = sources,
                        sessions = sessions,
                        activeSessionId = defaultActiveId,
                        settingsEditor = buildEditorFromSettings(settings, state.settingsEditor.isOpen)
                    )
                }
                if (runningSession != null) {
                    runJob?.cancel()
                    runJob = attachRunningSession(
                        viewModelScope, repository, runningSession, ::updateViewState, ::handleProgressEvent
                    )
                }
            }.onFailure {
                updateViewState { current -> current.copy(isInitialLoading = false) }
            }
        }
    }

    private fun selectSource(sourceId: String) {
        viewModelScope.launch {
            updateViewState { it.copy(selectedSourceId = sourceId, isLoadingSourceItems = true) }
            suspendRunCatching { repository.getInputSourceItems(AiSourceId(sourceId)) }
                .onSuccess { items ->
                    updateViewState { it.copy(isLoadingSourceItems = false, selectedItems = items) }
                }
                .onFailure { updateViewState { current -> current.copy(isLoadingSourceItems = false) } }
        }
    }

    private fun onSearchQueryChange(query: String) {
        updateViewState { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < MIN_SEARCH_LENGTH) {
            updateViewState { it.copy(isSearching = false, searchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            updateViewState { it.copy(isSearching = true) }
            suspendRunCatching { repository.searchMediaForInput(SearchQuery(trimmed)) }
                .onSuccess { results -> updateViewState { it.copy(isSearching = false, searchResults = results) } }
                .onFailure { updateViewState { current -> current.copy(isSearching = false) } }
        }
    }

    private fun toggleItem(item: AiRecommendationInputItemDto) {
        updateViewState { state ->
            val exists = state.selectedItems.any { it.mediaId == item.mediaId && it.mediaType == item.mediaType }
            val next = if (exists) {
                state.selectedItems.filterNot { it.mediaId == item.mediaId && it.mediaType == item.mediaType }
            } else {
                state.selectedItems + item
            }
            state.copy(selectedItems = next, selectedSourceId = null)
        }
    }

    private fun startRun() {
        val snapshot = viewState.value
        if (snapshot.isRunning || snapshot.selectedItems.isEmpty()) return
        runJob?.cancel()
        runJob = viewModelScope.launch {
            val request = StartAiRecommendationRequest(
                title = buildAiSessionTitle(snapshot),
                targetMediaType = snapshot.targetMediaType,
                inputItems = snapshot.selectedItems,
                userNote = snapshot.userNote.trim().takeIf { it.isNotEmpty() },
                includeRemakeOriginals = snapshot.includeRemakeOriginals
            )
            val startingTitle = getString(Res.string.ai_recommendations_run_starting_title)
            val startingDetail = getString(Res.string.ai_recommendations_run_starting_detail)
            val connectionError = getString(Res.string.ai_recommendations_run_connection_error)
            updateViewState {
                it.copy(
                    isRunning = true,
                    runError = null,
                    justCompletedSessionId = null,
                    runProgress = AiRunProgressUiState(title = startingTitle, detail = startingDetail)
                )
            }
            suspendRunCatching {
                repository.startRecommendationRun(request).collect(::handleProgressEvent)
            }.onFailure { e ->
                updateViewState { it.copy(isRunning = false, runError = e.message ?: connectionError) }
            }
        }
    }

    private suspend fun handleProgressEvent(event: AiRecommendationProgressEvent) {
        when (event) {
            is AiRecommendationProgressEvent.WaveStarted -> {
                val display = resolveWaveDisplayText(event.wave)
                updateProgress { it.withResolvedWave(event, display) }
            }
            is AiRecommendationProgressEvent.RedThreadDiscovered ->
                updateProgress { it.copy(redThreadSummary = event.summary) }
            is AiRecommendationProgressEvent.TmdbGroundingStats -> {
                val stats = getString(
                    Res.string.ai_recommendations_grounding_stats_fmt,
                    event.totalCandidates, event.verifiedCount, event.filteredOutCount
                )
                updateProgress { it.copy(groundingStatsText = stats) }
            }
            is AiRecommendationProgressEvent.CriticSummary -> {
                val summary = getString(
                    Res.string.ai_recommendations_critic_summary_fmt, event.rejectedCount, event.passedCount
                )
                updateProgress { it.copy(criticSummaryText = summary) }
            }
            is AiRecommendationProgressEvent.CandidatePoolDiscovered ->
                updateProgress { it.copy(candidatePool = event.candidates) }
            is AiRecommendationProgressEvent.CriticVerdictsDiscovered ->
                updateProgress { it.copy(criticVerdicts = event.verdicts.associateBy { v -> v.tmdbId }) }
            is AiRecommendationProgressEvent.Completed -> updateViewState { state ->
                val updated = listOf(event.session) + state.sessions.filterNot { it.id == event.session.id }
                state.copy(
                    isRunning = false, runProgress = null, sessions = updated,
                    activeSessionId = event.session.id, justCompletedSessionId = event.session.id
                )
            }
            is AiRecommendationProgressEvent.Failed -> {
                val errorText = event.failure.toLocalizedMessage()
                updateViewState { it.copy(isRunning = false, runProgress = null, runError = errorText) }
            }
        }
    }

    private fun updateProgress(transform: (AiRunProgressUiState) -> AiRunProgressUiState) {
        updateViewState { state ->
            state.copy(runProgress = transform(state.runProgress ?: AiRunProgressUiState()))
        }
    }

    private fun cancelRun() {
        runJob?.cancel()
        runJob = null
        updateViewState { it.copy(isRunning = false, runProgress = null) }
    }

    private fun toggleSessionCollapsed(sessionId: String, collapsed: Boolean) {
        updateViewState { state ->
            state.copy(
                sessions = state.sessions.map {
                    if (it.id == sessionId) it.copy(isCollapsed = collapsed) else it
                }
            )
        }
        viewModelScope.launch {
            suspendRunCatching { repository.setSessionCollapsed(AiSessionId(sessionId), collapsed) }.let { }
        }
    }

    private fun deleteSession(sessionId: String) {
        updateViewState { state ->
            val remaining = state.sessions.filterNot { it.id == sessionId }
            val nextActiveId = if (state.activeSessionId == sessionId) {
                remaining.firstOrNull {
                    it.status == AiRecommendationSessionStatus.COMPLETED && it.cards.isNotEmpty()
                }?.id
            } else {
                state.activeSessionId
            }
            state.copy(sessions = remaining, activeSessionId = nextActiveId)
        }
        viewModelScope.launch { suspendRunCatching { repository.deleteSession(AiSessionId(sessionId)) }.let { } }
    }

    private fun restoreSession(session: AiRecommendationSessionDto) {
        updateViewState { state ->
            state.copy(
                selectedItems = session.inputItems,
                selectedSourceId = null,
                targetMediaType = session.targetMediaType,
                userNote = session.userNote.orEmpty(),
                runError = null
            )
        }
    }
}

private fun attachRunningSession(
    scope: CoroutineScope,
    repository: AiRecommendationsRepository,
    session: AiRecommendationSessionDto,
    updateState: ((AiRecommendationsUiState) -> AiRecommendationsUiState) -> Unit,
    onEvent: suspend (AiRecommendationProgressEvent) -> Unit
): Job = scope.launch {
    updateState {
        it.copy(
            isRunning = true,
            runProgress = AiRunProgressUiState(sessionId = session.id, redThreadSummary = session.redThreadSummary)
        )
    }
    var receivedAny = false
    suspendRunCatching {
        repository.attachToSession(AiSessionId(session.id)).collect { event ->
            receivedAny = true
            onEvent(event)
        }
    }.let { }
    if (!receivedAny) {
        updateState { it.copy(isRunning = false, runProgress = null) }
    }
}
