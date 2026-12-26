package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_genres_count_fmt
import avalonmediacard.client.generated.resources.stats_genres_empty
import avalonmediacard.client.generated.resources.stats_genres_title
import avalonmediacard.client.generated.resources.stats_genres_total_fmt
import avalonmediacard.client.generated.resources.stats_library_list_title_fmt
import org.ensodai.avalonmediacard.contract.common.GenreId
import org.ensodai.avalonmediacard.contract.model.GenreStatDto
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val MAX_VISIBLE_GENRES = 7
private const val PERCENT_SCALE = 100f
private const val MIN_CARD_HEIGHT_DP = 260
private const val MIN_BAR_FRACTION = 0.05f
private const val DIMMED_BAR_ALPHA = 0.50f

private data class GenreRowVisualState(
    val name: String,
    val count: Int,
    val percentage: Float,
    val fraction: Float,
    val isLeader: Boolean,
    val isHovered: Boolean,
    val isAnyHovered: Boolean
)

private data class GenreRowColors(
    val name: Color,
    val count: Color,
    val percent: Color,
    val track: Color,
    val bar: Color
)

@Composable
fun GenreDnaCard(
    genres: List<GenreStatDto>,
    modifier: Modifier = Modifier
) {
    val genresTitle = stringResource(Res.string.stats_genres_title)
    val totalHits = computeTotalGenreHits(genres)
    var hoveredGenreId by remember { mutableStateOf<GenreId?>(null) }

    AvalonBentoCard(
        modifier = modifier.defaultMinSize(minHeight = MIN_CARD_HEIGHT_DP.dp),
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
        ) {
            GenreCardHeader(title = genresTitle, totalHits = totalHits)
            Spacer(modifier = Modifier.height(16.dp))
            GenreListBody(
                genres = genres,
                genresTitle = genresTitle,
                hoveredGenreId = hoveredGenreId,
                onHoverChange = { hoveredGenreId = it }
            )
        }
    }
}

private fun computeTotalGenreHits(genres: List<GenreStatDto>): Int =
    if (genres.isEmpty()) {
        0
    } else {
        val first = genres.first()
        val sum = genres.sumOf { it.watchedCount }
        if (first.percentage <= 0f) {
            sum
        } else {
            val estimated = ((first.watchedCount * PERCENT_SCALE) / first.percentage).roundToInt()
            maxOf(sum, estimated)
        }
    }

@Composable
private fun GenreCardHeader(title: String, totalHits: Int) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.bentoTitle,
            color = colors.textSecondary
        )
        if (totalHits > 0) {
            AvalonText(
                text = stringResource(Res.string.stats_genres_total_fmt, totalHits),
                style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun GenreListBody(
    genres: List<GenreStatDto>,
    genresTitle: String,
    hoveredGenreId: GenreId?,
    onHoverChange: (GenreId?) -> Unit
) {
    if (genres.isEmpty()) {
        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            AvalonText(
                text = stringResource(Res.string.stats_genres_empty),
                style = AvalonTheme.typography.bodyMedium,
                color = AvalonTheme.colors.textSecondary
            )
        }
        return
    }
    GenreListColumn(
        topGenres = genres.take(MAX_VISIBLE_GENRES),
        genresTitle = genresTitle,
        hoveredGenreId = hoveredGenreId,
        onHoverChange = onHoverChange
    )
}

@Composable
private fun GenreListColumn(
    topGenres: List<GenreStatDto>,
    genresTitle: String,
    hoveredGenreId: GenreId?,
    onHoverChange: (GenreId?) -> Unit
) {
    val navigation = LocalNavigation.current
    val maxPercentage = topGenres.firstOrNull()?.percentage?.coerceAtLeast(1f) ?: 1f

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        topGenres.forEachIndexed { index, genre ->
            val formattedName = genre.genreName.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase() else it.toString()
            }
            val screenTitle = stringResource(Res.string.stats_library_list_title_fmt, genresTitle, formattedName)
            val rowState = GenreRowVisualState(
                name = formattedName,
                count = genre.watchedCount,
                percentage = genre.percentage,
                fraction = (genre.percentage / maxPercentage).coerceIn(MIN_BAR_FRACTION, 1f),
                isLeader = index == 0,
                isHovered = hoveredGenreId == genre.genreId,
                isAnyHovered = hoveredGenreId != null
            )
            GenreRow(
                state = rowState,
                genreId = genre.genreId,
                hoveredGenreId = hoveredGenreId,
                onHoverChange = onHoverChange,
                onClick = {
                    val filter = UserMediaFilter.ByGenre(genre.genreId)
                    navigation.navigateTo(Screen.UserMediaList(filter = filter, title = screenTitle))
                }
            )
        }
    }
}

