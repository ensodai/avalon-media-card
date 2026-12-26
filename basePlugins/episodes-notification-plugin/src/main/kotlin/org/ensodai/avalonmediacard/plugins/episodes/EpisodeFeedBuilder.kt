package org.ensodai.avalonmediacard.plugins.episodes

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.NotificationType
import org.ensodai.avalonmediacard.contract.model.resolveTargetLanguage
import org.ensodai.avalonmediacard.contract.plugins.EpisodeNotificationItemDto
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.EpisodesSection
import org.ensodai.avalonmediacard.contract.slot.MarkNotificationsReadCommand
import org.ensodai.avalonmediacard.contract.slot.MissedShowRollupItem
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen

private const val WEEK_WINDOW_DAYS = 7
private const val MONTH_WINDOW_DAYS = 30
private const val ROLLUP_MIN_OLDER_EPISODES = 3
private const val EPISODE_SORT_MULTIPLIER = 1000

private data class DateWindows(
    val today: String,
    val sevenDaysAgo: String,
    val thirtyDaysAgo: String
)

private data class EpisodeBuckets(
    val today: MutableList<NewEpisodeCardItem> = mutableListOf(),
    val thisWeek: MutableList<NewEpisodeCardItem> = mutableListOf(),
    val earlier: MutableList<NewEpisodeCardItem> = mutableListOf(),
    val rollups: MutableList<MissedShowRollupItem> = mutableListOf()
)

internal class EpisodeFeedBuilder(
    private val context: PluginContext
) {
    suspend fun build(userId: Uuid): SlotData.EpisodesFeed {
        val notifications = context.episodeNotifications.getNotifications(userId)
        val now = Clock.System.now()
        val windows = DateWindows(
            today = now.toString().substringBefore("T"),
            sevenDaysAgo = (now - WEEK_WINDOW_DAYS.days).toString().substringBefore("T"),
            thirtyDaysAgo = (now - MONTH_WINDOW_DAYS.days).toString().substringBefore("T")
        )
        val userLang = suspendRunCatching {
            context.userGlobalSettings.getUserSettings(userId).resolveTargetLanguage()
        }.getOrDefault("ru")

        val buckets = EpisodeBuckets()
        notifications.groupBy { it.mediaKey }.forEach { (key, showNotifications) ->
            processShowNotifications(userId, userLang, key, showNotifications, windows, buckets)
        }

        buckets.today.sortByDescending { it.airDate }
        buckets.thisWeek.sortByDescending { it.airDate }
        buckets.earlier.sortByDescending { it.airDate }

        val allEpisodes = buckets.today + buckets.thisWeek + buckets.earlier
        return SlotData.EpisodesFeed(
            sections = buildSections(buckets),
            rollups = buckets.rollups,
            totalUnreadCount = notifications.count { !it.isRead },
            recentUnreadCount = buckets.today.count { it.isNew } + buckets.thisWeek.count { it.isNew },
            unwatchedCount = allEpisodes.count { !it.isWatched },
            markAllReadAction = MarkNotificationsReadCommand
        )
    }

    private suspend fun processShowNotifications(
        userId: Uuid,
        userLang: String,
        key: MediaKey,
        showNotifications: List<EpisodeNotificationItemDto>,
        windows: DateWindows,
        buckets: EpisodeBuckets
    ) {
        val isMovie = key.type == EntityType.MOVIE
        val mediaDetails = suspendRunCatching {
            context.catalog.getMediaDetails(
                key,
                requireSeasons = !isMovie,
                requireVideos = false,
                language = userLang
            )
        }.getOrNull()

        val progressMap = loadEpisodeProgressMap(userId, key, isMovie)
        val seasonEpisodesMap = loadSeasonEpisodesMap(key, isMovie, userLang, showNotifications)
        val showTitle = mediaDetails?.title?.takeIf { it.isNotBlank() } ?: key.id
        val showContext = ShowCardContext(key, isMovie, showTitle, mediaDetails)
        val showOlderEpisodes = mutableListOf<NewEpisodeCardItem>()

        for (item in showNotifications) {
            val epKey = "${item.seasonNumber ?: "none"}_${item.episodeNumber ?: "none"}"
            val epProgress = progressMap[epKey]
            val epDetail = seasonEpisodesMap[epKey]
            val episodeTitle = resolveEpisodeTitle(
                isMovie || item.notificationType == NotificationType.MOVIE_RELEASE,
                context,
                epDetail
            )
            val progress = EpisodeCardProgress(epProgress?.isWatched ?: false, epProgress?.userRating)
            val cardItem = buildCardItem(EpisodeCardInput(showContext, episodeTitle, item, epDetail, progress))
            routeCardItem(cardItem, windows, buckets, showOlderEpisodes)
        }

        finalizeShowOlderEpisodes(isMovie, key, showTitle, mediaDetails?.posterUrl, showOlderEpisodes, buckets)
    }

    private suspend fun loadEpisodeProgressMap(
        userId: Uuid,
        key: MediaKey,
        isMovie: Boolean
    ) = if (isMovie) {
        emptyMap()
    } else {
        suspendRunCatching {
            context.userEpisodes.getEpisodesProgress(userId, key.id, key.provider.id.lowercase())
        }.getOrDefault(emptyList()).associateBy { "${it.season}_${it.episode}" }
    }

    private suspend fun loadSeasonEpisodesMap(
        key: MediaKey,
        isMovie: Boolean,
        userLang: String,
        showNotifications: List<EpisodeNotificationItemDto>
    ): Map<String, EpisodeItem> {
        if (isMovie) return emptyMap()
        val distinctSeasons = showNotifications.mapNotNull { it.seasonNumber }.distinct()
        return distinctSeasons.flatMap { seasonNumber ->
            suspendRunCatching {
                context.catalog.getSeasonDetails(key, seasonNumber, language = userLang)
            }.getOrDefault(emptyList()).map { seasonNumber to it }
        }.associate { (seasonNumber, episode) -> "${seasonNumber}_${episode.episodeNumber}" to episode }
    }

    private suspend fun buildSections(buckets: EpisodeBuckets): List<EpisodesSection> = buildList {
        if (buckets.today.isNotEmpty()) {
            add(EpisodesSection("today", context.i18n.t("feed.section.today"), buckets.today))
        }
        if (buckets.thisWeek.isNotEmpty()) {
            add(EpisodesSection("this_week", context.i18n.t("feed.section.this_week"), buckets.thisWeek))
        }
        if (buckets.earlier.isNotEmpty()) {
            add(EpisodesSection("earlier", context.i18n.t("feed.section.earlier"), buckets.earlier))
        }
    }
}

