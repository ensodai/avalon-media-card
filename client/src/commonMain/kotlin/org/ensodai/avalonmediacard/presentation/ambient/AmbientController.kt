package org.ensodai.avalonmediacard.presentation.ambient

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

sealed interface AmbientSource {
    data object None : AmbientSource
    data class ImageUrl(val url: String) : AmbientSource
}

@Stable
class AmbientController {
    private var screenAnchorOwner: Any? = null
    private var focusOverrideOwner: Any? = null

    var screenAnchor: AmbientSource by mutableStateOf(AmbientSource.None)
        private set

    var focusOverride: AmbientSource by mutableStateOf(AmbientSource.None)
        private set

    fun setScreenAnchor(owner: Any, url: String?) {
        val normalized = url?.trim().orEmpty()
        if (normalized.isEmpty()) {
            clearScreenAnchor(owner)
            return
        }
        screenAnchorOwner = owner
        screenAnchor = AmbientSource.ImageUrl(normalized)
    }

    fun clearScreenAnchor(owner: Any) {
        if (screenAnchorOwner === owner) {
            screenAnchorOwner = null
            screenAnchor = AmbientSource.None
        }
    }

    fun setFocusOverride(owner: Any, url: String?) {
        val normalized = url?.trim().orEmpty()
        if (normalized.isEmpty()) {
            clearFocusOverride(owner)
            return
        }
        focusOverrideOwner = owner
        focusOverride = AmbientSource.ImageUrl(normalized)
    }

    fun clearFocusOverride(owner: Any) {
        if (focusOverrideOwner === owner) {
            focusOverrideOwner = null
            focusOverride = AmbientSource.None
        }
    }

    fun effectiveSource(isTv: Boolean): AmbientSource =
        if (isTv && focusOverride !is AmbientSource.None) focusOverride else screenAnchor

    fun isUsingFocusOverride(isTv: Boolean): Boolean =
        isTv && focusOverride !is AmbientSource.None
}

val LocalAmbientController = compositionLocalOf<AmbientController?> { null }
val LocalAmbientFocusOverrideEnabled = compositionLocalOf { true }
