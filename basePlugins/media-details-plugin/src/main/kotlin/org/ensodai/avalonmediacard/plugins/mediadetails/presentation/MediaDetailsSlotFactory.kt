package org.ensodai.avalonmediacard.plugins.mediadetails.presentation

import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.i18n.PluginI18n
import org.ensodai.avalonmediacard.contract.logging.AppLogger
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserSettingsDto
import org.ensodai.avalonmediacard.contract.model.resolveTargetLanguage
import org.ensodai.avalonmediacard.contract.model.withLocalizedGenres
import org.ensodai.avalonmediacard.contract.model.withUserSettings
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.plugins.UserGlobalSettingsProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.CastMemberItem
import org.ensodai.avalonmediacard.contract.slot.GenreItem
import org.ensodai.avalonmediacard.contract.slot.MarkSeasonWatchedCommand
import org.ensodai.avalonmediacard.contract.slot.MediaRatingItem
import org.ensodai.avalonmediacard.contract.slot.SeasonContent
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.contract.slot.SelectSeasonCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.MediaDetailsState
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.MediaDetailsStatus
import org.ensodai.avalonmediacard.plugins.mediadetails.useractions.RetryLoadMediaDetailsCommand

private const val MAX_CAST_MEMBERS = 15
private const val RATING_ROUND_FACTOR = 10.0

private data class HeaderSlotContext(
    val pluginId: String,
    val userSettingsProvider: UserGlobalSettingsProvider?,
    val genreDictionaryProvider: GenreDictionaryProvider?,
    val logger: AppLogger
)

private data class TvSeasonsSlotContext(
    val pluginId: String,
    val userMovies: UserMovieProvider?,
    val i18n: PluginI18n,
    val logger: AppLogger
)

