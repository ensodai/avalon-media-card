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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_media_card_label
import avalonmediacard.client.generated.resources.watch_party_media_info_season_ep
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Tv
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.jetbrains.compose.resources.stringResource

private val MediaHeaderAccent = Color(0xFF6C63FF)
private val MediaHeaderIconTint = Color(0xFF8C82FF)
private const val HEADER_ICON_BG_ALPHA = 0.2f

@Composable
fun WatchPartyMediaHeaderCard(
    roomTitle: String,
    seasonNum: Int?,
    episodeNum: Int?,
    sourceLabel: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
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
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MediaHeaderAccent.copy(alpha = HEADER_ICON_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = if (isSeries) Lucide.Tv else Lucide.Film,
            contentDescription = null,
            tint = MediaHeaderIconTint,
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
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.45f),
            letterSpacing = 1.sp
        )
        AvalonText(text = roomTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (seasonNum != null && episodeNum != null) {
                AvalonText(
                    text = stringResource(Res.string.watch_party_media_info_season_ep, seasonNum, episodeNum),
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.65f)
                )
                AvalonText(text = "•", fontSize = 12.sp, color = Color.White.copy(alpha = 0.3f))
            }
            AvalonText(
                text = sourceLabel,
                fontSize = 12.sp,
                color = MediaHeaderAccent,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