private suspend fun resolveEpisodeTitle(
    itemIsMovie: Boolean,
    context: PluginContext,
    epDetail: EpisodeItem?
): String? = if (itemIsMovie) {
    context.i18n.t("feed.movie_premiere")
} else {
    epDetail?.name?.takeIf { it.isNotBlank() }
}

private data class ShowCardContext(
    val key: MediaKey,
    val isMovie: Boolean,
    val showTitle: String,
    val mediaDetails: MediaMetadata?
)

private data class EpisodeCardProgress(
    val isWatched: Boolean,
    val userRating: Int?
)

private data class EpisodeCardInput(
    val show: ShowCardContext,
    val episodeTitle: String?,
    val item: EpisodeNotificationItemDto,
    val epDetail: EpisodeItem?,
    val progress: EpisodeCardProgress
)

private fun buildCardItem(input: EpisodeCardInput): NewEpisodeCardItem {
    val show = input.show
    val itemIsMovie = show.isMovie || input.item.notificationType == NotificationType.MOVIE_RELEASE
    val seasonNum = input.item.seasonNumber ?: 1
    val episodeNum = input.item.episodeNumber ?: 1
    val openDetailsScreen = if (itemIsMovie) Screen.MovieDetails(show.key) else Screen.Details(show.key)
    return NewEpisodeCardItem(
        id = input.item.id.toString(),
        mediaKey = show.key,
        showTitle = show.showTitle,
        showPosterUrl = show.mediaDetails?.posterUrl,
        episodeTitle = input.episodeTitle,
        seasonNumber = input.item.seasonNumber,
        episodeNumber = input.item.episodeNumber,
        airDate = input.item.airDate ?: input.epDetail?.airDate.orEmpty(),
        durationMinutes = resolveEpisodeDuration(itemIsMovie, show.mediaDetails, input.epDetail),
        stillUrl = resolveEpisodeStillUrl(itemIsMovie, show.mediaDetails, input.epDetail),
        overview = resolveEpisodeOverview(itemIsMovie, show.mediaDetails, input.epDetail),
        isNew = !input.item.isRead,
        isWatched = input.progress.isWatched,
        voteAverage = input.epDetail?.voteAverage,
        userRating = input.progress.userRating,
        playAction = buildPlayAction(show.key, show.showTitle, input.item, itemIsMovie, seasonNum, episodeNum),
        markWatchedAction = buildMarkWatchedAction(
            show.key,
            itemIsMovie,
            seasonNum,
            episodeNum,
            input.progress.isWatched
        ),
        openDetailsAction = ActionNavigate(openDetailsScreen),
        notificationType = input.item.notificationType
    )
}

