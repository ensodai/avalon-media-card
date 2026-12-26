package org.ensodai.avalonmediacard.plugins.homefeed.domain

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.DynamicSection
import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto

@JvmInline
value class FeedErrorMessage(val value: String)

@JvmInline
value class SearchQuery(val value: String)

@JvmInline
value class LanguageCode(val value: String)

@JvmInline
value class SectionId(val value: String)

@JvmInline
value class FeedScopeName(val value: String)

@JvmInline
value class SectionCacheKey(val value: String)

@JvmInline
value class SectionOwnerKey(val value: String)

sealed interface SectionOwner {
    data object Anonymous : SectionOwner
    data class Authenticated(val userId: Uuid) : SectionOwner

    val keySegment: SectionOwnerKey
        get() = when (this) {
            is Anonymous -> SectionOwnerKey("anon")
            is Authenticated -> SectionOwnerKey(userId.toString())
        }
}

sealed interface ActiveSectionLookup {
    data object NotFound : ActiveSectionLookup
    data class Found(val section: DynamicSection) : ActiveSectionLookup
}

sealed interface FeedSectionState {
    data object Loading : FeedSectionState
    data class Success(val movies: List<TmdbMovieDto>) : FeedSectionState
    data class Error(val message: FeedErrorMessage) : FeedSectionState
}

data class SearchRequest(
    val query: SearchQuery,
    val page: Int,
    val isLoadMore: Boolean
)

data class UserDisplaySettings(
    val targetLanguage: LanguageCode,
    val titleMode: TitleDisplayMode
)
