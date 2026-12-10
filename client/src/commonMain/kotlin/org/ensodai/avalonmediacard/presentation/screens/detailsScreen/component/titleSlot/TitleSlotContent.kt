package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.titleSlot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

private const val ORIGINAL_TITLE_PLACEHOLDER = "Original Title Placeholder"
private const val TAGLINE_PLACEHOLDER = "Placeholder for tagline in skeleton loading state"

@Composable
fun TitleSlotContent(
    data: SlotData.Header,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        AvalonText(
            text = data.title,
            style = AvalonTheme.typography.displayHero,
            fontWeight = FontWeight.ExtraBold,
            color = if (isLoading) Color.Transparent else Color.White,
            modifier = Modifier.shimmerPlaceholder(isLoading, AvalonTheme.shapes.segmentThumb)
        )
        OriginalTitleSubtitle(
            originalTitle = data.originalTitle,
            mainTitle = data.title,
            isLoading = isLoading
        )
        TaglineSubtitle(tagline = data.tagline, isLoading = isLoading)
    }
}

@Composable
private fun OriginalTitleSubtitle(
    originalTitle: String?,
    mainTitle: String,
    isLoading: Boolean
) {
    val hasDistinctOriginal = !originalTitle.isNullOrEmpty() && originalTitle != mainTitle
    if (!hasDistinctOriginal && !isLoading) return

    val titleText = if (isLoading && originalTitle.isNullOrEmpty()) {
        ORIGINAL_TITLE_PLACEHOLDER
    } else {
        originalTitle.orEmpty()
    }
    AvalonText(
        text = titleText,
        style = AvalonTheme.typography.sectionTitle,
        fontWeight = FontWeight.SemiBold,
        color = if (isLoading) Color.Transparent else Color.White.copy(alpha = 0.7f),
        modifier = Modifier
            .padding(top = 2.dp)
            .shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
    )
}

@Composable
private fun TaglineSubtitle(tagline: String?, isLoading: Boolean) {
    if (tagline.isNullOrEmpty() && !isLoading) return

    val taglineText = if (isLoading && tagline.isNullOrEmpty()) {
        TAGLINE_PLACEHOLDER
    } else {
        tagline?.replace("«", "")?.replace("»", "")?.trim().orEmpty()
    }
    AvalonText(
        text = taglineText,
        style = AvalonTheme.typography.bodySynopsis,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Light,
        color = if (isLoading) Color.Transparent else Color.White.copy(alpha = 0.6f),
        modifier = Modifier
            .padding(top = 6.dp)
            .shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
    )
}
