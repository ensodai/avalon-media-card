package org.ensodai.avalonmediacard.core

actual fun createPlatformUpdateManager(): AppUpdateManager = NoOpAppUpdateManager()
