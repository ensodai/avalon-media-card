package org.ensodai.avalonmediacard.presentation.ambient

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget

@Composable
fun AmbientScreenAnchor(imageUrl: String?) {
    val controller = LocalAmbientController.current ?: return
    val owner = remember { Any() }

    LaunchedEffect(controller, imageUrl) {
        controller.setScreenAnchor(owner, imageUrl)
    }

    DisposableEffect(controller) {
        onDispose {
            controller.clearScreenAnchor(owner)
        }
    }
}

@Composable
fun AmbientTvFocusSource(imageUrl: String?, isFocused: Boolean) {
    val controller = LocalAmbientController.current ?: return
    val isTv = LocalDeviceTarget.current.isTv
    val isEnabled = isTv && LocalAmbientFocusOverrideEnabled.current
    val owner = remember { Any() }

    LaunchedEffect(controller, isEnabled, isFocused, imageUrl) {
        if (isEnabled && isFocused && !imageUrl.isNullOrBlank()) {
            controller.setFocusOverride(owner, imageUrl)
        } else {
            controller.clearFocusOverride(owner)
        }
    }

    DisposableEffect(controller) {
        onDispose {
            controller.clearFocusOverride(owner)
        }
    }
}
