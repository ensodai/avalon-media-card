package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.criticsRatingsSlot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

@Composable
fun RatingPill(
    source: String,
    value: String,
    tint: Color = AvalonTheme.colors.accentGold,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.micro

    Box(
        modifier = modifier
            .background(if (isLoading) Color.Transparent else colors.bgElevated, shape = shape)
            .border(
                width = AvalonTheme.elevation.borderWidth,
                color = if (isLoading) Color.Transparent else colors.borderSubtle,
                shape = shape
            )
            .shimmerPlaceholder(isLoading, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        RatingPillRow(source = source, value = value, tint = tint, isLoading = isLoading)
    }
}

@Composable
private fun RatingPillRow(
    source: String,
    value: String,
    tint: Color,
    isLoading: Boolean
) {
    val colors = AvalonTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = if (isLoading) Color.Transparent else tint,
            modifier = Modifier.size(13.dp)
        )
        AvalonText(
            text = source,
            color = if (isLoading) Color.Transparent else colors.textSecondary,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium
        )
        AvalonText(
            text = value,
            color = if (isLoading) Color.Transparent else colors.textPrimary,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold
        )
    }
}
