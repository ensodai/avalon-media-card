package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_collapse
import avalonmediacard.client.generated.resources.stats_country_empty
import avalonmediacard.client.generated.resources.stats_country_geography_title
import avalonmediacard.client.generated.resources.stats_country_show_all_fmt
import avalonmediacard.client.generated.resources.stats_genres_count_fmt
import avalonmediacard.client.generated.resources.stats_genres_total_fmt
import avalonmediacard.client.generated.resources.stats_library_list_title_fmt
import org.ensodai.avalonmediacard.contract.common.Iso3166CountryCode
import org.ensodai.avalonmediacard.contract.model.CountryStatDto
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.utils.rememberResolvedCountryName
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val DEFAULT_VISIBLE_COUNTRIES = 6
private const val MIN_BAR_FRACTION = 0.05f
private const val DIMMED_BAR_ALPHA = 0.50f

private data class CountryRowVisualState(
    val name: String,
    val count: Int,
    val percentage: Float,
    val fraction: Float,
    val isLeader: Boolean,
    val isHovered: Boolean,
    val isAnyHovered: Boolean
)

private data class CountryRowColors(
    val name: Color,
    val count: Color,
    val percent: Color,
    val track: Color,
    val bar: Color
)

/**
 * Карточка географии просмотров (Tufte Monochrome интерактивный рейтинг стран с переходом к списку).
 */
@Composable
fun CountryGeographyCard(
    countries: List<CountryStatDto>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var hoveredCountryCode by remember { mutableStateOf<Iso3166CountryCode?>(null) }
    val hasMore = countries.size > DEFAULT_VISIBLE_COUNTRIES
    val visibleCountries = if (expanded) countries else countries.take(DEFAULT_VISIBLE_COUNTRIES)
    val totalHits = countries.sumOf { it.watchedCount }

    AvalonBentoCard(modifier = modifier, contentPadding = 0.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
                .animateContentSize()
        ) {
            CountryGeographyHeader(totalHits = totalHits)
            Spacer(modifier = Modifier.height(16.dp))
            CountryGeographyBody(
                countries = countries,
                visibleCountries = visibleCountries,
                hasMore = hasMore,
                expanded = expanded,
                hoveredCountryCode = hoveredCountryCode,
                onHoverChange = { hoveredCountryCode = it },
                onToggleExpand = { expanded = !expanded }
            )
        }
    }
}

@Composable
private fun CountryGeographyHeader(totalHits: Int) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.stats_country_geography_title),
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
private fun CountryGeographyBody(
    countries: List<CountryStatDto>,
    visibleCountries: List<CountryStatDto>,
    hasMore: Boolean,
    expanded: Boolean,
    hoveredCountryCode: Iso3166CountryCode?,
    onHoverChange: (Iso3166CountryCode?) -> Unit,
    onToggleExpand: () -> Unit
) {
    if (visibleCountries.isEmpty()) {
        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            AvalonText(
                text = stringResource(Res.string.stats_country_empty),
                style = AvalonTheme.typography.bodyMedium,
                color = AvalonTheme.colors.textSecondary
            )
        }
        return
    }
    val maxPercentage = countries.firstOrNull()?.percentage?.coerceAtLeast(1f) ?: 1f
    CountryGeographyList(
        visibleCountries = visibleCountries,
        maxPercentage = maxPercentage,
        hoveredCountryCode = hoveredCountryCode,
        onHoverChange = onHoverChange
    )
    if (hasMore) {
        CountryExpandToggle(expanded = expanded, totalCount = countries.size, onToggleExpand = onToggleExpand)
    }
}

@Composable
private fun CountryGeographyList(
    visibleCountries: List<CountryStatDto>,
    maxPercentage: Float,
    hoveredCountryCode: Iso3166CountryCode?,
    onHoverChange: (Iso3166CountryCode?) -> Unit
) {
    val navigation = LocalNavigation.current
    val cardTitle = stringResource(Res.string.stats_country_geography_title)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        visibleCountries.forEachIndexed { index, country ->
            val countryName = rememberResolvedCountryName(country.countryCode.value)
            val screenTitle = stringResource(Res.string.stats_library_list_title_fmt, cardTitle, countryName)
            val rowState = CountryRowVisualState(
                name = countryName,
                count = country.watchedCount,
                percentage = country.percentage,
                fraction = (country.percentage / maxPercentage).coerceIn(MIN_BAR_FRACTION, 1f),
                isLeader = index == 0,
                isHovered = hoveredCountryCode == country.countryCode,
                isAnyHovered = hoveredCountryCode != null
            )
            CountryRow(
                visualState = rowState,
                countryCode = country.countryCode,
                hoveredCountryCode = hoveredCountryCode,
                onHoverChange = onHoverChange,
                onClick = {
                    val filter = UserMediaFilter.ByCountry(country.countryCode)
                    navigation.navigateTo(Screen.UserMediaList(filter = filter, title = screenTitle))
                }
            )
        }
    }
}

