package org.ensodai.avalonmediacard.presentation.screens.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_integrations_configured
import avalonmediacard.client.generated.resources.admin_integrations_not_set
import avalonmediacard.client.generated.resources.settings_btn_save
import avalonmediacard.client.generated.resources.settings_language
import avalonmediacard.client.generated.resources.settings_overview_language
import avalonmediacard.client.generated.resources.settings_poster_language
import avalonmediacard.client.generated.resources.settings_section_general
import avalonmediacard.client.generated.resources.settings_section_media
import avalonmediacard.client.generated.resources.settings_title_mode
import avalonmediacard.client.generated.resources.settings_tmdb_token_description
import avalonmediacard.client.generated.resources.settings_tmdb_token_placeholder
import avalonmediacard.client.generated.resources.settings_tmdb_token_title
import avalonmediacard.client.generated.resources.settings_ui_mode
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Key
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.data.AppLocales
import org.ensodai.avalonmediacard.data.LanguageDescriptor
import org.ensodai.avalonmediacard.data.UiModeOverride
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.settings.action.SettingsActions
import org.ensodai.avalonmediacard.presentation.screens.settings.viewState.SettingsViewState
import org.jetbrains.compose.resources.stringResource

private const val CONFIGURED_GREEN_HEX = 0xFF10B981
private const val CARD_BG_ALPHA = 0.2f
private const val CARD_BORDER_ALPHA = 0.3f
private const val BADGE_BG_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.4f
private const val UNCONFIGURED_BG_ALPHA = 0.5f

internal data class MediaFocusRequesters(
    val posterLanguage: FocusRequester,
    val titleMode: FocusRequester,
    val overviewLanguage: FocusRequester
)

@Composable
internal fun SettingsGeneralCard(
    state: SettingsViewState,
    actions: SettingsActions,
    appLanguageFocusRequester: FocusRequester,
    uiModeFocusRequester: FocusRequester
) {
    SettingsCardContainer {
        SettingsSectionHeader(Lucide.Settings, stringResource(Res.string.settings_section_general))
        SettingsLanguageSelectorRow(
            config = LanguageSelectorConfig(
                key = "settings_app_language",
                title = stringResource(Res.string.settings_language),
                displayValue = getSettingsLanguageLabel(state.uiLocale, isMediaOption = false),
                icon = Lucide.Languages,
                options = AppLocales.supported,
                selectedCode = state.uiLocale,
                isMediaOption = false,
                onSelected = actions.onLanguageSelected
            ),
            focusRequester = appLanguageFocusRequester
        )
        SettingsUiModeBlock(state.uiModeOverride, actions.onUiModeSelected, uiModeFocusRequester)
    }
}

@Composable
private fun SettingsUiModeBlock(
    currentMode: UiModeOverride,
    onSelect: (UiModeOverride) -> Unit,
    focusRequester: FocusRequester
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AvalonText(
            text = stringResource(Res.string.settings_ui_mode),
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Medium,
            color = AvalonTheme.colors.onSurface
        )
        UiModeSegmentedSelector(currentMode = currentMode, onSelect = onSelect, focusRequester = focusRequester)
    }
}

private data class MediaLanguageOptionSets(
    val poster: List<LanguageDescriptor>,
    val title: List<LanguageDescriptor>,
    val overview: List<LanguageDescriptor>
)

@Composable
private fun rememberMediaLanguageOptionSets(): MediaLanguageOptionSets = remember {
    val base = AppLocales.supported.filter { it.code != "auto" }
    val autoItem = LanguageDescriptor("auto", "As in app", "Auto")
    MediaLanguageOptionSets(
        poster = listOf(autoItem, LanguageDescriptor("original", "Original / Textless", "Original")) + base,
        title = listOf(autoItem, LanguageDescriptor("original", "Original", "Original")) + base,
        overview = listOf(autoItem) + base
    )
}

