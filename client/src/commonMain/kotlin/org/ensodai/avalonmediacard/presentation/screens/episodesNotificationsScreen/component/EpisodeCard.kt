package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeDetailsDialog
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun parseReleaseDateParts(airDate: String?): Pair<Int, StringResource>? {
    if (airDate.isNullOrBlank()) return null
    val parts = airDate.split("-")
    if (parts.size != 3) return null
    val day = parts[2].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val res = when (month) {
        1 -> Res.string.month_jan_short
        2 -> Res.string.month_feb_short
        3 -> Res.string.month_mar_short
        4 -> Res.string.month_apr_short
        5 -> Res.string.month_may_short
        6 -> Res.string.month_jun_short
        7 -> Res.string.month_jul_short
        8 -> Res.string.month_aug_short
        9 -> Res.string.month_sep_short
        10 -> Res.string.month_oct_short
        11 -> Res.string.month_nov_short
        12 -> Res.string.month_dec_short
        else -> null
    } ?: return null
    return day to res
}

@Composable
fun formatReleaseDate(airDate: String?): String? {
    if (airDate.isNullOrBlank()) return null
    val parsed = parseReleaseDateParts(airDate)
    return if (parsed != null) {
        val monthName = stringResource(parsed.second)
        "${parsed.first} $monthName"
    } else {
        airDate
    }
}

