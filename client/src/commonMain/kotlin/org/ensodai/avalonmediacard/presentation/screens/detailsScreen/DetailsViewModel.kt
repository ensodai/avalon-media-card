package org.ensodai.avalonmediacard.presentation.screens.detailsScreen

import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionOpenSources
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.model.MediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.model.ProviderId
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.core.StreamScreenSlotsUseCase
import org.ensodai.avalonmediacard.domain.useCases.playback.SearchMediaSourcesUseCase
import org.ensodai.avalonmediacard.domain.useCases.playback.SelectMediaSourceUseCase
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class DetailsViewModel(
    @InjectedParam internal val mediaKey: MediaKey,
    internal val streamScreenSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase,
    private val selectMediaSource: SelectMediaSourceUseCase,
    private val searchMediaSources: SearchMediaSourcesUseCase,
    private val manifestRepository: GlobalManifestRepository,
    internal val tokenStorage: TokenStorage
) : SduiViewModel<DetailsViewState>(DetailsViewState(mediaKey = mediaKey)) {

    internal val logger = AppLogging.logger("DetailsViewModel")
    internal val stateUpdater: ((DetailsViewState) -> DetailsViewState) -> Unit = ::updateViewState

    init {
        logger.d { "[PROFILING] DetailsViewModel INIT: ${Clock.System.now()}" }
        val screenName = DetailsSlotMapper.detailsScreenName(mediaKey)
        val layout = manifestRepository.getScreenManifest(screenName)?.layout.orEmpty()
        logger.d { "[MANIFEST_DUMP] $screenName Layout at Frame 0: $layout" }
        updateViewState { DetailsSlotMapper.createInitialMirageState(mediaKey, layout) }
        loadDetailsSlots()
    }

    override suspend fun executeServerAction(action: ServerAction): ActionResult {
        if (action in viewState.value.loadingActions) return ActionResult.NoOp

        updatePlayingEpisodeForAction(action)
        updateViewState { DetailsOptimisticActionReducer.reduce(it, action) }

        val previousState = viewState.value
        updateViewState { it.copy(loadingActions = it.loadingActions + action) }
        return try {
            suspendRunCatching {
                val result = executeServerAction.invoke(action)
                if (result is ActionResult.Error) {
                    updateViewState { previousState.copy(loadingActions = it.loadingActions) }
                }
                result
            }.getOrElse { e ->
                updateViewState { previousState.copy(loadingActions = it.loadingActions) }
                ActionResult.Error(INTERNAL_ERROR_CODE, e.message ?: "Action failed")
            }
        } catch (e: CancellationException) {
            updateViewState { previousState.copy(loadingActions = it.loadingActions) }
            throw e
        } finally {
            updateViewState { it.copy(loadingActions = it.loadingActions - action) }
        }
    }

    fun toggleSources(expanded: Boolean) {
        updateViewState { it.copy(isSourcesExpanded = expanded) }
    }

    fun openWatchParty(step: WatchPartyStep = WatchPartyStep.SETUP, roomId: Uuid? = null) {
        updateViewState {
            it.copy(
                isWatchPartyOpen = true,
                watchPartyInitialStep = step,
                watchPartyRoomId = roomId
            )
        }
    }

    fun closeWatchParty() {
        updateViewState {
            it.copy(
                isWatchPartyOpen = false,
                watchPartyInitialStep = WatchPartyStep.SETUP,
                watchPartyRoomId = null
            )
        }
    }

    fun closePlayer() {
        setPlayerState(DetailsViewState.PlayerState.Idle)
    }

    fun refreshSources(forceRefresh: Boolean = false) {
        viewModelScope.launch { searchMediaSources(mediaKey, forceRefresh).let { } }
    }

    fun openSourcesSheet(forceRefresh: Boolean = false) {
        setPlayerState(DetailsViewState.PlayerState.Idle)
        toggleSources(true)
        refreshSources(forceRefresh)
    }

    fun selectSource(
        providerId: String,
        sourceId: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        onComplete: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val result = selectMediaSource(
                    mediaKey,
                    ProviderId(providerId),
                    MediaSourceId(sourceId),
                    seasonNumber?.let(OptionalSeasonNumber::Present) ?: OptionalSeasonNumber.Absent,
                    episodeNumber?.let(OptionalEpisodeNumber::Present) ?: OptionalEpisodeNumber.Absent
                )
                applySourceSelectionResult(result, providerId, sourceId, seasonNumber, episodeNumber)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    fun setPlayerState(state: DetailsViewState.PlayerState) {
        updateViewState { it.copy(playerState = state, isSourcesExpanded = false) }
    }

    override fun handleLocalAction(action: Action): Boolean = when (action) {
        is ActionPlayVideo -> {
            handlePlayVideoAction(action)
            true
        }
        is ActionOpenSources -> {
            openSourcesSheet()
            true
        }
        is ActionPreparePlayer -> {
            handlePreparePlayerAction(action)
            true
        }
        else -> super.handleLocalAction(action)
    }

    private companion object {
        const val INTERNAL_ERROR_CODE = 500
    }
}