private fun resolveEpisodeDuration(
    itemIsMovie: Boolean,
    mediaDetails: MediaMetadata?,
    epDetail: EpisodeItem?
): Int? = if (itemIsMovie) mediaDetails?.runtime else epDetail?.runtime ?: mediaDetails?.runtime

private fun resolveEpisodeStillUrl(
    itemIsMovie: Boolean,
    mediaDetails: MediaMetadata?,
    epDetail: EpisodeItem?
): String? = if (itemIsMovie) {
    mediaDetails?.backgroundUrl ?: mediaDetails?.posterUrl
} else {
    epDetail?.stillUrl ?: mediaDetails?.backgroundUrl
}

private fun resolveEpisodeOverview(
    itemIsMovie: Boolean,
    mediaDetails: MediaMetadata?,
    epDetail: EpisodeItem?
): String? = if (itemIsMovie) {
    mediaDetails?.description
} else {
    epDetail?.overview?.takeIf { it.isNotBlank() } ?: mediaDetails?.description
}

private fun buildPlayAction(
    key: MediaKey,
    showTitle: String,
    item: EpisodeNotificationItemDto,
    itemIsMovie: Boolean,
    seasonNum: Int,
    episodeNum: Int
): ActionPreparePlayer = if (itemIsMovie) {
    ActionPreparePlayer(key = key, title = showTitle)
} else {
    ActionPreparePlayer(
        key = key,
        title = "$showTitle S${seasonNum}E$episodeNum",
        targetSeason = item.seasonNumber,
        targetEpisode = item.episodeNumber
    )
}

private fun buildMarkWatchedAction(
    key: MediaKey,
    itemIsMovie: Boolean,
    seasonNum: Int,
    episodeNum: Int,
    isWatched: Boolean
) = if (itemIsMovie) {
    SetStatusCommand(key = key, status = MediaStatus.COMPLETED)
} else {
    ToggleEpisodeWatchedCommand(
        key = key,
        seasonNumber = seasonNum,
        episodeNumber = episodeNum,
        isWatched = !isWatched
    )
}

private fun routeCardItem(
    cardItem: NewEpisodeCardItem,
    windows: DateWindows,
    buckets: EpisodeBuckets,
    showOlderEpisodes: MutableList<NewEpisodeCardItem>
) {
    val airDate = cardItem.airDate.orEmpty()
    when {
        airDate == windows.today -> buckets.today.add(cardItem)
        airDate >= windows.sevenDaysAgo -> buckets.thisWeek.add(cardItem)
        airDate >= windows.thirtyDaysAgo -> buckets.earlier.add(cardItem)
        else -> showOlderEpisodes.add(cardItem)
    }
}

private fun finalizeShowOlderEpisodes(
    isMovie: Boolean,
    key: MediaKey,
    showTitle: String,
    showPosterUrl: String?,
    showOlderEpisodes: List<NewEpisodeCardItem>,
    buckets: EpisodeBuckets
) {
    if (!isMovie && showOlderEpisodes.size >= ROLLUP_MIN_OLDER_EPISODES) {
        buckets.rollups.add(buildMissedShowRollup(key, showTitle, showPosterUrl, showOlderEpisodes))
    } else {
        buckets.earlier.addAll(showOlderEpisodes)
    }
}

private fun buildMissedShowRollup(
    key: MediaKey,
    showTitle: String,
    showPosterUrl: String?,
    showOlderEpisodes: List<NewEpisodeCardItem>
): MissedShowRollupItem {
    val firstEp = showOlderEpisodes.minByOrNull { sortScore(it) } ?: showOlderEpisodes.first()
    val lastEp = showOlderEpisodes.maxByOrNull { sortScore(it) } ?: showOlderEpisodes.last()
    val startSeason = firstEp.seasonNumber ?: 1
    val startEpisode = firstEp.episodeNumber ?: 1
    return MissedShowRollupItem(
        mediaKey = key,
        showTitle = showTitle,
        showPosterUrl = showPosterUrl,
        missedEpisodesCount = showOlderEpisodes.size,
        startSeason = startSeason,
        startEpisode = startEpisode,
        endSeason = lastEp.seasonNumber ?: 1,
        endEpisode = lastEp.episodeNumber ?: 1,
        continueAction = ActionPreparePlayer(
            key = key,
            title = "$showTitle S${startSeason}E$startEpisode",
            targetSeason = firstEp.seasonNumber,
            targetEpisode = firstEp.episodeNumber
        ),
        openDetailsAction = ActionNavigate(Screen.Details(key))
    )
}

private fun sortScore(item: NewEpisodeCardItem): Int =
    (item.seasonNumber ?: 0) * EPISODE_SORT_MULTIPLIER + (item.episodeNumber ?: 0)
