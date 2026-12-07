package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonBadge
import org.ensodai.avalonmediacard.designsystem.components.AvalonBadgeVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Tv
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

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
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    val typeLabel = if (seasonNum != null) {
        if (episodeNum != null) {
            stringResource(Res.string.watch_party_media_info_season_ep, seasonNum, episodeNum)
        } else {
            stringResource(Res.string.watch_party_season_label) + " $seasonNum"
        }
    } else {
        stringResource(Res.string.details_meta_movie)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Чистая карточка бэкдропа без вложенных рамок и плашек поверх кадра
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(shapes.media)
                .background(colors.bgElevated)
                .border(1.dp, colors.borderSubtle, shapes.media)
        ) {
            if (!backdropUrl.isNullOrBlank()) {
                ShimmerImage(
                    model = backdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    shape = shapes.media,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.35f to colors.bgCanvas.copy(alpha = 0.35f),
                                    1.0f to colors.bgCanvas.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AvalonText(
                    text = typeLabel,
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary
                )
                AvalonText(
                    text = mediaTitle,
                    style = AvalonTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. Отдельная аккуратная строка источника видеопотока под кадром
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
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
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

            if (isHost) {
                Spacer(modifier = Modifier.width(12.dp))
                AvalonButton(
                    text = if (isSelectingSource) {
                        stringResource(Res.string.watch_party_source_close_selector)
                    } else {
                        stringResource(Res.string.watch_party_source_change)
                    },
                    variant = if (isSelectingSource) AvalonButtonVariant.Primary else AvalonButtonVariant.Secondary,
                    size = AvalonButtonSize.Compact,
                    leadingIcon = {
                        AvalonIcon(
                            imageVector = Lucide.RefreshCw,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    onClick = onToggleSelectSource
                )
            }
        }
    }
}
