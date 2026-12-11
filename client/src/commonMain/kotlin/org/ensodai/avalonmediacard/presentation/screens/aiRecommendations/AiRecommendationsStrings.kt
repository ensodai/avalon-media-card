package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations

import androidx.compose.runtime.Composable
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_entity_custom
import avalonmediacard.client.generated.resources.ai_recommendations_entity_person
import avalonmediacard.client.generated.resources.ai_recommendations_provider_gemini
import avalonmediacard.client.generated.resources.ai_recommendations_provider_openrouter
import avalonmediacard.client.generated.resources.ai_recommendations_provider_vertex_ai
import avalonmediacard.client.generated.resources.ai_recommendations_session_title_more_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_slot_clever_inversion
import avalonmediacard.client.generated.resources.ai_recommendations_slot_exact_nerve_hit
import avalonmediacard.client.generated.resources.ai_recommendations_slot_hidden_gem_classic
import avalonmediacard.client.generated.resources.ai_recommendations_slot_lateral_genre_shift
import avalonmediacard.client.generated.resources.ai_recommendations_source_custom_list
import avalonmediacard.client.generated.resources.ai_recommendations_source_high_rated
import avalonmediacard.client.generated.resources.ai_recommendations_source_planned
import avalonmediacard.client.generated.resources.ai_recommendations_source_recent_watched
import avalonmediacard.client.generated.resources.ai_recommendations_status_cancelled
import avalonmediacard.client.generated.resources.ai_recommendations_status_completed
import avalonmediacard.client.generated.resources.ai_recommendations_status_failed
import avalonmediacard.client.generated.resources.ai_recommendations_status_running
import avalonmediacard.client.generated.resources.ai_recommendations_target_mixed
import avalonmediacard.client.generated.resources.ai_recommendations_target_mixed_short
import avalonmediacard.client.generated.resources.ai_recommendations_target_movie
import avalonmediacard.client.generated.resources.ai_recommendations_target_tv
import avalonmediacard.client.generated.resources.details_meta_movie
import avalonmediacard.client.generated.resources.details_meta_series
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceKind
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSlotCategory
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val MAX_TITLE_ITEMS = 3

internal fun AiInputSourceKind.toTitleRes(): StringResource = when (this) {
    AiInputSourceKind.RECENT_WATCHED -> Res.string.ai_recommendations_source_recent_watched
    AiInputSourceKind.HIGH_RATED -> Res.string.ai_recommendations_source_high_rated
    AiInputSourceKind.PLANNED -> Res.string.ai_recommendations_source_planned
    AiInputSourceKind.CUSTOM_LIST -> Res.string.ai_recommendations_source_custom_list
}

@Composable
internal fun AiInputSourceDto.localizedTitle(): String = when (kind) {
    AiInputSourceKind.RECENT_WATCHED,
    AiInputSourceKind.HIGH_RATED,
    AiInputSourceKind.PLANNED -> stringResource(kind.toTitleRes())
    AiInputSourceKind.CUSTOM_LIST -> title
}

internal suspend fun AiInputSourceDto.resolveLocalizedTitle(): String = when (kind) {
    AiInputSourceKind.RECENT_WATCHED,
    AiInputSourceKind.HIGH_RATED,
    AiInputSourceKind.PLANNED -> getString(kind.toTitleRes())
    AiInputSourceKind.CUSTOM_LIST -> title
}

internal fun AiRecommendationSlotCategory.toLabelRes(): StringResource = when (this) {
    AiRecommendationSlotCategory.EXACT_NERVE_HIT -> Res.string.ai_recommendations_slot_exact_nerve_hit
    AiRecommendationSlotCategory.HIDDEN_GEM_CLASSIC -> Res.string.ai_recommendations_slot_hidden_gem_classic
    AiRecommendationSlotCategory.LATERAL_GENRE_SHIFT -> Res.string.ai_recommendations_slot_lateral_genre_shift
    AiRecommendationSlotCategory.CLEVER_INVERSION -> Res.string.ai_recommendations_slot_clever_inversion
}

internal fun AiRecommendationSessionStatus.toLabelRes(): StringResource = when (this) {
    AiRecommendationSessionStatus.RUNNING -> Res.string.ai_recommendations_status_running
    AiRecommendationSessionStatus.COMPLETED -> Res.string.ai_recommendations_status_completed
    AiRecommendationSessionStatus.FAILED -> Res.string.ai_recommendations_status_failed
    AiRecommendationSessionStatus.CANCELLED -> Res.string.ai_recommendations_status_cancelled
}

internal fun AiTargetMediaType.toLabelRes(): StringResource = when (this) {
    AiTargetMediaType.MOVIE -> Res.string.ai_recommendations_target_movie
    AiTargetMediaType.TV -> Res.string.ai_recommendations_target_tv
    AiTargetMediaType.MIXED -> Res.string.ai_recommendations_target_mixed
}

internal fun AiTargetMediaType.toSelectorLabelRes(): StringResource = when (this) {
    AiTargetMediaType.MOVIE -> Res.string.ai_recommendations_target_movie
    AiTargetMediaType.TV -> Res.string.ai_recommendations_target_tv
    AiTargetMediaType.MIXED -> Res.string.ai_recommendations_target_mixed_short
}

internal fun AiProviderType.toLabelRes(): StringResource = when (this) {
    AiProviderType.GEMINI -> Res.string.ai_recommendations_provider_gemini
    AiProviderType.OPENROUTER -> Res.string.ai_recommendations_provider_openrouter
    AiProviderType.VERTEX_AI -> Res.string.ai_recommendations_provider_vertex_ai
}

internal fun EntityType.toMediaTypeLabelRes(): StringResource = when (this) {
    EntityType.MOVIE -> Res.string.details_meta_movie
    EntityType.TV -> Res.string.details_meta_series
    EntityType.PERSON -> Res.string.ai_recommendations_entity_person
    EntityType.CUSTOM -> Res.string.ai_recommendations_entity_custom
}

internal suspend fun buildAiSessionTitle(snapshot: AiRecommendationsUiState): String {
    val selectedSource = snapshot.selectedSourceId?.let { id ->
        snapshot.inputSources.firstOrNull { it.id == id }
    }
    if (selectedSource != null) return selectedSource.resolveLocalizedTitle()
    val names = snapshot.selectedItems.take(MAX_TITLE_ITEMS).joinToString(", ") { it.title }
    val rest = snapshot.selectedItems.size - MAX_TITLE_ITEMS
    return if (rest > 0) {
        getString(Res.string.ai_recommendations_session_title_more_fmt, names, rest)
    } else {
        names
    }
}