@Composable
private fun CountryExpandToggle(
    expanded: Boolean,
    totalCount: Int,
    onToggleExpand: () -> Unit
) {
    Spacer(modifier = Modifier.height(8.dp))
    val label = if (expanded) {
        stringResource(Res.string.common_collapse)
    } else {
        stringResource(Res.string.stats_country_show_all_fmt, totalCount)
    }
    AvalonText(
        text = label,
        style = AvalonTheme.typography.uiLabel,
        fontWeight = FontWeight.Medium,
        color = AvalonTheme.colors.textSecondary,
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .avalonInteractive(shape = AvalonTheme.shapes.micro, onClick = onToggleExpand)
            .padding(vertical = 4.dp)
    )
}

@Composable
private fun CountryRow(
    visualState: CountryRowVisualState,
    countryCode: Iso3166CountryCode,
    hoveredCountryCode: Iso3166CountryCode?,
    onHoverChange: (Iso3166CountryCode?) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val currentHovered by rememberUpdatedState(hoveredCountryCode)
    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }
    val rowColors = rememberCountryRowColors(visualState)

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        shape = shapes.control,
        color = if (visualState.isHovered) colors.bgElevated else restingColor,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null,
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .countryHoverTracker(countryCode, currentHovered, onHoverChange)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            CountryRowHeader(visualState = visualState, rowColors = rowColors)
            Spacer(modifier = Modifier.height(6.dp))
            CountryProgressBar(fraction = visualState.fraction, rowColors = rowColors)
        }
    }
}

private fun Modifier.countryHoverTracker(
    countryCode: Iso3166CountryCode,
    currentHovered: Iso3166CountryCode?,
    onHoverChange: (Iso3166CountryCode?) -> Unit
): Modifier = pointerInput(countryCode) {
    awaitPointerEventScope {
        while (true) {
            when (awaitPointerEvent().type) {
                PointerEventType.Enter, PointerEventType.Move -> onHoverChange(countryCode)
                PointerEventType.Exit -> if (currentHovered == countryCode) onHoverChange(null)
            }
        }
    }
}

@Composable
private fun CountryRowHeader(
    visualState: CountryRowVisualState,
    rowColors: CountryRowColors
) {
    val weight = if (visualState.isHovered || visualState.isLeader) FontWeight.SemiBold else FontWeight.Medium
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = visualState.name,
            style = AvalonTheme.typography.bodyMedium,
            fontWeight = weight,
            color = rowColors.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonText(
                text = stringResource(Res.string.stats_genres_count_fmt, visualState.count),
                style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
                color = rowColors.count,
                modifier = Modifier.width(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            AvalonText(
                text = "${visualState.percentage.roundToInt()}%",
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
private fun CountryProgressBar(
    fraction: Float,
    rowColors: CountryRowColors
) {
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
private fun rememberCountryRowColors(state: CountryRowVisualState): CountryRowColors {
    val colors = AvalonTheme.colors
    val nameColor by animateColorAsState(
        resolveHighlightColor(state, colors.textPrimary, colors.textMuted, colors.textPrimary, colors.textSecondary)
    )
    val countColor by animateColorAsState(
        resolveHighlightColor(state, colors.textPrimary, colors.textMuted, colors.textSecondary, colors.textSecondary)
    )
    val percentColor by animateColorAsState(
        resolveHighlightColor(state, colors.chartBarPeak, colors.textMuted, colors.chartBarPeak, colors.textSecondary)
    )
    val trackColor by animateColorAsState(if (state.isHovered) colors.borderStrong else colors.chartTrack)
    val barColor by animateColorAsState(
        resolveHighlightColor(
            state = state,
            hovered = colors.chartBarPeak,
            dimmed = colors.chartBarDefault.copy(alpha = DIMMED_BAR_ALPHA),
            leader = colors.chartBarPeak,
            default = colors.chartBarDefault
        )
    )
    return CountryRowColors(nameColor, countColor, percentColor, trackColor, barColor)
}

private fun resolveHighlightColor(
    state: CountryRowVisualState,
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
