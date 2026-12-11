package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_error_card_generation_empty
import avalonmediacard.client.generated.resources.ai_recommendations_error_critic_rejected_all
import avalonmediacard.client.generated.resources.ai_recommendations_error_decomposition_empty
import avalonmediacard.client.generated.resources.ai_recommendations_error_empty_input
import avalonmediacard.client.generated.resources.ai_recommendations_error_empty_response_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_error_hydration_failed
import avalonmediacard.client.generated.resources.ai_recommendations_error_invalid_model_json
import avalonmediacard.client.generated.resources.ai_recommendations_error_key_not_configured
import avalonmediacard.client.generated.resources.ai_recommendations_error_missing_credentials
import avalonmediacard.client.generated.resources.ai_recommendations_error_no_grounded_candidates
import avalonmediacard.client.generated.resources.ai_recommendations_error_output_truncated
import avalonmediacard.client.generated.resources.ai_recommendations_error_pipeline
import avalonmediacard.client.generated.resources.ai_recommendations_error_profile_empty
import avalonmediacard.client.generated.resources.ai_recommendations_error_researchers_failed
import avalonmediacard.client.generated.resources.ai_recommendations_error_strategy_empty
import avalonmediacard.client.generated.resources.ai_recommendations_error_unauthorized
import avalonmediacard.client.generated.resources.ai_recommendations_test_connection_success_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_wave_0_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_0_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_1_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_1_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_2_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_2_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_3_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_3_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_4_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_4_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_5_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_5_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_6_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_6_title
import avalonmediacard.client.generated.resources.ai_recommendations_wave_7_detail
import avalonmediacard.client.generated.resources.ai_recommendations_wave_7_title
import org.ensodai.avalonmediacard.contract.model.AiConnectionTestResultDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.contract.model.AiRecommendationProgressEvent
import org.ensodai.avalonmediacard.contract.model.AiRecommendationWave
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRunProgressUiState
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.WaveDisplayText
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal fun AiRecommendationWave.toTitleRes(): StringResource = when (this) {
    AiRecommendationWave.TMDB_HYDRATION -> Res.string.ai_recommendations_wave_0_title
    AiRecommendationWave.NARRATIVE_DNA -> Res.string.ai_recommendations_wave_1_title
    AiRecommendationWave.RED_THREAD -> Res.string.ai_recommendations_wave_2_title
    AiRecommendationWave.SEARCH_STRATEGY -> Res.string.ai_recommendations_wave_3_title
    AiRecommendationWave.RESEARCHERS -> Res.string.ai_recommendations_wave_4_title
    AiRecommendationWave.TMDB_GROUNDING -> Res.string.ai_recommendations_wave_5_title
    AiRecommendationWave.CRITIC_PORTFOLIO -> Res.string.ai_recommendations_wave_6_title
    AiRecommendationWave.CARD_WRITING -> Res.string.ai_recommendations_wave_7_title
}

internal fun AiRecommendationWave.toDetailRes(): StringResource = when (this) {
    AiRecommendationWave.TMDB_HYDRATION -> Res.string.ai_recommendations_wave_0_detail
    AiRecommendationWave.NARRATIVE_DNA -> Res.string.ai_recommendations_wave_1_detail
    AiRecommendationWave.RED_THREAD -> Res.string.ai_recommendations_wave_2_detail
    AiRecommendationWave.SEARCH_STRATEGY -> Res.string.ai_recommendations_wave_3_detail
    AiRecommendationWave.RESEARCHERS -> Res.string.ai_recommendations_wave_4_detail
    AiRecommendationWave.TMDB_GROUNDING -> Res.string.ai_recommendations_wave_5_detail
    AiRecommendationWave.CRITIC_PORTFOLIO -> Res.string.ai_recommendations_wave_6_detail
    AiRecommendationWave.CARD_WRITING -> Res.string.ai_recommendations_wave_7_detail
}

