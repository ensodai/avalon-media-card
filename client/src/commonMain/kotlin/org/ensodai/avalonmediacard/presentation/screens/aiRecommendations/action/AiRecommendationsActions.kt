package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action

import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.presentation.core.mvi.BaseActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiInputSelectionMode
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsTab

data class AiRecommendationsActions(
    val onSelectMode: (AiInputSelectionMode) -> Unit,
    val onSelectSource: (String) -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onToggleItem: (AiRecommendationInputItemDto) -> Unit,
    val onClearSelectedItems: () -> Unit,
    val onSelectTargetMediaType: (AiTargetMediaType) -> Unit,
    val onUserNoteChange: (String) -> Unit,
    val onToggleIncludeRemakes: (Boolean) -> Unit,
    val onStartRun: () -> Unit,
    val onCancelRun: () -> Unit,
    val onSelectSession: (String) -> Unit,
    val onRestoreSession: (AiRecommendationSessionDto) -> Unit,
    val onRetrySession: (AiRecommendationSessionDto) -> Unit,
    val onToggleSessionCollapsed: (String, Boolean) -> Unit,
    val onDeleteSession: (String) -> Unit,
    val onOpenSettings: () -> Unit,
    val onCloseSettings: () -> Unit,
    val onSelectSettingsTab: (AiSettingsTab) -> Unit,
    val onChangeProvider: (AiProviderType) -> Unit,
    val onChangeApiKey: (String) -> Unit,
    val onClearApiKey: () -> Unit,
    val onChangeVertexLocation: (String) -> Unit,
    val onChangeShareWithUsers: (Boolean) -> Unit,
    val onChangeModels: (AiModelRoutingDto) -> Unit,
    val onResetDefaultModels: () -> Unit,
    val onSaveSettings: () -> Unit,
    val onTestConnection: () -> Unit
) : BaseActions()