class MediaDetailsSlotFactory(
    private val pluginId: String,
    private val stateManager: MediaDetailsStateManager,
    private val i18n: PluginI18n,
    private val genreDictionaryProvider: GenreDictionaryProvider? = null
) {
    private val logger = AppLogging.logger("MediaDetailsSlotFactory")
    private val relatedFlows = MediaDetailsRelatedFlows(pluginId, stateManager, i18n)

    fun buildHeaderFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> {
        val ctx = HeaderSlotContext(pluginId, userSettingsProvider, genreDictionaryProvider, logger)
        return stateManager.getMediaDetailsState(key)
            .map { state -> mapHeaderSlotUpdate(ctx, key, userId, state) }
            .distinctUntilChanged()
            .onStart {
                val targetLang = fetchSettingsSafe(userId, userSettingsProvider).resolveTargetLanguage()
                logger.d { "[PROFILING] SERVER buildHeaderFlow onStart emit Loading: ${Clock.System.now()}" }
                emit(SlotUpdate(slotId = SlotId.Header, nodeId = pluginId, state = SlotState.Loading()))
                stateManager.loadMediaDetailsInitial(key, language = targetLang)
            }
    }

    fun buildDescriptionFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> = stateManager.getMediaDetailsState(key)
        .map { state ->
            val userSettings = fetchSettingsSafe(userId, userSettingsProvider)
            val slotState = when (val status = state.status) {
                is MediaDetailsStatus.Failed -> SlotState.Empty
                is MediaDetailsStatus.Loading -> SlotState.Loading()
                is MediaDetailsStatus.Loaded -> {
                    val text = status.metadata.withUserSettings(userSettings).description.orEmpty()
                    if (text.isNotBlank()) SlotState.Content(SlotData.Text(text)) else SlotState.Empty
                }
            }
            SlotUpdate(slotId = SlotId.Description, nodeId = pluginId, state = slotState)
        }
        .distinctUntilChanged()
        .onStart {
            emit(SlotUpdate(slotId = SlotId.Description, nodeId = pluginId, state = SlotState.Loading()))
        }

    fun buildCastFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> = stateManager.getMediaDetailsState(key)
        .map { state -> mapCastSlotUpdate(pluginId, userId, userSettingsProvider, i18n, state) }
        .distinctUntilChanged()
        .onStart {
            emit(SlotUpdate(slotId = SlotId.Cast, nodeId = pluginId, state = SlotState.Loading()))
        }

    fun buildTvSeasonsFlow(
        key: MediaKey,
        userId: Uuid?,
        userMovies: UserMovieProvider?,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> {
        val ctx = TvSeasonsSlotContext(pluginId, userMovies, i18n, logger)
        val tmdbFlow = stateManager.getMediaDetailsState(key)
        val userTriggerFlow = if (userId != null && userMovies != null) {
            userMovies.observeUserMovies(userId).map { }
        } else {
            flowOf(Unit)
        }

        return combine(tmdbFlow, userTriggerFlow) { state, _ ->
            mapTvSeasonsSlotUpdate(ctx, key, userId, state)
        }
            .distinctUntilChanged()
            .onStart {
                if (key.type == EntityType.TV) {
                    emit(
                        SlotUpdate(
                            slotId = SlotId.TvSeasons,
                            nodeId = "${pluginId}_seasons",
                            state = SlotState.Loading()
                        )
                    )
                    val targetLang = fetchSettingsSafe(userId, userSettingsProvider).resolveTargetLanguage()
                    stateManager.loadMediaDetailsInitial(key, language = targetLang)
                }
            }
    }

    fun buildRecommendationsFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> = relatedFlows.buildRecommendationsFlow(key, userId, userSettingsProvider)

    fun buildSimilarFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> = relatedFlows.buildSimilarFlow(key, userId, userSettingsProvider)

    fun buildRecommendationsGridFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> = relatedFlows.buildRecommendationsGridFlow(key, userId, userSettingsProvider)

    fun buildSimilarGridFlow(
        key: MediaKey,
        userId: Uuid? = null,
        userSettingsProvider: UserGlobalSettingsProvider? = null
    ): Flow<SlotUpdate> = relatedFlows.buildSimilarGridFlow(key, userId, userSettingsProvider)
}

private suspend fun fetchSettingsSafe(
    userId: Uuid?,
    userSettingsProvider: UserGlobalSettingsProvider?
): UserSettingsDto? {
    if (userId == null || userSettingsProvider == null) return null
    return suspendRunCatching { userSettingsProvider.getUserSettings(userId) }.getOrNull()
}

private suspend fun mapHeaderSlotUpdate(
    ctx: HeaderSlotContext,
    key: MediaKey,
    userId: Uuid?,
    state: MediaDetailsState
): SlotUpdate {
    val slotState = when (val status = state.status) {
        is MediaDetailsStatus.Failed -> SlotState.Error(
            message = status.message.value,
            retryAction = RetryLoadMediaDetailsCommand(key)
        )
        is MediaDetailsStatus.Loading -> SlotState.Loading()
        is MediaDetailsStatus.Loaded -> SlotState.Content(
            buildHeaderData(key, userId, ctx.userSettingsProvider, ctx.genreDictionaryProvider, status.metadata)
        )
    }
    val stateType = if (state.status is MediaDetailsStatus.Loading) "Loading" else "Content"
    ctx.logger.d { "[PROFILING] SERVER buildHeaderFlow emit $stateType: ${Clock.System.now()}" }
    return SlotUpdate(slotId = SlotId.Header, nodeId = ctx.pluginId, state = slotState)
}

private suspend fun buildHeaderData(
    key: MediaKey,
    userId: Uuid?,
    userSettingsProvider: UserGlobalSettingsProvider?,
    genreDictionaryProvider: GenreDictionaryProvider?,
    meta: MediaMetadata
): SlotData.Header {
    val userSettings = fetchSettingsSafe(userId, userSettingsProvider)
    val customized = meta.withUserSettings(userSettings)
    val userLocale = userSettings?.uiLocale ?: "ru"
    val localizedGenres = genreDictionaryProvider?.getLocalizedGenres(userLocale)
    val mappedGenres = customized.genres.withLocalizedGenres(localizedGenres)
    val ratingDouble = customized.rating?.replace(',', '.')?.toDoubleOrNull()
    val ratingString = ratingDouble?.let { ((it * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_FACTOR).toString() }
        ?: customized.rating?.replace(',', '.')
    return SlotData.Header(
        title = customized.title,
        originalTitle = customized.originalTitle,
        subtitle = customized.subtitle,
        tagline = customized.tagline,
        rating = ratingDouble,
        ratings = ratingString?.let { listOf(MediaRatingItem("TMDB", it)) }.orEmpty(),
        genres = mappedGenres.map { GenreItem(id = it.id.toString(), name = it.name, clickAction = null) },
        releaseDate = customized.releaseDate,
        posterUrl = customized.posterUrl,
        backgroundUrl = customized.backgroundUrl,
        trailerUrl = customized.trailers.firstOrNull()?.videoUrl,
        mediaType = key.type.name,
        status = customized.status,
        productionCountries = customized.productionCountries
    )
}

private suspend fun mapCastSlotUpdate(
    pluginId: String,
    userId: Uuid?,
    userSettingsProvider: UserGlobalSettingsProvider?,
    i18n: PluginI18n,
    state: MediaDetailsState
): SlotUpdate {
    val userSettings = fetchSettingsSafe(userId, userSettingsProvider)
    val slotState = when (val status = state.status) {
        is MediaDetailsStatus.Failed -> SlotState.Empty
        is MediaDetailsStatus.Loading -> SlotState.Loading()
        is MediaDetailsStatus.Loaded -> {
            val cast = status.metadata.withUserSettings(userSettings).cast.ifEmpty { status.metadata.cast }
            if (cast.isEmpty()) {
                SlotState.Empty
            } else {
                val members = cast.take(MAX_CAST_MEMBERS).map { member ->
                    CastMemberItem(
                        key = MediaKey(MediaProvider.Tmdb, EntityType.PERSON, member.id.orEmpty()),
                        name = member.name,
                        character = member.character,
                        profileUrl = member.profileUrl
                    )
                }
                SlotState.Content(SlotData.Cast(i18n.t("details.cast_title"), members))
            }
        }
    }
    return SlotUpdate(slotId = SlotId.Cast, nodeId = pluginId, state = slotState)
}

private suspend fun mapTvSeasonsSlotUpdate(
    ctx: TvSeasonsSlotContext,
    key: MediaKey,
    userId: Uuid?,
    state: MediaDetailsState
): SlotUpdate {
    val userEpisodes = loadUserEpisodesSafe(key, userId, ctx.userMovies, ctx.logger)
    val status = state.status
    val seasons = (status as? MediaDetailsStatus.Loaded)?.metadata?.seasons.orEmpty()
    val isLoading = status is MediaDetailsStatus.Loading
    ctx.logger.d {
        "[buildTvSeasonsFlow] mediaId=${key.id}, isLoading=$isLoading, " +
            "seasons.size=${seasons.size}, key.type=${key.type}"
    }
    val slotState = when {
        isLoading -> SlotState.Loading()
        seasons.isEmpty() || key.type != EntityType.TV -> SlotState.Empty
        else -> SlotState.Content(
            SlotData.TvSeasons(
                seasons = mapSeasonItems(key, seasons, userEpisodes),
                selectedSeasonNumber = state.selectedSeasonNumber,
                seasonContents = mapSeasonContents(key, state.seasonContents, userEpisodes, ctx.i18n)
            )
        )
    }
    return SlotUpdate(slotId = SlotId.TvSeasons, nodeId = "${ctx.pluginId}_seasons", state = slotState)
}

private suspend fun loadUserEpisodesSafe(
    key: MediaKey,
    userId: Uuid?,
    userMovies: UserMovieProvider?,
    logger: AppLogger
): List<UserEpisodeItem> {
    if (userId == null || userMovies == null) return emptyList()
    return suspendRunCatching { userMovies.getUserEpisodes(userId, key.id) }
        .onFailure { logger.e(it) { "[buildTvSeasonsFlow] Error getting userEpisodes: ${it.message.orEmpty()}" } }
        .getOrDefault(emptyList())
}

private fun mapSeasonItems(
    key: MediaKey,
    seasons: List<SeasonMetadata>,
    userEpisodes: List<UserEpisodeItem>
): List<SeasonItem> = seasons.map { season ->
    val watchedCount = userEpisodes.count { it.season == season.seasonNumber && it.isWatched }
    val isFullyWatched = watchedCount > 0 && watchedCount >= season.episodeCount
    val isWatching = watchedCount > 0 && watchedCount < season.episodeCount
    SeasonItem(
        id = season.id,
        seasonNumber = season.seasonNumber,
        name = season.name,
        episodeCount = season.episodeCount,
        isFullyWatched = isFullyWatched,
        isWatching = isWatching,
        selectAction = SelectSeasonCommand(key, season.seasonNumber),
        markWatchedAction = MarkSeasonWatchedCommand(key, season.seasonNumber, !isFullyWatched)
    )
}

private suspend fun mapSeasonContents(
    key: MediaKey,
    seasonContents: Map<Int, SeasonContent>,
    userEpisodes: List<UserEpisodeItem>,
    i18n: PluginI18n
): Map<Int, SeasonContent> = seasonContents.mapValues { (seasonNumber, content) ->
    val mappedEpisodes = content.episodes?.map { ep ->
        val userEp = userEpisodes.find { it.season == seasonNumber && it.episode == ep.episodeNumber }
        val isWatched = userEp?.isWatched ?: false
        ep.copy(
            isWatched = isWatched,
            userRating = userEp?.userRating,
            playAction = ActionPreparePlayer(
                key = key,
                title = ep.name.ifBlank { i18n.t("details.episode_title_fmt", ep.episodeNumber) },
                targetSeason = seasonNumber,
                targetEpisode = ep.episodeNumber
            ),
            toggleWatchedAction = ToggleEpisodeWatchedCommand(key, seasonNumber, ep.episodeNumber, !isWatched)
        )
    }
    content.copy(episodes = mappedEpisodes)
}
