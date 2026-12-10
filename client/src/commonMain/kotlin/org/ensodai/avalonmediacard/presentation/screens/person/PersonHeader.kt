package org.ensodai.avalonmediacard.presentation.screens.person

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.person_unknown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.jetbrains.compose.resources.stringResource

private const val PORTRAIT_ASPECT_RATIO = 2f / 3f
private const val NAME_CROSSFADE_MS = 300
private const val BORDER_ALPHA = 0.5f
private const val BADGE_BORDER_ALPHA = 0.6f
private const val BADGE_TEXT_ALPHA = 0.9f

@Composable
internal fun PersonHeaderDesktop(
    headerData: SlotData.Header?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val title = headerData?.title.orEmpty()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(36.dp),
        verticalAlignment = Alignment.Top
    ) {
        PersonPortrait(
            posterUrl = headerData?.posterUrl,
            title = title,
            isLoading = isLoading,
            width = 220.dp,
            cornerRadius = 16.dp
        )

        PersonDesktopInfo(
            title = title,
            department = headerData?.subtitle,
            tagline = headerData?.tagline,
            isLoading = isLoading,
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp)
        )
    }
}

@Composable
internal fun PersonHeaderMobile(
    headerData: SlotData.Header?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val title = headerData?.title.orEmpty()
    val department = headerData?.subtitle
    val tagline = headerData?.tagline

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PersonPortrait(
            posterUrl = headerData?.posterUrl,
            title = title,
            isLoading = isLoading,
            width = 160.dp,
            cornerRadius = 14.dp
        )
        PersonMobileName(title = title, isLoading = isLoading)
        if (!isLoading && !department.isNullOrBlank()) {
            PersonDepartmentBadge(department, 10.dp, 4.dp, 12.sp)
        }
        if (!isLoading && !tagline.isNullOrBlank()) {
            AvalonText(
                text = tagline,
                fontSize = 13.sp,
                color = AvalonTheme.colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun PersonPortrait(
    posterUrl: String?,
    title: String,
    isLoading: Boolean,
    width: Dp,
    cornerRadius: Dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .width(width)
            .aspectRatio(PORTRAIT_ASPECT_RATIO)
            .clip(shape)
            .border(1.dp, AvalonTheme.colors.outline.copy(alpha = BORDER_ALPHA), shape)
            .shimmerPlaceholder(isLoading, shape),
        contentAlignment = Alignment.Center
    ) {
        if (!isLoading) {
            ShimmerImage(
                model = posterUrl?.takeIf { it.isNotBlank() },
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                shape = shape,
                errorIcon = Lucide.User,
                errorIconTint = AvalonTheme.colors.onSurfaceVariant.copy(alpha = BORDER_ALPHA)
            )
        }
    }
}

@Composable
private fun PersonDesktopInfo(
    title: String,
    department: String?,
    tagline: String?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        PersonDesktopName(title = title, isLoading = isLoading)
        PersonDesktopDepartment(department = department, isLoading = isLoading)
        PersonDesktopTagline(tagline = tagline, isLoading = isLoading)
    }
}

@Composable
private fun PersonDesktopName(
    title: String,
    isLoading: Boolean
) {
    Crossfade(
        targetState = isLoading,
        animationSpec = tween(NAME_CROSSFADE_MS, easing = FastOutSlowInEasing)
    ) { loading ->
        if (loading) {
            Box(
                modifier = Modifier
                    .width(360.dp)
                    .height(44.dp)
                    .shimmerPlaceholder(true, RoundedCornerShape(8.dp))
            )
        } else {
            AvalonText(
                text = title.ifBlank { stringResource(Res.string.person_unknown) },
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                lineHeight = 44.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PersonDesktopDepartment(
    department: String?,
    isLoading: Boolean
) {
    if (isLoading) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(28.dp)
                .shimmerPlaceholder(true, RoundedCornerShape(6.dp))
        )
    } else if (!department.isNullOrBlank()) {
        PersonDepartmentBadge(
            department = department,
            horizontalPadding = 12.dp,
            verticalPadding = 6.dp,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun PersonDesktopTagline(
    tagline: String?,
    isLoading: Boolean
) {
    if (isLoading) {
        Box(
            modifier = Modifier
                .width(260.dp)
                .height(20.dp)
                .shimmerPlaceholder(true, RoundedCornerShape(4.dp))
        )
    } else if (!tagline.isNullOrBlank()) {
        AvalonText(
            text = tagline,
            fontSize = 15.sp,
            color = AvalonTheme.colors.onSurfaceVariant,
            lineHeight = 22.sp
        )
    }
}

@Composable
private fun PersonMobileName(
    title: String,
    isLoading: Boolean
) {
    if (isLoading) {
        Box(
            modifier = Modifier
                .width(220.dp)
                .height(30.dp)
                .shimmerPlaceholder(true, RoundedCornerShape(6.dp))
        )
    } else {
        AvalonText(
            text = title.ifBlank { stringResource(Res.string.person_unknown) },
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            lineHeight = 30.sp
        )
    }
}

@Composable
private fun PersonDepartmentBadge(
    department: String,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    fontSize: TextUnit
) {
    AvalonSurface(
        color = AvalonTheme.colors.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            AvalonTheme.colors.outline.copy(alpha = BADGE_BORDER_ALPHA)
        )
    ) {
        AvalonText(
            text = department,
            color = Color.White.copy(alpha = BADGE_TEXT_ALPHA),
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding)
        )
    }
}
