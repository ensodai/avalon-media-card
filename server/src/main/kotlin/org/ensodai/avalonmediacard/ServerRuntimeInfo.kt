package org.ensodai.avalonmediacard

import kotlin.time.Clock
import kotlin.time.Instant
import org.ensodai.avalonmediacard.contract.version.CoreVersion


object ServerRuntimeInfo {
    val startTime: Instant = Clock.System.now()

    val serverVersion: String by lazy {
        ServerRuntimeInfo::class.java.`package`?.implementationVersion
            ?: System.getProperty("app.version")
            ?: CoreVersion.VERSION
    }

    fun getUptimeSeconds(): Long {
        return (Clock.System.now() - startTime).inWholeSeconds
    }
}
