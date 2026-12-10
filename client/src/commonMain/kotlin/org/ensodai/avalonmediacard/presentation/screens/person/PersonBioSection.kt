package org.ensodai.avalonmediacard.presentation.screens.person

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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

// Strips trailing localized or English Wikipedia attribution suffix
private const val WIKI_RU_PATTERN = "@\u0412\u0438\u043a\u0438\u043f\u0435\u0434\u0438\u044f"
private val wikiSuffixRegex = Regex("($WIKI_RU_PATTERN|@Wikipedia).*$", RegexOption.IGNORE_CASE)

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
                .background(Color.White, AvalonTheme.shapes.micro)
        )
        AvalonText(
            text = stringResource(Res.string.person_biography),
            style = AvalonTheme.typography.sectionTitle,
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

@Composable
private fun Modifier.bioToggleModifier(
    canToggle: Boolean,
    isLoading: Boolean,
    onHoverChange: (Boolean) -> Unit,
    onToggle: () -> Unit
): Modifier = this
    .fillMaxWidth()
    .tvAndWebHoverEffect(
        scaleTarget = 1.0f,
        activeBorderColor = Color.Transparent,
        activeBorderWidth = 0.dp,
        defaultBorderWidth = 0.dp,
        shape = AvalonTheme.shapes.segmentThumb,
        clickEnabled = canToggle && !isLoading,
        focusEnabled = canToggle,
        onClick = if (canToggle) onToggle else null,
        onStateChange = onHoverChange
    )
    .clip(AvalonTheme.shapes.segmentThumb)

@Composable
private fun PersonBioSkeleton() {
    val lineShape = AvalonTheme.shapes.micro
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
        style = AvalonTheme.typography.bodySynopsis,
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
            style = AvalonTheme.typography.uiLabel,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.primary.copy(alpha = if (isHovered) 1f else BIO_ACTION_ALPHA)
        )
    }
}
