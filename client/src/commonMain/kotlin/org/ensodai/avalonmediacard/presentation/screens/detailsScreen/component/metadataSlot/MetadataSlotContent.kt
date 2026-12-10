package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.metadataSlot

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_meta_movie
import avalonmediacard.client.generated.resources.details_meta_series
import avalonmediacard.client.generated.resources.details_meta_status_canceled
import avalonmediacard.client.generated.resources.details_meta_status_completed
import avalonmediacard.client.generated.resources.details_meta_status_ongoing
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.GenreItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonMetaLine
import org.ensodai.avalonmediacard.designsystem.components.MetaSegment
import org.ensodai.avalonmediacard.designsystem.components.StatusTone
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.utils.rememberResolvedCountryNames
import org.jetbrains.compose.resources.stringResource

private const val METADATA_CROSSFADE_MS = 300
private const val RATING_ROUND_FACTOR = 10
private const val RATING_ROUND_DIVISOR = 10.0
private const val YEAR_LENGTH = 4
private const val MAX_GENRES_DISPLAY = 4

@Composable
fun MetadataSlotContent(
    data: SlotData.Header,
    isLoading: Boolean,
    onAction: (Action) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = isLoading,
        animationSpec = tween(METADATA_CROSSFADE_MS, easing = FastOutSlowInEasing),
        modifier = modifier,
        label = "MetadataSlotCrossfade"
    ) { loading ->
        if (loading) {
            MetadataLoadingShimmer()
        } else {
            val segments = rememberMetadataSegments(data)
            AvalonMetaLine(segments = segments)
        }
    }
}

@Composable
private fun MetadataLoadingShimmer() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(48.dp, 36.dp, 58.dp, 140.dp).forEach { boxWidth ->
            Box(
                modifier = Modifier
                    .width(boxWidth)
                    .height(18.dp)
                    .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
            )
        }
    }
}

@Composable
private fun rememberMetadataSegments(data: SlotData.Header): List<MetaSegment> {
    val countriesText = rememberResolvedCountryNames(data.productionCountries)
    val movieLabel = stringResource(Res.string.details_meta_movie)
    val seriesLabel = stringResource(Res.string.details_meta_series)
    val statusSegment = resolveTvStatusSegment(data.status)

    return buildList {
        resolveRatingSegment(data)?.let(::add)
        resolveYear(data.releaseDate)?.let { add(MetaSegment.Fact(it)) }
        if (!countriesText.isNullOrBlank()) {
            add(MetaSegment.Fact(countriesText))
        }
        when (data.mediaType?.uppercase()) {
            "MOVIE" -> add(MetaSegment.Fact(movieLabel))
            "TV" -> {
                add(MetaSegment.Fact(seriesLabel))
                statusSegment?.let(::add)
            }
        }
        resolveGenresText(data.genres)?.let { add(MetaSegment.Fact(it)) }
    }
}

private fun resolveRatingSegment(data: SlotData.Header): MetaSegment.Rating? {
    val rating = data.rating ?: data.ratings.firstOrNull()?.value?.replace(',', '.')?.toDoubleOrNull()
    if (rating == null || rating <= 0.0) return null
    val formatted = if (rating % 1.0 == 0.0) {
        rating.toInt().toString()
    } else {
        ((rating * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_DIVISOR).toString()
    }
    return MetaSegment.Rating(formatted)
}

private fun resolveYear(releaseDate: String?): String? =
    (releaseDate?.split("-")?.firstOrNull() ?: releaseDate?.take(YEAR_LENGTH))
        ?.takeIf { it.isNotBlank() }

@Composable
private fun resolveTvStatusSegment(status: String?): MetaSegment.StatusDot? {
    if (status.isNullOrBlank()) return null
    val normalized = status.lowercase()
    return when (normalized) {
        "идет", "ongoing", "returning series" -> MetaSegment.StatusDot(
            label = stringResource(Res.string.details_meta_status_ongoing),
            tone = StatusTone.Live
        )
        "завершен", "ended", "completed" -> MetaSegment.StatusDot(
            label = stringResource(Res.string.details_meta_status_completed),
            tone = StatusTone.Warn
        )
        "отменен", "canceled", "cancelled" -> MetaSegment.StatusDot(
            label = stringResource(Res.string.details_meta_status_canceled),
            tone = StatusTone.Danger
        )
        else -> MetaSegment.StatusDot(label = status, tone = StatusTone.Warn)
    }
}

private fun resolveGenresText(genres: List<GenreItem>): String? {
    if (genres.isEmpty()) return null
    return genres.take(MAX_GENRES_DISPLAY).mapIndexed { idx, genre ->
        val name = genre.name.trim()
        if (idx == 0) {
            name.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        } else {
            name.lowercase()
        }
    }.joinToString(", ")
}
