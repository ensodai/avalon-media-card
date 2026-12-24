package org.ensodai.avalonmediacard.presentation.screens.mediaSources.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.details_inspector_episode
import avalonmediacard.client.generated.resources.details_inspector_not_video
import avalonmediacard.client.generated.resources.details_inspector_save
import avalonmediacard.client.generated.resources.details_inspector_saved
import avalonmediacard.client.generated.resources.details_inspector_season
import avalonmediacard.client.generated.resources.details_inspector_subtitle
import avalonmediacard.client.generated.resources.details_inspector_title
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.TorrentFileItem
import org.ensodai.avalonmediacard.contract.slot.withParameter
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.ButtonDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSyncedTextFieldState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.jetbrains.compose.resources.stringResource

private const val INSPECTOR_BG_HEX = 0xFF1E1E2E
private const val INSPECTOR_INFO_TINT_HEX = 0xFFFFB300
private const val INSPECTOR_SAVED_GREEN_HEX = 0xFF4CAF50

@Composable
fun TorrentInspectorSection(
    component: SlotData.TorrentInspector,
    onAction: (Action) -> Unit,
    isExpanded: Boolean,
    onCloseSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalDeviceTarget.current.isTv
    val containerModifier = if (isTv) {
        modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.background)
            .padding(horizontal = 24.dp, vertical = 24.dp)
    } else {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp)
            .background(Color(INSPECTOR_BG_HEX).copy(alpha = 0.8f), AvalonTheme.shapes.media)
            .padding(16.dp)
    }

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TorrentInspectorHeader(isTv = isTv, onCloseSources = onCloseSources)
        AvalonText(
            text = stringResource(Res.string.details_inspector_subtitle, component.torrentTitle),
            color = Color.White.copy(alpha = 0.7f),
            style = AvalonTheme.typography.uiLabel
        )
        LazyColumn(
            modifier = if (isTv) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(component.files, key = { it.path }) { file ->
                TorrentInspectorFileRow(file = file, onAction = onAction, isTv = isTv)
            }
        }
    }
}

@Composable
private fun TorrentInspectorHeader(
    isTv: Boolean,
    onCloseSources: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvalonIcon(
                Lucide.Info,
                contentDescription = null,
                tint = Color(INSPECTOR_INFO_TINT_HEX),
                modifier = Modifier.size(if (isTv) 28.dp else 22.dp)
            )
            AvalonText(
                text = stringResource(Res.string.details_inspector_title),
                color = Color.White,
                style = AvalonTheme.typography.sectionTitle,
                fontWeight = FontWeight.Bold
            )
        }
        TorrentInspectorCloseButton(isTv = isTv, onCloseSources = onCloseSources)
    }
}

@Composable
private fun TorrentInspectorCloseButton(
    isTv: Boolean,
    onCloseSources: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(if (isTv) 44.dp else 36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIconButton(onClick = onCloseSources) {
            AvalonIcon(
                Lucide.X,
                contentDescription = stringResource(Res.string.common_close),
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TorrentInspectorFileRow(
    file: TorrentFileItem,
    onAction: (Action) -> Unit,
    isTv: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.05f), AvalonTheme.shapes.segmentThumb)
            .padding(if (isTv) 16.dp else 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = file.path.substringAfterLast('/'),
            color = Color.White,
            style = AvalonTheme.typography.metadata,
            modifier = Modifier.weight(1f)
        )
        if (file.isVideo) {
            TorrentVideoMappingControls(file = file, onAction = onAction, isTv = isTv)
        } else {
            AvalonText(
                text = stringResource(Res.string.details_inspector_not_video),
                color = Color.Gray,
                style = AvalonTheme.typography.microCaption
            )
        }
    }
}

@Composable
private fun TorrentVideoMappingControls(
    file: TorrentFileItem,
    onAction: (Action) -> Unit,
    isTv: Boolean
) {
    var season by remember(file) { mutableStateOf(file.mappedSeasons?.firstOrNull()?.toString().orEmpty()) }
    var episode by remember(file) { mutableStateOf(file.mappedEpisodes?.firstOrNull()?.toString().orEmpty()) }
    var isSaved by remember(file) {
        mutableStateOf(file.mappedSeasons != null && file.mappedEpisodes != null)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SmallNumberInput(
            value = season,
            onValueChange = {
                season = it
                isSaved = false
            },
            placeholder = stringResource(Res.string.details_inspector_season),
            isTv = isTv
        )
        SmallNumberInput(
            value = episode,
            onValueChange = {
                episode = it
                isSaved = false
            },
            placeholder = stringResource(Res.string.details_inspector_episode),
            isTv = isTv
        )
        TorrentSaveMappingButton(
            isSaved = isSaved,
            enabled = !isSaved && season.isNotBlank() && episode.isNotBlank(),
            isTv = isTv,
            onClick = {
                val saved = dispatchRemapAction(file, season, episode, onAction)
                if (saved) isSaved = true
            }
        )
    }
}

@Composable
private fun TorrentSaveMappingButton(
    isSaved: Boolean,
    enabled: Boolean,
    isTv: Boolean,
    onClick: () -> Unit
) {
    val labelRes = if (isSaved) Res.string.details_inspector_saved else Res.string.details_inspector_save
    AvalonButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSaved) Color(INSPECTOR_SAVED_GREEN_HEX) else AvalonTheme.colors.primary
        ),
        contentPadding = PaddingValues(
            horizontal = if (isTv) 16.dp else 12.dp,
            vertical = if (isTv) 8.dp else 6.dp
        ),
        modifier = Modifier.height(if (isTv) 40.dp else 32.dp)
    ) {
        AvalonText(
            text = stringResource(labelRes),
            style = AvalonTheme.typography.microCaption
        )
    }
}

private fun dispatchRemapAction(
    file: TorrentFileItem,
    seasonText: String,
    episodeText: String,
    onAction: (Action) -> Unit
): Boolean {
    val seasonNum = seasonText.toIntOrNull()
    val episodeNum = episodeText.toIntOrNull()
    val act = if (seasonNum != null && episodeNum != null) {
        file.remapAction
            ?.withParameter("season", seasonNum)
            ?.withParameter("episode", episodeNum)
    } else {
        null
    }
    return if (act != null) {
        onAction(act)
        true
    } else {
        false
    }
}

@Composable
private fun SmallNumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isTv: Boolean = false
) {
    val textStyle = AvalonTheme.typography.uiLabel
    val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = onValueChange)
    BasicTextField(
        state = textFieldState,
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = InputTransformation {
            if (!asCharSequence().all { it.isDigit() }) {
                revertAllChanges()
            }
        },
        textStyle = textStyle.copy(color = Color.White),
        decorator = TextFieldDecorator { innerTextField ->
            Box(
                modifier = Modifier
                    .width(if (isTv) 72.dp else 60.dp)
                    .background(Color.White.copy(alpha = 0.1f), AvalonTheme.shapes.micro)
                    .padding(horizontal = 8.dp, vertical = if (isTv) 8.dp else 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (textFieldState.text.isEmpty()) {
                    AvalonText(
                        text = placeholder,
                        color = Color.White.copy(alpha = 0.3f),
                        style = textStyle
                    )
                }
                innerTextField()
            }
        }
    )
}
