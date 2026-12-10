package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.commentsSlot

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_comments_spoilers
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.slot.CommentItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val COMMENT_HOVER_SCALE = 1.02f
private const val COMMENT_RATING_STAR_HEX = 0xFFFFC107
private const val COMMENT_LIKES_HEART_HEX = 0xFFE91E63
private const val COMMENT_COLLAPSED_MAX_LINES = 5

@Composable
internal fun CommentCard(comment: CommentItem) {
    var showSpoiler by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var hasVisualOverflow by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }

    val isClickable = (comment.isSpoiler && !showSpoiler) || hasVisualOverflow
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    BringCommentIntoViewEffect(expanded, showSpoiler, bringIntoViewRequester)
    val (authorTextColor, commentTextColor) = rememberCommentTextColors(isActive)

    Column(
        modifier = commentCardModifier(
            bringIntoViewRequester = bringIntoViewRequester,
            isClickable = isClickable,
            expanded = expanded,
            onActiveChange = { isActive = it },
            onClick = {
                if (comment.isSpoiler && !showSpoiler) showSpoiler = true else expanded = !expanded
            }
        )
    ) {
        CommentCardHeader(comment = comment, authorTextColor = authorTextColor)
        Spacer(modifier = Modifier.height(12.dp))
        CommentCardBody(
            comment = comment,
            showSpoiler = showSpoiler,
            expanded = expanded,
            commentTextColor = commentTextColor,
            onOverflowMeasured = { hasVisualOverflow = it },
            modifier = if (expanded) Modifier else Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun rememberCommentTextColors(isActive: Boolean): Pair<Color, Color> {
    val authorTextColor by animateColorAsState(
        targetValue = if (isActive) Color.White else AvalonTheme.colors.onSurface
    )
    val commentTextColor by animateColorAsState(
        targetValue = if (isActive) {
            Color.White.copy(alpha = 0.9f)
        } else {
            AvalonTheme.colors.onSurfaceVariant
        }
    )
    return authorTextColor to commentTextColor
}

@Composable
private fun commentCardModifier(
    bringIntoViewRequester: BringIntoViewRequester,
    isClickable: Boolean,
    expanded: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onClick: () -> Unit
): Modifier {
    val defaultBorderColor = AvalonTheme.colors.outlineVariant.copy(alpha = 0.3f)
    val activeBorderColor = if (isClickable) Color.White.copy(alpha = 0.8f) else defaultBorderColor
    val backgroundColor = AvalonTheme.colors.surfaceVariant.copy(alpha = 0.2f)
    return Modifier
        .bringIntoViewRequester(bringIntoViewRequester)
        .tvAndWebHoverEffect(
            scaleTarget = COMMENT_HOVER_SCALE,
            activeBorderWidth = 1.dp,
            activeBorderColor = activeBorderColor,
            defaultBorderWidth = 1.dp,
            defaultBorderColor = defaultBorderColor,
            shape = RoundedCornerShape(12.dp),
            clickEnabled = isClickable,
            onStateChange = onActiveChange
        )
        .animateContentSize()
        .width(if (expanded) 480.dp else 300.dp)
        .then(if (expanded) Modifier.wrapContentHeight() else Modifier.height(200.dp))
        .background(backgroundColor, RoundedCornerShape(12.dp))
        .then(if (isClickable) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(16.dp)
}

@Composable
private fun BringCommentIntoViewEffect(
    expanded: Boolean,
    showSpoiler: Boolean,
    bringIntoViewRequester: BringIntoViewRequester
) {
    val density = LocalDensity.current
    LaunchedEffect(expanded, showSpoiler) {
        if (expanded || showSpoiler) {
            val targetWidthDp = if (expanded) 480.dp else 300.dp
            val extraMarginDp = 60.dp
            val leftPx = with(density) { (-extraMarginDp).toPx() }
            val rightPx = with(density) { (targetWidthDp + extraMarginDp).toPx() }
            val heightPx = with(density) { 200.dp.toPx() }
            bringIntoViewRequester.bringIntoView(
                Rect(left = leftPx, top = 0f, right = rightPx, bottom = heightPx)
            )
        }
    }
}

@Composable
private fun CommentCardHeader(
    comment: CommentItem,
    authorTextColor: Color
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ShimmerImage(
            model = comment.authorAvatarUrl.takeIf { !it.isNullOrEmpty() },
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            errorIcon = Lucide.User,
            errorIconTint = AvalonTheme.colors.onSurfaceVariant.copy(alpha = 0.6f),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            AvalonText(
                text = comment.authorName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = authorTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val date = comment.dateText
            if (!date.isNullOrEmpty()) {
                AvalonText(
                    text = date,
                    fontSize = 11.sp,
                    color = AvalonTheme.colors.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
        CommentRatingAndLikes(comment = comment, authorTextColor = authorTextColor)
    }
}

@Composable
private fun CommentRatingAndLikes(
    comment: CommentItem,
    authorTextColor: Color
) {
    if (comment.userRating != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AvalonIcon(
                imageVector = Lucide.Star,
                contentDescription = "User Rating",
                tint = Color(COMMENT_RATING_STAR_HEX),
                modifier = Modifier.size(14.dp)
            )
            AvalonText(
                text = comment.userRating.toString(),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = authorTextColor
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
    }
    if (comment.likesCount > 0) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AvalonIcon(
                imageVector = Lucide.Heart,
                contentDescription = "Likes",
                tint = Color(COMMENT_LIKES_HEART_HEX),
                modifier = Modifier.size(14.dp)
            )
            AvalonText(
                text = comment.likesCount.toString(),
                fontSize = 12.sp,
                color = AvalonTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CommentCardBody(
    comment: CommentItem,
    showSpoiler: Boolean,
    expanded: Boolean,
    commentTextColor: Color,
    onOverflowMeasured: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (comment.isSpoiler && !showSpoiler) {
        SpoilerWarningBanner(modifier = modifier)
    } else {
        AvalonText(
            text = comment.commentText,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = commentTextColor,
            maxLines = if (expanded) Int.MAX_VALUE else COMMENT_COLLAPSED_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { textLayoutResult ->
                if (!expanded) onOverflowMeasured(textLayoutResult.hasVisualOverflow)
            },
            modifier = modifier
        )
    }
}

@Composable
private fun SpoilerWarningBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(AvalonTheme.colors.statusDanger.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
            .border(1.dp, AvalonTheme.colors.statusDanger.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.EyeOff,
            contentDescription = "Spoiler warning",
            tint = AvalonTheme.colors.error,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        AvalonText(
            text = stringResource(Res.string.details_comments_spoilers),
            fontSize = 12.sp,
            color = AvalonTheme.colors.statusDanger,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
