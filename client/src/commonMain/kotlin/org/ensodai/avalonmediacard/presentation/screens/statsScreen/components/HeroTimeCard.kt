package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneType
import org.ensodai.avalonmediacard.contract.model.TimeStatsDto
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private enum class SplitSection {
    MOVIES,
    SHOWS
}

private fun Modifier.splitSectionHover(
    section: SplitSection,
    currentHovered: () -> SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
): Modifier = this
    .pointerHoverIcon(PointerIcon.Default)
    .pointerInput(section) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                when (event.type) {
                    PointerEventType.Enter, PointerEventType.Move -> {
                        onHoverChange(section)
                    }
                    PointerEventType.Exit -> {
                        if (currentHovered() == section) {
                            onHoverChange(null)
                        }
                    }
                }
            }
        }
    }

@Composable
fun HeroTimeCard(
    timeStats: TimeStatsDto,
    onMoviesClicked: (() -> Unit)? = null,
    onShowsClicked: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var hoveredSection by remember { mutableStateOf<SplitSection?>(null) }
    var isMilestonesDialogOpen by remember { mutableStateOf(false) }

    val milestone = timeStats.milestone

    val milestoneTitle = when (milestone.type) {
        TimeMilestoneType.FIRST_STEPS -> stringResource(Res.string.stats_milestone_first_steps_title)
        TimeMilestoneType.LOTR_MARATHON -> stringResource(Res.string.stats_milestone_lotr_title)
        TimeMilestoneType.APOLLO_11 -> stringResource(Res.string.stats_milestone_apollo_title)
        TimeMilestoneType.ORBITAL_MISSION -> stringResource(Res.string.stats_milestone_orbital_title)
        TimeMilestoneType.ARCHIVIST -> stringResource(Res.string.stats_milestone_archivist_title)
    }

    val milestoneDesc = when (milestone.type) {
        TimeMilestoneType.FIRST_STEPS -> stringResource(Res.string.stats_milestone_first_steps_desc)
        TimeMilestoneType.LOTR_MARATHON -> stringResource(Res.string.stats_milestone_lotr_desc, milestone.param)
        TimeMilestoneType.APOLLO_11 -> stringResource(Res.string.stats_milestone_apollo_desc)
        TimeMilestoneType.ORBITAL_MISSION -> stringResource(Res.string.stats_milestone_orbital_desc)
        TimeMilestoneType.ARCHIVIST -> stringResource(Res.string.stats_milestone_archivist_desc, milestone.param)
    }

    val hours = timeStats.totalMinutes / 60
    val days = hours / 24
    val remainingHours = hours % 24

    val formattedTotalTime = when {
        days > 0 -> stringResource(Res.string.stats_hero_time_days_hours_fmt, days, remainingHours)
        hours > 0 -> stringResource(Res.string.stats_hero_time_hours_mins_fmt, hours, timeStats.totalMinutes % 60)
        else -> stringResource(Res.string.stats_hero_time_mins_fmt, timeStats.totalMinutes)
    }

    val moviesHours = timeStats.moviesMinutes / 60
    val showsHours = timeStats.showsMinutes / 60
    val totalSafe = (timeStats.moviesMinutes + timeStats.showsMinutes).coerceAtLeast(1)
    val moviesShare = if (totalSafe > 0) ((timeStats.moviesMinutes.toFloat() / totalSafe) * 100f).roundToInt() else 0
    val showsShare = if (totalSafe > 0) 100 - moviesShare else 0
    val isMoviesDominant = timeStats.moviesMinutes >= timeStats.showsMinutes

    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    val moviesBarColor = if (isMoviesDominant) colors.chartBarPeak else colors.chartBarDefault
    val showsBarColor = if (!isMoviesDominant) colors.chartBarPeak else colors.chartBarDefault

    // Анимации интерактивности сплит-бара: утолщается ТОЛЬКО активный сегмент
    val movieHeight by animateDpAsState(
        targetValue = if (hoveredSection == SplitSection.MOVIES) 8.5.dp else 6.dp,
        label = "movie_height"
    )
    val showsHeight by animateDpAsState(
        targetValue = if (hoveredSection == SplitSection.SHOWS) 8.5.dp else 6.dp,
        label = "shows_height"
    )
    val movieAlpha by animateFloatAsState(
        targetValue = if (hoveredSection == SplitSection.SHOWS) 0.35f else 1f,
        label = "movie_alpha"
    )
    val showsAlpha by animateFloatAsState(
        targetValue = if (hoveredSection == SplitSection.MOVIES) 0.35f else 1f,
        label = "shows_alpha"
    )

    var isMilestoneHovered by remember { mutableStateOf(false) }
    val milestoneFocusRequester = remember { FocusRequester() }

    val milestoneTextColor by animateColorAsState(
        targetValue = if (isMilestoneHovered) colors.textPrimary else colors.textSecondary,
        label = "milestone_text_color"
    )
    val milestoneIconColor by animateColorAsState(
        targetValue = if (isMilestoneHovered) colors.accentGold else colors.textSecondary,
        label = "milestone_icon_color"
    )

    val isMoviesHovered = hoveredSection == SplitSection.MOVIES
    val isShowsHovered = hoveredSection == SplitSection.SHOWS

    val moviesRestingTextColor = if (isMoviesDominant) colors.textPrimary else colors.textSecondary
    val showsRestingTextColor = if (!isMoviesDominant) colors.textPrimary else colors.textSecondary

    val moviesTextColor by animateColorAsState(
        targetValue = if (isMoviesHovered) colors.textPrimary else moviesRestingTextColor,
        label = "movies_text_color"
    )
    val showsTextColor by animateColorAsState(
        targetValue = if (isShowsHovered) colors.textPrimary else showsRestingTextColor,
        label = "shows_text_color"
    )
    val moviesDotSize by animateDpAsState(
        targetValue = if (isMoviesHovered) 8.dp else 6.dp,
        label = "movies_dot_size"
    )
    val showsDotSize by animateDpAsState(
        targetValue = if (isShowsHovered) 8.dp else 6.dp,
        label = "shows_dot_size"
    )

    AvalonBentoCard(
        modifier = modifier.defaultMinSize(minHeight = 220.dp),
        contentPadding = 24.dp
    ) {
            // Верхний ряд: категория + интерактивный бейдж майлстоуна
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                AvalonText(
                    text = stringResource(Res.string.stats_hero_time_title),
                    style = AvalonTheme.typography.bentoTitle,
                    color = colors.textSecondary
                )

                // Интерактивный бейдж майлстоуна: открывает диалог шкалы достижений (без рамок и плашек)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .focusRequester(milestoneFocusRequester)
                        .tvAndWebHoverEffect(
                            scaleTarget = 1.05f,
                            shape = shapes.control,
                            activeBorderWidth = 0.dp,
                            activeBorderColor = Color.Transparent,
                            defaultBorderWidth = 0.dp,
                            defaultBorderColor = Color.Transparent,
                            onClick = { isMilestonesDialogOpen = true },
                            onStateChange = { isMilestoneHovered = it }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    AvalonIcon(
                        imageVector = Lucide.Flame,
                        contentDescription = null,
                        tint = milestoneIconColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AvalonText(
                        text = milestoneTitle,
                        style = AvalonTheme.typography.labelSmall,
                        fontWeight = if (isMilestoneHovered) FontWeight.Bold else FontWeight.SemiBold,
                        color = milestoneTextColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    AvalonIcon(
                        imageVector = Lucide.ChevronRight,
                        contentDescription = null,
                        tint = milestoneTextColor.copy(alpha = if (isMilestoneHovered) 0.9f else 0.5f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Крупное отображение времени
            AvalonText(
                text = formattedTotalTime,
                style = AvalonTheme.typography.kpiHero.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textPrimary
            )

            AvalonText(
                text = milestoneDesc,
                style = AvalonTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            Spacer(modifier = Modifier.weight(1f, fill = false))

            // Интерактивный двухцветный сплит-бар: Фильмы vs Сериалы
            // Контейнер высотой 26dp дает комфортную увеличенную зону наведения (hit-box) без Layout Shift
            // При этом визуальная полоска центрируется, а утолщается только выбранный сегмент
            val movieWeight = moviesShare.toFloat().coerceIn(5f, 95f)
            val showsWeight = (100f - movieWeight).coerceIn(5f, 95f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                // Серый фоновый трек всей полосы
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(shapes.micro)
                        .background(colors.chartTrack)
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Сегмент Фильмов (хит-бокс на всю высоту 26dp, обычный курсор мыши, без клика)
                    Box(
                        modifier = Modifier
                            .weight(movieWeight)
                            .fillMaxHeight()
                            .splitSectionHover(
                                section = SplitSection.MOVIES,
                                currentHovered = { hoveredSection },
                                onHoverChange = { hoveredSection = it }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Визуальная полоска фильмов (утолщается ТОЛЬКО она при ее ховере)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 1.dp)
                                .height(movieHeight)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 4.dp,
                                        bottomStart = 4.dp,
                                        topEnd = 1.5.dp,
                                        bottomEnd = 1.5.dp
                                    )
                                )
                                .background(moviesBarColor.copy(alpha = movieAlpha))
                        )
                    }

                    // Сегмент Сериалов (хит-бокс на всю высоту 26dp, обычный курсор мыши, без клика)
                    Box(
                        modifier = Modifier
                            .weight(showsWeight)
                            .fillMaxHeight()
                            .splitSectionHover(
                                section = SplitSection.SHOWS,
                                currentHovered = { hoveredSection },
                                onHoverChange = { hoveredSection = it }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Визуальная полоска сериалов (утолщается ТОЛЬКО она при ее ховере)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 1.dp)
                                .height(showsHeight)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 1.5.dp,
                                        bottomStart = 1.5.dp,
                                        topEnd = 4.dp,
                                        bottomEnd = 4.dp
                                    )
                                )
                                .background(showsBarColor.copy(alpha = showsAlpha))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Чистая интерактивная легенда (только визуальная подсветка без клика и без смены курсора)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Легенда фильмов
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .splitSectionHover(
                            section = SplitSection.MOVIES,
                            currentHovered = { hoveredSection },
                            onHoverChange = { hoveredSection = it }
                        )
                        .padding(vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(moviesDotSize)
                            .clip(CircleShape)
                            .background(moviesBarColor)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    AvalonText(
                        text = stringResource(Res.string.stats_hero_time_movies_fmt, moviesHours, moviesShare),
                        style = AvalonTheme.typography.bodySmall.copy(
                            fontSize = if (isMoviesHovered) 13.5.sp else 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = if (isMoviesHovered) FontWeight.SemiBold else if (isMoviesDominant) FontWeight.Medium else FontWeight.Normal,
                        color = moviesTextColor
                    )
                }

                // Легенда сериалов
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .splitSectionHover(
                            section = SplitSection.SHOWS,
                            currentHovered = { hoveredSection },
                            onHoverChange = { hoveredSection = it }
                        )
                        .padding(vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(showsDotSize)
                            .clip(CircleShape)
                            .background(showsBarColor)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    AvalonText(
                        text = stringResource(Res.string.stats_hero_time_shows_fmt, showsHours, showsShare),
                        style = AvalonTheme.typography.bodySmall.copy(
                            fontSize = if (isShowsHovered) 13.5.sp else 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = if (isShowsHovered) FontWeight.SemiBold else if (!isMoviesDominant) FontWeight.Medium else FontWeight.Normal,
                        color = showsTextColor
                    )
                }
            }
        }

    // Модальный диалог всех экранных майлстоунов
    if (isMilestonesDialogOpen) {
        MilestonesDialog(
            currentMilestone = milestone.type,
            totalHours = hours,
            callerFocusRequester = milestoneFocusRequester,
            onDismiss = { isMilestonesDialogOpen = false }
        )
    }
}