@Composable
fun EpisodeCard(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val playAction = item.playAction
    val markWatchedAction = item.markWatchedAction
    val openDetailsAction = item.openDetailsAction
    val formattedDate = formatReleaseDate(item.airDate)
    val durationMinutes = item.durationMinutes

    val isWatched = item.isWatched
    val userRating = item.userRating

    val seasonNum = item.seasonNumber ?: 1
    val epNum = item.episodeNumber ?: 1
    val onToggleWatched: () -> Unit = {
        val action = markWatchedAction ?: ToggleEpisodeWatchedCommand(
            key = item.mediaKey,
            seasonNumber = seasonNum,
            episodeNumber = epNum,
            isWatched = !item.isWatched
        )
        onAction(action)
    }

    val isTouch = LocalDeviceTarget.current.isTouch
    var isHovered by remember { mutableStateOf(false) }
    var isSelectedOnTouch by remember { mutableStateOf(false) }
    var isRatingPopupOpen by remember { mutableStateOf(false) }
    var isDetailsDialogOpen by remember { mutableStateOf(false) }

    val isControlsVisible = if (isTouch) isSelectedOnTouch || isRatingPopupOpen else isHovered || isRatingPopupOpen
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    val cardBgColor by animateColorAsState(
        targetValue = if (isControlsVisible) colors.bgElevated else colors.bgSurface,
        label = "CardBgColor"
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isControlsVisible) colors.borderStrong else colors.borderSubtle,
        label = "CardBorderColor"
    )
    val epTitleColor by animateColorAsState(
        targetValue = if (isControlsVisible) colors.accentPrimary else colors.textPrimary,
        label = "EpTitleColor"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isCardHovered by interactionSource.collectIsHoveredAsState()

    LaunchedEffect(isCardHovered) {
        if (!isTouch) isHovered = isCardHovered
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1.0f,
        animationSpec = if (isPressed) tween(50) else spring(),
        label = "CardScale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .border(1.dp, cardBorderColor, shapes.media)
            .clip(shapes.media)
            .background(cardBgColor, shapes.media)
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interactionSource = interactionSource, enabled = !isTouch)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (isTouch) {
                        isSelectedOnTouch = !isSelectedOnTouch
                    } else if (playAction != null) {
                        onAction(playAction)
                    } else if (openDetailsAction != null) {
                        onAction(openDetailsAction)
                    } else {
                        isDetailsDialogOpen = true
                    }
                }
            )
    ) {
        // 1. Превью 16:9
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(colors.bgCanvas),
            contentAlignment = Alignment.Center
        ) {
            val imageAlpha = if (item.isWatched && !isControlsVisible) 0.65f else 1.0f

            val still = item.stillUrl ?: item.showPosterUrl
            if (!still.isNullOrEmpty() && still != "placeholder") {
                ShimmerImage(
                    model = still,
                    contentDescription = item.episodeTitle ?: item.showTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = imageAlpha }
                )
            } else {
                AvalonIcon(
                    imageVector = Lucide.Film,
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(28.dp)
                )
            }

            // Бейдж "NEW" (top-left)
            if (item.isNew && !item.isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(shapes.micro)
                        .background(colors.statusLive.copy(alpha = 0.20f))
                        .border(1.dp, colors.statusLive.copy(alpha = 0.45f), shapes.micro)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    AvalonText(
                        text = stringResource(Res.string.episodes_notifications_badge_new),
                        style = AvalonTheme.typography.monoTech,
                        fontWeight = FontWeight.Bold,
                        color = colors.statusLive
                    )
                }
            }

            // Длительность серии (bottom-left)
            if (durationMinutes != null && durationMinutes > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(shapes.micro)
                        .background(colors.bgCanvas.copy(alpha = 0.85f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    AvalonText(
                        text = stringResource(Res.string.player_duration_mins_single_fmt, durationMinutes),
                        style = AvalonTheme.typography.monoTech,
                        color = colors.textPrimary
                    )
                }
            }

            // Top-Right Action Pill (Статус просмотра + Рейтинг)
            androidx.compose.animation.AnimatedVisibility(
                visible = isControlsVisible,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                var isWatchHovered by remember { mutableStateOf(false) }
                var isRatingHovered by remember { mutableStateOf(false) }

                val hasRating = userRating != null && userRating > 0

                // Монолитная стеклянная капсула Obsidian Cinema
                Row(
                    modifier = Modifier
                        .shadow(8.dp, CircleShape)
                        .background(colors.bgOverlay.copy(alpha = 0.88f), CircleShape)
                        .border(1.dp, colors.borderOverlay, CircleShape)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // 1. Кнопка просмотра
                    val watchIconTint = if (isWatched) colors.statusLive else if (isWatchHovered) colors.textPrimary else colors.textSecondary
                    val watchHoverBg by animateColorAsState(
                        targetValue = if (isWatchHovered) {
                            if (isWatched) colors.statusLive.copy(alpha = 0.20f) else colors.stateLayerHover
                        } else Color.Transparent,
                        label = "WatchHoverBg"
                    )

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(watchHoverBg)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .tvAndWebHoverEffect(
                                scaleTarget = 1.0f,
                                shape = CircleShape,
                                activeBorderColor = Color.Transparent,
                                defaultBorderColor = Color.Transparent,
                                tiltEnabled = false,
                                onStateChange = { isWatchHovered = it },
                                onClick = onToggleWatched
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AvalonIcon(
                            imageVector = if (isWatched) Lucide.CheckCheck else Lucide.Eye,
                            contentDescription = if (isWatched) {
                                stringResource(Res.string.episodes_notifications_mark_watched)
                            } else {
                                stringResource(Res.string.episodes_dialog_mark_watched)
                            },
                            tint = watchIconTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // 2. Разделитель
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(colors.borderSubtle)
                    )

                    // 3. Кнопка рейтинга
                    val ratingIconTint = if (hasRating || isRatingHovered) colors.accentGold else colors.textSecondary
                    val ratingHoverBg by animateColorAsState(
                        targetValue = if (isRatingHovered) colors.accentGold.copy(alpha = 0.16f) else Color.Transparent,
                        label = "RatingHoverBg"
                    )

                    Box(contentAlignment = Alignment.Center) {
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .then(
                                    if (hasRating) Modifier.padding(horizontal = 7.dp)
                                    else Modifier.size(28.dp)
                                )
                                .clip(CircleShape)
                                .background(ratingHoverBg)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .tvAndWebHoverEffect(
                                    scaleTarget = 1.0f,
                                    shape = CircleShape,
                                    activeBorderColor = Color.Transparent,
                                    defaultBorderColor = Color.Transparent,
                                    tiltEnabled = false,
                                    onStateChange = { isRatingHovered = it },
                                    onClick = { isRatingPopupOpen = true }
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            AvalonIcon(
                                imageVector = Lucide.Star,
                                contentDescription = if (hasRating) "$userRating" else null,
                                tint = ratingIconTint,
                                modifier = Modifier.size(15.dp)
                            )
                            if (hasRating) {
                                Spacer(modifier = Modifier.width(3.dp))
                                AvalonText(
                                    text = "$userRating",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accentGold
                                )
                            }
                        }

                        if (isRatingPopupOpen) {
                            EpisodeRatingPopup(
                                currentRating = userRating,
                                alignment = Alignment.TopEnd,
                                offset = IntOffset(0, -50),
                                onDismiss = { isRatingPopupOpen = false },
                                onRate = { rating ->
                                    isRatingPopupOpen = false
                                    onAction(RateEpisodeCommand(item.mediaKey, seasonNum, epNum, rating))
                                }
                            )
                        }
                    }
                }
            }

            // Полоска прогресса снизу (2dp)
            if (isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.statusLive)
                )
            }
        }

        // 2. Текстовый контент (116dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                val seasonPart = item.seasonNumber?.let { "S${it.toString().padStart(2, '0')}" }
                val epPart = item.episodeNumber?.let { "E${it.toString().padStart(2, '0')}" }
                val epCode = listOfNotNull(seasonPart, epPart).joinToString(" · ")
                val fallbackTitle = item.episodeNumber?.let { stringResource(Res.string.episodes_notifications_episode_fallback, it) } ?: ""
                val epTitle = item.episodeTitle?.ifBlank { null } ?: fallbackTitle

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isWatched) {
                        AvalonIcon(
                            imageVector = Lucide.CheckCheck,
                            contentDescription = "Просмотрено",
                            tint = colors.statusLive,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    AvalonText(
                        text = if (epCode.isNotEmpty()) "$epCode · $epTitle" else epTitle,
                        style = AvalonTheme.typography.cardTitle,
                        color = epTitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Строка метаданных: дата релиза · рейтинг
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (formattedDate != null) {
                        AvalonText(
                            text = formattedDate,
                            style = AvalonTheme.typography.metadata,
                            color = colors.textSecondary
                        )
                    }

                    val effectiveRating = userRating?.toDouble() ?: item.voteAverage
                    if (effectiveRating != null && effectiveRating > 0.0) {
                        if (formattedDate != null) {
                            AvalonText(
                                text = "·",
                                style = AvalonTheme.typography.metadata,
                                color = colors.textSecondary.copy(alpha = 0.5f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            AvalonIcon(
                                imageVector = Lucide.Star,
                                contentDescription = null,
                                tint = colors.accentGold,
                                modifier = Modifier.size(12.dp)
                            )
                            val ratingText = if (userRating != null && userRating > 0) {
                                "$userRating"
                            } else {
                                ((effectiveRating * 10).toInt() / 10.0).toString()
                            }
                            AvalonText(
                                text = ratingText,
                                style = AvalonTheme.typography.metadata,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentGold
                            )
                        }
                    }
                }
            }

            // Синопсис
            val overview = item.overview?.trim()
            if (!overview.isNullOrBlank()) {
                AvalonText(
                    text = overview,
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
            } else {
                Spacer(modifier = Modifier.height(1.dp))
            }
        }
    }

    // Модальный диалог деталей серии
    if (isDetailsDialogOpen) {
        EpisodeDetailsDialog(
            title = item.episodeTitle ?: item.showTitle,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber,
            stillUrl = item.stillUrl ?: item.showPosterUrl,
            airDate = item.airDate,
            durationMinutes = item.durationMinutes,
            voteAverage = item.voteAverage,
            overview = item.overview,
            isWatched = isWatched,
            userRating = userRating,
            onPlay = playAction?.let { act ->
                {
                    isDetailsDialogOpen = false
                    onAction(act)
                }
            },
            onToggleWatch = onToggleWatched,
            onRate = { rating ->
                onAction(RateEpisodeCommand(item.mediaKey, seasonNum, epNum, rating))
            },
            onDismiss = { isDetailsDialogOpen = false }
        )
    }
}
