package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import avalonmediacard.client.generated.resources.stats_people_actors
import avalonmediacard.client.generated.resources.stats_people_directors
import avalonmediacard.client.generated.resources.stats_people_empty_actors
import avalonmediacard.client.generated.resources.stats_people_empty_directors
import avalonmediacard.client.generated.resources.stats_people_title
import org.ensodai.avalonmediacard.contract.common.PersonId
import org.ensodai.avalonmediacard.contract.model.PersonStatDto
import org.ensodai.avalonmediacard.contract.model.TopPeopleStatsDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val DUAL_COLUMN_BREAKPOINT_DP = 680
private const val MAX_VISIBLE_PEOPLE = 5
private const val TAB_FONT_SIZE_SP = 11

@Composable
fun TopPeopleCard(
    topPeople: TopPeopleStatsDto,
    onPersonClicked: (personId: String, name: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }

    AvalonBentoCard(modifier = modifier.fillMaxWidth(), contentPadding = 24.dp) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isDualColumn = maxWidth >= DUAL_COLUMN_BREAKPOINT_DP.dp
            Column(modifier = Modifier.fillMaxWidth()) {
                TopPeopleHeader(
                    isDualColumn = isDualColumn,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )
                Spacer(modifier = Modifier.height(20.dp))
                if (isDualColumn) {
                    TopPeopleDualColumns(topPeople = topPeople, onPersonClicked = onPersonClicked)
                } else {
                    val isDirector = selectedTab == 0
                    val people = if (isDirector) topPeople.directors else topPeople.actors
                    PeopleList(people = people, onPersonClicked = onPersonClicked, isDirector = isDirector)
                }
            }
        }
    }
}

@Composable
private fun TopPeopleHeader(
    isDualColumn: Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.stats_people_title),
            style = AvalonTheme.typography.bentoTitle,
            color = colors.textSecondary
        )
        if (!isDualColumn) {
            AvalonSegmentedControl(
                items = listOf(0, 1),
                selectedItem = selectedTab,
                isCompact = true,
                onItemSelected = onSelectTab,
                itemLabel = { tab ->
                    val label = if (tab == 0) {
                        stringResource(Res.string.stats_people_directors)
                    } else {
                        stringResource(Res.string.stats_people_actors)
                    }
                    BasicText(
                        text = label,
                        style = AvalonTheme.typography.labelSmall.copy(
                            fontSize = TAB_FONT_SIZE_SP.sp,
                            color = if (tab == selectedTab) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (tab == selectedTab) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun TopPeopleDualColumns(
    topPeople: TopPeopleStatsDto,
    onPersonClicked: (personId: String, name: String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            SectionHeader(stringResource(Res.string.stats_people_directors))
            Spacer(modifier = Modifier.height(12.dp))
            PeopleList(people = topPeople.directors, onPersonClicked = onPersonClicked, isDirector = true)
        }
        Column(modifier = Modifier.weight(1f)) {
            SectionHeader(stringResource(Res.string.stats_people_actors))
            Spacer(modifier = Modifier.height(12.dp))
            PeopleList(people = topPeople.actors, onPersonClicked = onPersonClicked, isDirector = false)
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    AvalonText(
        text = title,
        style = AvalonTheme.typography.uiLabel,
        color = AvalonTheme.colors.textSecondary
    )
}

@Composable
private fun PeopleList(
    people: List<PersonStatDto>,
    onPersonClicked: (personId: String, name: String) -> Unit,
    isDirector: Boolean
) {
    var hoveredPersonId by remember { mutableStateOf<PersonId?>(null) }

    if (people.isEmpty()) {
        val emptyRes = if (isDirector) Res.string.stats_people_empty_directors else Res.string.stats_people_empty_actors
        AvalonText(
            text = stringResource(emptyRes),
            style = AvalonTheme.typography.bodySmall,
            color = AvalonTheme.colors.textSecondary,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        people.take(MAX_VISIBLE_PEOPLE).forEachIndexed { index, person ->
            PersonRow(
                rank = index + 1,
                person = person,
                isHovered = hoveredPersonId == person.personId,
                isAnyHovered = hoveredPersonId != null,
                onHoverChange = { hovered -> hoveredPersonId = if (hovered) person.personId else null },
                onClick = { onPersonClicked(person.personId.value, person.name) }
            )
        }
    }
}
