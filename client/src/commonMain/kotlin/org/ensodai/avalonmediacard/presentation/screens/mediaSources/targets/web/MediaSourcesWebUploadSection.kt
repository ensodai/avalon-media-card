package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.web

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_sources_select_file
import avalonmediacard.client.generated.resources.details_sources_torrent_analyzing
import avalonmediacard.client.generated.resources.details_sources_torrent_processing
import avalonmediacard.client.generated.resources.details_sources_upload_torrent_desc
import avalonmediacard.client.generated.resources.details_sources_upload_torrent_title
import com.composables.icons.lucide.FileUp
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WebAddTorrentSection(
    state: MediaSourcesViewState,
    horizontalPadding: Dp,
    onPickTorrentFile: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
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
            WebUploadingTorrentState(uploadingFileName = state.uploadingFileName)
        } else {
            WebPickTorrentState(
                uploadErrorMessage = state.uploadErrorMessage,
                onPickTorrentFile = onPickTorrentFile
            )
        }
    }
}

@Composable
private fun WebUploadingTorrentState(uploadingFileName: String?) {
    val colors = AvalonTheme.colors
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
        uploadingFileName?.let { fname ->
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
}

@Composable
private fun WebPickTorrentState(
    uploadErrorMessage: String?,
    onPickTorrentFile: () -> Unit
) {
    val colors = AvalonTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        WebPickTorrentBadge()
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
        uploadErrorMessage?.let { err ->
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
            onClick = onPickTorrentFile
        )
    }
}

@Composable
private fun WebPickTorrentBadge() {
    val colors = AvalonTheme.colors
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
}