internal suspend fun resolveWaveDisplayText(wave: AiRecommendationWave): WaveDisplayText =
    WaveDisplayText(
        title = getString(wave.toTitleRes()),
        detail = getString(wave.toDetailRes())
    )

internal fun AiRunProgressUiState.withResolvedWave(
    event: AiRecommendationProgressEvent.WaveStarted,
    display: WaveDisplayText
): AiRunProgressUiState = copy(
    sessionId = event.sessionId,
    waveNumber = event.wave.stepIndex,
    totalWaves = AiRecommendationWave.entries.size,
    title = display.title,
    detail = display.detail
)

internal suspend fun AiRecommendationFailure.toLocalizedMessage(): String = when (this) {
    is AiRecommendationFailure.RequestError -> getString(toMessageRes())
    is AiRecommendationFailure.StageError -> getString(toMessageRes())
    is AiRecommendationFailure.RuntimeError -> toLocalizedRuntimeMessage()
}

private fun AiRecommendationFailure.RequestError.toMessageRes(): StringResource = when (this) {
    AiRecommendationFailure.RequestError.Unauthorized -> Res.string.ai_recommendations_error_unauthorized
    AiRecommendationFailure.RequestError.KeyNotConfigured -> Res.string.ai_recommendations_error_key_not_configured
    AiRecommendationFailure.RequestError.EmptyInput -> Res.string.ai_recommendations_error_empty_input
    AiRecommendationFailure.RequestError.TmdbHydrationFailed -> Res.string.ai_recommendations_error_hydration_failed
}

private fun AiRecommendationFailure.StageError.toMessageRes(): StringResource = when (this) {
    AiRecommendationFailure.StageError.DecompositionEmpty -> Res.string.ai_recommendations_error_decomposition_empty
    AiRecommendationFailure.StageError.ProfileEmpty -> Res.string.ai_recommendations_error_profile_empty
    AiRecommendationFailure.StageError.StrategyEmpty -> Res.string.ai_recommendations_error_strategy_empty
    AiRecommendationFailure.StageError.ResearchersFailed -> Res.string.ai_recommendations_error_researchers_failed
    AiRecommendationFailure.StageError.NoGroundedCandidates ->
        Res.string.ai_recommendations_error_no_grounded_candidates
    AiRecommendationFailure.StageError.CriticRejectedAll -> Res.string.ai_recommendations_error_critic_rejected_all
    AiRecommendationFailure.StageError.CardGenerationEmpty ->
        Res.string.ai_recommendations_error_card_generation_empty
}

private suspend fun AiRecommendationFailure.RuntimeError.toLocalizedRuntimeMessage(): String = when (this) {
    is AiRecommendationFailure.RuntimeError.InvalidModelJson ->
        getString(Res.string.ai_recommendations_error_invalid_model_json)
    is AiRecommendationFailure.RuntimeError.OutputTruncated ->
        getString(Res.string.ai_recommendations_error_output_truncated)
    is AiRecommendationFailure.RuntimeError.ProviderError ->
        detail.ifBlank { "[$errorCode] $stageName" }
    is AiRecommendationFailure.RuntimeError.UnexpectedPipelineError ->
        detail.ifBlank { getString(Res.string.ai_recommendations_error_pipeline) }
}

internal suspend fun AiConnectionTestResultDto.toStatusBanner(): Pair<Boolean, String> = when (this) {
    is AiConnectionTestResultDto.Connected ->
        true to getString(Res.string.ai_recommendations_test_connection_success_fmt, model)
    AiConnectionTestResultDto.MissingCredentials ->
        false to getString(Res.string.ai_recommendations_error_missing_credentials)
    is AiConnectionTestResultDto.EmptyResponse ->
        false to getString(Res.string.ai_recommendations_error_empty_response_fmt, model, finishReason)
    is AiConnectionTestResultDto.Failed ->
        false to "[$errorCode] $detail"
}
