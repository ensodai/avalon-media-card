package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_media_card_label
import avalonmediacard.client.generated.resources.watch_party_media_info_season_ep
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Tv
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val HEADER_ICON_BG_ALPHA = 0.2f

@Composable
fun WatchPartyMediaHeaderCard(
    roomTitle: String,
    seasonNum: Int?,
    episodeNum: Int?,
    sourceLabel: String,
    modifier: Modifier = Modifier
) {
    val cardShape = AvalonTheme.shapes.container
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MediaHeaderIconBadge(isSeries = seasonNum != null)
        MediaHeaderDetails(
            roomTitle = roomTitle,
            seasonNum = seasonNum,
            episodeNum = episodeNum,
            sourceLabel = sourceLabel,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MediaHeaderIconBadge(isSeries: Boolean) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(AvalonTheme.shapes.control)
            .background(colors.accentWatchParty.copy(alpha = HEADER_ICON_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = if (isSeries) Lucide.Tv else Lucide.Film,
            contentDescription = null,
            tint = colors.accentWatchPartyLight,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun MediaHeaderDetails(
    roomTitle: String,
    seasonNum: Int?,
    episodeNum: Int?,
    sourceLabel: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        AvalonText(
            text = stringResource(Res.string.watch_party_media_card_label).uppercase(),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.45f)
        )
        AvalonText(
            text = roomTitle,
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (seasonNum != null && episodeNum != null) {
                AvalonText(
                    text = stringResource(Res.string.watch_party_media_info_season_ep, seasonNum, episodeNum),
                    style = AvalonTheme.typography.microCaption,
                    color = Color.White.copy(alpha = 0.65f)
                )
                AvalonText(
                    text = "•",
                    style = AvalonTheme.typography.microCaption,
                    color = Color.White.copy(alpha = 0.3f)
                )
            }
            AvalonText(
                text = sourceLabel,
                style = AvalonTheme.typography.microCaption,
                color = AvalonTheme.colors.accentWatchParty,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

