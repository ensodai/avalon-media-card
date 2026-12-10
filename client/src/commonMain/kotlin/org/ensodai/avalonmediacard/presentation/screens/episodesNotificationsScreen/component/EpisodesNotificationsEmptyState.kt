package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_empty_desc
import avalonmediacard.client.generated.resources.episodes_notifications_empty_title
import avalonmediacard.client.generated.resources.episodes_notifications_go_to_tv_shows
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Tv
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val EMPTY_ICON_BG_ALPHA = 0.6f

@Composable
fun EpisodesNotificationsEmptyState(
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            EmptyStateIcon()
            Spacer(modifier = Modifier.height(20.dp))
            EmptyStateMessages()
            Spacer(modifier = Modifier.height(24.dp))
            EmptyStateActionButton(onAction = onAction)
        }
    }
}

@Composable
private fun EmptyStateIcon() {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(AvalonTheme.colors.primaryContainer.copy(alpha = EMPTY_ICON_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.CheckCheck,
            contentDescription = null,
            tint = AvalonTheme.colors.primary,
            modifier = Modifier.size(44.dp)
        )
    }
}

@Composable
private fun EmptyStateMessages() {
    AvalonText(
        text = stringResource(Res.string.episodes_notifications_empty_title),
        style = AvalonTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onSurface
        ),
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(8.dp))
    AvalonText(
        text = stringResource(Res.string.episodes_notifications_empty_desc),
        style = AvalonTheme.typography.bodyMedium.copy(
            color = AvalonTheme.colors.onSurfaceVariant
        ),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun EmptyStateActionButton(onAction: (Action) -> Unit) {
    AvalonButton(
        onClick = { onAction(ActionNavigate(Screen.TvShows)) },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.height(44.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Tv,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.size(8.dp))
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_go_to_tv_shows),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

