package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_meta_movie
import avalonmediacard.client.generated.resources.watch_party_media_info_season_ep
import avalonmediacard.client.generated.resources.watch_party_season_label
import avalonmediacard.client.generated.resources.watch_party_source_change
import avalonmediacard.client.generated.resources.watch_party_source_close_selector
import avalonmediacard.client.generated.resources.watch_party_source_selected
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val HERO_GRADIENT_MID_STOP = 0.35f
private const val HERO_GRADIENT_MID_ALPHA = 0.35f
private const val HERO_GRADIENT_BOTTOM_ALPHA = 0.92f

fun formatSourceProviderTitle(sourceType: String?): String? {
    if (sourceType.isNullOrBlank()) return null
    return when (sourceType.lowercase().trim()) {
        "vk", "vk_video", "vkvideo" -> "VK Video"
        "rutube" -> "Rutube"
        "torrserver", "torrent", "torrents", "jackett", "prowlarr" -> "TorrServer"
        "anilibria" -> "AniLibria"
        "lampac" -> "Lampac"
        "collaps" -> "Collaps"
        else -> sourceType.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}

@Composable
fun WatchPartyMediaHeroCard(
    mediaTitle: String,
    seasonNum: Int?,
    episodeNum: Int?,
    sourceProvider: String?,
    sourceDetails: String?,
    backdropUrl: String?,
    isHost: Boolean,
    isSelectingSource: Boolean,
    onToggleSelectSource: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeLabel = resolveMediaTypeLabel(seasonNum = seasonNum, episodeNum = episodeNum)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HeroBackdropCard(
            mediaTitle = mediaTitle,
            typeLabel = typeLabel,
            backdropUrl = backdropUrl
        )
        HeroSourceRow(
            sourceProvider = sourceProvider,
            sourceDetails = sourceDetails,
            isHost = isHost,
            isSelectingSource = isSelectingSource,
            onToggleSelectSource = onToggleSelectSource
        )
    }
}

@Composable
private fun resolveMediaTypeLabel(seasonNum: Int?, episodeNum: Int?): String = when {
    seasonNum != null && episodeNum != null ->
        stringResource(Res.string.watch_party_media_info_season_ep, seasonNum, episodeNum)
    seasonNum != null ->
        "${stringResource(Res.string.watch_party_season_label)} $seasonNum"
    else -> stringResource(Res.string.details_meta_movie)
}

@Composable
private fun HeroBackdropCard(mediaTitle: String, typeLabel: String, backdropUrl: String?) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(shapes.media)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderSubtle, shapes.media)
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            HeroBackdropImage(backdropUrl = backdropUrl)
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AvalonText(text = typeLabel, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
            AvalonText(
                text = mediaTitle,
                style = AvalonTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroBackdropImage(backdropUrl: String) {
    val colors = AvalonTheme.colors
    ShimmerImage(
        model = backdropUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        shape = AvalonTheme.shapes.media,
        modifier = Modifier.fillMaxSize()
    )
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    HERO_GRADIENT_MID_STOP to colors.bgCanvas.copy(alpha = HERO_GRADIENT_MID_ALPHA),
                    1.0f to colors.bgCanvas.copy(alpha = HERO_GRADIENT_BOTTOM_ALPHA)
                )
            )
        )
    )
}

@Composable
private fun HeroSourceRow(
    sourceProvider: String?,
    sourceDetails: String?,
    isHost: Boolean,
    isSelectingSource: Boolean,
    onToggleSelectSource: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.control)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderSubtle, shapes.control)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        HeroSourceDetails(
            sourceProvider = sourceProvider,
            sourceDetails = sourceDetails,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isHost) {
            Spacer(modifier = Modifier.width(12.dp))
            HeroSourceChangeButton(isSelectingSource = isSelectingSource, onClick = onToggleSelectSource)
        }
    }
}

@Composable
private fun HeroSourceDetails(
    sourceProvider: String?,
    sourceDetails: String?,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AvalonText(
            text = sourceProvider ?: stringResource(Res.string.watch_party_source_selected),
            style = AvalonTheme.typography.uiLabel,
            fontSize = 13.sp,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        sourceDetails?.takeIf { it.isNotBlank() }?.let { details ->
            AvalonText(
                text = details,
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroSourceChangeButton(isSelectingSource: Boolean, onClick: () -> Unit) {
    val btnRes = if (isSelectingSource) {
        Res.string.watch_party_source_close_selector
    } else {
        Res.string.watch_party_source_change
    }
    val btnVariant = if (isSelectingSource) AvalonButtonVariant.Primary else AvalonButtonVariant.Secondary
    AvalonButton(
        text = stringResource(btnRes),
        variant = btnVariant,
        size = AvalonButtonSize.Compact,
        leadingIcon = {
            AvalonIcon(Lucide.RefreshCw, contentDescription = null, modifier = Modifier.size(13.dp))
        },
        onClick = onClick
    )
}

