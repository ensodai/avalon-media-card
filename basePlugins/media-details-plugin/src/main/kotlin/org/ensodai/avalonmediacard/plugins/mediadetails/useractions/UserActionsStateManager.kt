package org.ensodai.avalonmediacard.plugins.mediadetails.useractions

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.CustomListInfo
import org.ensodai.avalonmediacard.contract.plugins.CustomListStatus
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider

data class UserMediaState(
    val item: UserMovieItem? = null,
    val customLists: List<CustomListStatus> = emptyList(),
    val isLoading: Boolean = true
)

class UserActionsStateManager(
    private val scope: CoroutineScope,
    private val userMovieProvider: UserMovieProvider,
    private val userCustomListProvider: UserCustomListProvider,
    private val catalog: MediaCatalog
) {
    private val logger = AppLogging.logger("UserActionsStateManager")
    private val statesMap = ConcurrentHashMap<String, MutableStateFlow<UserMediaState>>()
    private val listObservationJobs = ConcurrentHashMap<Uuid, Job>()

    fun getStateFlow(userId: Uuid, key: MediaKey): StateFlow<UserMediaState> =
        statesMap.getOrPut(buildStateKey(userId, key)) { MutableStateFlow(UserMediaState(isLoading = true)) }

    private fun ensureObservingCustomLists(userId: Uuid) {
        listObservationJobs.computeIfAbsent(userId) {
            scope.launch {
                userCustomListProvider.observeUserLists(userId).collect { updatedInfos ->
                    propagateCustomListMetadata(statesMap, userId, updatedInfos)
                }
            }
        }
    }

    fun loadInitial(userId: Uuid, key: MediaKey) {
        ensureObservingCustomLists(userId)
        val flow = statesMap.getOrPut(buildStateKey(userId, key)) { MutableStateFlow(UserMediaState(isLoading = true)) }
        if (!flow.value.isLoading && flow.value.item != null) return

        scope.launch {
            suspendRunCatching {
                val movies = userMovieProvider.getUserMovies(userId)
                val expectedType = if (key.type == EntityType.MOVIE) MediaType.MOVIE else MediaType.TV
                val item = movies.find { it.mediaId == key.id && it.mediaType == expectedType }
                val lists = userCustomListProvider.getCustomListsWithStatus(userId, key)
                flow.value = UserMediaState(item = item, customLists = lists, isLoading = false)
            }.onFailure { error ->
                logger.w { "Failed to load user actions state for ${key.id}: ${error.message.orEmpty()}" }
                flow.value = flow.value.copy(isLoading = false)
            }
        }
    }

    fun toggleCollection(userId: Uuid, key: MediaKey, inCollection: Boolean) {
        updateUserMovie(userId, key) { it.copy(inCollection = inCollection) }
    }

    fun setRating(userId: Uuid, key: MediaKey, rating: Int) {
        updateUserMovie(userId, key) { it.copy(userRating = rating) }
    }

    fun setStatus(userId: Uuid, key: MediaKey, status: MediaStatus) {
        updateUserMovie(userId, key) { it.copy(status = status) }
    }

    private fun updateUserMovie(userId: Uuid, key: MediaKey, transform: (UserMovieItem) -> UserMovieItem) {
        val flow = statesMap.getOrPut(buildStateKey(userId, key)) { MutableStateFlow(UserMediaState()) }
        val currentState = flow.value
        val mediaType = if (key.type == EntityType.MOVIE) MediaType.MOVIE else MediaType.TV
        val baseItem = currentState.item?.copy(mediaType = mediaType) ?: UserMovieItem(
            id = Uuid.random(),
            userId = userId,
            catalogId = key.provider.id.lowercase(),
            mediaId = key.id,
            mediaType = mediaType,
            status = MediaStatus.NONE,
            lastWatchedAt = Clock.System.now()
        )
        val updated = transform(baseItem)
        flow.value = currentState.copy(item = updated, isLoading = false)

        scope.launch {
            suspendRunCatching { userMovieProvider.updateUserMovie(updated) }
                .onFailure { error -> logger.w { "Failed to update user movie ${key.id}: ${error.message.orEmpty()}" } }
        }
    }

    fun toggleCustomList(userId: Uuid, key: MediaKey, listId: String) {
        val flow = statesMap.getOrPut(buildStateKey(userId, key)) { MutableStateFlow(UserMediaState()) }
        val current = flow.value
        val updatedLists = current.customLists.map {
            if (it.id == listId) it.copy(isAdded = !it.isAdded) else it
        }
        flow.value = current.copy(customLists = updatedLists)

        scope.launch {
            suspendRunCatching {
                userCustomListProvider.toggleList(userId, listId, key)
                val lists = userCustomListProvider.getCustomListsWithStatus(userId, key)
                flow.value = flow.value.copy(customLists = lists)
            }.onFailure { error ->
                logger.w { "Failed to toggle custom list $listId for ${key.id}: ${error.message.orEmpty()}" }
            }
        }
    }

    fun createCustomList(userId: Uuid, key: MediaKey, listName: String) {
        val flow = statesMap.getOrPut(buildStateKey(userId, key)) { MutableStateFlow(UserMediaState()) }
        val current = flow.value
        val optimisticList = CustomListStatus(id = "temp_${Uuid.random()}", name = listName, isAdded = true)
        flow.value = current.copy(customLists = current.customLists + optimisticList)

        scope.launch {
            suspendRunCatching {
                userCustomListProvider.createList(userId, listName, key)
                val lists = userCustomListProvider.getCustomListsWithStatus(userId, key)
                flow.value = flow.value.copy(customLists = lists)
            }.onFailure { error ->
                logger.w { "Failed to create custom list '$listName': ${error.message.orEmpty()}" }
            }
        }
    }

    fun toggleEpisodeWatched(userId: Uuid, key: MediaKey, seasonNumber: Int, episodeNumber: Int, isWatched: Boolean) {
        scope.launch {
            suspendRunCatching {
                val episodes = userMovieProvider.getUserEpisodes(userId, key.id)
                val existing = episodes.find { it.season == seasonNumber && it.episode == episodeNumber }
                val item = buildUserEpisodeItem(userId, key, seasonNumber, episodeNumber, existing)
                    .copy(isWatched = isWatched, lastWatchedAt = Clock.System.now())
                val _ = userMovieProvider.updateUserEpisode(item)

                if (isWatched) {
                    ensureShowIsWatching(userMovieProvider, userId, key) { newStatus ->
                        setStatus(userId, key, newStatus)
                    }
                }
                userMovieProvider.notifyUpdate()
            }.onFailure { error ->
                logger.w { "Failed to toggle episode S${seasonNumber}E$episodeNumber: ${error.message.orEmpty()}" }
            }
        }
    }

    fun rateEpisode(userId: Uuid, key: MediaKey, seasonNumber: Int, episodeNumber: Int, rating: Int) {
        scope.launch {
            suspendRunCatching {
                val episodes = userMovieProvider.getUserEpisodes(userId, key.id)
                val existing = episodes.find { it.season == seasonNumber && it.episode == episodeNumber }
                val item = buildUserEpisodeItem(userId, key, seasonNumber, episodeNumber, existing)
                    .copy(userRating = rating, lastWatchedAt = Clock.System.now())
                val _ = userMovieProvider.updateUserEpisode(item)
                userMovieProvider.notifyUpdate()
            }.onFailure { error ->
                logger.w { "Failed to rate episode S${seasonNumber}E$episodeNumber: ${error.message.orEmpty()}" }
            }
        }
    }

    fun markSeasonWatched(userId: Uuid, key: MediaKey, seasonNumber: Int, isWatched: Boolean) {
        scope.launch {
            suspendRunCatching {
                val episodes = catalog.getSeasonDetails(key, seasonNumber)
                val existingEpisodes = userMovieProvider.getUserEpisodes(userId, key.id)
                episodes.forEach { ep ->
                    val existing = existingEpisodes.find {
                        it.season == seasonNumber && it.episode == ep.episodeNumber
                    }
                    val updated = buildUserEpisodeItem(userId, key, seasonNumber, ep.episodeNumber, existing)
                        .copy(isWatched = isWatched, lastWatchedAt = Clock.System.now())
                    val _ = userMovieProvider.updateUserEpisode(updated)
                }
                if (isWatched) {
                    ensureShowIsWatching(userMovieProvider, userId, key) { newStatus ->
                        setStatus(userId, key, newStatus)
                    }
                }
                userMovieProvider.notifyUpdate()
            }.onFailure { error ->
                logger.w { "Failed to mark season $seasonNumber watched: ${error.message.orEmpty()}" }
            }
        }
    }
}

