package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_library_backlog_status
import avalonmediacard.client.generated.resources.stats_library_movies_status
import avalonmediacard.client.generated.resources.stats_library_tab_movies
import avalonmediacard.client.generated.resources.stats_library_tab_shows
import avalonmediacard.client.generated.resources.stats_library_title
import org.ensodai.avalonmediacard.contract.model.LibraryStatsDto
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.ui.navigation.Navigation
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.jetbrains.compose.resources.stringResource

private const val CARD_MIN_HEIGHT_DP = 160
private const val SEGMENT_FONT_SIZE_SP = 11

internal enum class LibraryStatsMode {
    SHOWS,
    MOVIES
}

internal enum class ShowStatusCategory {
    WATCHING,
    COMPLETED,
    ON_HOLD,
    DNF
}

internal data class LibraryModeMetrics(
    val mediaType: MediaType,
    val watchingCount: Int,
    val completedCount: Int,
    val onHoldCount: Int,
    val dnfCount: Int
) {
    val totalCategorized: Int get() = watchingCount + completedCount + onHoldCount + dnfCount
}

private fun resolveLibraryModeMetrics(
    libraryStats: LibraryStatsDto,
    mode: LibraryStatsMode
): LibraryModeMetrics = when (mode) {
    LibraryStatsMode.SHOWS -> LibraryModeMetrics(
        mediaType = MediaType.TV,
        watchingCount = libraryStats.watchingShowsCount,
        completedCount = libraryStats.completedShowsCount,
        onHoldCount = libraryStats.onHoldShowsCount,
        dnfCount = libraryStats.dnfShowsCount
    )
    LibraryStatsMode.MOVIES -> LibraryModeMetrics(
        mediaType = MediaType.MOVIE,
        watchingCount = libraryStats.watchingMoviesCount,
        completedCount = libraryStats.completedMoviesCount,
        onHoldCount = libraryStats.onHoldMoviesCount,
        dnfCount = libraryStats.dnfMoviesCount
    )
}

@Composable
fun LibraryCountersCard(
    libraryStats: LibraryStatsDto,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(LibraryStatsMode.SHOWS) }
    var hoveredCategory by remember { mutableStateOf<ShowStatusCategory?>(null) }

    AvalonBentoCard(
        title = stringResource(Res.string.stats_library_title),
        modifier = modifier.defaultMinSize(minHeight = CARD_MIN_HEIGHT_DP.dp),
        contentPadding = 24.dp
    ) {
        LibraryCountersContent(
            libraryStats = libraryStats,
            selectedMode = selectedMode,
            hoveredCategory = hoveredCategory,
            onModeChange = { mode ->
                selectedMode = mode
                hoveredCategory = null
            },
            onHoverChange = { hoveredCategory = it },
            spacerWeightModifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LibraryCountersContent(
    libraryStats: LibraryStatsDto,
    selectedMode: LibraryStatsMode,
    hoveredCategory: ShowStatusCategory?,
    onModeChange: (LibraryStatsMode) -> Unit,
    onHoverChange: (ShowStatusCategory?) -> Unit,
    spacerWeightModifier: Modifier
) {
    val navigation = LocalNavigation.current
    val showsTabName = stringResource(Res.string.stats_library_tab_shows)
    val moviesTabName = stringResource(Res.string.stats_library_tab_movies)
    val metrics = remember(libraryStats, selectedMode) {
        resolveLibraryModeMetrics(libraryStats, selectedMode)
    }
    val currentTypeName = if (selectedMode == LibraryStatsMode.SHOWS) showsTabName else moviesTabName

    LibraryCountersKpiSection(
        libraryStats = libraryStats,
        selectedMode = selectedMode,
        moviesTabName = moviesTabName,
        showsTabName = showsTabName,
        navigation = navigation,
        onModeChange = onModeChange
    )
    Spacer(modifier = Modifier.height(20.dp))
    Spacer(modifier = spacerWeightModifier)
    LibraryBacklogSectionHeader(selectedMode = selectedMode, onModeChange = onModeChange)
    Spacer(modifier = Modifier.height(8.dp))
    BacklogBar(metrics = metrics, hoveredCategory = hoveredCategory, onHoverChange = onHoverChange)
    Spacer(modifier = Modifier.height(10.dp))
    LibraryStatusGrid(
        metrics = metrics,
        currentTypeName = currentTypeName,
        hoveredCategory = hoveredCategory,
        onHoverChange = onHoverChange,
        onNavigateStatus = { status, listTitle ->
            val filter = UserMediaFilter.ByStatus(metrics.mediaType, status)
            navigation.navigateTo(Screen.UserMediaList(filter = filter, title = listTitle))
        }
    )
}

@Composable
private fun LibraryCountersKpiSection(
    libraryStats: LibraryStatsDto,
    selectedMode: LibraryStatsMode,
    moviesTabName: String,
    showsTabName: String,
    navigation: Navigation,
    onModeChange: (LibraryStatsMode) -> Unit
) {
    LibraryKpiRow(
        libraryStats = libraryStats,
        selectedMode = selectedMode,
        onSelectMovies = {
            onModeChange(LibraryStatsMode.MOVIES)
            navigation.navigateTo(Screen.UserMediaList(UserMediaFilter.ByType(MediaType.MOVIE), moviesTabName))
        },
        onSelectShows = {
            onModeChange(LibraryStatsMode.SHOWS)
            navigation.navigateTo(Screen.UserMediaList(UserMediaFilter.ByType(MediaType.TV), showsTabName))
        }
    )
}

@Composable
private fun LibraryBacklogSectionHeader(
    selectedMode: LibraryStatsMode,
    onModeChange: (LibraryStatsMode) -> Unit
) {
    val colors = AvalonTheme.colors
    val headerRes = if (selectedMode == LibraryStatsMode.SHOWS) {
        Res.string.stats_library_backlog_status
    } else {
        Res.string.stats_library_movies_status
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(headerRes),
            style = AvalonTheme.typography.uiLabel,
            color = colors.textSecondary
        )
        AvalonSegmentedControl(
            items = listOf(LibraryStatsMode.MOVIES, LibraryStatsMode.SHOWS),
            selectedItem = selectedMode,
            isCompact = true,
            onItemSelected = onModeChange,
            itemLabel = { mode ->
                val labelRes = when (mode) {
                    LibraryStatsMode.MOVIES -> Res.string.stats_library_tab_movies
                    LibraryStatsMode.SHOWS -> Res.string.stats_library_tab_shows
                }
                BasicText(
                    text = stringResource(labelRes),
                    style = AvalonTheme.typography.labelSmall.copy(
                        fontSize = SEGMENT_FONT_SIZE_SP.sp,
                        color = if (mode == selectedMode) colors.textPrimary else colors.textSecondary,
                        fontWeight = if (mode == selectedMode) FontWeight.SemiBold else FontWeight.Medium
                    )
                )
            }
        )
    }
}
