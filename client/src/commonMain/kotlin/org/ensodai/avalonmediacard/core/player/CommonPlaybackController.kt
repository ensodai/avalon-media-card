package org.ensodai.avalonmediacard.core.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.PlaybackState
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching

private val playbackLogger = AppLogging.logger("CommonPlaybackController")
private const val MILLIS_PER_SECOND = 1000L

abstract class CommonPlaybackController(
    dispatcher: CoroutineDispatcher
) : PlaybackController {

    override val state: PlaybackState = PlaybackState()

    private val mutableIsBufferingFlow = MutableStateFlow(true)
    override val isBufferingFlow: StateFlow<Boolean> = mutableIsBufferingFlow.asStateFlow()

    private var audioTracksState by mutableStateOf<List<AudioTrack>>(emptyList())
    override val audioTracks: List<AudioTrack> get() = audioTracksState

    private var selectedAudioTrackState by mutableStateOf<AudioTrack?>(null)
    override val selectedAudioTrack: AudioTrack? get() = selectedAudioTrackState

    private var subtitleTracksState by mutableStateOf<List<SubtitleTrack>>(emptyList())
    override val subtitleTracks: List<SubtitleTrack> get() = subtitleTracksState

    private var selectedSubtitleTrackState by mutableStateOf<SubtitleTrack?>(null)
    override val selectedSubtitleTrack: SubtitleTrack? get() = selectedSubtitleTrackState

    override val stopHandler: (() -> Unit)?
        get() = {
            pause()
            setBuffering(true)
        }

    private var activeSubtitleCues: List<SubtitleCue> = emptyList()
    protected val playbackScope = CoroutineScope(dispatcher + SupervisorJob())
    private val httpClient = HttpClient()

    fun setBuffering(buffering: Boolean) {
        state.isBuffering = buffering
        mutableIsBufferingFlow.value = buffering
    }

    fun setCues(cues: List<SubtitleCue>) {
        activeSubtitleCues = cues
        updateSubtitleForTime(state.currentTime)
    }

    protected fun updateSelectedTracks(audio: AudioTrack?, subtitle: SubtitleTrack?) {
        if (audio != null) selectedAudioTrackState = audio
        if (subtitle != null) selectedSubtitleTrackState = subtitle
    }

    protected fun setSelectedSubtitleTrackOnly(track: SubtitleTrack?) {
        selectedSubtitleTrackState = track
        activeSubtitleCues = emptyList()
        state.currentSubtitleText = null
    }

    protected fun clearAllTracks() {
        audioTracksState = emptyList()
        subtitleTracksState = emptyList()
        selectedAudioTrackState = null
        selectedSubtitleTrackState = null
    }

    override fun setTracks(audioTracks: List<AudioTrack>, subtitleTracks: List<SubtitleTrack>) {
        audioTracksState = audioTracks
        subtitleTracksState = subtitleTracks

        val currentAudio = selectedAudioTrackState
        if (currentAudio == null || audioTracks.none { it.id == currentAudio.id }) {
            selectedAudioTrackState =
                audioTracks.firstOrNull { it.isDefault } ?: audioTracks.firstOrNull()
        }

        val currentSub = selectedSubtitleTrackState
        val isSubRemoved =
            currentSub != null &&
                subtitleTracks.isNotEmpty() &&
                subtitleTracks.none { it.id == currentSub.id }
        if (isSubRemoved) {
            selectedSubtitleTrackState = null
        }
    }

    override fun selectAudioTrack(track: AudioTrack) {
        selectedAudioTrackState = track
    }

    override fun selectSubtitleTrack(track: SubtitleTrack?) {
        selectedSubtitleTrackState = track
        if (track == null) {
            activeSubtitleCues = emptyList()
            state.currentSubtitleText = null
            return
        }

        val url = track.url
        playbackLogger.d { "selectSubtitleTrack: name='${track.name}', url='${url ?: "none"}'" }
        if (!url.isNullOrBlank() && !url.contains(".m3u8") && !url.contains("/subs/")) {
            loadExternalSubtitle(url)
        }
    }

    private fun loadExternalSubtitle(url: String) {
        playbackScope.launch {
            suspendRunCatching {
                val rawText = httpClient.get(url).bodyAsText()
                playbackLogger.d { "Fetched raw VTT text bytes=${rawText.length}" }
                activeSubtitleCues = UniversalSubtitleParser.parseSubtitle(rawText)
                playbackLogger.d { "Parsed activeSubtitleCues count=${activeSubtitleCues.size}" }
                updateSubtitleForTime(state.currentTime)
            }.onFailure { e ->
                playbackLogger.w { "Failed to fetch/parse subtitle: ${e.message.orEmpty()}" }
                activeSubtitleCues = emptyList()
                state.currentSubtitleText = null
            }
        }
    }

    fun updateTime(currentTimeSeconds: Double) {
        state.currentTime = currentTimeSeconds
        updateSubtitleForTime(currentTimeSeconds)
    }

    private fun updateSubtitleForTime(currentTimeSeconds: Double) {
        if (selectedSubtitleTrackState != null && activeSubtitleCues.isNotEmpty()) {
            val timeMs = (currentTimeSeconds * MILLIS_PER_SECOND).toLong()
            val activeCues =
                UniversalSubtitleParser.binarySearchActiveCues(activeSubtitleCues, timeMs)
            state.currentSubtitleText = activeCues.firstOrNull()?.text
        } else if (selectedSubtitleTrackState == null) {
            state.currentSubtitleText = null
        }
    }

    override fun release() {
        playbackScope.cancel()
        httpClient.close()
    }
}
