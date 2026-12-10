package org.ensodai.avalonmediacard.presentation.screens.settings.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.settings_language_as_in_app
import avalonmediacard.client.generated.resources.settings_language_auto
import avalonmediacard.client.generated.resources.settings_language_en
import avalonmediacard.client.generated.resources.settings_language_original
import avalonmediacard.client.generated.resources.settings_language_ru
import avalonmediacard.client.generated.resources.settings_ui_mode_auto
import avalonmediacard.client.generated.resources.settings_ui_mode_pc
import avalonmediacard.client.generated.resources.settings_ui_mode_tv
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.Zap
import org.ensodai.avalonmediacard.data.AppLocales
import org.ensodai.avalonmediacard.data.LanguageDescriptor
import org.ensodai.avalonmediacard.data.UiModeOverride
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerScreen
import org.jetbrains.compose.resources.stringResource

@Composable
fun getSettingsLanguageLabel(code: String, isMediaOption: Boolean = false): String {
    return when (code) {
        "auto" -> {
            val res = if (isMediaOption) {
                Res.string.settings_language_as_in_app
            } else {
                Res.string.settings_language_auto
            }
            stringResource(res)
        }
        "original" -> stringResource(Res.string.settings_language_original)
        "ru" -> stringResource(Res.string.settings_language_ru)
        "en" -> stringResource(Res.string.settings_language_en)
        else -> AppLocales.supported.firstOrNull { it.code == code }?.displayName ?: code
    }
}

/**
 * Экран выбора языка в правой ТВ-шторке.
 */
class SettingsLanguageDrawerScreen(
    override val key: String,
    override val title: String,
    override val icon: ImageVector = Lucide.Languages,
    override val callerFocusRequester: FocusRequester? = null,
    private val options: List<LanguageDescriptor>,
    private val selectedCode: String,
    private val isMediaOption: Boolean = false,
    private val onSelected: (String) -> Unit
) : TvDrawerScreen {

    @Composable
    override fun Content(navigator: TvDrawerNavigator) {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(options, key = { it.code }) { lang ->
                val iconVector = when (lang.code) {
                    "auto" -> Lucide.Globe
                    "original" -> Lucide.Film
                    else -> Lucide.Languages
                }
                AvalonTvDrawerItem(
                    title = getSettingsLanguageLabel(lang.code, isMediaOption = isMediaOption),
                    icon = iconVector,
                    isSelected = selectedCode == lang.code,
                    onClick = {
                        onSelected(lang.code)
                        navigator.clear()
                    }
                )
            }
        }
    }
}

/**
 * Экран выбора режима интерфейса в правой ТВ-шторке.
 */
class SettingsUiModeDrawerScreen(
    override val title: String,
    override val callerFocusRequester: FocusRequester? = null,
    private val currentMode: UiModeOverride,
    private val onSelected: (UiModeOverride) -> Unit
) : TvDrawerScreen {
    override val key: String = "settings_ui_mode"
    override val icon: ImageVector = Lucide.Monitor

    @Composable
    override fun Content(navigator: TvDrawerNavigator) {
        val options = listOf(
            Triple(UiModeOverride.AUTO, Res.string.settings_ui_mode_auto, Lucide.Zap),
            Triple(UiModeOverride.TV, Res.string.settings_ui_mode_tv, Lucide.Tv),
            Triple(UiModeOverride.PC, Res.string.settings_ui_mode_pc, Lucide.Monitor)
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(options, key = { it.first.name }) { (mode, titleRes, itemIcon) ->
                AvalonTvDrawerItem(
                    title = stringResource(titleRes),
                    icon = itemIcon,
                    isSelected = currentMode == mode,
                    onClick = {
                        onSelected(mode)
                        navigator.clear()
                    }
                )
            }
        }
    }
}
