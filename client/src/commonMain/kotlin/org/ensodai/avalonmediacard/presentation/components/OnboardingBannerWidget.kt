package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Sparkles
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.ButtonDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect

private const val CONTAINER_ALPHA_START = 0.45f
private const val CONTAINER_ALPHA_END = 0.7f
private const val BORDER_ALPHA = 0.3f
private const val ICON_BG_ALPHA = 0.2f
private const val OUTER_PADDING_H_DP = 24
private const val OUTER_PADDING_V_DP = 16
private const val CARD_CORNER_DP = 20
private const val CARD_PADDING_DP = 32
private const val HEADER_SPACING_DP = 12
private const val ICON_BOX_SIZE_DP = 48
private const val ICON_BOX_CORNER_DP = 12
private const val ICON_SIZE_DP = 26
private const val TITLE_FONT_SP = 22
private const val DESC_TOP_SPACER_DP = 14
private const val DESC_FONT_SP = 15
private const val DESC_LINE_HEIGHT_SP = 22
private const val CTA_TOP_SPACER_DP = 24
private const val CTA_CORNER_DP = 12
private const val CTA_PADDING_H_DP = 8
private const val CTA_PADDING_V_DP = 4

@Composable
fun OnboardingBannerWidget(
    state: SlotUiState<SlotData.Banner>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val data = state.data ?: return
    val gradientBackground = Brush.linearGradient(
        colors = listOf(
            AvalonTheme.colors.primaryContainer.copy(alpha = CONTAINER_ALPHA_START),
            AvalonTheme.colors.surfaceVariant.copy(alpha = CONTAINER_ALPHA_END)
        )
    )
    val cardShape = RoundedCornerShape(CARD_CORNER_DP.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OUTER_PADDING_H_DP.dp, vertical = OUTER_PADDING_V_DP.dp)
            .clip(cardShape)
            .background(gradientBackground)
            .border(1.dp, AvalonTheme.colors.primary.copy(alpha = BORDER_ALPHA), cardShape)
            .padding(CARD_PADDING_DP.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            OnboardingBannerHeader(iconName = data.iconName, title = data.title)
            Spacer(modifier = Modifier.height(DESC_TOP_SPACER_DP.dp))
            AvalonText(
                text = data.description,
                fontSize = DESC_FONT_SP.sp,
                lineHeight = DESC_LINE_HEIGHT_SP.sp,
                color = AvalonTheme.colors.onSurfaceVariant
            )
            val action = data.primaryAction
            val label = data.primaryActionLabel
            if (action != null && !label.isNullOrBlank()) {
                OnboardingBannerActionButton(label = label, onClick = { onAction(action) })
            }
        }
    }
}

@Composable
private fun OnboardingBannerHeader(iconName: String?, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HEADER_SPACING_DP.dp)
    ) {
        Box(
            modifier = Modifier
                .size(ICON_BOX_SIZE_DP.dp)
                .clip(RoundedCornerShape(ICON_BOX_CORNER_DP.dp))
                .background(AvalonTheme.colors.primary.copy(alpha = ICON_BG_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = if (iconName == "settings") Lucide.Settings else Lucide.Sparkles,
                contentDescription = null,
                modifier = Modifier.size(ICON_SIZE_DP.dp),
                tint = AvalonTheme.colors.primary
            )
        }
        AvalonText(
            text = title,
            fontSize = TITLE_FONT_SP.sp,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onSurface
        )
    }
}

@Composable
private fun OnboardingBannerActionButton(label: String, onClick: () -> Unit) {
    val buttonShape = RoundedCornerShape(CTA_CORNER_DP.dp)
    Spacer(modifier = Modifier.height(CTA_TOP_SPACER_DP.dp))
    AvalonButton(
        onClick = onClick,
        shape = buttonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AvalonTheme.colors.primary,
            contentColor = AvalonTheme.colors.onPrimary
        ),
        modifier = Modifier.tvAndWebHoverEffect(shape = buttonShape, onClick = onClick)
    ) {
        AvalonText(
            text = label,
            fontWeight = FontWeight.SemiBold,
            fontSize = DESC_FONT_SP.sp,
            modifier = Modifier.padding(horizontal = CTA_PADDING_H_DP.dp, vertical = CTA_PADDING_V_DP.dp)
        )
    }
}