@Composable
internal fun SettingsMediaCard(
    state: SettingsViewState,
    actions: SettingsActions,
    focusRequesters: MediaFocusRequesters
) {
    val options = rememberMediaLanguageOptionSets()
    val titleSelected = state.titleLanguage
        ?: if (state.titleMode == TitleDisplayMode.ORIGINAL) "original" else "auto"
    SettingsCardContainer {
        SettingsSectionHeader(Lucide.Globe, stringResource(Res.string.settings_section_media))
        SettingsMediaRow(
            key = "settings_poster_language",
            title = stringResource(Res.string.settings_poster_language),
            icon = Lucide.Image,
            options = options.poster,
            selectedCode = state.posterLanguage ?: "auto",
            focusRequester = focusRequesters.posterLanguage,
            onSelected = actions.onPosterLanguageSelected
        )
        SettingsMediaRow(
            key = "settings_title_mode",
            title = stringResource(Res.string.settings_title_mode),
            icon = Lucide.Film,
            options = options.title,
            selectedCode = titleSelected,
            focusRequester = focusRequesters.titleMode,
            onSelected = actions.onTitleLanguageSelected
        )
        SettingsMediaRow(
            key = "settings_overview_language",
            title = stringResource(Res.string.settings_overview_language),
            icon = Lucide.BookOpen,
            options = options.overview,
            selectedCode = state.overviewLanguage ?: "auto",
            focusRequester = focusRequesters.overviewLanguage,
            onSelected = actions.onOverviewLanguageSelected
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SettingsMediaRow(
    key: String,
    title: String,
    icon: ImageVector,
    options: List<LanguageDescriptor>,
    selectedCode: String,
    focusRequester: FocusRequester,
    onSelected: (String?) -> Unit
) {
    SettingsLanguageSelectorRow(
        config = LanguageSelectorConfig(
            key = key,
            title = title,
            displayValue = getSettingsLanguageLabel(selectedCode, isMediaOption = true),
            icon = icon,
            options = options,
            selectedCode = selectedCode,
            isMediaOption = true,
            onSelected = { code -> onSelected(if (code == "auto") null else code) }
        ),
        focusRequester = focusRequester
    )
}

@Composable
internal fun SettingsTmdbCard(
    state: SettingsViewState,
    actions: SettingsActions,
    tmdbTokenFocusRequester: FocusRequester,
    saveButtonFocusRequester: FocusRequester
) {
    SettingsCardContainer {
        SettingsTmdbHeader(isConfigured = !state.tmdbReadToken.isNullOrBlank())
        AvalonText(
            text = stringResource(Res.string.settings_tmdb_token_description),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.onSurfaceVariant
        )
        AvalonTextField(
            value = state.tmdbReadToken.orEmpty(),
            onValueChange = { actions.onTmdbTokenChanged(it.ifBlank { null }) },
            placeholder = stringResource(Res.string.settings_tmdb_token_placeholder),
            leadingIcon = {
                AvalonIcon(
                    imageVector = Lucide.Key,
                    contentDescription = null,
                    tint = AvalonTheme.colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            focusRequester = tmdbTokenFocusRequester,
            modifier = Modifier.fillMaxWidth()
        )
        SettingsTmdbFooter(state, actions.onSaveClicked, saveButtonFocusRequester)
    }
}

@Composable
private fun SettingsTmdbFooter(
    state: SettingsViewState,
    onSaveClick: () -> Unit,
    saveButtonFocusRequester: FocusRequester
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        AvalonButton(
            text = stringResource(Res.string.settings_btn_save),
            onClick = onSaveClick,
            variant = AvalonButtonVariant.Primary,
            isLoading = state.isLoading,
            modifier = Modifier.focusRequester(saveButtonFocusRequester)
        )
    }
    state.error?.let {
        AvalonText(text = it, color = AvalonTheme.colors.error, style = AvalonTheme.typography.metadata)
    }
    state.successMessage?.let {
        AvalonText(text = it, color = Color(CONFIGURED_GREEN_HEX), style = AvalonTheme.typography.metadata)
    }
}

@Composable
private fun SettingsTmdbHeader(isConfigured: Boolean) {
    val greenColor = Color(CONFIGURED_GREEN_HEX)
    val badgeBg = if (isConfigured) {
        greenColor.copy(alpha = BADGE_BG_ALPHA)
    } else {
        AvalonTheme.colors.surfaceVariant.copy(alpha = UNCONFIGURED_BG_ALPHA)
    }
    val badgeBorder = if (isConfigured) {
        greenColor.copy(alpha = BADGE_BORDER_ALPHA)
    } else {
        AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA)
    }
    val labelRes = if (isConfigured) Res.string.admin_integrations_configured else Res.string.admin_integrations_not_set
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsSectionHeader(icon = Lucide.Key, title = stringResource(Res.string.settings_tmdb_token_title))
        Box(
            modifier = Modifier
                .clip(AvalonTheme.shapes.micro)
                .background(badgeBg)
                .border(1.dp, badgeBorder, AvalonTheme.shapes.micro)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            AvalonText(
                text = stringResource(labelRes),
                style = AvalonTheme.typography.microCaption,
                fontWeight = FontWeight.SemiBold,
                color = if (isConfigured) greenColor else AvalonTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsCardContainer(content: @Composable ColumnScope.() -> Unit) {
    val shape = AvalonTheme.shapes.container
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = CARD_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = CARD_BORDER_ALPHA), shape)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
private fun SettingsSectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = AvalonTheme.colors.primary,
            modifier = Modifier.size(24.dp)
        )
        AvalonText(
            text = title,
            style = AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onSurface
        )
    }
}