private suspend fun ensureShowIsWatching(
    userMovieProvider: UserMovieProvider,
    userId: Uuid,
    key: MediaKey,
    onSetStatus: (MediaStatus) -> Unit
) {
    val expectedType = if (key.type == EntityType.MOVIE) MediaType.MOVIE else MediaType.TV
    val existingShow = userMovieProvider.getUserMovies(userId)
        .find { it.mediaId == key.id && it.mediaType == expectedType }
    if (existingShow == null || existingShow.status == MediaStatus.NONE) {
        onSetStatus(MediaStatus.WATCHING)
    }
}

private fun propagateCustomListMetadata(
    statesMap: ConcurrentHashMap<String, MutableStateFlow<UserMediaState>>,
    userId: Uuid,
    updatedInfos: List<CustomListInfo>
) {
    val prefix = "$userId-"
    statesMap.forEach { (stateKey, stateFlow) ->
        if (!stateKey.startsWith(prefix)) return@forEach
        val current = stateFlow.value
        if (current.isLoading) return@forEach
        val addedById = current.customLists.associate { it.id to it.isAdded }
        val merged = updatedInfos.map { info ->
            val listIdStr = info.id.toString()
            CustomListStatus(
                id = listIdStr,
                name = info.name,
                isAdded = addedById[listIdStr] == true,
                iconName = info.iconName
            )
        }
        stateFlow.value = current.copy(customLists = merged)
    }
}

private fun buildStateKey(userId: Uuid, key: MediaKey): String = "$userId-${key.id}"

private fun buildUserEpisodeItem(
    userId: Uuid,
    key: MediaKey,
    seasonNumber: Int,
    episodeNumber: Int,
    existing: UserEpisodeItem?
): UserEpisodeItem = existing ?: UserEpisodeItem(
    id = Uuid.random(),
    userId = userId,
    catalogId = key.provider.id.lowercase(),
    mediaId = key.id,
    season = seasonNumber,
    episode = episodeNumber,
    inCollection = false,
    lastWatchedAt = Clock.System.now()
)