@Composable
private fun GenreRow(
    state: GenreRowVisualState,
    genreId: GenreId,
    hoveredGenreId: GenreId?,
    onHoverChange: (GenreId?) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val currentHovered by rememberUpdatedState(hoveredGenreId)
    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }
    val rowColors = rememberGenreRowColors(state)

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        shape = shapes.control,
        color = if (state.isHovered) colors.bgElevated else restingColor,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null,
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .genreHoverTracker(genreId, currentHovered, onHoverChange)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            GenreRowHeader(state = state, rowColors = rowColors)
            Spacer(modifier = Modifier.height(6.dp))
            GenreProgressBar(fraction = state.fraction, rowColors = rowColors)
        }
    }
}

private fun Modifier.genreHoverTracker(
    genreId: GenreId,
    currentHovered: GenreId?,
    onHoverChange: (GenreId?) -> Unit
): Modifier = pointerInput(genreId) {
    awaitPointerEventScope {
        while (true) {
            when (awaitPointerEvent().type) {
                PointerEventType.Enter, PointerEventType.Move -> onHoverChange(genreId)
                PointerEventType.Exit -> if (currentHovered == genreId) onHoverChange(null)
            }
        }
    }
}

@Composable
private fun GenreRowHeader(state: GenreRowVisualState, rowColors: GenreRowColors) {
    val weight = if (state.isHovered || state.isLeader) FontWeight.SemiBold else FontWeight.Medium
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = state.name,
            style = AvalonTheme.typography.bodyMedium,
            fontWeight = weight,
            color = rowColors.name
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonText(
                text = stringResource(Res.string.stats_genres_count_fmt, state.count),
                style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
                color = rowColors.count,
                modifier = Modifier.width(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            AvalonText(
                text = "${state.percentage.roundToInt()}%",
                style = AvalonTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
                fontWeight = weight,
                color = rowColors.percent,
                modifier = Modifier.width(36.dp)
            )
        }
    }
}

@Composable
private fun GenreProgressBar(fraction: Float, rowColors: GenreRowColors) {
    val shapes = AvalonTheme.shapes
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(shapes.micro)
            .background(rowColors.track)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(shapes.micro)
                .background(rowColors.bar)
        )
    }
}

@Composable
private fun rememberGenreRowColors(state: GenreRowVisualState): GenreRowColors {
    val colors = AvalonTheme.colors
    val nameColor by animateColorAsState(
        resolveGenreColor(state, colors.textPrimary, colors.textMuted, colors.textPrimary, colors.textSecondary)
    )
    val countColor by animateColorAsState(
        resolveGenreColor(state, colors.textPrimary, colors.textMuted, colors.textSecondary, colors.textSecondary)
    )
    val percentColor by animateColorAsState(
        resolveGenreColor(state, colors.chartBarPeak, colors.textMuted, colors.chartBarPeak, colors.textSecondary)
    )
    val trackColor by animateColorAsState(if (state.isHovered) colors.borderStrong else colors.chartTrack)
    val barColor by animateColorAsState(
        resolveGenreColor(
            state = state,
            hovered = colors.chartBarPeak,
            dimmed = colors.chartBarDefault.copy(alpha = DIMMED_BAR_ALPHA),
            leader = colors.chartBarPeak,
            default = colors.chartBarDefault
        )
    )
    return GenreRowColors(nameColor, countColor, percentColor, trackColor, barColor)
}

private fun resolveGenreColor(
    state: GenreRowVisualState,
    hovered: Color,
    dimmed: Color,
    leader: Color,
    default: Color
): Color = when {
    state.isHovered -> hovered
    state.isAnyHovered -> dimmed
    state.isLeader -> leader
    else -> default
}
