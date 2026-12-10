package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_episodes_all
import avalonmediacard.client.generated.resources.player_episodes_hide
import avalonmediacard.client.generated.resources.player_episodes_title
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val EXPANDED_ROTATION_DEG = 180f

/**
 * Индикатор-островок "Все серии" / "Скрыть серии".
 * Оформлен в едином стиле темных парящих островков (Floating Island) с поддержкой D-Pad фокуса и тача.
 */
@Composable
fun TvEpisodeShelfExpander(
    isExpanded: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(targetValue = if (isExpanded) EXPANDED_ROTATION_DEG else 0f)
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .tvAndWebHoverEffect(
                    scaleTarget = 1.06f,
                    shape = shape,
                    activeBorderColor = AvalonTheme.colors.primary,
                    activeBorderWidth = 2.dp,
                    defaultBorderColor = Color.White.copy(alpha = 0.08f),
                    defaultBorderWidth = 1.dp,
                    onClick = { onClick?.invoke() }
                )
                .clip(shape)
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            ShelfExpanderContent(isExpanded = isExpanded, rotation = rotation)
        }
    }
}

@Composable
private fun ShelfExpanderContent(
    isExpanded: Boolean,
    rotation: Float
) {
    val label = if (isExpanded) {
        stringResource(Res.string.player_episodes_hide)
    } else {
        stringResource(Res.string.player_episodes_all)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonText(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(8.dp))
        AvalonIcon(
            imageVector = Lucide.ChevronDown,
            contentDescription = stringResource(Res.string.player_episodes_title),
            tint = AvalonTheme.colors.primary,
            modifier = Modifier.size(16.dp).rotate(rotation)
        )
    }
}
