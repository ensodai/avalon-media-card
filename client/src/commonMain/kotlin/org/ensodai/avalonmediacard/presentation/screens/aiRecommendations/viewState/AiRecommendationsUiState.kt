package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState

import androidx.compose.runtime.Immutable
import org.ensodai.avalonmediacard.contract.model.AiCandidatePreviewDto
import org.ensodai.avalonmediacard.contract.model.AiCandidateVerdictDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationWave
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.presentation.core.mvi.BaseViewState

private const val DEFAULT_VERTEX_LOCATION = "global"

enum class AiInputSelectionMode {
    MANUAL,
    LIST
}

enum class AiSettingsTab {
    PERSONAL,
    ADMIN
}

@Immutable
internal data class WaveDisplayText(
    val title: String,
    val detail: String
)

@Immutable
data class AiRunProgressUiState(
    val sessionId: String = "",
    val waveNumber: Int = 0,
    val totalWaves: Int = AiRecommendationWave.entries.size,
    val title: String = "",
    val detail: String = "",
    val redThreadSummary: String? = null,
    val groundingStatsText: String? = null,
    val criticSummaryText: String? = null,
    val candidatePool: List<AiCandidatePreviewDto> = emptyList(),
    val criticVerdicts: Map<Int, AiCandidateVerdictDto> = emptyMap()
)

@Immutable
data class AiSettingsEditorUiState(
    val isOpen: Boolean = false,
    val activeTab: AiSettingsTab = AiSettingsTab.PERSONAL,
    val personalProvider: AiProviderType = AiProviderType.GEMINI,
    val personalApiKeyInput: String = "",
    val personalClearKey: Boolean = false,
    val personalVertexLocation: String = DEFAULT_VERTEX_LOCATION,
    val personalModels: AiModelRoutingDto = AiModelRoutingDto("", "", "", ""),
    val adminProvider: AiProviderType = AiProviderType.GEMINI,
    val adminApiKeyInput: String = "",
    val adminClearKey: Boolean = false,
    val adminShareWithUsers: Boolean = true,
    val adminVertexLocation: String = DEFAULT_VERTEX_LOCATION,
    val adminModels: AiModelRoutingDto = AiModelRoutingDto("", "", "", ""),
    val isSaving: Boolean = false,
    val isTesting: Boolean = false,
    val testResultMessage: String? = null,
    val testSuccess: Boolean? = null
)

@Immutable
data class AiRecommendationsUiState(
    val isInitialLoading: Boolean = true,
    val settingsState: AiSettingsStateDto? = null,
    val selectionMode: AiInputSelectionMode = AiInputSelectionMode.MANUAL,
    val inputSources: List<AiInputSourceDto> = emptyList(),
    val selectedSourceId: String? = null,
    val isLoadingSourceItems: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<AiRecommendationInputItemDto> = emptyList(),
    val selectedItems: List<AiRecommendationInputItemDto> = emptyList(),
    val targetMediaType: AiTargetMediaType = AiTargetMediaType.MOVIE,
    val userNote: String = "",
    val includeRemakeOriginals: Boolean = false,
    val isRunning: Boolean = false,
    val runProgress: AiRunProgressUiState? = null,
    val runError: String? = null,
    val sessions: List<AiRecommendationSessionDto> = emptyList(),
    val activeSessionId: String? = null,
    val justCompletedSessionId: String? = null,
    val settingsEditor: AiSettingsEditorUiState = AiSettingsEditorUiState()
) : BaseViewState()
