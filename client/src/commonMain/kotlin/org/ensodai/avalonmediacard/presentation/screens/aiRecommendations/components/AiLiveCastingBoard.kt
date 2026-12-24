package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_casting_filtered_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_casting_passed
import avalonmediacard.client.generated.resources.ai_recommendations_casting_pool_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_casting_rejected
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.AiCandidatePreviewDto
import org.ensodai.avalonmediacard.contract.model.AiCandidateVerdictDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val POSTER_WIDTH_DP = 76
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val TILE_SPACING_DP = 10
private const val STAGGER_STEP_MS = 35L
private const val MAX_STAGGER_DELAY_MS = 420L
private const val ENTRANCE_DURATION_MS = 320
private const val ENTRANCE_OFFSET_PX = 18f
private const val VERDICT_ANIM_MS = 420
private const val REJECTED_ALPHA = 0.28f
private const val REJECTED_SCALE = 0.92f
private const val FULL_ALPHA = 1f
private const val FULL_SCALE = 1f
private const val FULL_SATURATION = 1f
private const val ZERO_SATURATION = 0f
private const val BORDER_ALPHA_PASSED = 0.65f
private const val VERDICT_DETAIL_MAX_WIDTH_DP = 640

@Immutable
private data class CastingTileVisual(
    val alpha: Float,
    val translationY: Float,
    val scale: Float,
    val colorFilter: ColorFilter?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiLiveCastingBoard(
    candidates: List<AiCandidatePreviewDto>,
    verdicts: Map<Int, AiCandidateVerdictDto>,
    modifier: Modifier = Modifier
) {
    var selectedTmdbId by remember { mutableStateOf<Int?>(null) }
    val selectedCandidate = candidates.firstOrNull { it.tmdbId == selectedTmdbId }
    val selectedVerdict = selectedTmdbId?.let { verdicts[it] }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CastingHeaderText(candidates.size, verdicts)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TILE_SPACING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(TILE_SPACING_DP.dp)
        ) {
            candidates.forEachIndexed { index, candidate ->
                CastingPosterTile(
                    candidate = candidate,
                    index = index,
                    verdict = verdicts[candidate.tmdbId],
                    isSelected = candidate.tmdbId == selectedTmdbId,
                    onClick = {
                        selectedTmdbId = if (selectedTmdbId == candidate.tmdbId) null else candidate.tmdbId
                    }
                )
            }
        }
        AnimatedVisibility(
            visible = selectedCandidate != null && selectedVerdict != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (selectedCandidate != null && selectedVerdict != null) {
                CastingVerdictDetail(candidate = selectedCandidate, verdict = selectedVerdict)
            }
        }
    }
}

@Composable
private fun CastingHeaderText(totalCount: Int, verdicts: Map<Int, AiCandidateVerdictDto>) {
    val headerText = if (verdicts.isEmpty()) {
        stringResource(Res.string.ai_recommendations_casting_pool_fmt, totalCount)
    } else {
        val passedCount = verdicts.values.count { it.passed }
        stringResource(Res.string.ai_recommendations_casting_filtered_fmt, passedCount, totalCount)
    }
    AvalonText(
        text = headerText,
        style = AvalonTheme.typography.uiLabel,
        color = AvalonTheme.colors.textSecondary
    )
}

@Composable
private fun rememberCastingTileVisual(
    tmdbId: Int,
    index: Int,
    isRejected: Boolean
): CastingTileVisual {
    val entranceProgress = remember(tmdbId) { Animatable(0f) }
    LaunchedEffect(tmdbId) {
        delay((index * STAGGER_STEP_MS).coerceAtMost(MAX_STAGGER_DELAY_MS))
        entranceProgress.animateTo(targetValue = FULL_ALPHA, animationSpec = tween(ENTRANCE_DURATION_MS))
    }
    val verdictAlpha by animateFloatAsState(
        targetValue = if (isRejected) REJECTED_ALPHA else FULL_ALPHA,
        animationSpec = tween(VERDICT_ANIM_MS)
    )
    val verdictScale by animateFloatAsState(
        targetValue = if (isRejected) REJECTED_SCALE else FULL_SCALE,
        animationSpec = tween(VERDICT_ANIM_MS)
    )
    val saturation by animateFloatAsState(
        targetValue = if (isRejected) ZERO_SATURATION else FULL_SATURATION,
        animationSpec = tween(VERDICT_ANIM_MS)
    )
    val colorFilter = remember(saturation) {
        if (saturation >= FULL_SATURATION) {
            null
        } else {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
        }
    }
    return CastingTileVisual(
        alpha = entranceProgress.value * verdictAlpha,
        translationY = (FULL_ALPHA - entranceProgress.value) * ENTRANCE_OFFSET_PX,
        scale = verdictScale,
        colorFilter = colorFilter
    )
}

@Composable
private fun CastingPosterTile(
    candidate: AiCandidatePreviewDto,
    index: Int,
    verdict: AiCandidateVerdictDto?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val visual = rememberCastingTileVisual(candidate.tmdbId, index, isRejected = verdict?.passed == false)
    val colors = AvalonTheme.colors
    val border = when {
        isSelected -> BorderStroke(1.5.dp, colors.accentPrimary)
        verdict?.passed == true -> BorderStroke(1.dp, colors.statusLive.copy(alpha = BORDER_ALPHA_PASSED))
        else -> null
    }
    AvalonSurface(
        modifier = Modifier
            .width(POSTER_WIDTH_DP.dp)
            .aspectRatio(POSTER_ASPECT_RATIO)
            .graphicsLayer {
                alpha = visual.alpha
                translationY = visual.translationY
                scaleX = visual.scale
                scaleY = visual.scale
            },
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        border = border,
        onClick = if (verdict != null) onClick else null,
        role = AvalonInteractiveRole.Card
    ) {
        ShimmerImage(
            model = resolveAiPosterProxyUrl(candidate.posterPath, AiPosterSize.SMALL),
            contentDescription = candidate.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            shape = AvalonTheme.shapes.control,
            colorFilter = visual.colorFilter
        )
    }
}

@Composable
private fun CastingVerdictDetail(candidate: AiCandidatePreviewDto, verdict: AiCandidateVerdictDto) {
    val colors = AvalonTheme.colors
    val statusColor = if (verdict.passed) colors.statusLive else colors.statusDanger
    val statusText = if (verdict.passed) {
        stringResource(Res.string.ai_recommendations_casting_passed)
    } else {
        stringResource(Res.string.ai_recommendations_casting_rejected)
    }
    AvalonSurface(
        modifier = Modifier.widthIn(max = VERDICT_DETAIL_MAX_WIDTH_DP.dp).fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AvalonText(text = candidate.title, style = AvalonTheme.typography.uiLabel, color = colors.textPrimary)
                AvalonText(text = statusText, style = AvalonTheme.typography.metadata, color = statusColor)
            }
            if (verdict.reason.isNotBlank()) {
                AvalonText(
                    text = verdict.reason,
                    style = AvalonTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}
