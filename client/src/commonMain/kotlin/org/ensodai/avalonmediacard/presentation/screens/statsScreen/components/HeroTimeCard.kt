package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_hero_time_days_hours_fmt
import avalonmediacard.client.generated.resources.stats_hero_time_hours_mins_fmt
import avalonmediacard.client.generated.resources.stats_hero_time_mins_fmt
import avalonmediacard.client.generated.resources.stats_milestone_apollo_desc
import avalonmediacard.client.generated.resources.stats_milestone_apollo_title
import avalonmediacard.client.generated.resources.stats_milestone_archivist_desc
import avalonmediacard.client.generated.resources.stats_milestone_archivist_title
import avalonmediacard.client.generated.resources.stats_milestone_first_steps_desc
import avalonmediacard.client.generated.resources.stats_milestone_first_steps_title
import avalonmediacard.client.generated.resources.stats_milestone_lotr_desc
import avalonmediacard.client.generated.resources.stats_milestone_lotr_title
import avalonmediacard.client.generated.resources.stats_milestone_orbital_desc
import avalonmediacard.client.generated.resources.stats_milestone_orbital_title
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneDto
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneType
import org.ensodai.avalonmediacard.contract.model.TimeStatsDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
private const val PERCENT_FULL = 100
private const val PERCENT_FULL_FLOAT = 100f
private const val MIN_CARD_HEIGHT_DP = 220

internal enum class SplitSection {
    MOVIES,
    SHOWS
}

internal data class HeroTimeDisplayData(
    val milestoneTitle: String,
    val milestoneDesc: String,
    val formattedTotalTime: String,
    val totalHours: Long,
    val moviesHours: Long,
    val showsHours: Long,
    val moviesShare: Int,
    val showsShare: Int,
    val isMoviesDominant: Boolean
)

@Suppress("UnusedParameter")
@Composable
fun HeroTimeCard(
    timeStats: TimeStatsDto,
    onMoviesClicked: (() -> Unit)? = null,
    onShowsClicked: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var hoveredSection by remember { mutableStateOf<SplitSection?>(null) }
    var isMilestonesDialogOpen by remember { mutableStateOf(false) }
    val milestoneFocusRequester = remember { FocusRequester() }
    val displayData = rememberHeroTimeDisplayData(timeStats)

    HeroTimeCardBody(
        displayData = displayData,
        hoveredSection = hoveredSection,
        milestoneFocusRequester = milestoneFocusRequester,
        onHoverChange = { hoveredSection = it },
        onOpenMilestones = { isMilestonesDialogOpen = true },
        modifier = modifier
    )

    if (isMilestonesDialogOpen) {
        MilestonesDialog(
            currentMilestone = timeStats.milestone.type,
            totalHours = displayData.totalHours,
            callerFocusRequester = milestoneFocusRequester,
            onDismiss = { isMilestonesDialogOpen = false }
        )
    }
}

@Composable
private fun HeroTimeCardBody(
    displayData: HeroTimeDisplayData,
    hoveredSection: SplitSection?,
    milestoneFocusRequester: FocusRequester,
    onHoverChange: (SplitSection?) -> Unit,
    onOpenMilestones: () -> Unit,
    modifier: Modifier = Modifier
) {
    AvalonBentoCard(
        modifier = modifier.defaultMinSize(minHeight = MIN_CARD_HEIGHT_DP.dp),
        contentPadding = 24.dp
    ) {
        HeroTimeHeader(
            milestoneTitle = displayData.milestoneTitle,
            milestoneFocusRequester = milestoneFocusRequester,
            onOpenMilestones = onOpenMilestones
        )
        Spacer(modifier = Modifier.height(18.dp))
        HeroTimeKpi(
            formattedTotalTime = displayData.formattedTotalTime,
            milestoneDesc = displayData.milestoneDesc
        )
        Spacer(modifier = Modifier.weight(1f, fill = false))
        HeroTimeSplitBar(
            moviesShare = displayData.moviesShare,
            isMoviesDominant = displayData.isMoviesDominant,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
        Spacer(modifier = Modifier.height(10.dp))
        HeroTimeLegend(
            displayData = displayData,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
    }
}

@Composable
private fun rememberHeroTimeDisplayData(timeStats: TimeStatsDto): HeroTimeDisplayData {
    val hours = timeStats.totalMinutes / MINUTES_PER_HOUR
    val totalSafe = (timeStats.moviesMinutes + timeStats.showsMinutes).coerceAtLeast(1)
    val moviesShare = ((timeStats.moviesMinutes.toFloat() / totalSafe) * PERCENT_FULL_FLOAT).roundToInt()

    return HeroTimeDisplayData(
        milestoneTitle = milestoneTitle(timeStats.milestone.type),
        milestoneDesc = milestoneDescription(timeStats.milestone),
        formattedTotalTime = formatTotalTime(timeStats.totalMinutes),
        totalHours = hours,
        moviesHours = timeStats.moviesMinutes / MINUTES_PER_HOUR,
        showsHours = timeStats.showsMinutes / MINUTES_PER_HOUR,
        moviesShare = moviesShare,
        showsShare = PERCENT_FULL - moviesShare,
        isMoviesDominant = timeStats.moviesMinutes >= timeStats.showsMinutes
    )
}

@Composable
private fun milestoneTitle(type: TimeMilestoneType): String = when (type) {
    TimeMilestoneType.FIRST_STEPS -> stringResource(Res.string.stats_milestone_first_steps_title)
    TimeMilestoneType.LOTR_MARATHON -> stringResource(Res.string.stats_milestone_lotr_title)
    TimeMilestoneType.APOLLO_11 -> stringResource(Res.string.stats_milestone_apollo_title)
    TimeMilestoneType.ORBITAL_MISSION -> stringResource(Res.string.stats_milestone_orbital_title)
    TimeMilestoneType.ARCHIVIST -> stringResource(Res.string.stats_milestone_archivist_title)
}

@Composable
private fun milestoneDescription(milestone: TimeMilestoneDto): String = when (milestone.type) {
    TimeMilestoneType.FIRST_STEPS -> stringResource(Res.string.stats_milestone_first_steps_desc)
    TimeMilestoneType.LOTR_MARATHON -> stringResource(Res.string.stats_milestone_lotr_desc, milestone.param)
    TimeMilestoneType.APOLLO_11 -> stringResource(Res.string.stats_milestone_apollo_desc)
    TimeMilestoneType.ORBITAL_MISSION -> stringResource(Res.string.stats_milestone_orbital_desc)
    TimeMilestoneType.ARCHIVIST -> stringResource(Res.string.stats_milestone_archivist_desc, milestone.param)
}

@Composable
private fun formatTotalTime(totalMinutes: Long): String {
    val hours = totalMinutes / MINUTES_PER_HOUR
    val days = hours / HOURS_PER_DAY
    val remainingHours = hours % HOURS_PER_DAY
    return when {
        days > 0 -> stringResource(Res.string.stats_hero_time_days_hours_fmt, days, remainingHours)
        hours > 0 -> stringResource(
            Res.string.stats_hero_time_hours_mins_fmt,
            hours,
            totalMinutes % MINUTES_PER_HOUR
        )

        else -> stringResource(Res.string.stats_hero_time_mins_fmt, totalMinutes)
    }
}
