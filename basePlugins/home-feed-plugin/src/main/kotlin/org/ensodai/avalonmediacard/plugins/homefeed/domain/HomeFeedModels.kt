package org.ensodai.avalonmediacard.plugins.homefeed.domain

import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto

sealed interface FeedSectionState {
    data object Loading : FeedSectionState
    data class Success(val movies: List<TmdbMovieDto>) : FeedSectionState
    data class Error(val message: String) : FeedSectionState
}

data class SearchRequest(
    val query: String,
    val page: Int,
    val isLoadMore: Boolean
)

data class UserDisplaySettings(
    val targetLanguage: String,
    val titleMode: TitleDisplayMode
)
