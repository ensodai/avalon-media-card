package org.ensodai.avalonmediacard.presentation.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Clapperboard
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonDesignSystemTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.DeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.player.component.UnifiedVideoPlayer
import org.ensodai.avalonmediacard.presentation.screens.player.component.tv.TvPlayerLayout

private const val SURFACE_COLOR_TOP = 0xFF1E293B
private const val SURFACE_COLOR_MID = 0xFF0F172A
private const val SURFACE_COLOR_BOTTOM = 0xFF020617
private const val MOCK_MOVIE_TIME = 2840.0
private const val MOCK_MOVIE_DURATION = 9960.0
private const val MOCK_SERIES_TIME = 1420.0
private const val MOCK_SERIES_DURATION = 2880.0

/**
 * Заглушка видеоповерхности с красивым фоном для реалистичного превью.
 */
@Composable
fun MockVideoSurface(
    title: String = "Avalon Cinema Preview",
    subtitle: String = "4K HDR • Dolby Vision • 60 FPS",
    modifier: Modifier = Modifier
) {
    val bgBrush = Brush.radialGradient(
        colors = listOf(Color(SURFACE_COLOR_TOP), Color(SURFACE_COLOR_MID), Color(SURFACE_COLOR_BOTTOM))
    )
    Box(
        modifier = modifier.fillMaxSize().background(brush = bgBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AvalonIcon(
                imageVector = Lucide.Clapperboard,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.15f),
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            AvalonText(
                text = title,
                color = Color.White.copy(alpha = 0.35f),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            MockVideoSurfaceBadge(subtitle = subtitle)
        }
    }
}

@Composable
private fun MockVideoSurfaceBadge(subtitle: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        AvalonText(
            text = subtitle,
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp
        )
    }
}

/**
 * Базовая обертка темы и провайдеров для превью плеера.
 */
@Composable
fun PlayerPreviewTheme(
    deviceTarget: DeviceTarget = DeviceTarget.ANDROID_TV,
    content: @Composable () -> Unit
) {
    val drawerState = remember { TvDrawerNavigator() }

    AvalonDesignSystemTheme(isTv = deviceTarget.isTv) {
        CompositionLocalProvider(
            LocalDeviceTarget provides deviceTarget,
            LocalTvDrawerNavigator provides drawerState
        ) {
            content()
        }
    }
}

/**
 * Превью мобильного плеера в портретной ориентации (Смартфон: Фильм).
 */
@Preview(name = "Mobile Portrait - Movie", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun MobilePortraitMoviePreview() {
    val state = remember { createMockMoviePlayerState() }
    val controller = remember {
        MockPlaybackController(initialTime = MOCK_MOVIE_TIME, initialDuration = MOCK_MOVIE_DURATION)
    }
    val actions = remember { createMockPlayerActions() }

    PlayerPreviewTheme(deviceTarget = DeviceTarget.ANDROID_MOBILE) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            UnifiedVideoPlayer(
                state = state,
                actions = actions,
                controller = controller,
                videoSurface = {
                    MockVideoSurface(
                        title = state.title,
                        subtitle = "1080p Mobile Stream"
                    )
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Превью мобильного плеера в портретной ориентации (Смартфон: Сериал с полкой серий).
 */
@Preview(name = "Mobile Portrait - Series", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun MobilePortraitSeriesPreview() {
    val state = remember { createMockSeriesPlayerState() }
    val controller = remember {
        MockPlaybackController(initialTime = MOCK_SERIES_TIME, initialDuration = MOCK_SERIES_DURATION)
    }
    val actions = remember { createMockPlayerActions() }

    PlayerPreviewTheme(deviceTarget = DeviceTarget.ANDROID_MOBILE) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            UnifiedVideoPlayer(
                state = state,
                actions = actions,
                controller = controller,
                videoSurface = {
                    MockVideoSurface(
                        title = state.displayTitleData.topText,
                        subtitle = state.displayTitleData.bottomText
                    )
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Превью ТВ-плеера в ландшафтном режиме (1280x720 / 16:9).
 */
@Preview(name = "TV Landscape - Movie", widthDp = 1280, heightDp = 720, showBackground = true)
@Composable
fun TvPlayerLandscapeMoviePreview() {
    val state = remember { createMockMoviePlayerState() }
    val controller = remember {
        MockPlaybackController(initialTime = MOCK_MOVIE_TIME, initialDuration = MOCK_MOVIE_DURATION)
    }
    val actions = remember { createMockPlayerActions() }

    PlayerPreviewTheme(deviceTarget = DeviceTarget.ANDROID_TV) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            TvPlayerLayout(
                state = state,
                actions = actions,
                controller = controller,
                videoSurface = {
                    MockVideoSurface(
                        title = state.title,
                        subtitle = "4K IMAX Enhanced • Dolby Atmos"
                    )
                }
            )
        }
    }
}

/**
 * Превью ТВ-плеера в ландшафтном режиме (Сериал с полкой серий).
 */
@Preview(name = "TV Landscape - Series (Shelf)", widthDp = 1280, heightDp = 720, showBackground = true)
@Composable
fun TvPlayerLandscapeSeriesPreview() {
    val state = remember { createMockSeriesPlayerState() }
    val controller = remember {
        MockPlaybackController(initialTime = MOCK_SERIES_TIME, initialDuration = MOCK_SERIES_DURATION)
    }
    val actions = remember { createMockPlayerActions() }

    PlayerPreviewTheme(deviceTarget = DeviceTarget.ANDROID_TV) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            TvPlayerLayout(
                state = state,
                actions = actions,
                controller = controller,
                videoSurface = {
                    MockVideoSurface(
                        title = state.displayTitleData.topText,
                        subtitle = state.displayTitleData.bottomText
                    )
                }
            )
        }
    }
}

/**
 * Превью единого плеера для Desktop / Web (1440x900).
 */
@Preview(name = "Desktop/Web Landscape", widthDp = 1440, heightDp = 900, showBackground = true)
@Composable
fun DesktopPlayerPreview() {
    val state = remember { createMockSeriesPlayerState() }
    val controller = remember {
        MockPlaybackController(initialTime = MOCK_SERIES_TIME, initialDuration = MOCK_SERIES_DURATION)
    }
    val actions = remember { createMockPlayerActions() }

    PlayerPreviewTheme(deviceTarget = DeviceTarget.DESKTOP_WEB) {
        UnifiedVideoPlayer(
            state = state,
            actions = actions,
            controller = controller,
            videoSurface = {
                MockVideoSurface(
                    title = state.displayTitleData.topText,
                    subtitle = state.displayTitleData.bottomText
                )
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
