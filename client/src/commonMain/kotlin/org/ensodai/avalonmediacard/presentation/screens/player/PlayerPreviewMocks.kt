package org.ensodai.avalonmediacard.presentation.screens.player

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerEngine
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState

private const val MOCK_MOVIE_DURATION = 9960.0
private const val MOCK_MOVIE_PROGRESS = 2840L
private const val MOCK_MOVIE_BUFFERED = 3200.0
private const val MOCK_SERIES_TIME = 1420.0
private const val MOCK_SERIES_DURATION = 2880.0
private const val MOCK_SERIES_BUFFERED = 1600.0
private const val MOCK_RATING_TEN = 10
private const val MOCK_RATING_NINE = 9
private const val MOCK_EPISODE_THREE = 3
private const val MOCK_EP1_DURATION = 3480.0
private const val MOCK_EP1_PROGRESS = 3480L
private const val MOCK_EP3_DURATION = 3120.0
private const val MOCK_EP4_DURATION = 2940.0

/**
 * Создает моковые данные для фильма.
 */
fun createMockMoviePlayerState(): PlayerViewState {
    val movieStream = MediaStream(
        title = "Дюна: Часть вторая (2024)",
        url = "https://mock.stream/dune2.m3u8",
        type = StreamType.Hls,
        sourceName = "MockSource",
        durationSeconds = MOCK_MOVIE_DURATION,
        watchedProgressSeconds = MOCK_MOVIE_PROGRESS,
        isWatched = false,
        userRating = MOCK_RATING_TEN
    )
    return PlayerViewState(
        title = "Дюна: Часть вторая (2024)",
        seriesTitle = null,
        mediaKey = MediaKey(
            provider = MediaProvider.Tmdb,
            type = EntityType.MOVIE,
            id = "movie_dune_2"
        ),
        currentStreamUrl = movieStream.url,
        playlist = listOf(movieStream),
        status = PlaybackStatus.PLAYING,
        currentTime = MOCK_MOVIE_PROGRESS.toDouble(),
        duration = MOCK_MOVIE_DURATION,
        bufferedTime = MOCK_MOVIE_BUFFERED,
        isFullscreen = true,
        areControlsVisible = true,
        defaultPlayerEngine = PlayerEngine.MEDIA3
    )
}

/**
 * Создает моковые данные для сериала со списком сезонов и серий.
 */
fun createMockSeriesPlayerState(): PlayerViewState {
    val episodes = createMockSeriesEpisodes()
    return PlayerViewState(
        title = "Во все тяжкие",
        seriesTitle = "Во все тяжкие",
        mediaKey = MediaKey(provider = MediaProvider.Tmdb, type = EntityType.TV, id = "tv_breaking_bad"),
        currentStreamUrl = episodes[1].url,
        playlist = episodes,
        status = PlaybackStatus.PLAYING,
        currentTime = MOCK_SERIES_TIME,
        duration = MOCK_SERIES_DURATION,
        bufferedTime = MOCK_SERIES_BUFFERED,
        isFullscreen = true,
        areControlsVisible = true,
        defaultPlayerEngine = PlayerEngine.MEDIA3
    )
}

private fun createMockSeriesEpisodes(): List<MediaStream> = listOf(
    mockSeriesEpisode(
        "Пилотная серия", "Пилот", "https://mock.stream/s01e01.m3u8",
        1, 1, MOCK_EP1_DURATION, MOCK_EP1_PROGRESS, true
    ),
    mockSeriesEpisode(
        "Кот в мешке", "Кот в мешке", "https://mock.stream/s01e02.m3u8",
        1, 2, MOCK_SERIES_DURATION, MOCK_SERIES_TIME.toLong(), false
    ),
    mockSeriesEpisode(
        "И птичка улетела...", "И птичка улетела...", "https://mock.stream/s01e03.m3u8",
        1, MOCK_EPISODE_THREE, MOCK_EP3_DURATION, 0L, false
    ),
    mockSeriesEpisode(
        "Семь тридцать семь", "Семь тридцать семь", "https://mock.stream/s02e01.m3u8",
        2, 1, MOCK_EP4_DURATION, 0L, false
    )
)

@Suppress("LongParameterList")
private fun mockSeriesEpisode(
    title: String,
    episodeName: String,
    url: String,
    season: Int,
    episode: Int,
    duration: Double,
    progress: Long,
    isWatched: Boolean
): MediaStream = MediaStream(
    title = title,
    url = url,
    type = StreamType.Hls,
    sourceName = "MockSource",
    episodeNumber = episode,
    seasonNumber = season,
    episodeName = episodeName,
    durationSeconds = duration,
    watchedProgressSeconds = progress,
    isWatched = isWatched,
    userRating = MOCK_RATING_NINE
)

/**
 * Создает моковые действия плеера для превью.
 */
fun createMockPlayerActions(): PlayerActions = PlayerActions(
    onPlayPauseClicked = {},
    onSeek = {},
    onEpisodeSelected = {},
    onAudioTrackSelected = {},
    onSubtitleTrackSelected = {},
    onToggleFullscreen = {},
    onFullscreenChanged = {},
    onControlsVisibilityChanged = {},
    onProgressUpdate = { _, _ -> },
    onPlaybackStateChanged = {},
    onError = {},
    onStreamRecovery = {},
    onCloseClicked = {},
    onToggleEpisodeWatched = {},
    onRateEpisode = { _, _ -> },
    onChangeDefaultPlayer = {},
    onRequestOtherSource = {}
)
