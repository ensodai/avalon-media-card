package org.ensodai.avalonmediacard.presentation.screens.player

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.core.player.watchparty.ClientSyncController
import org.ensodai.avalonmediacard.core.player.watchparty.ClockSyncService
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.domain.model.MediaSourceId
import org.ensodai.avalonmediacard.domain.model.MediaSourceType
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceType
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.playback.GetPlaybackMetadataUseCase
import org.ensodai.avalonmediacard.domain.useCases.playback.GetPlaybackStreamUseCase
import org.ensodai.avalonmediacard.presentation.core.mvi.BaseViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.action.createPlayerChatActions
import org.ensodai.avalonmediacard.presentation.screens.player.action.onAudioTrackSelected
import org.ensodai.avalonmediacard.presentation.screens.player.action.onChangeDefaultPlayer
import org.ensodai.avalonmediacard.presentation.screens.player.action.onControlsVisibilityChanged
import org.ensodai.avalonmediacard.presentation.screens.player.action.onEpisodeSelected
import org.ensodai.avalonmediacard.presentation.screens.player.action.onError
import org.ensodai.avalonmediacard.presentation.screens.player.action.onFullscreenChanged
import org.ensodai.avalonmediacard.presentation.screens.player.action.onPlayPauseClicked
import org.ensodai.avalonmediacard.presentation.screens.player.action.onPlaybackStateChanged
import org.ensodai.avalonmediacard.presentation.screens.player.action.onProgressUpdate
import org.ensodai.avalonmediacard.presentation.screens.player.action.onRateEpisode
import org.ensodai.avalonmediacard.presentation.screens.player.action.onSeek
import org.ensodai.avalonmediacard.presentation.screens.player.action.onStreamRecovery
import org.ensodai.avalonmediacard.presentation.screens.player.action.onSubtitleTrackSelected
import org.ensodai.avalonmediacard.presentation.screens.player.action.onToggleEpisodeWatched
import org.ensodai.avalonmediacard.presentation.screens.player.action.onToggleFullscreen
import org.ensodai.avalonmediacard.presentation.screens.player.action.persistProgress
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

