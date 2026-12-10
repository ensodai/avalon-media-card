package org.ensodai.avalonmediacard.presentation.screens.mediaSources.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect

private const val SELECTED_BADGE_ALPHA = 0.14f
private const val FILTER_ACTIVE_BG_ALPHA = 0.2f
private const val FILTER_ACTIVE_BORDER_ALPHA = 0.6f
private const val HOVER_SCALE_TARGET = 1.05f

@Composable
internal fun SourceTab(
    text: String,
    count: Int,
    isSelected: Boolean,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.control
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) colors.accentPrimary else colors.bgSurface,
        label = "SourceTabBg"
    )
    val textColor = if (isSelected) colors.bgCanvas else colors.textPrimary

    Row(
        modifier = modifier
            .tvAndWebHoverEffect(scaleTarget = HOVER_SCALE_TARGET, shape = shape, onClick = onClick)
            .clip(shape)
            .background(bgColor)
            .padding(horizontal = if (isTv) 20.dp else 16.dp, vertical = if (isTv) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = text,
            color = textColor,
            fontSize = if (isTv) 18.sp else 14.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )
        Spacer(modifier = Modifier.width(8.dp))
        SourceTabTrailing(count = count, isSelected = isSelected, isTv = isTv, isLoading = isLoading, tint = textColor)
    }
}

@Composable
private fun SourceTabTrailing(
    count: Int,
    isSelected: Boolean,
    isTv: Boolean,
    isLoading: Boolean,
    tint: Color
) {
    if (isLoading) {
        AvalonCircularProgressIndicator(
            modifier = Modifier.size(if (isTv) 16.dp else 12.dp),
            color = tint,
            strokeWidth = 2.dp
        )
    } else if (count > 0) {
        val badgeBg = if (isSelected) {
            AvalonTheme.colors.bgCanvas.copy(alpha = SELECTED_BADGE_ALPHA)
        } else {
            AvalonTheme.colors.bgElevated
        }
        Box(
            modifier = Modifier
                .background(color = badgeBg, shape = AvalonTheme.shapes.micro)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            AvalonText(
                text = count.toString(),
                color = tint,
                fontSize = if (isTv) 14.sp else 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
internal fun SubFilterChip(
    label: String,
    count: Int?,
    isSelected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.control
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) colors.accentPrimary.copy(alpha = FILTER_ACTIVE_BG_ALPHA) else colors.bgSurface,
        label = "SubFilterChipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            colors.accentPrimary.copy(alpha = FILTER_ACTIVE_BORDER_ALPHA)
        } else {
            colors.borderSubtle
        },
        label = "SubFilterChipBorder"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) colors.accentPrimary else colors.textSecondary,
        label = "SubFilterChipText"
    )

    Row(
        modifier = Modifier
            .tvAndWebHoverEffect(scaleTarget = HOVER_SCALE_TARGET, shape = shape, onClick = onClick)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AvalonText(
            text = label,
            color = textColor,
            fontSize = if (isTv) 13.sp else 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )
        if (count != null && count > 0) {
            SubFilterCountBadge(count = count, isSelected = isSelected, isTv = isTv)
        }
    }
}

@Composable
private fun SubFilterCountBadge(count: Int, isSelected: Boolean, isTv: Boolean) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isSelected) colors.accentPrimary else colors.bgElevated)
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        AvalonText(
            text = "$count",
            color = if (isSelected) colors.bgCanvas else colors.textPrimary,
            fontSize = if (isTv) 11.sp else 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
