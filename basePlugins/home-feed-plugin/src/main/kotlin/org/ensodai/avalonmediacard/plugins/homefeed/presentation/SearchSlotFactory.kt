package org.ensodai.avalonmediacard.plugins.homefeed.presentation

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.transformLatest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.plugins.homefeed.LoadMoreSearchPageCommand
import org.ensodai.avalonmediacard.plugins.homefeed.domain.SearchQuery
import org.ensodai.avalonmediacard.plugins.homefeed.domain.SearchRequest
import org.ensodai.avalonmediacard.plugins.homefeed.domain.resolveDisplaySettings
import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.Uuid

private const val INITIAL_SEARCH_PAGE = 1

internal class SearchSlotFactory(
    private val context: PluginContext
) {
    private val userSearchRequests = ConcurrentHashMap<Uuid, MutableStateFlow<SearchRequest>>()
    private val userSearchItems = ConcurrentHashMap<Uuid, List<MovieCarouselItem>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun buildSearchSlots(screen: Screen.Search, userId: Uuid?): ScreenSlots {
        if (userId == null) return ScreenSlots(emptyList(), emptyFlow())

        val queryFlow = userSearchRequests.getOrPut(userId) {
            MutableStateFlow(
                SearchRequest(
                    query = SearchQuery(screen.initialQuery),
                    page = INITIAL_SEARCH_PAGE,
                    isLoadMore = false
                )
            )
        }
        if (queryFlow.value.query.value != screen.initialQuery) {
            queryFlow.value = SearchRequest(
                query = SearchQuery(screen.initialQuery),
                page = INITIAL_SEARCH_PAGE,
                isLoadMore = false
            )
        }

        val flow = queryFlow.asStateFlow().transformLatest { request ->
            if (request.query.value.isBlank()) {
                userSearchItems[userId] = emptyList()
                emit(blankSearchUpdate())
            } else {
                if (!request.isLoadMore) {
                    userSearchItems[userId] = emptyList()
                    emit(loadingSearchUpdate())
                }
                emit(executeSearch(userId, request))
            }
        }

        return ScreenSlots(
            layout = listOf(LayoutNode(SEARCH_RESULTS_NODE_ID, SlotId.SearchResults)),
            flow = flow
        )
    }

    fun updateQuery(userId: Uuid?, query: String) {
        if (userId == null) return
        userSearchRequests[userId]?.value = SearchRequest(
            query = SearchQuery(query),
            page = INITIAL_SEARCH_PAGE,
            isLoadMore = false
        )
    }

    fun loadNextPage(userId: Uuid?) {
        if (userId == null) return
        val currentState = userSearchRequests[userId]?.value ?: return
        if (currentState.query.value.isNotBlank()) {
            userSearchRequests[userId]?.value = currentState.copy(
                page = currentState.page + 1,
                isLoadMore = true
            )
        }
    }

    private suspend fun executeSearch(userId: Uuid, request: SearchRequest): ScreenStreamEvent.Update {
        return suspendRunCatching {
            val displaySettings = context.resolveDisplaySettings(userId)
            val results = context.catalog.searchMedia(
                request.query.value,
                request.page,
                displaySettings.targetLanguage.value
            )
            val tvText = context.i18n.t("media.tv")
            val movieText = context.i18n.t("media.movie")
            val mediaText = context.i18n.t("media.media")

            val newItems = results.map { dto ->
                val typeBadge = when (dto.mediaType) {
                    "tv" -> tvText
                    "movie" -> movieText
                    else -> mediaText
                }
                dto.toSearchGridItem(displaySettings.titleMode, typeBadge)
            }

            val accumulatedItems = if (request.isLoadMore) {
                userSearchItems[userId].orEmpty() + newItems
            } else {
                newItems
            }
            userSearchItems[userId] = accumulatedItems

            val loadMoreAction = if (newItems.isNotEmpty()) LoadMoreSearchPageCommand(request.page + 1) else null
            searchContentUpdate(accumulatedItems, loadMoreAction)
        }.getOrElse { error ->
            context.logger.warn("Search failed for query='${request.query.value}': ${error.message.orEmpty()}")
            searchErrorUpdate()
        }
    }

    private suspend fun blankSearchUpdate(): ScreenStreamEvent.Update = ScreenStreamEvent.Update(
        SlotUpdate(
            slotId = SlotId.SearchResults,
            nodeId = SEARCH_RESULTS_NODE_ID,
            state = SlotState.Content(
                SlotData.Grid(
                    id = SEARCH_RESULTS_NODE_ID,
                    title = context.i18n.t("search.placeholder"),
                    items = emptyList()
                )
            )
        )
    )

    private fun loadingSearchUpdate(): ScreenStreamEvent.Update = ScreenStreamEvent.Update(
        SlotUpdate(
            slotId = SlotId.SearchResults,
            nodeId = SEARCH_RESULTS_NODE_ID,
            state = SlotState.Loading()
        )
    )

    private suspend fun searchContentUpdate(
        items: List<MovieCarouselItem>,
        loadMoreAction: LoadMoreSearchPageCommand?
    ): ScreenStreamEvent.Update = ScreenStreamEvent.Update(
        SlotUpdate(
            slotId = SlotId.SearchResults,
            nodeId = SEARCH_RESULTS_NODE_ID,
            state = SlotState.Content(
                SlotData.Grid(
                    id = SEARCH_RESULTS_NODE_ID,
                    title = context.i18n.t("search.results"),
                    items = items,
                    loadMoreAction = loadMoreAction
                )
            )
        )
    )

    private suspend fun searchErrorUpdate(): ScreenStreamEvent.Update = ScreenStreamEvent.Update(
        SlotUpdate(
            slotId = SlotId.SearchResults,
            nodeId = SEARCH_RESULTS_NODE_ID,
            state = SlotState.Error(context.i18n.t("search.error"))
        )
    )
}
