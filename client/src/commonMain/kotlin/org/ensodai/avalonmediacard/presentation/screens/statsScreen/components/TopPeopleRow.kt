package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.common.PersonId
import org.ensodai.avalonmediacard.contract.model.PersonStatDto
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage

private const val AVATAR_SIZE_DP = 36
private const val DIMMED_TEXT_ALPHA = 0.5f
private const val DIMMED_COUNT_ALPHA = 0.4f
private const val RATING_ROUND_FACTOR = 10
private const val RATING_ROUND_DIVISOR = 10.0
private const val PLURAL_BASE = 10
private const val PLURAL_HUNDRED = 100
private const val TEEN_START = 11
private const val TEEN_END = 19
private const val FEW_END = 4

private data class PersonRowColors(
    val name: Color,
    val rank: Color,
    val count: Color,
    val rating: Color
)

@Composable
internal fun PersonRow(
    rank: Int,
    person: PersonStatDto,
    isHovered: Boolean,
    isAnyHovered: Boolean,
    onHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val rowColors = rememberPersonRowColors(rank, isHovered, isAnyHovered)
    val restingColor = remember(colors.bgElevated) { colors.bgElevated.copy(alpha = 0f) }

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        shape = AvalonTheme.shapes.control,
        color = if (isHovered) colors.bgElevated else restingColor,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null,
        modifier = Modifier
            .fillMaxWidth()
            .personHoverTracker(person.personId, onHoverChange)
    ) {
        PersonRowContent(
            rank = rank,
            person = person,
            isHovered = isHovered,
            rowColors = rowColors
        )
    }
}

@Composable
private fun PersonRowContent(
    rank: Int,
    person: PersonStatDto,
    isHovered: Boolean,
    rowColors: PersonRowColors
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = "$rank",
            style = AvalonTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (isHovered || rank == 1) FontWeight.SemiBold else FontWeight.Medium,
            color = rowColors.rank,
            modifier = Modifier.width(18.dp)
        )
        PersonAvatar(person = person)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            AvalonText(
                text = person.name,
                style = AvalonTheme.typography.bodyMedium,
                fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Medium,
                color = rowColors.name
            )
            AvalonText(
                text = formatWatchedWorks(person.watchedCount),
                style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = rowColors.count
            )
        }
        person.averageRating?.let { avg ->
            PersonRatingBadge(avg = avg, color = rowColors.rating)
        }
    }
}

@Composable
private fun PersonAvatar(person: PersonStatDto) {
    val colors = AvalonTheme.colors
    val photoUrl = person.photoUrl?.toProxyImageUrl("w185") ?: person.photoUrl
    if (!photoUrl.isNullOrBlank()) {
        ShimmerImage(
            model = photoUrl,
            contentDescription = person.name,
            contentScale = ContentScale.Crop,
            shape = CircleShape,
            errorIcon = Lucide.User,
            modifier = Modifier.size(AVATAR_SIZE_DP.dp)
        )
    } else {
        Box(
            modifier = Modifier
                .size(AVATAR_SIZE_DP.dp)
                .clip(CircleShape)
                .background(colors.chartTrack),
            contentAlignment = Alignment.Center
        ) {
            AvalonText(
                text = person.name.firstOrNull()?.uppercase() ?: "?",
                style = AvalonTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun PersonRatingBadge(avg: Double, color: Color) {
    val rounded = ((avg * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_DIVISOR).toString()
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(3.dp))
        AvalonText(
            text = rounded,
            style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun rememberPersonRowColors(
    rank: Int,
    isHovered: Boolean,
    isAnyHovered: Boolean
): PersonRowColors {
    val colors = AvalonTheme.colors
    val shouldDim = !isHovered && isAnyHovered
    val name by animateColorAsState(
        if (shouldDim) colors.textSecondary.copy(alpha = DIMMED_TEXT_ALPHA) else colors.textPrimary
    )
    val rankColor by animateColorAsState(resolvePersonRankColor(rank, isHovered, shouldDim))
    val count by animateColorAsState(
        if (shouldDim) colors.textSecondary.copy(alpha = DIMMED_COUNT_ALPHA) else colors.textSecondary
    )
    val rating by animateColorAsState(
        if (shouldDim) colors.accentGold.copy(alpha = DIMMED_TEXT_ALPHA) else colors.accentGold
    )
    return PersonRowColors(name, rankColor, count, rating)
}

@Composable
private fun resolvePersonRankColor(
    rank: Int,
    isHovered: Boolean,
    shouldDim: Boolean
): Color {
    val colors = AvalonTheme.colors
    return when {
        isHovered -> colors.textPrimary
        shouldDim -> colors.textSecondary.copy(alpha = DIMMED_TEXT_ALPHA)
        rank == 1 -> colors.textPrimary
        else -> colors.textSecondary
    }
}

private fun Modifier.personHoverTracker(
    personId: PersonId,
    onHoverChange: (Boolean) -> Unit
): Modifier = pointerInput(personId) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            when (event.type) {
                PointerEventType.Enter, PointerEventType.Move -> onHoverChange(true)
                PointerEventType.Exit -> onHoverChange(false)
            }
        }
    }
}

private fun formatWatchedWorks(count: Int): String {
    val rem10 = count % PLURAL_BASE
    val rem100 = count % PLURAL_HUNDRED
    val word = when {
        rem100 in TEEN_START..TEEN_END -> "работ"
        rem10 == 1 -> "работа"
        rem10 in 2..FEW_END -> "работы"
        else -> "работ"
    }
    return "$count $word просмотрено"
}
