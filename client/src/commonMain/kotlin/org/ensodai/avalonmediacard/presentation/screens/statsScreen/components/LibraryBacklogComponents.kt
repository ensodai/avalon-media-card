package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_library_episodes
import avalonmediacard.client.generated.resources.stats_library_list_title_fmt
import avalonmediacard.client.generated.resources.stats_library_movies
import avalonmediacard.client.generated.resources.stats_library_shows
import avalonmediacard.client.generated.resources.stats_library_status_completed
import avalonmediacard.client.generated.resources.stats_library_status_dropped
import avalonmediacard.client.generated.resources.stats_library_status_planned
import avalonmediacard.client.generated.resources.stats_library_status_watching
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Tv
import org.ensodai.avalonmediacard.contract.model.LibraryStatsDto
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val PERCENT_SCALE = 100f
private const val KPI_ANIM_MS = 120
private const val MUTED_TEXT_ALPHA = 0.5f
private const val MUTED_DOT_ALPHA = 0.4f
private const val DIMMED_SEGMENT_ALPHA = 0.35f
private const val COMPLETED_SEGMENT_ALPHA = 0.85f

@Composable
internal fun LibraryKpiRow(
    libraryStats: LibraryStatsDto,
    selectedMode: LibraryStatsMode,
    onSelectMovies: () -> Unit,
    onSelectShows: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KpiPill(
            icon = Lucide.Film,
            count = libraryStats.totalMoviesCount,
            label = stringResource(Res.string.stats_library_movies),
            isSelected = selectedMode == LibraryStatsMode.MOVIES,
            onClick = onSelectMovies,
            modifier = Modifier.weight(1f)
        )
        KpiPill(
            icon = Lucide.Tv,
            count = libraryStats.totalEpisodesCount,
            label = stringResource(Res.string.stats_library_episodes),
            isSelected = false,
            onClick = null,
            modifier = Modifier.weight(1f)
        )
        KpiPill(
            icon = Lucide.Folder,
            count = libraryStats.totalShowsCount,
            label = stringResource(Res.string.stats_library_shows),
            isSelected = selectedMode == LibraryStatsMode.SHOWS,
            onClick = onSelectShows,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KpiPill(
    icon: ImageVector,
    count: Int,
    label: String,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val isInteractive = onClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isItemActive = isSelected || (isInteractive && isHovered)

    val animatedContentColor by animateColorAsState(
        targetValue = if (isItemActive) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(KPI_ANIM_MS),
        label = "kpi_content_color"
    )

    AvalonSurface(
        onClick = onClick,
        enabled = isInteractive,
        role = AvalonInteractiveRole.Card,
        modifier = modifier,
        interactionSource = interactionSource,
        shape = AvalonTheme.shapes.control,
        color = if (isItemActive) colors.bgOverlay else colors.bgElevated,
        hoverColor = colors.bgOverlay,
        pressedColor = colors.bgElevatedPressed,
        border = null
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            AvalonIcon(icon, contentDescription = null, tint = animatedContentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.height(6.dp))
            AvalonText(text = count.toString(), style = AvalonTheme.typography.kpiTile, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(text = label, style = AvalonTheme.typography.metadata, color = animatedContentColor)
        }
    }
}

@Composable
internal fun BacklogBar(
    metrics: LibraryModeMetrics,
    hoveredCategory: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val completedTint = colors.textPrimary.copy(alpha = COMPLETED_SEGMENT_ALPHA)
    val segments = listOf(
        ShowStatusCategory.WATCHING to (metrics.watchingCount to colors.statusLive),
        ShowStatusCategory.COMPLETED to (metrics.completedCount to completedTint),
        ShowStatusCategory.ON_HOLD to (metrics.onHoldCount to colors.statusWarn),
        ShowStatusCategory.DNF to (metrics.dnfCount to colors.statusDanger)
    )

    Box(modifier = modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(shapes.micro).background(colors.chartTrack))
        if (metrics.totalCategorized > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().height(20.dp).clip(shapes.micro),
                verticalAlignment = Alignment.CenterVertically
            ) {
                segments.forEach { (category, pair) ->
                    val (count, color) = pair
                    if (count > 0) {
                        BacklogSegment(
                            category = category,
                            color = color,
                            hoveredCategory = hoveredCategory,
                            onHoverChange = onHoverChange,
                            modifier = Modifier.weight(count.toFloat() / metrics.totalCategorized)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BacklogSegment(
    category: ShowStatusCategory,
    color: Color,
    hoveredCategory: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentHovered by rememberUpdatedState(hoveredCategory)
    val isHovered = hoveredCategory == category
    val isAnyHovered = hoveredCategory != null

    val animatedHeight by animateDpAsState(targetValue = if (isHovered) 6.5.dp else 4.dp)
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isHovered) 1f else if (isAnyHovered) DIMMED_SEGMENT_ALPHA else 1f
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .pointerHoverIcon(PointerIcon.Default)
            .trackPointerHover(category, currentHovered, onHoverChange)
            .padding(horizontal = 0.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .clip(AvalonTheme.shapes.micro)
                .background(color.copy(alpha = animatedAlpha))
        )
    }
}

private data class StatusSpec(
    val category: ShowStatusCategory,
    val status: MediaStatus,
    val dotColor: Color,
    val count: Int,
    val labelRes: StringResource
)

@Composable
internal fun LibraryStatusGrid(
    metrics: LibraryModeMetrics,
    currentTypeName: String,
    hoveredCategory: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    onNavigateStatus: (MediaStatus, String) -> Unit
) {
    val colors = AvalonTheme.colors
    val rows = remember(metrics, colors) {
        buildStatusGridRows(metrics, colors)
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { pair ->
            StatusTagRow(
                specs = pair,
                currentTypeName = currentTypeName,
                totalCategorized = metrics.totalCategorized,
                hoveredCategory = hoveredCategory,
                onHoverChange = onHoverChange,
                onNavigateStatus = onNavigateStatus
            )
        }
    }
}

private fun buildStatusGridRows(
    metrics: LibraryModeMetrics,
    colors: org.ensodai.avalonmediacard.designsystem.theme.AvalonColors
): List<List<StatusSpec>> = listOf(
    listOf(
        StatusSpec(
            ShowStatusCategory.WATCHING,
            MediaStatus.WATCHING,
            colors.statusLive,
            metrics.watchingCount,
            Res.string.stats_library_status_watching
        ),
        StatusSpec(
            ShowStatusCategory.COMPLETED,
            MediaStatus.COMPLETED,
            colors.textPrimary.copy(alpha = COMPLETED_SEGMENT_ALPHA),
            metrics.completedCount,
            Res.string.stats_library_status_completed
        )
    ),
    listOf(
        StatusSpec(
            ShowStatusCategory.ON_HOLD,
            MediaStatus.PLANNED,
            colors.statusWarn,
            metrics.onHoldCount,
            Res.string.stats_library_status_planned
        ),
        StatusSpec(
            ShowStatusCategory.DNF,
            MediaStatus.DROPPED,
            colors.statusDanger,
            metrics.dnfCount,
            Res.string.stats_library_status_dropped
        )
    )
)

@Composable
private fun StatusTagRow(
    specs: List<StatusSpec>,
    currentTypeName: String,
    totalCategorized: Int,
    hoveredCategory: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    onNavigateStatus: (MediaStatus, String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        specs.forEach { spec ->
            val label = stringResource(spec.labelRes)
            val listTitle = stringResource(Res.string.stats_library_list_title_fmt, currentTypeName, label)
            StatusTag(
                category = spec.category,
                dotColor = spec.dotColor,
                count = spec.count,
                label = label,
                percent = formatStatusPercent(spec.count, totalCategorized),
                hoveredCategory = hoveredCategory,
                onHoverChange = onHoverChange,
                onClick = { onNavigateStatus(spec.status, listTitle) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun formatStatusPercent(count: Int, total: Int): String? {
    if (total <= 0 || count <= 0) return null
    val pct = maxOf(1, (count * PERCENT_SCALE / total).roundToInt())
    return "$pct%"
}

@Composable
private fun StatusTag(
    category: ShowStatusCategory,
    dotColor: Color,
    count: Int,
    label: String,
    percent: String?,
    hoveredCategory: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val currentHovered by rememberUpdatedState(hoveredCategory)
    val isHovered = hoveredCategory == category
    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .trackPointerHover(category, currentHovered, onHoverChange),
        shape = AvalonTheme.shapes.control,
        color = if (isHovered) colors.bgElevated else restingColor,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null
    ) {
        StatusTagRowContent(dotColor, count, label, percent, isHovered, isAnyHovered = hoveredCategory != null)
    }
}

@Composable
private fun StatusTagRowContent(
    dotColor: Color,
    count: Int,
    label: String,
    percent: String?,
    isHovered: Boolean,
    isAnyHovered: Boolean
) {
    val colors = AvalonTheme.colors
    val dotSize by animateDpAsState(if (isHovered) 8.dp else 6.dp)
    val dimOthers = !isHovered && isAnyHovered
    val textColor by animateColorAsState(
        if (dimOthers) colors.textPrimary.copy(alpha = MUTED_TEXT_ALPHA) else colors.textPrimary
    )
    val dotAlpha by animateFloatAsState(if (dimOthers) MUTED_DOT_ALPHA else 1f)

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(dotSize).clip(CircleShape).background(dotColor.copy(alpha = dotAlpha)))
            Spacer(modifier = Modifier.width(8.dp))
            AvalonText(
                text = label,
                style = AvalonTheme.typography.uiLabel,
                fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonText(
                text = count.toString(),
                style = AvalonTheme.typography.uiLabel.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
            percent?.let { pct ->
                Spacer(modifier = Modifier.width(6.dp))
                val pctColor = colors.textSecondary.copy(
                    alpha = if (isHovered) COMPLETED_SEGMENT_ALPHA else MUTED_TEXT_ALPHA
                )
                AvalonText(pct, style = AvalonTheme.typography.microCaption, color = pctColor)
            }
        }
    }
}

private fun Modifier.trackPointerHover(
    category: ShowStatusCategory,
    currentHovered: ShowStatusCategory?,
    onHoverChange: (ShowStatusCategory?) -> Unit
): Modifier = pointerInput(category) {
    awaitPointerEventScope {
        while (true) {
            when (awaitPointerEvent().type) {
                PointerEventType.Enter, PointerEventType.Move -> onHoverChange(category)
                PointerEventType.Exit -> if (currentHovered == category) onHoverChange(null)
            }
        }
    }
}
