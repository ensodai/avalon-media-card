package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaDescriptionSlot

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_desc_collapse
import avalonmediacard.client.generated.resources.details_desc_expand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val DESCRIPTION_COLLAPSED_LINES = 4

@Composable
fun MediaDescriptionSlotContent(
    component: SlotData.Text,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var hasVisualOverflow by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }

    val cleanedText = remember(component.content) {
        component.content.replace(Regex("(@Википедия|@Wikipedia).*$", RegexOption.IGNORE_CASE), "").trim()
    }
    val textColor by animateColorAsState(
        targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.7f)
    )
    val canToggle = hasVisualOverflow || isExpanded

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp)) {
        DescriptionCardContent(
            text = cleanedText,
            textColor = textColor,
            isLoading = isLoading,
            isExpanded = isExpanded,
            canToggle = canToggle,
            isActive = isActive,
            onActiveChange = { isActive = it },
            onToggleExpand = { isExpanded = !isExpanded },
            onOverflowMeasured = { if (!isExpanded) hasVisualOverflow = it }
        )
    }
}

@Composable
private fun DescriptionCardContent(
    text: String,
    textColor: Color,
    isLoading: Boolean,
    isExpanded: Boolean,
    canToggle: Boolean,
    isActive: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onToggleExpand: () -> Unit,
    onOverflowMeasured: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                activeBorderColor = Color.Transparent,
                activeBorderWidth = 0.dp,
                defaultBorderWidth = 0.dp,
                shape = AvalonTheme.shapes.segmentThumb,
                clickEnabled = canToggle && !isLoading,
                onClick = if (canToggle) onToggleExpand else null,
                onStateChange = onActiveChange
            )
            .clip(AvalonTheme.shapes.segmentThumb)
            .padding(8.dp)
    ) {
        AvalonText(
            text = text,
            color = if (isLoading) Color.Transparent else textColor,
            style = AvalonTheme.typography.bodySynopsis,
            maxLines = if (isExpanded) Int.MAX_VALUE else DESCRIPTION_COLLAPSED_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { onOverflowMeasured(it.hasVisualOverflow) },
            modifier = Modifier.shimmerPlaceholder(isLoading, AvalonTheme.shapes.segmentThumb)
        )
        if (canToggle && !isLoading) {
            DescriptionToggleLabel(isExpanded = isExpanded, isActive = isActive)
        }
    }
}

@Composable
private fun DescriptionToggleLabel(isExpanded: Boolean, isActive: Boolean) {
    Spacer(modifier = Modifier.height(4.dp))
    val toggleLabel = if (isExpanded) {
        stringResource(Res.string.details_desc_collapse)
    } else {
        stringResource(Res.string.details_desc_expand)
    }
    AvalonText(
        text = toggleLabel,
        style = AvalonTheme.typography.uiLabel,
        fontWeight = FontWeight.Bold,
        color = AvalonTheme.colors.primary.copy(alpha = if (isActive) 1f else 0.8f)
    )
}
