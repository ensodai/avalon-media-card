package org.ensodai.avalonmediacard.plugins.traktmetadata

import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.CommentItem
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.plugins.traktmetadata.domain.GetMediaCommentsUseCase
import org.ensodai.avalonmediacard.plugins.traktmetadata.domain.TraktMetadataRepositoryImpl

private const val DEFAULT_COMMENTS_PAGE_SIZE = 10

@Serializable
data class LoadMoreComments(
    val mediaKey: MediaKey,
    val page: Int
) : ServerAction

data class CommentsState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val comments: List<CommentItem> = emptyList(),
    val currentPage: Int = 1,
    val hasMore: Boolean = true,
    val error: String? = null
)

class TraktMetadataPlugin : AvalonPlugin {
    override val id: String = "org.ensodai.traktmetadata"
    override val name: String = "Интеграция метаданных Trakt"
    override val version: String = "1.2.4"
    override val author: String = "Avalon Media Card"

    private val commentsStateMap = ConcurrentHashMap<MediaKey, MutableStateFlow<CommentsState>>()

    private fun getCommentsState(key: MediaKey): MutableStateFlow<CommentsState> =
        commentsStateMap.getOrPut(key) { MutableStateFlow(CommentsState(isLoading = true)) }

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) {
            subclass(LoadMoreComments::class)
        }
        polymorphic(ServerAction::class) {
            subclass(LoadMoreComments::class)
        }
    }

    override fun onInitialize(context: PluginContext) {
        val repository = TraktMetadataRepositoryImpl(context)
        val getMediaCommentsUseCase = GetMediaCommentsUseCase(repository)

        context.slots.declare<Screen.MovieDetails>(listOf(SlotId.Comments)) {
            buildCommentsLayout(context)
        }
        context.slots.onScreen<Screen.MovieDetails> { screen, userId ->
            buildCommentsSlots(screen.key, userId, getMediaCommentsUseCase, context, buildCommentsLayout(context))
        }

        context.slots.declare<Screen.TvShowDetails>(listOf(SlotId.Comments)) {
            buildCommentsLayout(context)
        }
        context.slots.onScreen<Screen.TvShowDetails> { screen, userId ->
            buildCommentsSlots(screen.key, userId, getMediaCommentsUseCase, context, buildCommentsLayout(context))
        }

        context.actions.bind<LoadMoreComments> { cmd, _ ->
            loadNextPage(cmd.mediaKey, cmd.page, getMediaCommentsUseCase, context)
            ActionResult.NoOp
        }
    }

    private suspend fun buildCommentsLayout(context: PluginContext): List<LayoutNode> =
        listOf(LayoutNode(id, SlotId.Comments, title = context.i18n.t("trakt.reviews_title")))

    private fun buildCommentsSlots(
        key: MediaKey,
        userId: Uuid?,
        useCase: GetMediaCommentsUseCase,
        context: PluginContext,
        commentsLayout: List<LayoutNode>
    ): ScreenSlots {
        val stream = flow {
            if (userId == null || !context.integrationManager.hasTraktAuth(userId)) {
                emit(ScreenStreamEvent.Update(SlotUpdate(SlotId.Comments, id, SlotState.Empty)))
                return@flow
            }
            getCommentsState(key).collect { state ->
                val update = mapCommentsStateToUpdate(key, state, context)
                emit(ScreenStreamEvent.Update(update))
            }
        }.onStart {
            if (userId != null && context.integrationManager.hasTraktAuth(userId)) {
                loadComments(key, useCase, context)
            }
        }
        return ScreenSlots(layout = commentsLayout, flow = stream)
    }

    private suspend fun mapCommentsStateToUpdate(
        key: MediaKey,
        state: CommentsState,
        context: PluginContext
    ): SlotUpdate {
        val slotState = when {
            state.isLoading && state.comments.isEmpty() -> SlotState.Loading()
            state.error != null && state.comments.isEmpty() -> SlotState.Empty
            else -> {
                val loadMoreAction = if (state.hasMore && !state.isLoadingMore) {
                    LoadMoreComments(key, state.currentPage + 1)
                } else {
                    null
                }
                SlotState.Content(
                    SlotData.Comments(
                        title = context.i18n.t("trakt.reviews_title"),
                        comments = state.comments,
                        currentPage = state.currentPage,
                        loadMoreAction = loadMoreAction
                    )
                )
            }
        }
        return SlotUpdate(slotId = SlotId.Comments, nodeId = id, state = slotState)
    }

    private fun loadComments(key: MediaKey, useCase: GetMediaCommentsUseCase, context: PluginContext) {
        val flow = commentsStateMap.getOrPut(key) { MutableStateFlow(CommentsState()) }
        if (!flow.value.isLoading && flow.value.comments.isNotEmpty()) {
            return
        }

        flow.value = CommentsState(isLoading = true)

        context.scope.launch {
            suspendRunCatching { useCase(key, page = 1, limit = DEFAULT_COMMENTS_PAGE_SIZE) }
                .onSuccess { comments ->
                    flow.value = CommentsState(
                        comments = comments,
                        currentPage = 1,
                        hasMore = comments.isNotEmpty(),
                        isLoading = false
                    )
                }
                .onFailure { error ->
                    flow.value = CommentsState(
                        error = error.message ?: "Failed to load comments",
                        isLoading = false
                    )
                }
        }
    }

    private fun loadNextPage(key: MediaKey, page: Int, useCase: GetMediaCommentsUseCase, context: PluginContext) {
        val flow = commentsStateMap.getOrPut(key) { MutableStateFlow(CommentsState()) }
        val state = flow.value
        if (state.isLoadingMore || !state.hasMore) return

        flow.value = state.copy(isLoadingMore = true)

        context.scope.launch {
            suspendRunCatching { useCase(key, page = page, limit = DEFAULT_COMMENTS_PAGE_SIZE) }
                .onSuccess { nextComments ->
                    val updatedState = flow.value
                    flow.value = updatedState.copy(
                        comments = updatedState.comments + nextComments,
                        currentPage = page,
                        isLoadingMore = false,
                        hasMore = nextComments.isNotEmpty()
                    )
                }
                .onFailure { error ->
                    flow.value = flow.value.copy(
                        isLoadingMore = false,
                        error = error.message ?: "Failed to load more comments"
                    )
                }
        }
    }
}
