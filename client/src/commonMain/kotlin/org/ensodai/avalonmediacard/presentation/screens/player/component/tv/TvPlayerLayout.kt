package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.*
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.focusDomain
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvEpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerCenterOverlays
import org.ensodai.avalonmediacard.presentation.screens.player.component.PremiumSeekBar
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.chat.WatchPartyChatPanel
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.formatTime
import org.ensodai.avalonmediacard.presentation.screens.player.component.reactions.WatchPartyReactionOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.component.reactions.WatchPartyReactionsBar
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import avalonmediacard.client.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Состояние отображения полки серий в ТВ-плеере.
 */
enum class TvShelfState {
    COLLAPSED,
    EXPANDED
}

/**
 * Специализированная верстка плеера под ТВ-таргет (D-Pad и выезжающие ТВ-шторки).
 */
@Composable
fun TvPlayerLayout(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    videoSurface: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val tvDrawerState = LocalTvDrawerState.current
    var isUiVisible by remember { mutableStateOf(true) }
    var showReactionsBar by remember { mutableStateOf(false) }
    var shelfState by remember { mutableStateOf(TvShelfState.COLLAPSED) }
    val isShelfExpanded = shelfState == TvShelfState.EXPANDED
    var showRatingPopup by remember { mutableStateOf(false) }

    var shelfHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val shelfHeightDp = with(density) { shelfHeightPx.toDp() }

    val columnOffsetY by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (!state.hasEpisodesContext) {
            0.dp
        } else if (isShelfExpanded) {
            0.dp
        } else {
            if (shelfHeightPx > 0) shelfHeightDp else 240.dp
        },
        label = "columnOffsetY"
    )

    val playPauseFocusRequester = remember { FocusRequester() }
    val settingsButtonFocusRequester = remember { FocusRequester() }
    val watchedButtonFocusRequester = remember { FocusRequester() }
    val ratingButtonFocusRequester = remember { FocusRequester() }
    val participantsButtonFocusRequester = remember { FocusRequester() }
    val playerDomainFocusRequester = remember { FocusRequester() }
    val mainInputFocusRequester = remember { FocusRequester() }
    val smileButtonFocusRequester = remember { FocusRequester() }
    val reactionFirstItemFocusRequester = remember { FocusRequester() }
    var lastInteractionTrigger by remember { mutableLongStateOf(0L) }

    fun wakeUpUi() {
        isUiVisible = true
        lastInteractionTrigger = Clock.System.now().toEpochMilliseconds()
    }

    // Автоматический перевод фокуса на первый смайлик при раскрытии плашки реакций
    LaunchedEffect(showReactionsBar) {
        if (showReactionsBar) {
            delay(50.milliseconds)
            reactionFirstItemFocusRequester.safeRequestFocus()
        }
    }

    // Автоматическое скрытие UI через 5 секунд неактивности (если полка серий не раскрыта, не идет ввод текста, список участников свернут и не открыта плашка реакций)
    LaunchedEffect(isUiVisible, controller.state.isPlaying, isShelfExpanded, state.chatState.isInputFocused, state.isParticipantsPanelVisible, showReactionsBar, lastInteractionTrigger) {
        if (isUiVisible && controller.state.isPlaying && !tvDrawerState.isOpen && !isShelfExpanded && !state.chatState.isInputFocused && !state.isParticipantsPanelVisible && !showReactionsBar) {
            delay(5000.milliseconds)
            isUiVisible = false
        }
    }

    // При закрытии ТВ-шторки пробуждаем интерфейс плеера, чтобы фокус вернулся на кнопку настроек
    var wasDrawerOpen by remember { mutableStateOf(false) }
    LaunchedEffect(tvDrawerState.isOpen) {
        if (tvDrawerState.isOpen) {
            wasDrawerOpen = true
        } else if (wasDrawerOpen) {
            wasDrawerOpen = false
            wakeUpUi()
            settingsButtonFocusRequester.safeRequestFocus()
        }
    }

    // Первичный фокус и переключение фокуса:
    // Когда UI виден -> фокус на Play/Pause кнопке
    // Когда UI скрыт -> фокус на mainInputFocusRequester для перехвата любых кнопок пульта
    LaunchedEffect(isUiVisible) {
        if (isUiVisible) {
            playPauseFocusRequester.safeRequestFocus()
        } else {
            mainInputFocusRequester.safeRequestFocus()
        }
    }

    CompositionLocalProvider(LocalContentFocusRequester provides playerDomainFocusRequester) {
        TvPlayerInputHandler(
            actions = actions,
            controller = controller,
            isUiVisible = isUiVisible,
            isShelfVisible = isShelfExpanded,
            isChatVisible = state.chatState.isVisible,
            isChatInputFocused = state.chatState.isInputFocused,
            isParticipantsVisible = state.isParticipantsPanelVisible,
            isReactionsVisible = showReactionsBar,
            onCloseChat = { actions.chat.onToggleChatVisibility() },
            onCloseParticipants = { actions.onToggleParticipantsPanel() },
            onCloseReactions = {
                showReactionsBar = false
                smileButtonFocusRequester.safeRequestFocus()
            },
            onWakeUpUi = { wakeUpUi() },
            onHideUi = { isUiVisible = false },
            onToggleShelf = {
                shelfState = if (isShelfExpanded) TvShelfState.COLLAPSED else TvShelfState.EXPANDED
            },
            onCloseShelf = { shelfState = TvShelfState.COLLAPSED },
            onClosePlayer = { actions.onCloseClicked() },
            focusRequester = mainInputFocusRequester,
            modifier = modifier.fillMaxSize().background(Color.Black)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusDomain(domainRequester = playerDomainFocusRequester, fallbackRequester = playPauseFocusRequester)
            ) {
                // 1. Видео поверхность
                videoSurface()

            // 2. Оверлеи ошибок, буферизации
            PlayerCenterOverlays(
                controller = controller,
                url = state.currentStreamUrl,
                title = state.title,
                errorOverride = state.errorMessage,
                onTap = {
                    isUiVisible = !isUiVisible
                },
                modifier = Modifier.fillMaxSize()
            )

            // 3. Центральный блок управления (Play/Pause, Перемотка, Переключение серий)
            AnimatedVisibility(
                visible = isUiVisible && !isShelfExpanded,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                val playlist = state.playlist
                val currentIndex = playlist.indexOfFirst { it.url == state.currentStreamUrl }
                val prevEp = if (currentIndex > 0) playlist.getOrNull(currentIndex - 1) else null
                val nextEp = if (currentIndex >= 0 && currentIndex < playlist.size - 1) playlist.getOrNull(currentIndex + 1) else null

                TvPlayerCenterControls(
                    controller = controller,
                    hasEpisodesContext = state.hasEpisodesContext,
                    prevEpisode = prevEp,
                    nextEpisode = nextEp,
                    onSelectEpisode = { ep -> actions.onEpisodeSelected(ep) },
                    playPauseFocusRequester = playPauseFocusRequester,
                    onPlayPauseClick = { actions.onPlayPauseClicked() },
                    onSeek = { actions.onSeek(it) }
                )
            }

            // 4. Верхний ТВ-бар
            AnimatedVisibility(
                visible = isUiVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                val titleData = state.displayTitleData
                val currentEpisode = state.currentEpisode
                val settingsTitle = stringResource(Res.string.player_settings_title)
                TvPlayerTopBar(
                    topText = titleData.topText,
                    bottomText = titleData.bottomText,
                    onClose = { actions.onCloseClicked() },
                    onOpenSettings = {
                        wakeUpUi()
                        tvDrawerState.open(
                            screen = PlayerSettingsDrawerScreen(
                                title = settingsTitle,
                                callerFocusRequester = settingsButtonFocusRequester,
                                state = state,
                                controller = controller,
                                actions = actions
                            ),
                            caller = settingsButtonFocusRequester
                        )
                    },
                    hasCustomAudioOrSubtitle = controller.selectedAudioTrack != null || controller.selectedSubtitleTrack != null,
                    currentEpisode = currentEpisode,
                    onToggleEpisodeWatched = currentEpisode?.let { ep ->
                        {
                            wakeUpUi()
                            actions.onToggleEpisodeWatched(ep)
                        }
                    },
                    onRateEpisode = {
                        wakeUpUi()
                        showRatingPopup = true
                    },
                    settingsFocusRequester = settingsButtonFocusRequester,
                    watchedFocusRequester = watchedButtonFocusRequester,
                    ratingFocusRequester = ratingButtonFocusRequester,
                    isWatchParty = state.mode == PlayerMode.WATCH_PARTY,
                    participants = state.watchRoomParticipants,
                    currentUserId = state.currentUserId,
                    isParticipantsExpanded = state.isParticipantsPanelVisible,
                    onToggleParticipantsExpanded = {
                        wakeUpUi()
                        actions.onToggleParticipantsPanel()
                    },
                    isLocalBuffering = controller.state.isBuffering,
                    participantsFocusRequester = participantsButtonFocusRequester
                )
            }

            // 5. Нижняя панель управления для ТВ (SeekBar и полка серий)
            AnimatedVisibility(
                visible = isUiVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = columnOffsetY)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -12f) {
                                shelfState = TvShelfState.EXPANDED // Свайп вверх открывает серии
                            } else if (dragAmount > 12f) {
                                shelfState = TvShelfState.COLLAPSED // Свайп вниз скрывает серии
                            }
                        }
                    }
            ) {
                // Контроллерная часть (SeekBar)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (isShelfExpanded) 6.dp else 16.dp)
                ) {
                    val expectedDur = state.duration
                    val ctrlDur = controller.state.duration
                    val currentTime = controller.state.currentTime
                    val duration = when {
                        ctrlDur > 0.0 && !ctrlDur.isInfinite() && !ctrlDur.isNaN() && ctrlDur > (currentTime + 1.0) -> {
                            if (expectedDur > 0.0 && expectedDur > ctrlDur * 1.5) expectedDur else ctrlDur
                        }
                        expectedDur > 0.0 -> expectedDur
                        ctrlDur > 0.0 && !ctrlDur.isInfinite() && !ctrlDur.isNaN() && !controller.state.isBuffering && currentTime > 5.0 -> ctrlDur
                        else -> 0.0
                    }

                    // Фокус-группа 1: Шкала времени (SeekBar) + Время воспроизведения (скрываются при раскрытии полки)
                    AnimatedVisibility(
                        visible = !isShelfExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        if (duration > 0.0) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                            ) {
                                if (state.mode == PlayerMode.WATCH_PARTY) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        WatchPartyReactionsBar(
                                            isVisible = showReactionsBar,
                                            firstItemFocusRequester = reactionFirstItemFocusRequester,
                                            onDismissRequest = {
                                                showReactionsBar = false
                                                smileButtonFocusRequester.safeRequestFocus()
                                            },
                                            onSendReaction = { emoji ->
                                                wakeUpUi()
                                                actions.onSendReaction(emoji)
                                            }
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusGroup()
                                ) {
                                    PremiumSeekBar(
                                        currentTime = currentTime,
                                        duration = duration,
                                        bufferTime = currentTime + controller.state.bufferAheadSeconds,
                                        onSeek = { actions.onSeek(it) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Текущее время / Общая длительность
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AvalonText(
                                            text = formatTime(currentTime),
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        AvalonText(
                                            text = " / ${formatTime(duration)}",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }

                                    if (state.mode == PlayerMode.WATCH_PARTY) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .focusRequester(smileButtonFocusRequester)
                                                .tvAndWebHoverEffect(
                                                    scaleTarget = 1.15f,
                                                    shape = CircleShape,
                                                    activeBorderColor = AvalonTheme.colors.primary,
                                                    activeBorderWidth = 2.dp,
                                                    onClick = {
                                                        wakeUpUi()
                                                        showReactionsBar = !showReactionsBar
                                                    }
                                                )
                                                .clip(CircleShape)
                                                .background(
                                                    if (showReactionsBar) AvalonTheme.colors.primary.copy(alpha = 0.35f)
                                                    else Color.White.copy(alpha = 0.12f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AvalonIcon(
                                                imageVector = Lucide.Smile,
                                                contentDescription = "Reactions",
                                                tint = if (showReactionsBar) AvalonTheme.colors.primary else Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    // Оставшееся время
                                    val remainingTime = (duration - currentTime).coerceAtLeast(0.0)
                                    AvalonText(
                                        text = "-${formatTime(remainingTime)}",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // Индикатор полки серий
                    if (state.hasEpisodesContext) {
                        TvEpisodeShelfExpander(
                            isExpanded = isShelfExpanded,
                            onClick = {
                                shelfState = if (isShelfExpanded) TvShelfState.COLLAPSED else TvShelfState.EXPANDED
                            }
                        )
                    }
                }

                // Полка серий (находится под контролами в той же колонке)
                if (state.hasEpisodesContext) {
                    TvBottomEpisodeShelf(
                        seasonEpisodes = state.seasonEpisodes,
                        currentStreamId = state.currentStreamId,
                        currentUrl = state.currentStreamUrl,
                        currentEpisode = state.currentEpisode,
                        onEpisodeClick = { ep ->
                            actions.onEpisodeSelected(ep)
                        },
                        upTarget = playPauseFocusRequester,
                        onFocusChanged = { hasFocus ->
                            shelfState = if (hasFocus) TvShelfState.EXPANDED else TvShelfState.COLLAPSED
                        },
                        modifier = Modifier.onSizeChanged { size ->
                            shelfHeightPx = size.height
                        }
                    )
                }
            }
            }


            // 6. ТВ-попап оценки звездами
            val currentEpisode = state.currentEpisode
            if (showRatingPopup && currentEpisode != null) {
                TvEpisodeRatingPopup(
                    currentRating = currentEpisode.userRating,
                    maxRating = 10,
                    callerFocusRequester = ratingButtonFocusRequester,
                    onDismiss = {
                        wakeUpUi()
                        showRatingPopup = false
                    },
                    onRate = { newRating ->
                        wakeUpUi()
                        actions.onRateEpisode(currentEpisode, newRating)
                        showRatingPopup = false
                    }
                )
            }

            // 7. Внутриплеерный чат совместного просмотра (левый оверлей)
            val showChatPanel = state.mode == PlayerMode.WATCH_PARTY && isUiVisible
            AnimatedVisibility(
                visible = showChatPanel,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .imePadding()
                    .padding(
                        top = 84.dp,
                        bottom = if (isShelfExpanded) 220.dp else 100.dp,
                        start = 24.dp
                    )
                    .focusProperties {
                        left = FocusRequester.Cancel
                    }
            ) {
                WatchPartyChatPanel(
                    chatState = state.chatState,
                    actions = actions.chat,
                    episodeTitle = state.displayTitleData.bottomText.takeIf { it.isNotBlank() && it != state.title }
                )
            }

            // 8. Оверлей всплывающих реакций (слева снизу)
            if (state.mode == PlayerMode.WATCH_PARTY) {
                WatchPartyReactionOverlay(
                    lastReaction = state.lastReaction,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
    }
}

