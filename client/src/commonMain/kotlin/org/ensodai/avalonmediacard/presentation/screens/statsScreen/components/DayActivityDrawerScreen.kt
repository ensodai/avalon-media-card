package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.model.DayActivityDto
import org.ensodai.avalonmediacard.contract.model.DayActivityItemDto
import org.ensodai.avalonmediacard.contract.ui.navigation.Navigation
import org.ensodai.avalonmediacard.domain.repository.StatsRepository
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerScreen
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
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
            val colors = AvalonTheme.colors
            val shapes = AvalonTheme.shapes

            var dayActivity by remember { mutableStateOf<DayActivityDto?>(null) }
            var isLoading by remember { mutableStateOf(true) }
            var error by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(date) {
            isLoading = true
            error = null
            try {
                dayActivity = statsRepository.getDayActivity(date)
            } catch (e: Exception) {
                error = e.message
            } finally {
                isLoading = false
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AvalonCircularProgressIndicator(
                            color = colors.accentGold,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                error != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AvalonText(
                            text = error ?: stringResource(Res.string.stats_loading_error),
                            style = AvalonTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                dayActivity != null -> {
                    val activity = dayActivity!!
                    if (activity.items.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AvalonText(
                                text = stringResource(Res.string.stats_day_activity_empty),
                                style = AvalonTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Сводный блок дня
                            item {
                                DaySummaryCard(activity = activity)
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            // Список просмотренных тайтлов
                            items(activity.items, key = { "${it.mediaKey.id}_${it.seasonNumber}_${it.episodeNumber}_${it.isCompleted}" }) { item ->
                                DayActivityItemCard(
                                    item = item,
                                    onClick = {
                                        navigator.clear()
                                        navigation.navigateToDetails(item.mediaKey)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun DaySummaryCard(
    activity: DayActivityDto
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    val hours = activity.totalMinutes / 60
    val minutes = activity.totalMinutes % 60
    val timeFormatted = if (hours > 0) {
        if (minutes > 0) stringResource(Res.string.stats_day_activity_hours_mins_fmt, hours, minutes)
        else stringResource(Res.string.stats_day_activity_hours_only_fmt, hours)
    } else {
        stringResource(Res.string.stats_day_activity_mins_only_fmt, minutes)
    }

    AvalonSurface(
        shape = shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AvalonText(
                    text = timeFormatted,
                    style = AvalonTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                AvalonText(
                    text = pluralizeTitles(activity.items.size),
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary
                )
            }

            if (activity.averageRating != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AvalonIcon(
                        imageVector = Lucide.Star,
                        contentDescription = null,
                        tint = colors.accentGold,
                        modifier = Modifier.size(15.dp)
                    )
                    AvalonText(
                        text = activity.averageRating.toString(),
                        style = AvalonTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.accentGold
                    )
                }
            }
        }
    }
}

@Composable
private fun DayActivityItemCard(
    item: DayActivityItemDto,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val posterShape = remember { RoundedCornerShape(8.dp) }

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        shape = shapes.control,
        color = colors.bgElevated,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Постер с оптическим контуром mediaHairline
            Box(
                modifier = Modifier
                    .size(width = 52.dp, height = 78.dp)
                    .clip(posterShape)
                    .border(1.dp, colors.mediaHairline, posterShape)
            ) {
                ShimmerImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    shape = posterShape,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Текстовая информация
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AvalonText(
                    text = item.title,
                    style = AvalonTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.isEpisode && item.seasonNumber != null && item.episodeNumber != null) {
                    val epText = buildString {
                        append("S${item.seasonNumber} · E${item.episodeNumber}")
                        if (!item.episodeTitle.isNullOrBlank()) {
                            append(" «${item.episodeTitle}»")
                        }
                    }
                    AvalonText(
                        text = epText,
                        style = AvalonTheme.typography.metadata,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Статус и время просмотра + рейтинг справа
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.isCompleted) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AvalonIcon(
                                imageVector = Lucide.Check,
                                contentDescription = null,
                                tint = colors.statusLive,
                                modifier = Modifier.size(13.dp)
                            )
                            AvalonText(
                                text = stringResource(Res.string.stats_day_activity_completed),
                                style = AvalonTheme.typography.metadata,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AvalonIcon(
                                imageVector = Lucide.Clock,
                                contentDescription = null,
                                tint = colors.statusWarn,
                                modifier = Modifier.size(13.dp)
                            )
                            val watchedStr = if (item.durationMinutes > 0) {
                                stringResource(
                                    Res.string.stats_day_activity_progress_fmt,
                                    item.watchedMinutes,
                                    item.durationMinutes
                                )
                            } else {
                                stringResource(Res.string.stats_day_activity_mins_only_fmt, item.watchedMinutes)
                            }
                            AvalonText(
                                text = watchedStr,
                                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary
                            )
                        }
                    }

                    if (item.userRating != null) {
                        Spacer(modifier = Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            AvalonIcon(
                                imageVector = Lucide.Star,
                                contentDescription = null,
                                tint = colors.accentGold,
                                modifier = Modifier.size(13.dp)
                            )
                            AvalonText(
                                text = item.userRating.toString(),
                                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.accentGold
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun formatHumanDate(dateStr: String): String {
    val parts = dateStr.split("-")
    if (parts.size != 3) return dateStr
    val year = parts[0]
    val month = parts[1].toIntOrNull() ?: return dateStr
    val day = parts[2].toIntOrNull() ?: return dateStr

    val monthName = when (month) {
        1 -> "января"
        2 -> "февраля"
        3 -> "марта"
        4 -> "апреля"
        5 -> "мая"
        6 -> "июня"
        7 -> "июля"
        8 -> "августа"
        9 -> "сентября"
        10 -> "октября"
        11 -> "ноября"
        12 -> "декабря"
        else -> return dateStr
    }
    return "$day $monthName $year"
}

@Composable
private fun pluralizeTitles(count: Int): String {
    val rem10 = count % 10
    val rem100 = count % 100
    val word = when {
        rem100 in 11..19 -> stringResource(Res.string.stats_day_activity_titles_5_more)
        rem10 == 1 -> stringResource(Res.string.stats_day_activity_titles_1)
        rem10 in 2..4 -> stringResource(Res.string.stats_day_activity_titles_2_4)
        else -> stringResource(Res.string.stats_day_activity_titles_5_more)
    }
    return "$count $word"
}
