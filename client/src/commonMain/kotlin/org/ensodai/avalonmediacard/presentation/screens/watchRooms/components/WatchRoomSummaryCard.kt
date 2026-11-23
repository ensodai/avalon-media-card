package org.ensodai.avalonmediacard.presentation.screens.watchRooms.components

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun WatchRoomSummaryCard(
    room: WatchRoomSummaryDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = room.phase == WatchRoomPhase.PLAYING_IN_SYNC || room.phase == WatchRoomPhase.STARTING_SCHEDULED
    val isBuffering = room.phase == WatchRoomPhase.PREPARING || room.phase == WatchRoomPhase.PARTIAL_BUFFERING
    val isPaused = room.phase == WatchRoomPhase.FORCE_PAUSED

    // Плавный локальный тикер времени во время активного LIVE-воспроизведения (TrueSync) без спама по сети
    val currentPositionSeconds by produceState(
        initialValue = room.lastPositionSeconds,
        key1 = room.id,
        key2 = room.lastPositionSeconds,
        key3 = isLive
    ) {
        value = room.lastPositionSeconds
        if (isLive) {
            val startLocalTime = Clock.System.now()
            val baseSeconds = room.lastPositionSeconds
            while (true) {
                delay(1000.milliseconds)
                val elapsed = (Clock.System.now() - startLocalTime).inWholeSeconds
                value = baseSeconds + elapsed
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.02f,
                webHoverScale = 1.0f,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = AvalonTheme.colors.borderSubtle,
                webHoverBorderWidth = 1.dp,
                webHoverBorderColor = AvalonTheme.colors.borderStrong,
                activeBorderWidth = 2.dp,
                activeBorderColor = AvalonTheme.colors.accentPrimary,
                shape = AvalonTheme.shapes.media,
                tiltEnabled = false,
                onClick = onClick
            )
            .background(AvalonTheme.colors.bgElevated)
    ) {
        // 1. Подложка арта (Backdrop)
        if (!room.backdropUrl.isNullOrBlank()) {
            ShimmerImage(
                model = room.backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                shape = AvalonTheme.shapes.media,
                modifier = Modifier.fillMaxSize()
            )

            // Кинематографичный светофильтр Obsidian Cinema для сочного кадра и читаемости текста
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.35f),
                                0.22f to Color.Transparent,
                                0.45f to Color.Transparent,
                                0.72f to Color.Black.copy(alpha = 0.65f),
                                1.0f to Color.Black.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                AvalonTheme.colors.bgElevated,
                                AvalonTheme.colors.bgSurface
                            )
                        )
                    )
            )
        }

        // 2. Контент карточки
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Верхняя строка: Бейдж активного статуса воспроизведения (слева) + Хост (справа)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Левая группа: Статус (только активные фазы LIVE / Пауза / Буферизация)
                when {
                    isLive -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AvalonTheme.colors.statusLive.copy(alpha = 0.16f))
                                .border(1.dp, AvalonTheme.colors.statusLive.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AvalonTheme.colors.statusLive)
                                )
                                val timeStr = if (currentPositionSeconds > 0L) {
                                    " · ${formatTimeSeconds(currentPositionSeconds)}"
                                } else ""
                                AvalonText(
                                    text = "${stringResource(Res.string.watch_party_live_badge)}$timeStr",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AvalonTheme.colors.statusLive
                                )
                            }
                        }
                    }
                    isPaused -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AvalonTheme.colors.statusWarn.copy(alpha = 0.16f))
                                .border(1.dp, AvalonTheme.colors.statusWarn.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            val pauseLabel = if (currentPositionSeconds > 0L) {
                                stringResource(Res.string.watch_party_paused_at, formatTimeSeconds(currentPositionSeconds))
                            } else {
                                stringResource(Res.string.watch_party_status_paused)
                            }
                            AvalonText(
                                text = pauseLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AvalonTheme.colors.statusWarn
                            )
                        }
                    }
                    isBuffering -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AvalonTheme.colors.statusWarn.copy(alpha = 0.16f))
                                .border(1.dp, AvalonTheme.colors.statusWarn.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            AvalonText(
                                text = stringResource(Res.string.watch_party_status_buffering),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AvalonTheme.colors.statusWarn
                            )
                        }
                    }
                    else -> {
                        // В лобби — не выводим серую плашку-заплатку, чтобы не засорять артворк
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                }

                // Правая группа: Бейдж создателя (Хост)
                if (room.isHost) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AvalonTheme.colors.bgOverlay.copy(alpha = 0.80f))
                            .border(1.dp, AvalonTheme.colors.borderOverlay, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        AvalonText(
                            text = stringResource(Res.string.watch_party_host_badge),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AvalonTheme.colors.textSecondary
                        )
                    }
                }
            }

            // Нижний блок: Заголовок + Метаданные + Социальная строка
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val cleanTitle = room.title.trim()
                val mediaTitle = room.mediaTitle?.trim()
                val isAutoTitle = mediaTitle != null && (
                    cleanTitle.equals(mediaTitle, ignoreCase = true) ||
                    cleanTitle.equals("Просмотр: $mediaTitle", ignoreCase = true) ||
                    cleanTitle.equals("Смотрим: $mediaTitle", ignoreCase = true)
                )

                val displayHeadline = if (isAutoTitle && !mediaTitle.isNullOrBlank()) {
                    mediaTitle
                } else {
                    cleanTitle
                }

                // Название комнаты
                AvalonText(
                    text = displayHeadline,
                    style = AvalonTheme.typography.cardTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AvalonTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Подзаголовок: Тайтл фильма/сериала + сезон/эпизод
                val episodeInfo = if (room.currentSeason != null && room.currentEpisode != null) {
                    "S${room.currentSeason.toString().padStart(2, '0')}E${room.currentEpisode.toString().padStart(2, '0')}"
                } else null

                val subtitleText = buildString {
                    if (!isAutoTitle && !mediaTitle.isNullOrBlank()) {
                        append(mediaTitle)
                        if (episodeInfo != null) append(" · ")
                    }
                    if (episodeInfo != null) {
                        append(episodeInfo)
                    } else if (room.mediaType == MediaType.TV) {
                        if (isNotEmpty()) append(" · ")
                        append("Сериал")
                    } else if (room.mediaType == MediaType.MOVIE) {
                        if (isNotEmpty()) append(" · ")
                        append("Фильм")
                    }
                }

                if (subtitleText.isNotBlank()) {
                    AvalonText(
                        text = subtitleText,
                        style = AvalonTheme.typography.metadata,
                        fontSize = 13.sp,
                        color = AvalonTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Строка социальных активностей (участники, онлайн, вайб)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (room.participants.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((-6).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayed = room.participants.take(4)
                            val remaining = room.participants.size - displayed.size
                            displayed.forEach { participant ->
                                ParticipantMiniAvatar(participant = participant)
                            }
                            if (remaining > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(AvalonTheme.colors.bgElevated)
                                        .border(1.dp, AvalonTheme.colors.borderSubtle, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AvalonText(
                                        text = "+$remaining",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AvalonTheme.colors.textMuted
                                    )
                                }
                            }
                        }
                    }

                    // Счетчик участников
                    val hasOnline = room.onlineParticipantsCount > 0
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasOnline) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AvalonTheme.colors.statusLive)
                            )
                        }

                        val (participantsLabel, labelColor) = when {
                            isLive && hasOnline -> {
                                stringResource(Res.string.watch_party_online_watching, room.onlineParticipantsCount) to AvalonTheme.colors.statusLive
                            }
                            hasOnline -> {
                                stringResource(Res.string.watch_party_participants_count, room.onlineParticipantsCount) to AvalonTheme.colors.textPrimary
                            }
                            else -> {
                                formatParticipantsCount(room.participantsCount) to AvalonTheme.colors.textSecondary
                            }
                        }

                        AvalonText(
                            text = participantsLabel,
                            style = AvalonTheme.typography.metadata,
                            fontSize = 12.sp,
                            fontWeight = if (hasOnline) FontWeight.Medium else FontWeight.Normal,
                            color = labelColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticipantMiniAvatar(
    participant: WatchRoomParticipantDto,
    modifier: Modifier = Modifier
) {
    val isOnline = participant.isOnline

    Box(
        modifier = modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(AvalonTheme.colors.bgElevated)
                .border(1.dp, AvalonTheme.colors.borderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AvalonText(
                text = participant.username.take(1).uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isOnline) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textMuted
            )
        }

        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AvalonTheme.colors.statusLive)
                    .border(1.dp, AvalonTheme.colors.bgCanvas, CircleShape)
            )
        }
    }
}

private fun formatTimeSeconds(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) {
        "${hrs}:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    } else {
        "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    }
}

@Composable
private fun formatParticipantsCount(count: Int): String {
    val mod10 = count % 10
    val mod100 = count % 100
    val res = when {
        mod100 in 11..19 -> Res.string.watch_party_participants_total_many
        mod10 == 1 -> Res.string.watch_party_participants_total_one
        mod10 in 2..4 -> Res.string.watch_party_participants_total_few
        else -> Res.string.watch_party_participants_total_many
    }
    return stringResource(res, count)
}
