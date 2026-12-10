package org.ensodai.avalonmediacard.di

import io.ktor.server.application.*
import org.koin.ktor.plugin.Koin
import org.koin.ktor.plugin.KoinIsolated


fun Application.koinPlugin(isolated: Boolean = false) {
    if (isolated) {
        install(KoinIsolated) {
            modules(
                AppKoinModule().module()
            )
        }
    } else {
        install(Koin) {
            modules(
                AppKoinModule().module()
            )
        }
    }
}
