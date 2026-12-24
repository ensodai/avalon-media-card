package org.ensodai.avalonmediacard.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.settings_subtitle
import avalonmediacard.client.generated.resources.settings_title
import org.ensodai.avalonmediacard.core.AppVersion
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.settings.components.MediaFocusRequesters
import org.ensodai.avalonmediacard.presentation.screens.settings.components.SettingsGeneralCard
import org.ensodai.avalonmediacard.presentation.screens.settings.components.SettingsMediaCard
import org.ensodai.avalonmediacard.presentation.screens.settings.components.SettingsTmdbCard
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val VERSION_ALPHA = 0.5f

private data class SettingsFocusRequesters(
    val appLanguage: FocusRequester,
    val uiMode: FocusRequester,
    val media: MediaFocusRequesters,
    val tmdbToken: FocusRequester,
    val saveButton: FocusRequester
)

@Composable
private fun rememberSettingsFocusRequesters(): SettingsFocusRequesters = remember {
    SettingsFocusRequesters(
        appLanguage = FocusRequester(),
        uiMode = FocusRequester(),
        media = MediaFocusRequesters(
            posterLanguage = FocusRequester(),
            titleMode = FocusRequester(),
            overviewLanguage = FocusRequester()
        ),
        tmdbToken = FocusRequester(),
        saveButton = FocusRequester()
    )
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = koinInject()
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions
    val focusRequesters = rememberSettingsFocusRequesters()

    LaunchedEffect(Unit) {
        focusRequesters.appLanguage.safeRequestFocus().let { }
    }

    Box(modifier = Modifier.fillMaxSize().background(AvalonTheme.colors.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SettingsHeader()
                SettingsGeneralCard(state, actions, focusRequesters.appLanguage, focusRequesters.uiMode)
                SettingsMediaCard(state, actions, focusRequesters.media)
                SettingsTmdbCard(state, actions, focusRequesters.tmdbToken, focusRequesters.saveButton)
                SettingsVersionFooter(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun SettingsHeader() {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        AvalonText(
            text = stringResource(Res.string.settings_title),
            style = AvalonTheme.typography.pageTitle,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        AvalonText(
            text = stringResource(Res.string.settings_subtitle),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsVersionFooter(modifier: Modifier = Modifier) {
    Spacer(modifier = Modifier.height(8.dp))
    AvalonText(
        text = "Avalon Media Card v${AppVersion.displayVersion}",
        style = AvalonTheme.typography.microCaption,
        fontWeight = FontWeight.Normal,
        color = AvalonTheme.colors.onSurfaceVariant.copy(alpha = VERSION_ALPHA),
        modifier = modifier
    )
}
