package org.ensodai.avalonmediacard.plugins.mediadetails.domain

import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.slot.SeasonContent

@JvmInline
value class DetailsErrorMessage(val value: String)

@JvmInline
value class DetailsLanguageCode(val value: String)

sealed interface DetailsWidgetStatus {
    data object Loading : DetailsWidgetStatus
    data object Idle : DetailsWidgetStatus
    data class Failed(val message: DetailsErrorMessage) : DetailsWidgetStatus
}

data class DetailsWidgetState(
    val movies: List<TmdbMovieDto>,
    val page: Int,
    val status: DetailsWidgetStatus
)

sealed interface MediaDetailsStatus {
    data object Loading : MediaDetailsStatus
    data class Loaded(val metadata: MediaMetadata) : MediaDetailsStatus
    data class Failed(val message: DetailsErrorMessage) : MediaDetailsStatus
}

data class MediaDetailsState(
    val status: MediaDetailsStatus,
    val selectedSeasonNumber: Int,
    val seasonContents: Map<Int, SeasonContent>
)
