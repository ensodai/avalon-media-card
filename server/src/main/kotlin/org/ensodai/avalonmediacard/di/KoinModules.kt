package org.ensodai.avalonmediacard.di

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import okhttp3.ConnectionPool
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.KoinApplication
import org.koin.core.annotation.Module
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

private const val DEFAULT_HTTP_TIMEOUT_MS = 120_000L
private const val DEFAULT_CONNECT_TIMEOUT_MS = 30_000L
private const val PROXY_MAX_IDLE_CONNECTIONS = 200
private const val PROXY_KEEP_ALIVE_MINUTES = 5L
private const val PROXY_SOCKET_TIMEOUT_MS = 60_000L
private const val PROXY_CONNECT_TIMEOUT_MS = 15_000L

@Module
@ComponentScan("org.ensodai.avalonmediacard")
class AppKoinModule {

    @Single
    fun clock(): Clock = Clock.System

    @Single
    fun httpClient(): HttpClient = HttpClient(OkHttp) {
        install(HttpCache)
        install(HttpTimeout) {
            requestTimeoutMillis = DEFAULT_HTTP_TIMEOUT_MS
            connectTimeoutMillis = DEFAULT_CONNECT_TIMEOUT_MS
            socketTimeoutMillis = DEFAULT_HTTP_TIMEOUT_MS
        }
        install(ContentNegotiation) {
            json(ExternalApiJson)
        }
    }

    @Single
    @Named("safeProxyHttpClient")
    fun safeProxyHttpClient(): HttpClient = HttpClient(OkHttp) {
        engine {
            config {
                followRedirects(false)
                followSslRedirects(false)
                connectionPool(
                    ConnectionPool(PROXY_MAX_IDLE_CONNECTIONS, PROXY_KEEP_ALIVE_MINUTES, TimeUnit.MINUTES)
                )
            }
        }
        followRedirects = false
        install(HttpTimeout) {
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            socketTimeoutMillis = PROXY_SOCKET_TIMEOUT_MS
            connectTimeoutMillis = PROXY_CONNECT_TIMEOUT_MS
        }
    }
}

@KoinApplication(modules = [AppKoinModule::class])
object KtorKoinAppConfig
