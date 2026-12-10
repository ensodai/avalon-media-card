package org.ensodai.avalonmediacard.presentation.screens.statsScreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_loading_error
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.ui.navigation.Navigation
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.action.StatsActions
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.components.StatsBentoGrid
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.components.StatsErrorState
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.components.StatsHeader
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.components.StatsLoadingState
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.viewState.StatsViewState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val MAX_CONTENT_WIDTH_DP = 1240
private const val SECTION_SPACING_DP = 24
private const val BOTTOM_SPACING_DP = 48

@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = koinViewModel()
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions
    val navigation = LocalNavigation.current
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MAX_CONTENT_WIDTH_DP.dp)
                .fillMaxWidth()
                .padding(horizontal = SECTION_SPACING_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(SECTION_SPACING_DP.dp))
            StatsHeader(isLoading = state.isLoading, onRefresh = actions.onRefresh)
            Spacer(modifier = Modifier.height(SECTION_SPACING_DP.dp))
            StatsBodyContent(state = state, actions = actions, navigation = navigation)
            Spacer(modifier = Modifier.height(BOTTOM_SPACING_DP.dp))
        }
    }
}

@Composable
private fun StatsBodyContent(
    state: StatsViewState,
    actions: StatsActions,
    navigation: Navigation
) {
    val stats = state.stats
    when {
        state.isLoading && stats == null -> StatsLoadingState()
        state.errorMessage != null && stats == null -> StatsErrorState(
            errorMessage = state.errorMessage ?: stringResource(Res.string.stats_loading_error),
            onRetry = actions.onRefresh
        )

        stats != null -> StatsBentoGrid(
            stats = stats,
            onShareArchetype = actions.onShareArchetype,
            onMoviesClicked = { navigation.navigateTo(Screen.Movies) },
            onShowsClicked = { navigation.navigateTo(Screen.TvShows) },
            onPersonClicked = { personId, name ->
                actions.onPersonClicked(personId, name)
                val key = MediaKey(MediaProvider.Tmdb, EntityType.PERSON, personId)
                navigation.navigateToPerson(key = key, personName = name)
            }
        )
    }
}
