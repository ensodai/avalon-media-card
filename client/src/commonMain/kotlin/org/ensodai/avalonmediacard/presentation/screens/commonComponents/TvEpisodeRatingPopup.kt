package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_rating_my_title
import avalonmediacard.client.generated.resources.details_rating_tv_hint
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_MAX_RATING = 10
private const val CONTAINER_PADDING_V_DP = 16
private const val TITLE_PADDING_BOTTOM_DP = 12
private const val SCORE_FONT_SP = 44
private const val SCORE_PADDING_BOTTOM_DP = 28
private const val STARS_SPACING_DP = 14
private const val INACTIVE_STAR_ALPHA = 0.25f
private const val STAR_HOVER_SCALE = 1.3f
private const val STAR_PADDING_DP = 6
private const val STAR_ICON_SIZE_DP = 40
private const val HINT_TOP_SPACER_DP = 36

@Composable
fun TvEpisodeRatingPopup(
    currentRating: Int?,
    maxRating: Int = DEFAULT_MAX_RATING,
    callerFocusRequester: FocusRequester? = null,
    onDismiss: () -> Unit,
    onRate: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    val initialRating = currentRating ?: maxRating
    var focusedRating by remember { mutableStateOf(initialRating) }
    val focusRequesters = remember { List(maxRating) { FocusRequester() } }
    val indexToFocus = (initialRating - 1).coerceIn(0, maxRating - 1)

    AvalonDialog(
        isOpen = true,
        onDismissRequest = onDismiss,
        callerFocusRequester = callerFocusRequester,
        initialFocusRequester = focusRequesters[indexToFocus]
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = CONTAINER_PADDING_V_DP.dp)
        ) {
            TvEpisodeRatingHeader(focusedRating = focusedRating, maxRating = maxRating)
            TvEpisodeRatingStarsRow(
                maxRating = maxRating,
                focusedRating = focusedRating,
                focusRequesters = focusRequesters,
                initialFocusRequester = focusRequesters[indexToFocus],
                onFocusedRatingChange = { focusedRating = it },
                onRate = onRate
            )
            Spacer(modifier = Modifier.height(HINT_TOP_SPACER_DP.dp))
            AvalonText(
                text = stringResource(Res.string.details_rating_tv_hint),
                color = colors.textMuted,
                style = AvalonTheme.typography.microCaption
            )
        }
    }
}

@Composable
private fun TvEpisodeRatingHeader(focusedRating: Int, maxRating: Int) {
    val colors = AvalonTheme.colors
    AvalonText(
        text = stringResource(Res.string.details_rating_my_title),
        color = colors.textSecondary,
        style = AvalonTheme.typography.sectionTitle,
        modifier = Modifier.padding(bottom = TITLE_PADDING_BOTTOM_DP.dp)
    )
    AvalonText(
        text = "$focusedRating / $maxRating",
        style = AvalonTheme.typography.kpiHero,
        fontSize = SCORE_FONT_SP.sp,
        fontWeight = FontWeight.Bold,
        color = colors.accentGold,
        modifier = Modifier.padding(bottom = SCORE_PADDING_BOTTOM_DP.dp)
    )
}

@Suppress("LongParameterList")
@Composable
private fun TvEpisodeRatingStarsRow(
    maxRating: Int,
    focusedRating: Int,
    focusRequesters: List<FocusRequester>,
    initialFocusRequester: FocusRequester,
    onFocusedRatingChange: (Int) -> Unit,
    onRate: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .focusProperties {
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
            }
            .focusRestorer(initialFocusRequester)
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(STARS_SPACING_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..maxRating) {
            key(i) {
                TvEpisodeRatingStar(
                    isActive = i <= focusedRating,
                    focusRequester = focusRequesters[i - 1],
                    onFocus = { onFocusedRatingChange(i) },
                    onClick = { onRate(i) }
                )
            }
        }
    }
}

@Composable
private fun TvEpisodeRatingStar(
    isActive: Boolean,
    focusRequester: FocusRequester,
    onFocus: () -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val starColor by animateColorAsState(
        if (isActive) colors.accentGold else colors.textMuted.copy(alpha = INACTIVE_STAR_ALPHA)
    )
    Box(
        modifier = Modifier
            .focusRequester(focusRequester)
            .tvAndWebHoverEffect(
                scaleTarget = STAR_HOVER_SCALE,
                activeBorderWidth = 0.dp,
                shape = CircleShape,
                tiltEnabled = false,
                onClick = onClick,
                onStateChange = { active -> if (active) onFocus() }
            )
            .padding(STAR_PADDING_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = starColor,
            modifier = Modifier.size(STAR_ICON_SIZE_DP.dp)
        )
    }
}
