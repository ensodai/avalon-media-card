package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.titleSlot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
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
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isLoading) Color.Transparent else Color.White,
            modifier = Modifier.shimmerPlaceholder(isLoading, RoundedCornerShape(8.dp))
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
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isLoading) Color.Transparent else Color.White.copy(alpha = 0.7f),
        modifier = Modifier
            .padding(top = 2.dp)
            .shimmerPlaceholder(isLoading, RoundedCornerShape(4.dp))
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
        fontSize = 15.sp,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Light,
        color = if (isLoading) Color.Transparent else Color.White.copy(alpha = 0.6f),
        modifier = Modifier
            .padding(top = 6.dp)
            .shimmerPlaceholder(isLoading, RoundedCornerShape(4.dp))
    )
}
