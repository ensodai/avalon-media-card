package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.web

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.details_sources_add_torrent
import avalonmediacard.client.generated.resources.details_sources_all
import avalonmediacard.client.generated.resources.details_sources_not_found
import avalonmediacard.client.generated.resources.details_sources_refresh
import avalonmediacard.client.generated.resources.details_sources_select
import avalonmediacard.client.generated.resources.details_sources_select_file
import avalonmediacard.client.generated.resources.details_sources_torrent_analyzing
import avalonmediacard.client.generated.resources.details_sources_torrent_processing
import avalonmediacard.client.generated.resources.details_sources_torrents
import avalonmediacard.client.generated.resources.details_sources_upload_torrent_desc
import avalonmediacard.client.generated.resources.details_sources_upload_torrent_title
import com.composables.icons.lucide.FileUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MonitorPlay
import com.composables.icons.lucide.RotateCw
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerEffect
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.horizontalScrollWithMouseAndTouch
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.MovieSourceCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.SeasonGroupSourceCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.SingleEpisodeSourceCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.SubFilterChip
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.TorrentSourceCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MovieSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SeasonGroupSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SingleEpisodeSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.TorrentSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState
import org.jetbrains.compose.resources.stringResource

@Composable
fun MediaSourcesLayoutWeb(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    modifier: Modifier = Modifier,
    isEmbedded: Boolean = false
) {
    val deviceTarget = LocalDeviceTarget.current
    val isTouch = deviceTarget.isTouch
    val maxWidth = if (isTouch) 800.dp else 640.dp
    val horizontalPadding = if (isEmbedded) 0.dp else 24.dp

    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    val bodyContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (isEmbedded) 0.dp else 16.dp)
        ) {
            // Шапка панели источников
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isEmbedded) Modifier.padding(bottom = 12.dp)
                        else Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isEmbedded) {
                        AvalonIcon(
                            Lucide.MonitorPlay,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    AvalonText(
                        text = stringResource(Res.string.details_sources_select),
                        style = if (isEmbedded) AvalonTheme.typography.sectionTitle else AvalonTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val btnSize = if (isTouch) AvalonButtonSize.Standard else AvalonButtonSize.Compact

                    // КНОПКА ДОБАВЛЕНИЯ СВОЕГО ТОРРЕНТА
                    AvalonIconButton(
                        onClick = actions.onToggleAddTorrent,
                        contentDescription = stringResource(Res.string.details_sources_add_torrent),
                        variant = if (state.isAddTorrentMode) AvalonButtonVariant.Primary else AvalonButtonVariant.Secondary,
                        size = btnSize
                    ) {
                        AvalonIcon(
                            Lucide.FileUp,
                            contentDescription = null
                        )
                    }

                    // КНОПКА ОБНОВИТЬ (ПОИСК ЗАНОВО)
                    AvalonIconButton(
                        onClick = actions.onRefresh,
                        contentDescription = stringResource(Res.string.details_sources_refresh),
                        variant = AvalonButtonVariant.Secondary,
                        size = btnSize
                    ) {
                        AvalonIcon(
                            Lucide.RotateCw,
                            contentDescription = null
                        )
                    }

                    // КНОПКА ЗАКРЫТЬ (только в автономном попапе)
                    if (!isEmbedded) {
                        AvalonIconButton(
                            onClick = actions.onClose,
                            contentDescription = stringResource(Res.string.common_close),
                            variant = AvalonButtonVariant.Secondary,
                            size = btnSize
                        ) {
                            AvalonIcon(
                                Lucide.X,
                                contentDescription = null
                            )
                        }
                    }
                }
            }

            if (state.isAddTorrentMode) {
                // Вкладка добавления своего торрента
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 16.dp)
                        .clip(shapes.media)
                        .background(colors.bgSurface)
                        .border(1.dp, colors.borderSubtle, shapes.media)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isUploadingFile) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AvalonCircularProgressIndicator(
                                modifier = Modifier.size(44.dp),
                                color = colors.accentPrimary,
                                strokeWidth = 3.dp
                            )
                            AvalonText(
                                text = stringResource(Res.string.details_sources_torrent_processing),
                                style = AvalonTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            state.uploadingFileName?.let { fname ->
                                AvalonText(
                                    text = fname,
                                    style = AvalonTheme.typography.uiLabel,
                                    color = colors.accentPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                            AvalonText(
                                text = stringResource(Res.string.details_sources_torrent_analyzing),
                                style = AvalonTheme.typography.metadata,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(colors.bgElevated, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                AvalonIcon(
                                    Lucide.FileUp,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            AvalonText(
                                text = stringResource(Res.string.details_sources_upload_torrent_title),
                                style = AvalonTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            AvalonText(
                                text = stringResource(Res.string.details_sources_upload_torrent_desc),
                                style = AvalonTheme.typography.metadata,
                                color = colors.textSecondary
                            )
                            state.uploadErrorMessage?.let { err ->
                                AvalonText(
                                    text = err,
                                    style = AvalonTheme.typography.metadata,
                                    color = colors.statusDanger,
                                    textAlign = TextAlign.Center
                                )
                            }
                            AvalonButton(
                                text = stringResource(Res.string.details_sources_select_file),
                                variant = AvalonButtonVariant.Primary,
                                size = AvalonButtonSize.Standard,
                                onClick = actions.onPickTorrentFile
                            )
                        }
                    }
                }
            } else {
                // Канонический сплит-пилл переключатель провайдеров
                val torrentsLabel = stringResource(Res.string.details_sources_torrents)

                if (state.visibleSlots.isNotEmpty()) {
                    val selectedSlot = state.visibleSlots.getOrNull(state.selectedTabIndex) ?: state.visibleSlots.first()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvalonSegmentedControl(
                            items = state.visibleSlots,
                            selectedItem = selectedSlot,
                            isCompact = true,
                            onItemSelected = { slot ->
                                val idx = state.visibleSlots.indexOf(slot)
                                if (idx >= 0) actions.onSelectTab(idx)
                            },
                            itemLabel = { slot ->
                                val providerTitle = slot.state.data?.providerTitle
                                    ?: if (slot.nodeId.contains("torrserver", ignoreCase = true)) torrentsLabel
                                    else slot.nodeId.replaceFirstChar { it.uppercase() }
                                val isSlotLoading = slot.state.isLoading || slot.state.isInitialLoading
                                val count = slot.state.data?.sources?.size ?: 0

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AvalonText(
                                        text = providerTitle,
                                        style = AvalonTheme.typography.uiLabel,
                                        fontSize = 13.sp,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                    if (isSlotLoading) {
                                        AvalonCircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            color = colors.textSecondary,
                                            strokeWidth = 1.5.dp
                                        )
                                    } else if (count > 0) {
                                        AvalonText(
                                            text = count.toString(),
                                            style = AvalonTheme.typography.monoTech,
                                            color = colors.textSecondary,
                                            modifier = Modifier.alignByBaseline()
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                // Универсальные подфильтры (сплит-пилл с горизонтальным скроллом мышью и тачем)
                val allFilterLabel = stringResource(Res.string.details_sources_all)
                if (state.subFilters.isNotEmpty()) {
                    val subFilterItems = listOf<org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SourceSubFilter?>(null) + state.subFilters
                    val subFiltersScrollState = rememberLazyListState()
                    LazyRow(
                        state = subFiltersScrollState,
                        contentPadding = PaddingValues(horizontal = horizontalPadding),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .horizontalScrollWithMouseAndTouch(subFiltersScrollState, wheelSpeedMultiplier = 0.35f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "subfilters_pill") {
                            AvalonSegmentedControl(
                                items = subFilterItems,
                                selectedItem = state.selectedSubFilter,
                                isCompact = true,
                                onItemSelected = { filter -> actions.onSelectSubFilter(filter) },
                                itemLabel = { filter ->
                                    val title = filter?.title ?: allFilterLabel
                                    val count = filter?.count ?: state.currentSources.size
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AvalonText(
                                            text = title,
                                            style = AvalonTheme.typography.uiLabel,
                                            fontSize = 12.sp,
                                            modifier = Modifier.alignByBaseline()
                                        )
                                        if (count > 0) {
                                            AvalonText(
                                                text = count.toString(),
                                                style = AvalonTheme.typography.monoTech,
                                                color = colors.textSecondary,
                                                modifier = Modifier.alignByBaseline()
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Контент провайдера
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 360.dp, max = 500.dp)
                ) {
                    if (state.isCurrentLoading && state.currentSources.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = horizontalPadding, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .clip(shapes.media)
                                        .background(colors.bgSurface)
                                        .shimmerEffect()
                                )
                            }
                        }
                    } else if (state.currentSources.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AvalonText(
                                text = stringResource(Res.string.details_sources_not_found),
                                style = AvalonTheme.typography.titleMedium,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.displayItems, key = { it.id.ifBlank { "${it.stream.url}_${it.stream.title}_${it.hashCode()}" } }) { item ->
                                val isThisLoading = state.loadingSourceId == item.id || state.loadingTorrentUrl == item.stream.url
                                val isOtherLoading = (state.loadingSourceId != null && state.loadingSourceId != item.id) ||
                                        (state.loadingTorrentUrl != null && state.loadingTorrentUrl != item.stream.url)

                                when (item) {
                                    is TorrentSourceUiItem -> TorrentSourceCard(
                                        item = item,
                                        isTv = false,
                                        isLoading = isThisLoading,
                                        isDisabled = isOtherLoading,
                                        onClick = { actions.onItemClick(item) }
                                    )
                                    is MovieSourceUiItem -> MovieSourceCard(
                                        item = item,
                                        isTv = false,
                                        isLoading = isThisLoading,
                                        isDisabled = isOtherLoading,
                                        onClick = { actions.onItemClick(item) }
                                    )
                                    is SeasonGroupSourceUiItem -> SeasonGroupSourceCard(
                                        item = item,
                                        isTv = false,
                                        isLoading = isThisLoading,
                                        isDisabled = isOtherLoading,
                                        onClick = { actions.onItemClick(item) }
                                    )
                                    is SingleEpisodeSourceUiItem -> SingleEpisodeSourceCard(
                                        item = item,
                                        isTv = false,
                                        isLoading = isThisLoading,
                                        isDisabled = isOtherLoading,
                                        onClick = { actions.onItemClick(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isEmbedded) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .animateContentSize()
        ) {
            bodyContent()
        }
    } else {
        AvalonSurface(
            modifier = modifier
                .padding(top = 16.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .animateContentSize(),
            shape = shapes.container,
            color = colors.bgSurface,
            border = BorderStroke(1.dp, colors.borderSubtle)
        ) {
            bodyContent()
        }
    }
}
