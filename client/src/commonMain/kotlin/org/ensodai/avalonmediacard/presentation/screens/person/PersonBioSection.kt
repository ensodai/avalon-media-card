package org.ensodai.avalonmediacard.presentation.screens.person

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_desc_collapse
import avalonmediacard.client.generated.resources.details_desc_expand
import avalonmediacard.client.generated.resources.person_biography
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_BIO_MAX_LINES = 5
private const val BIO_TEXT_ALPHA = 0.78f
private const val BIO_ACTION_ALPHA = 0.85f
private const val SKELETON_LINE_1_FRACTION = 0.9f
private const val SKELETON_LINE_2_FRACTION = 0.75f
private const val SKELETON_LINE_3_FRACTION = 0.5f

private val wikiSuffixRegex = Regex("(@Википедия|@Wikipedia).*$", RegexOption.IGNORE_CASE)

@Composable
internal fun PersonBioSection(
    bioData: SlotData.Text?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val rawText = bioData?.content
    val cleanedText = remember(rawText) {
        rawText?.replace(wikiSuffixRegex, "")?.trim().orEmpty()
    }
    if (!isLoading && cleanedText.isBlank()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PersonBioTitle()
        PersonBioContent(cleanedText = cleanedText, isLoading = isLoading)
    }
}

@Composable
private fun PersonBioTitle() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .background(Color.White, RoundedCornerShape(2.dp))
        )
        AvalonText(
            text = stringResource(Res.string.person_biography),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun PersonBioContent(
    cleanedText: String,
    isLoading: Boolean
) {
    var isExpanded by remember { mutableStateOf(false) }
    var hasVisualOverflow by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val canToggle = hasVisualOverflow || isExpanded
    val textColor by animateColorAsState(
        targetValue = if (isHovered) Color.White else Color.White.copy(alpha = BIO_TEXT_ALPHA)
    )

    Column(
        modifier = Modifier
            .bioToggleModifier(
                canToggle = canToggle,
                isLoading = isLoading,
                onHoverChange = { isHovered = it },
                onToggle = { isExpanded = !isExpanded }
            )
    ) {
        if (isLoading) {
            PersonBioSkeleton()
        } else {
            PersonBioText(
                cleanedText = cleanedText,
                textColor = textColor,
                isExpanded = isExpanded,
                isHovered = isHovered,
                canToggle = canToggle,
                onOverflowDetected = { hasVisualOverflow = it }
            )
        }
    }
}

private fun Modifier.bioToggleModifier(
    canToggle: Boolean,
    isLoading: Boolean,
    onHoverChange: (Boolean) -> Unit,
    onToggle: () -> Unit
): Modifier {
    val base = this
        .fillMaxWidth()
        .tvAndWebHoverEffect(
            scaleTarget = 1.0f,
            activeBorderColor = Color.Transparent,
            activeBorderWidth = 0.dp,
            defaultBorderWidth = 0.dp,
            shape = RoundedCornerShape(8.dp),
            clickEnabled = canToggle,
            onStateChange = onHoverChange
        )
        .clip(RoundedCornerShape(8.dp))
    return if (canToggle) {
        base.clickable(enabled = !isLoading, onClick = onToggle)
    } else {
        base
    }
}

@Composable
private fun PersonBioSkeleton() {
    val lineShape = RoundedCornerShape(4.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_LINE_1_FRACTION)
                .height(16.dp)
                .shimmerPlaceholder(true, lineShape)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_LINE_2_FRACTION)
                .height(16.dp)
                .shimmerPlaceholder(true, lineShape)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_LINE_3_FRACTION)
                .height(16.dp)
                .shimmerPlaceholder(true, lineShape)
        )
    }
}

@Composable
private fun PersonBioText(
    cleanedText: String,
    textColor: Color,
    isExpanded: Boolean,
    isHovered: Boolean,
    canToggle: Boolean,
    onOverflowDetected: (Boolean) -> Unit
) {
    AvalonText(
        text = cleanedText,
        color = textColor,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        maxLines = if (isExpanded) Int.MAX_VALUE else DEFAULT_BIO_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if (!isExpanded) {
                onOverflowDetected(result.hasVisualOverflow)
            }
        }
    )

    if (canToggle) {
        Spacer(modifier = Modifier.height(6.dp))
        AvalonText(
            text = stringResource(
                if (isExpanded) Res.string.details_desc_collapse else Res.string.details_desc_expand
            ),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.primary.copy(alpha = if (isHovered) 1f else BIO_ACTION_ALPHA)
        )
    }
}
