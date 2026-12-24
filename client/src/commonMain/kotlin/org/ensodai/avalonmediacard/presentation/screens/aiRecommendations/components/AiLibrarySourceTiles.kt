package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_count_few_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_count_many_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_count_one_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_library_start_heading
import avalonmediacard.client.generated.resources.ai_recommendations_source_custom_list
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceKind
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.localizedTitle
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.horizontalScrollWithMouseAndTouch
import org.jetbrains.compose.resources.stringResource

private const val TILE_WIDTH_DP = 188
private const val FAN_POSTER_ASPECT = 2f / 3f
private const val FAN_POSTER_COUNT = 3
private const val PLURAL_MOD_HUNDRED = 100
private const val PLURAL_MOD_TEN = 10
private const val PLURAL_TEENS_MIN = 11
private const val PLURAL_TEENS_MAX = 19
private const val PLURAL_FEW_MIN = 2
private const val PLURAL_FEW_MAX = 4

@Composable
internal fun AiLibrarySourceTilesSection(
    sources: List<AiInputSourceDto>,
    loadingSourceId: String?,
    onSelectSource: (String) -> Unit,
    horizontalPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val nonEmpty = remember(sources) {
        val filtered = sources.filter { it.itemCount > 0 }
        val system = filtered.filter { it.kind != AiInputSourceKind.CUSTOM_LIST }
        val custom = filtered.filter { it.kind == AiInputSourceKind.CUSTOM_LIST }
        system + custom
    }
    if (nonEmpty.isEmpty()) return
    val listState = rememberLazyListState()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_library_start_heading),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textSecondary,
            modifier = Modifier.padding(horizontalPadding)
        )
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().horizontalScrollWithMouseAndTouch(listState),
            contentPadding = horizontalPadding,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = nonEmpty, key = { it.id }) { source ->
                LibrarySourceTile(
                    source = source,
                    isLoading = source.id == loadingSourceId,
                    onClick = { onSelectSource(source.id) }
                )
            }
        }
    }
}

@Composable
private fun LibrarySourceTile(
    source: AiInputSourceDto,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val title = source.localizedTitle().ifBlank {
        stringResource(Res.string.ai_recommendations_source_custom_list)
    }
    AvalonSurface(
        modifier = Modifier.width(TILE_WIDTH_DP.dp),
        shape = AvalonTheme.shapes.container,
        color = colors.bgSurface,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, colors.borderOverlay),
        onClick = onClick,
        role = AvalonInteractiveRole.Card
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SourcePosterCollage(posters = source.previewPosterPaths, isLoading = isLoading)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AvalonText(
                    text = title,
                    style = AvalonTheme.typography.cardTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AvalonText(
                    text = formatTitlesCount(source.itemCount),
                    style = AvalonTheme.typography.metadata,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun formatTitlesCount(count: Int): String {
    val mod100 = count % PLURAL_MOD_HUNDRED
    val mod10 = count % PLURAL_MOD_TEN
    val res = when {
        mod100 in PLURAL_TEENS_MIN..PLURAL_TEENS_MAX -> Res.string.ai_recommendations_count_many_fmt
        mod10 == 1 -> Res.string.ai_recommendations_count_one_fmt
        mod10 in PLURAL_FEW_MIN..PLURAL_FEW_MAX -> Res.string.ai_recommendations_count_few_fmt
        else -> Res.string.ai_recommendations_count_many_fmt
    }
    return stringResource(res, count)
}

@Composable
private fun SourcePosterCollage(posters: List<String>, isLoading: Boolean) {
    val preview = posters.take(FAN_POSTER_COUNT)
    if (isLoading || preview.isEmpty()) {
        SourceCollagePlaceholder(isLoading = isLoading)
        return
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        preview.forEach { path -> SourceCollagePosterSlot(path = path, modifier = Modifier.weight(1f)) }
        repeat((FAN_POSTER_COUNT - preview.size).coerceAtLeast(0)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(FAN_POSTER_ASPECT)
                    .clip(AvalonTheme.shapes.micro)
                    .background(AvalonTheme.colors.bgElevated)
            )
        }
    }
}

@Composable
private fun SourceCollagePlaceholder(isLoading: Boolean) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(FAN_POSTER_ASPECT * FAN_POSTER_COUNT)
            .clip(AvalonTheme.shapes.media)
            .background(colors.bgElevated),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            AvalonCircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.accentPrimary)
        } else {
            AvalonIcon(Lucide.List, null, modifier = Modifier.size(22.dp), tint = colors.textMuted)
        }
    }
}

@Composable
private fun SourceCollagePosterSlot(path: String, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    ShimmerImage(
        model = resolveAiPosterProxyUrl(path, AiPosterSize.SMALL),
        contentDescription = null,
        modifier = modifier
            .aspectRatio(FAN_POSTER_ASPECT)
            .clip(AvalonTheme.shapes.micro)
            .border(BorderStroke(1.dp, colors.mediaHairline), AvalonTheme.shapes.micro)
            .background(colors.bgElevated),
        contentScale = ContentScale.Crop
    )
}
