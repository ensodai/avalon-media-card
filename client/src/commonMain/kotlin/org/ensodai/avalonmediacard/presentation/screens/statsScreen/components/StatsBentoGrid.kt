package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.model.UserStatsDto

private const val WIDE_BREAKPOINT_DP = 840
private const val MAX_GRID_WIDTH_DP = 1240
private const val GRID_SPACING_DP = 16

@Composable
fun StatsBentoGrid(
    stats: UserStatsDto,
    onShareArchetype: () -> Unit,
    onPersonClicked: (personId: String, name: String) -> Unit,
    onMoviesClicked: () -> Unit = {},
    onShowsClicked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= WIDE_BREAKPOINT_DP.dp
        Column(
            modifier = Modifier
                .widthIn(max = MAX_GRID_WIDTH_DP.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GRID_SPACING_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isWide) {
                BentoWideLayout(stats, onShareArchetype, onPersonClicked, onMoviesClicked, onShowsClicked)
            } else {
                BentoCompactLayout(stats, onShareArchetype, onPersonClicked, onMoviesClicked, onShowsClicked)
            }
        }
    }
}

@Composable
private fun BentoWideLayout(
    stats: UserStatsDto,
    onShareArchetype: () -> Unit,
    onPersonClicked: (personId: String, name: String) -> Unit,
    onMoviesClicked: () -> Unit,
    onShowsClicked: () -> Unit
) {
    BentoTwoColumnRow {
        ArchetypeCard(stats.archetype, onShareArchetype, Modifier.weight(1f).fillMaxHeight())
        HeroTimeCard(stats.timeOverview, onMoviesClicked, onShowsClicked, Modifier.weight(1f).fillMaxHeight())
    }
    BentoTwoColumnRow {
        LibraryCountersCard(stats.libraryOverview, Modifier.weight(1f).fillMaxHeight())
        GenreDnaCard(stats.genreBreakdown, Modifier.weight(1f).fillMaxHeight())
    }
    BentoTwoColumnRow {
        RatingDistributionCard(stats.ratingDistribution, Modifier.weight(1f).fillMaxHeight())
        DecadesCard(stats.decadesBreakdown, Modifier.weight(1f).fillMaxHeight())
    }
    ActivityHeatmapCard(heatmap = stats.activityHeatmap, modifier = Modifier.fillMaxWidth())
    TopPeopleCard(topPeople = stats.topPeople, onPersonClicked = onPersonClicked, modifier = Modifier.fillMaxWidth())
    if (stats.countryBreakdown.isNotEmpty()) {
        CountryGeographyCard(countries = stats.countryBreakdown, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun BentoTwoColumnRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(GRID_SPACING_DP.dp),
        content = content
    )
}

@Composable
private fun BentoCompactLayout(
    stats: UserStatsDto,
    onShareArchetype: () -> Unit,
    onPersonClicked: (personId: String, name: String) -> Unit,
    onMoviesClicked: () -> Unit,
    onShowsClicked: () -> Unit
) {
    ArchetypeCard(archetype = stats.archetype, onShare = onShareArchetype)
    HeroTimeCard(
        timeStats = stats.timeOverview,
        onMoviesClicked = onMoviesClicked,
        onShowsClicked = onShowsClicked
    )
    LibraryCountersCard(libraryStats = stats.libraryOverview)
    GenreDnaCard(genres = stats.genreBreakdown)
    RatingDistributionCard(ratingDistribution = stats.ratingDistribution)
    DecadesCard(decades = stats.decadesBreakdown)
    ActivityHeatmapCard(heatmap = stats.activityHeatmap)
    TopPeopleCard(topPeople = stats.topPeople, onPersonClicked = onPersonClicked)
    if (stats.countryBreakdown.isNotEmpty()) {
        CountryGeographyCard(countries = stats.countryBreakdown)
    }
}
