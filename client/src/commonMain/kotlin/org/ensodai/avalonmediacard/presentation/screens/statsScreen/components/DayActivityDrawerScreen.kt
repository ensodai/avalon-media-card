package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_day_activity_empty
import avalonmediacard.client.generated.resources.stats_loading_error
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.contract.model.DayActivityDto
import org.ensodai.avalonmediacard.contract.ui.navigation.Navigation
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.domain.repository.StatsRepository
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.formatHumanDate
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerScreen
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Выезжающая правая шторка хроники дня.
 * Отображает список фильмов и серий, просмотренных или отмеченных в выбранную дату.
 */
class DayActivityDrawerScreen(
    val date: String,
    val navigation: Navigation,
    override val callerFocusRequester: FocusRequester? = null
) : TvDrawerScreen {

    override val key: String = "day_activity_$date"
    override val title: String = formatHumanDate(date)
    override val subtitle: String? = "Хроника активности"
    override val icon: ImageVector = Lucide.Calendar

    @Composable
    override fun Content(navigator: TvDrawerNavigator) {
        CompositionLocalProvider(LocalNavigation provides navigation) {
            val statsRepository: StatsRepository = koinInject()
            var dayActivity by remember { mutableStateOf<DayActivityDto?>(null) }
            var isLoading by remember { mutableStateOf(true) }
            var error by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(date) {
                isLoading = true
                error = null
                try {
                    dayActivity = statsRepository.getDayActivity(date)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    error = e.message
                } finally {
                    isLoading = false
                }
            }

            DayActivityDrawerBody(
                isLoading = isLoading,
                error = error,
                dayActivity = dayActivity,
                onItemClicked = { item ->
                    navigator.clear()
                    navigation.navigateToDetails(item.mediaKey)
                }
            )
        }
    }
}

@Composable
private fun DayActivityDrawerBody(
    isLoading: Boolean,
    error: String?,
    dayActivity: DayActivityDto?,
    onItemClicked: (org.ensodai.avalonmediacard.contract.model.DayActivityItemDto) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when {
            isLoading -> DayActivityLoadingView()
            error != null -> DayActivityMessageView(text = error)
            dayActivity != null -> DayActivityContentView(
                activity = dayActivity,
                onItemClicked = onItemClicked
            )
        }
    }
}

@Composable
private fun DayActivityLoadingView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 80.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonCircularProgressIndicator(
            color = AvalonTheme.colors.accentGold,
            modifier = Modifier.size(36.dp)
        )
    }
}

@Composable
private fun DayActivityMessageView(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = text.ifBlank { stringResource(Res.string.stats_loading_error) },
            style = AvalonTheme.typography.bodyMedium,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
private fun DayActivityContentView(
    activity: DayActivityDto,
    onItemClicked: (org.ensodai.avalonmediacard.contract.model.DayActivityItemDto) -> Unit
) {
    if (activity.items.isEmpty()) {
        DayActivityMessageView(text = stringResource(Res.string.stats_day_activity_empty))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            DaySummaryCard(activity = activity)
            Spacer(modifier = Modifier.height(4.dp))
        }
        items(
            items = activity.items,
            key = { "${it.mediaKey.id}_${it.seasonNumber}_${it.episodeNumber}_${it.isCompleted}" }
        ) { item ->
            DayActivityItemCard(item = item, onClick = { onItemClicked(item) })
        }
    }
}