@KoinViewModel
class PlayerViewModel(
    @InjectedParam private val params: PlayerInitParams,
    val executeServerAction: ExecuteServerActionUseCase,
    val getPlaybackMetadata: GetPlaybackMetadataUseCase,
    val getPlaybackStream: GetPlaybackStreamUseCase,
    val tokenStorage: TokenStorage,
    val appSettings: AppSettingsStorage,
    val clockSync: ClockSyncService,
    val rpcService: WatchPartyRpcService
) : BaseViewModel<PlayerViewState, PlayerActions>(
    initialState = PlayerSessionStateMapper.buildInitialState(
        params = params,
        defaultEngine = appSettings.cachedDefaultPlayer,
        currentUserId = tokenStorage.cachedUserId
    )
) {
    var onCloseCallback: (() -> Unit)? = null
    var onRequestOtherSourceCallback: (() -> Unit)? = null
    var onConfirmSourceCallback: (() -> Unit)? = null
    var onReturnToLobbyCallback: ((roomId: Uuid) -> Unit)? = null
    var lastPersistedSeconds: Long = -1L
    var seekDebounceJob: Job? = null
    private var syncJob: Job? = null
    internal var syncEventsJob: Job? = null
    internal var soloSessionJob: Job? = null
    internal var currentSoloSessionId: Uuid? = null
    private var currentParams: PlayerInitParams = params
    private var currentLoadedKey: String? = null
    private var metadataJob: Job? = null
    private var playbackJob: Job? = null
    internal var controllerBufferingJob: Job? = null
    private var reactionCounter: Long = 0L
    private var osdToastCounter: Long = 0L

    var activeController: PlaybackController? = null
        internal set
    var syncController: ClientSyncController? = null
        internal set

    init {
        viewModelScope.launch {
            tokenStorage.userId.collect { uid -> updateViewState { it.copy(currentUserId = uid) } }
        }
        viewModelScope.launch {
            appSettings.defaultPlayer.collect { engine ->
                updateViewState { it.copy(defaultPlayerEngine = engine) }
            }
        }
        val streamUrl = params.streamUrl
        if (params.mode == PlayerMode.TEST_PREVIEW && !streamUrl.isNullOrBlank()) {
            val fullUrl = resolveAbsoluteUrl(streamUrl)
            updateViewState { PlayerSessionStateMapper.applyPreviewState(it, params, fullUrl) }
        } else {
            loadPlaybackSession(params.targetSeason, params.targetEpisode)
        }
    }

    internal fun nextReactionId(): Long = ++reactionCounter

    internal fun nextOsdToastId(): Long = ++osdToastCounter

    fun updateStream(newParams: PlayerInitParams) {
        currentParams = newParams
        val streamKey = PlayerSessionStateMapper.buildStreamKey(
            newParams,
            newParams.targetSeason,
            newParams.targetEpisode
        )
        val status = viewState.value.status
        val isActiveSameStream =
            currentLoadedKey == streamKey &&
                status != PlaybackStatus.IDLE &&
                status != PlaybackStatus.ERROR
        if (isActiveSameStream) return
        currentLoadedKey = streamKey
        val streamUrl = newParams.streamUrl
        if (newParams.mode == PlayerMode.TEST_PREVIEW && !streamUrl.isNullOrBlank()) {
            val fullUrl = resolveAbsoluteUrl(streamUrl)
            updateViewState { PlayerSessionStateMapper.applyPreviewState(it, newParams, fullUrl) }
        } else {
            loadPlaybackSession(newParams.targetSeason, newParams.targetEpisode)
        }
    }

    fun resolveAbsoluteUrl(url: String): String {
        val serverUrl = tokenStorage.cachedServerUrl?.takeIf { it.isNotBlank() }
            ?: platformServerUrl
        return StreamUrlResolver.resolveAbsoluteUrl(url, serverUrl)
    }

    fun loadPlaybackSession(season: Int? = null, episode: Int? = null) {
        val targetSeason = season ?: currentParams.targetSeason
        val targetEpisode = episode ?: currentParams.targetEpisode
        currentLoadedKey = PlayerSessionStateMapper.buildStreamKey(
            currentParams,
            targetSeason,
            targetEpisode
        )
        metadataJob?.cancel()
        playbackJob?.cancel()
        resetPlaybackStateForLoad()
        metadataJob = viewModelScope.launch {
            handleMetadataResult(
                params = currentParams,
                targetSeason = targetSeason,
                targetEpisode = targetEpisode,
                metaResult = getPlaybackMetadata(
                    key = currentParams.mediaKey,
                    seasonNumber = targetSeason?.let(OptionalSeasonNumber::Present) ?: OptionalSeasonNumber.Absent,
                    episodeNumber = targetEpisode?.let(OptionalEpisodeNumber::Present) ?: OptionalEpisodeNumber.Absent,
                    sourceType = currentParams.sourceType?.let { OptionalMediaSourceType.Present(MediaSourceType(it)) }
                        ?: OptionalMediaSourceType.Absent,
                    sourceId = currentParams.sourceId?.let { OptionalMediaSourceId.Present(MediaSourceId(it)) }
                        ?: OptionalMediaSourceId.Absent
                )
            )
        }
        loadStreamOnly(targetSeason, targetEpisode)
    }

    fun loadStreamOnly(season: Int? = null, episode: Int? = null) {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            val resolvedSeason = season ?: currentParams.targetSeason
            val resolvedEpisode = episode ?: currentParams.targetEpisode
            val result = getPlaybackStream(
                key = currentParams.mediaKey,
                seasonNumber = resolvedSeason?.let(OptionalSeasonNumber::Present) ?: OptionalSeasonNumber.Absent,
                episodeNumber = resolvedEpisode?.let(OptionalEpisodeNumber::Present) ?: OptionalEpisodeNumber.Absent,
                sourceType = currentParams.sourceType?.let { OptionalMediaSourceType.Present(MediaSourceType(it)) }
                    ?: OptionalMediaSourceType.Absent,
                sourceId = currentParams.sourceId?.let { OptionalMediaSourceId.Present(MediaSourceId(it)) }
                    ?: OptionalMediaSourceId.Absent
            )
            handlePlaybackStreamResult(currentParams, result)
        }
    }

    fun checkAndStartSyncLoop() {
        val state = viewState.value
        val shouldRun = state.mode != PlayerMode.TEST_PREVIEW &&
            (state.status == PlaybackStatus.PLAYING || state.isPlaying)
        if (!shouldRun) {
            syncJob?.cancel()
            syncJob = null
            return
        }
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            while (isActive) {
                delay(PROGRESS_PERSIST_INTERVAL_MS.milliseconds)
                val s = viewState.value
                val playing = s.isPlaying || s.status == PlaybackStatus.PLAYING
                if (playing && s.currentTime > 0.0 && s.duration > 0.0) {
                    persistProgress(s)
                }
            }
        }
    }

    fun stopPlaybackAndDispose() {
        syncJob?.cancel()
        syncJob = null
        syncEventsJob?.cancel()
        syncEventsJob = null
        currentSoloSessionId = null
        soloSessionJob?.cancel()
        soloSessionJob = null
        syncController?.stop()
        syncController = null
        detachController()
        if (viewState.value.mode != PlayerMode.TEST_PREVIEW) {
            persistProgress(viewState.value, force = true)
        }
        currentLoadedKey = null
        updateViewState { it.copy(status = PlaybackStatus.IDLE, currentStreamUrl = null) }
    }

    override fun onCleared() {
        super.onCleared()
        stopPlaybackAndDispose()
    }

    override val actions: PlayerActions = PlayerActions(
        onPlayPauseClicked = ::onPlayPauseClicked,
        onSeek = ::onSeek,
        onEpisodeSelected = { stream -> onEpisodeSelected(stream) },
        onNextEpisodeClicked = { viewState.value.nextEpisode?.let { onEpisodeSelected(it) } },
        onPrevEpisodeClicked = { viewState.value.prevEpisode?.let { onEpisodeSelected(it) } },
        onAudioTrackSelected = ::onAudioTrackSelected,
        onSubtitleTrackSelected = ::onSubtitleTrackSelected,
        onQualitySelected = ::onQualitySelected,
        onToggleFullscreen = ::onToggleFullscreen,
        onFullscreenChanged = ::onFullscreenChanged,
        onControlsVisibilityChanged = ::onControlsVisibilityChanged,
        onProgressUpdate = ::onProgressUpdate,
        onPlaybackStateChanged = ::onPlaybackStateChanged,
        onError = ::onError,
        onStreamRecovery = ::onStreamRecovery,
        onCloseClicked = {
            stopPlaybackAndDispose()
            onCloseCallback?.invoke()
        },
        onRequestOtherSource = {
            stopPlaybackAndDispose()
            onRequestOtherSourceCallback?.invoke()
        },
        onToggleEpisodeWatched = ::onToggleEpisodeWatched,
        onRateEpisode = ::onRateEpisode,
        onChangeDefaultPlayer = ::onChangeDefaultPlayer,
        onConfirmSource = {
            stopPlaybackAndDispose()
            onConfirmSourceCallback?.invoke()
        },
        onAttachController = ::attachController,
        onDetachController = ::detachController,
        onToggleParticipantsPanel = ::onToggleParticipantsPanel,
        onReturnToLobby = ::onReturnToLobby,
        onSendReaction = ::onSendReaction,
        chat = createPlayerChatActions()
    )

    private companion object {
        const val PROGRESS_PERSIST_INTERVAL_MS = 5000L
    }
}
