package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.PersonStatDto
import org.ensodai.avalonmediacard.contract.model.TopPeopleStatsDto
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

@Composable
fun TopPeopleCard(
    topPeople: TopPeopleStatsDto,
    onPersonClicked: (personId: String, name: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Режиссеры, 1: Актеры

    val colors = AvalonTheme.colors

    AvalonBentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 24.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isDualColumn = maxWidth >= 680.dp

            Column(modifier = Modifier.fillMaxWidth()) {
                // Заголовок категории и переключатель
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvalonIcon(
                            imageVector = Lucide.Users,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AvalonText(
                            text = stringResource(Res.string.stats_people_title),
                            style = AvalonTheme.typography.sectionTitle,
                            color = colors.textPrimary
                        )
                    }

                    // Табы показываем только если экран узкий и не помещаются 2 колонки
                    if (!isDualColumn) {
                        AvalonSegmentedControl(
                            items = listOf(0, 1),
                            selectedItem = selectedTab,
                            isCompact = true,
                            onItemSelected = { selectedTab = it },
                            itemLabel = { tab ->
                                BasicText(
                                    text = if (tab == 0) {
                                        stringResource(Res.string.stats_people_directors)
                                    } else {
                                        stringResource(Res.string.stats_people_actors)
                                    },
                                    style = AvalonTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        color = if (tab == selectedTab) colors.textPrimary else colors.textSecondary,
                                        fontWeight = if (tab == selectedTab) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (isDualColumn) {
                    // Широкий экран: Режиссеры слева, Актеры справа
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeader(stringResource(Res.string.stats_people_directors))
                            Spacer(modifier = Modifier.height(12.dp))
                            PeopleList(
                                people = topPeople.directors,
                                onPersonClicked = onPersonClicked,
                                isDirector = true
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeader(stringResource(Res.string.stats_people_actors))
                            Spacer(modifier = Modifier.height(12.dp))
                            PeopleList(
                                people = topPeople.actors,
                                onPersonClicked = onPersonClicked,
                                isDirector = false
                            )
                        }
                    }
                } else {
                    // Узкий экран: список по выбранному табу
                    val people = if (selectedTab == 0) topPeople.directors else topPeople.actors
                    PeopleList(
                        people = people,
                        onPersonClicked = onPersonClicked,
                        isDirector = selectedTab == 0
                    )
                }
            }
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
    val colors = AvalonTheme.colors
    var hoveredPersonId by remember { mutableStateOf<String?>(null) }

    if (people.isEmpty()) {
        val emptyRes = if (isDirector) Res.string.stats_people_empty_directors else Res.string.stats_people_empty_actors
        AvalonText(
            text = stringResource(emptyRes),
            style = AvalonTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(vertical = 12.dp)
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            people.take(5).forEachIndexed { index, person ->
                val isHovered = hoveredPersonId == person.personId
                val isAnyHovered = hoveredPersonId != null

                PersonRow(
                    rank = index + 1,
                    person = person,
                    isDirector = isDirector,
                    isHovered = isHovered,
                    isAnyHovered = isAnyHovered,
                    onHoverChange = { hovered ->
                        hoveredPersonId = if (hovered) person.personId else null
                    },
                    onClick = { onPersonClicked(person.personId, person.name) }
                )
            }
        }
    }
}

@Composable
private fun PersonRow(
    rank: Int,
    person: PersonStatDto,
    isDirector: Boolean,
    isHovered: Boolean,
    isAnyHovered: Boolean,
    onHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    val animatedNameColor by animateColorAsState(
        when {
            isHovered -> colors.textPrimary
            isAnyHovered -> colors.textSecondary.copy(alpha = 0.5f)
            else -> colors.textPrimary
        }
    )
    val animatedRankColor by animateColorAsState(
        when {
            isHovered -> colors.textPrimary
            isAnyHovered -> colors.textSecondary.copy(alpha = 0.5f)
            rank == 1 -> colors.textPrimary
            else -> colors.textSecondary
        }
    )
    val animatedCountColor by animateColorAsState(
        when {
            isHovered -> colors.textSecondary
            isAnyHovered -> colors.textSecondary.copy(alpha = 0.4f)
            else -> colors.textSecondary
        }
    )
    val animatedRatingColor by animateColorAsState(
        when {
            isHovered -> colors.accentGold
            isAnyHovered -> colors.accentGold.copy(alpha = 0.5f)
            else -> colors.accentGold
        }
    )

    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }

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
            .pointerInput(person.personId) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            androidx.compose.ui.input.pointer.PointerEventType.Enter,
                            androidx.compose.ui.input.pointer.PointerEventType.Move -> onHoverChange(true)
                            androidx.compose.ui.input.pointer.PointerEventType.Exit -> onHoverChange(false)
                        }
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Ранг по Тафти
            AvalonText(
                text = "$rank",
                style = AvalonTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = if (isHovered || rank == 1) FontWeight.Bold else FontWeight.Medium,
                color = animatedRankColor,
                modifier = Modifier.width(18.dp)
            )

            // Аватар персоны 1:1 — строго CircleShape по DESIGN.md через безопасный прокси
            val photoUrl = person.photoUrl?.toProxyImageUrl("w185") ?: person.photoUrl
            if (!photoUrl.isNullOrBlank()) {
                ShimmerImage(
                    model = photoUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    shape = CircleShape,
                    errorIcon = Lucide.User,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.chartTrack),
                    contentAlignment = Alignment.Center
                ) {
                    AvalonText(
                        text = person.name.firstOrNull()?.uppercase() ?: "?",
                        style = AvalonTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Имя персоны и количество тайтлов с грамотной русской грамматикой
            Column(modifier = Modifier.weight(1f)) {
                AvalonText(
                    text = person.name,
                    style = AvalonTheme.typography.bodyMedium,
                    fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Medium,
                    color = animatedNameColor
                )
                AvalonText(
                    text = formatWatchedWorks(person.watchedCount),
                    style = AvalonTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = animatedCountColor
                )
            }

            // Средний балл (золото accentGold)
            val avg = person.averageRating
            if (avg != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvalonIcon(
                        imageVector = Lucide.Star,
                        contentDescription = null,
                        tint = animatedRatingColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    AvalonText(
                        text = ((avg * 10).toInt() / 10.0).toString(),
                        style = AvalonTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = animatedRatingColor
                    )
                }
            }
        }
    }
}

private fun formatWatchedWorks(count: Int): String {
    val rem10 = count % 10
    val rem100 = count % 100
    val word = when {
        rem100 in 11..19 -> "работ"
        rem10 == 1 -> "работа"
        rem10 in 2..4 -> "работы"
        else -> "работ"
    }
    return "$count $word просмотрено"
}
