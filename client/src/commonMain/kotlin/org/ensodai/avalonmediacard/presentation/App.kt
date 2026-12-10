package org.ensodai.avalonmediacard.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import org.ensodai.avalonmediacard.core.getUrlQueryParameters
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.UiModeOverride
import org.ensodai.avalonmediacard.designsystem.theme.AvalonDesignSystemTheme
import org.ensodai.avalonmediacard.presentation.locale.setAppLocale
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.DeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.koin.compose.koinInject

@Composable
fun App() {
    val tokenStorage = koinInject<TokenStorage>()
    val appSettingsStorage = koinInject<AppSettingsStorage>()
    val isLoaded by tokenStorage.isLoaded.collectAsState()
    val tokenState by tokenStorage.token.collectAsState()
    val userRoleState by tokenStorage.userRole.collectAsState()
    val currentLanguage by appSettingsStorage.language.collectAsState(initial = "auto")
    val uiModeOverride by appSettingsStorage.uiModeOverride.collectAsState()
    val finalTarget = resolveFinalTarget(uiModeOverride, LocalDeviceTarget.current)

    LaunchedEffect(Unit) { applyInitialTvMode(appSettingsStorage) }
    LaunchedEffect(currentLanguage) { setAppLocale(currentLanguage) }

    key(currentLanguage) {
        AppRootSurface(isTv = finalTarget.isTv) {
            AppSessionContent(
                isLoaded = isLoaded,
                tokenState = tokenState,
                userRoleState = userRoleState,
                finalTarget = finalTarget,
                tokenStorage = tokenStorage
            )
        }
    }
}

private suspend fun applyInitialTvMode(appSettingsStorage: AppSettingsStorage) {
    val uiMode = getUrlQueryParameters()["ui"]
    if (uiMode.equals("tv", ignoreCase = true) &&
        appSettingsStorage.cachedUiModeOverride == UiModeOverride.AUTO
    ) {
        appSettingsStorage.saveUiModeOverride(UiModeOverride.TV)
    }
}

private fun resolveFinalTarget(
    uiModeOverride: UiModeOverride,
    baseTarget: DeviceTarget
): DeviceTarget = when (uiModeOverride) {
    UiModeOverride.AUTO -> baseTarget
    UiModeOverride.TV ->
        if (baseTarget == DeviceTarget.ANDROID_MOBILE || baseTarget == DeviceTarget.ANDROID_TV) {
            DeviceTarget.ANDROID_TV
        } else {
            DeviceTarget.TV_WEB
        }
    UiModeOverride.PC -> DeviceTarget.DESKTOP_WEB
}

@Composable
private fun AppRootSurface(isTv: Boolean, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    color = Color.Transparent,
                    size = this.size,
                    blendMode = BlendMode.Clear
                )
            }
    ) {
        AvalonDesignSystemTheme(isTv = isTv, content = content)
    }
}
