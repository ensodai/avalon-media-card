package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.details_sources_add_torrent
import avalonmediacard.client.generated.resources.details_sources_select_file
import avalonmediacard.client.generated.resources.details_sources_torrent_analyzing
import avalonmediacard.client.generated.resources.details_sources_torrent_processing
import avalonmediacard.client.generated.resources.details_sources_upload_torrent_desc
import avalonmediacard.client.generated.resources.details_sources_upload_torrent_title
import com.composables.icons.lucide.FileUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TvAddTorrentHeader(
    horizontalPadding: Dp,
    actions: MediaSourcesActions
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 24.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvCircleActionButton(
                icon = Lucide.X,
                contentDescription = stringResource(Res.string.common_close),
                onClick = actions.onClose
            )
            Spacer(modifier = Modifier.width(16.dp))
            AvalonIcon(
                Lucide.FileUp,
                contentDescription = null,
                tint = AvalonTheme.colors.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            AvalonText(
                text = stringResource(Res.string.details_sources_add_torrent),
                style = AvalonTheme.typography.sectionTitle,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        TvCircleActionButton(
            icon = Lucide.X,
            contentDescription = stringResource(Res.string.common_close),
            onClick = actions.onToggleAddTorrent
        )
    }
}

@Composable
internal fun TvAddTorrentContent(
    state: MediaSourcesViewState,
    horizontalPadding: Dp,
    onPickTorrentFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 24.dp)
            .clip(AvalonTheme.shapes.container)
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), AvalonTheme.shapes.container),
        contentAlignment = Alignment.Center
    ) {
        if (state.isUploadingFile) {
            TvUploadingTorrentState(uploadingFileName = state.uploadingFileName)
        } else {
            TvPickTorrentState(
                uploadErrorMessage = state.uploadErrorMessage,
                onPickTorrentFile = onPickTorrentFile
            )
        }
    }
}

@Composable
private fun TvUploadingTorrentState(uploadingFileName: String?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AvalonCircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color = AvalonTheme.colors.primary
        )
        AvalonText(
            text = stringResource(Res.string.details_sources_torrent_processing),
            color = Color.White,
            style = AvalonTheme.typography.uiLabel,
            fontWeight = FontWeight.Bold
        )
        uploadingFileName?.let { name ->
            AvalonText(
                text = name,
                color = AvalonTheme.colors.primary,
                style = AvalonTheme.typography.metadata,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        AvalonText(
            text = stringResource(Res.string.details_sources_torrent_analyzing),
            color = Color.White.copy(alpha = 0.5f),
            style = AvalonTheme.typography.microCaption,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TvPickTorrentState(
    uploadErrorMessage: String?,
    onPickTorrentFile: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TvPickTorrentIconBadge()
        AvalonText(
            text = stringResource(Res.string.details_sources_upload_torrent_title),
            color = Color.White,
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Bold
        )
        AvalonText(
            text = stringResource(Res.string.details_sources_upload_torrent_desc),
            color = Color.White.copy(alpha = 0.5f),
            style = AvalonTheme.typography.microCaption
        )
        uploadErrorMessage?.let { err ->
            AvalonText(
                text = err,
                color = AvalonTheme.colors.error,
                style = AvalonTheme.typography.microCaption,
                textAlign = TextAlign.Center
            )
        }
        TvPickTorrentActionButton(onPickTorrentFile = onPickTorrentFile)
    }
}

@Composable
private fun TvPickTorrentIconBadge() {
    Box(
        modifier = Modifier
            .size(64.dp)
            .background(AvalonTheme.colors.primary.copy(alpha = 0.1f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            Lucide.FileUp,
            contentDescription = null,
            tint = AvalonTheme.colors.primary,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
private fun TvPickTorrentActionButton(onPickTorrentFile: () -> Unit) {
    Box(
        modifier = Modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.segmentThumb,
                onClick = onPickTorrentFile
            )
            .clip(AvalonTheme.shapes.segmentThumb)
            .background(AvalonTheme.colors.primary)
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.details_sources_select_file),
            color = AvalonTheme.colors.onPrimary,
            fontWeight = FontWeight.Bold,
            style = AvalonTheme.typography.uiLabel
        )
    }
}
