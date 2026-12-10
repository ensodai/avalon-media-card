package org.ensodai.avalonmediacard.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface AppUpdateManager {
    val isUpdateAvailable: StateFlow<Boolean>
    val newVersionName: StateFlow<String?>
    fun checkForUpdates()
    fun applyUpdate()
    fun dismissUpdate()
}

internal class NoOpAppUpdateManager : AppUpdateManager {
    override val isUpdateAvailable: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val newVersionName: StateFlow<String?> = MutableStateFlow<String?>(null).asStateFlow()
    override fun checkForUpdates() = Unit
    override fun applyUpdate() = Unit
    override fun dismissUpdate() = Unit
}

expect fun createPlatformUpdateManager(): AppUpdateManager
