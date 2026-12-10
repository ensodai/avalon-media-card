package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect

private const val UNSELECTED_BG_ALPHA = 0.4f
private const val BUTTON_HOVER_SCALE = 1.05f

@Composable
fun ProxyProtocolSelector(
    selectedType: ProxyType,
    onTypeSelected: (ProxyType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ProxyTypeButton(
            type = ProxyType.HTTP,
            isSelected = selectedType == ProxyType.HTTP,
            onClick = { onTypeSelected(ProxyType.HTTP) }
        )
        ProxyTypeButton(
            type = ProxyType.SOCKS5,
            isSelected = selectedType == ProxyType.SOCKS5,
            onClick = { onTypeSelected(ProxyType.SOCKS5) }
        )
    }
}

@Composable
fun ProxyTypeButton(
    type: ProxyType,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.segmentThumb
    val unselectedBg = colors.bgElevated.copy(alpha = UNSELECTED_BG_ALPHA)
    val bgColor by animateColorAsState(if (isSelected) colors.accentPrimary else unselectedBg)
    val textColor by animateColorAsState(
        if (isSelected) colors.onAccentPrimary else colors.textSecondary
    )

    Box(
        modifier = Modifier
            .height(38.dp)
            .tvAndWebHoverEffect(
                shape = shape,
                scaleTarget = BUTTON_HOVER_SCALE,
                clickEnabled = true,
                onClick = onClick,
                activeBorderColor = colors.borderFocus,
                activeBorderWidth = 1.5.dp
            )
            .clip(shape)
            .background(bgColor)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = type.name,
            style = AvalonTheme.typography.uiLabel,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
    }
}
