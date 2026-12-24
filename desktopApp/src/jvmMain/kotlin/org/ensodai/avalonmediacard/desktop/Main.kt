package org.ensodai.avalonmediacard.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.ensodai.avalonmediacard.desktop.di.DesktopKoinAppConfig
import org.ensodai.avalonmediacard.presentation.App
import org.koin.plugin.module.dsl.startKoin

fun main() = application {
    startKoin<DesktopKoinAppConfig> {}

    val windowState = rememberWindowState(
        width = 1280.dp,
        height = 800.dp
    )
    val iconPainter = remember {
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icons/icon.png")
            ?: throw MissingDesktopResourceException("Missing desktop icon resource: icons/icon.png")
        BitmapPainter(stream.use { it.readBytes().decodeToImageBitmap() })
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "Avalon Media Card",
        state = windowState,
        icon = iconPainter
    ) {
        App()
    }
}
