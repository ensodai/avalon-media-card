package org.ensodai.avalonmediacard.presentation.screens.mediaSources.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.CircleArrowDown
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.TorrentSourceUiItem
import kotlin.math.ln
import kotlin.math.pow

private const val DISABLED_CARD_ALPHA = 0.4f
private const val BYTES_PER_KIB_INT = 1024L
private const val BYTES_PER_KIB = 1024.0
private const val TENTH_SCALE = 10.0

@Composable
internal fun TorrentSourceCard(
    item: TorrentSourceUiItem,
    isTv: Boolean,
    isLoading: Boolean = false,
    isDisabled: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    AvalonSurface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (isDisabled) DISABLED_CARD_ALPHA else 1f },
        shape = shapes.media,
        color = colors.bgSurface,
        border = BorderStroke(1.dp, colors.borderSubtle),
        role = AvalonInteractiveRole.Card,
        enabled = !isDisabled && !isLoading,
        onClick = onClick
    ) {
        TorrentSourceCardBody(item = item, isTv = isTv, isLoading = isLoading)
    }
}

@Composable
private fun TorrentSourceCardBody(
    item: TorrentSourceUiItem,
    isTv: Boolean,
    isLoading: Boolean
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(if (isTv) 20.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvalonText(
                    text = item.title,
                    color = colors.textPrimary,
                    fontSize = if (isTv) 18.sp else 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isLoading) {
                    Spacer(modifier = Modifier.width(12.dp))
                    AvalonCircularProgressIndicator(
                        color = colors.accentPrimary,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            TorrentStatsRow(item = item, isTv = isTv)
        }
        if (hasTorrentMetadata(item)) {
            Spacer(modifier = Modifier.width(16.dp))
            TorrentBadgesColumn(item = item, isTv = isTv)
        }
    }
}

@Composable
private fun TorrentStatsRow(item: TorrentSourceUiItem, isTv: Boolean) {
    val colors = AvalonTheme.colors
    val statSize = if (isTv) 14.sp else 12.sp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val sizeBytes = item.sizeBytes
        if (sizeBytes != null && sizeBytes > 0) {
            TorrentStatItem(Lucide.HardDrive, formatBytes(sizeBytes), colors.textMuted, colors.textSecondary, statSize)
        }
        if (item.seeders != null) {
            TorrentStatItem(
                icon = Lucide.CircleArrowDown,
                label = "${item.seeders}",
                iconTint = colors.statusLive,
                textColor = colors.statusLive,
                fontSize = statSize,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (item.leechers != null) {
            TorrentStatItem(
                icon = Lucide.CircleArrowDown,
                label = "${item.leechers}",
                iconTint = colors.statusDanger,
                textColor = colors.statusDanger,
                fontSize = statSize
            )
        }
    }
}

@Composable
private fun TorrentStatItem(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    textColor: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Normal
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(fontSize.value.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(text = label, color = textColor, fontSize = fontSize, fontWeight = fontWeight)
    }
}

@Composable
private fun TorrentBadgesColumn(item: TorrentSourceUiItem, isTv: Boolean) {
    val colors = AvalonTheme.colors
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val quality = item.quality
        if (!quality.isNullOrEmpty()) QualityPill(quality = quality, isTv = isTv)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item.sourceName.isNotBlank()) MetadataBadge(item.sourceName, colors.textSecondary, isTv = isTv)
            if (item.isHdr) MetadataBadge("HDR", colors.statusWarn, isTv = isTv)
            item.videoCodec?.let { MetadataBadge(it, colors.textSecondary, isTv = isTv) }
            item.audioCodec?.let { MetadataBadge(it, colors.textSecondary, isTv = isTv) }
            item.format?.let { format ->
                val tint = if (format == "AVI") colors.statusDanger else colors.textSecondary
                MetadataBadge(format, tint, isTv = isTv)
            }
        }
    }
}

private fun hasTorrentMetadata(item: TorrentSourceUiItem): Boolean {
    return !item.quality.isNullOrEmpty() ||
        item.format != null ||
        item.videoCodec != null ||
        item.audioCodec != null ||
        item.isHdr ||
        item.sourceName.isNotBlank()
}

@Composable
internal fun MetadataBadge(text: String, tint: Color, isTv: Boolean) {
    val shape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .background(tint.copy(alpha = 0.1f), shape)
            .border(1.dp, tint.copy(alpha = 0.2f), shape)
            .padding(horizontal = if (isTv) 6.dp else 4.dp, vertical = if (isTv) 4.dp else 2.dp)
    ) {
        AvalonText(text = text, color = tint, fontSize = if (isTv) 12.sp else 9.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun QualityPill(quality: String, isTv: Boolean) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .border(1.dp, colors.borderStrong, shape)
            .padding(horizontal = if (isTv) 8.dp else 6.dp, vertical = if (isTv) 4.dp else 2.dp)
    ) {
        AvalonText(
            text = quality,
            color = colors.textPrimary,
            fontSize = if (isTv) 14.sp else 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < BYTES_PER_KIB_INT) return "$bytes B"
    val exp = (ln(bytes.toDouble()) / ln(BYTES_PER_KIB)).toInt()
    val pre = "KMGTPE"[exp - 1]
    val value = bytes / BYTES_PER_KIB.pow(exp.toDouble())
    return "${(value * TENTH_SCALE).toInt() / TENTH_SCALE} ${pre}B"
}
