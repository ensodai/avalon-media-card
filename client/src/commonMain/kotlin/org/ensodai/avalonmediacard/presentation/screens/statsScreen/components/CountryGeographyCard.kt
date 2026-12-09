package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.*
import org.ensodai.avalonmediacard.contract.common.Iso3166CountryCode
import org.ensodai.avalonmediacard.contract.model.CountryStatDto
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.utils.rememberResolvedCountryName
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val DEFAULT_VISIBLE_COUNTRIES = 6

/**
 * Карточка географии просмотров (Tufte Monochrome интерактивный рейтинг стран с переходом к списку).
 */
@Composable
fun CountryGeographyCard(
    countries: List<CountryStatDto>,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val navigation = LocalNavigation.current
    val cardTitle = "География просмотров"

    var expanded by remember { mutableStateOf(false) }
    var hoveredCountryCode by remember { mutableStateOf<Iso3166CountryCode?>(null) }

    val hasMore = countries.size > DEFAULT_VISIBLE_COUNTRIES
    val visibleCountries = if (expanded) countries else countries.take(DEFAULT_VISIBLE_COUNTRIES)
    val maxPercentage = countries.firstOrNull()?.percentage?.coerceAtLeast(1f) ?: 1f
    val totalHits = countries.sumOf { it.watchedCount }

    AvalonBentoCard(
        modifier = modifier,
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
                .animateContentSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvalonText(
                    text = cardTitle,
                    style = AvalonTheme.typography.bentoTitle,
                    color = colors.textSecondary
                )

                if (totalHits > 0) {
                    AvalonText(
                        text = stringResource(Res.string.stats_genres_total_fmt, totalHits),
                        style = AvalonTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (visibleCountries.isEmpty()) {
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    AvalonText(
                        text = "Нет данных о странах производства",
                        style = AvalonTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    visibleCountries.forEachIndexed { index, country ->
                        val isLeader = index == 0
                        val isHovered = hoveredCountryCode == country.countryCode
                        val isAnyHovered = hoveredCountryCode != null
                        val countryName = rememberResolvedCountryName(country.countryCode.value)
                        val screenTitle = stringResource(
                            Res.string.stats_library_list_title_fmt,
                            cardTitle,
                            countryName
                        )

                        CountryRow(
                            name = countryName,
                            count = country.watchedCount,
                            percentage = country.percentage,
                            fraction = (country.percentage / maxPercentage).coerceIn(0.05f, 1f),
                            isLeader = isLeader,
                            isHovered = isHovered,
                            isAnyHovered = isAnyHovered,
                            countryCode = country.countryCode,
                            hoveredCountryCode = hoveredCountryCode,
                            onHoverChange = { code -> hoveredCountryCode = code },
                            onClick = {
                                navigation.navigateTo(
                                    Screen.UserMediaList(
                                        filter = UserMediaFilter.ByCountry(country.countryCode),
                                        title = screenTitle
                                    )
                                )
                            }
                        )
                    }
                }

                if (hasMore) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AvalonText(
                        text = if (expanded) "Свернуть" else "Показать все (${countries.size})",
                        style = AvalonTheme.typography.uiLabel,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .clip(shapes.micro)
                            .clickable { expanded = !expanded }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CountryRow(
    name: String,
    count: Int,
    percentage: Float,
    fraction: Float,
    isLeader: Boolean,
    isHovered: Boolean,
    isAnyHovered: Boolean,
    countryCode: Iso3166CountryCode,
    hoveredCountryCode: Iso3166CountryCode?,
    onHoverChange: (Iso3166CountryCode?) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val currentHovered by rememberUpdatedState(hoveredCountryCode)
    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }

    val animatedNameColor by animateColorAsState(
        if (isHovered) colors.textPrimary
        else if (isAnyHovered) colors.textMuted
        else if (isLeader) colors.textPrimary
        else colors.textSecondary
    )
    val animatedCountColor by animateColorAsState(
        if (isHovered) colors.textPrimary
        else if (isAnyHovered) colors.textMuted
        else colors.textSecondary
    )
    val animatedPercentColor by animateColorAsState(
        if (isHovered) colors.chartBarPeak
        else if (isAnyHovered) colors.textMuted
        else if (isLeader) colors.chartBarPeak
        else colors.textSecondary
    )
    val animatedTrackColor by animateColorAsState(
        if (isHovered) colors.borderStrong else colors.chartTrack
    )
    val animatedBarColor by animateColorAsState(
        if (isHovered) colors.chartBarPeak
        else if (isAnyHovered) colors.chartBarDefault.copy(alpha = 0.50f)
        else if (isLeader) colors.chartBarPeak
        else colors.chartBarDefault
    )

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        shape = shapes.control,
        color = if (isHovered) colors.bgElevated else restingColor,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null,
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(countryCode) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> onHoverChange(countryCode)
                            PointerEventType.Exit -> {
                                if (currentHovered == countryCode) onHoverChange(null)
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvalonText(
                    text = name,
                    style = AvalonTheme.typography.bodyMedium,
                    fontWeight = if (isHovered || isLeader) FontWeight.SemiBold else FontWeight.Medium,
                    color = animatedNameColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvalonText(
                        text = stringResource(Res.string.stats_genres_count_fmt, count),
                        style = AvalonTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        textAlign = TextAlign.End,
                        color = animatedCountColor,
                        modifier = Modifier.width(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    AvalonText(
                        text = "${percentage.roundToInt()}%",
                        style = AvalonTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        textAlign = TextAlign.End,
                        fontWeight = if (isHovered || isLeader) FontWeight.SemiBold else FontWeight.Medium,
                        color = animatedPercentColor,
                        modifier = Modifier.width(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(shapes.micro)
                    .background(animatedTrackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(shapes.micro)
                        .background(animatedBarColor)
                )
            }
        }
    }
}
