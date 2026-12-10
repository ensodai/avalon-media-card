package org.ensodai.avalonmediacard

import io.ktor.client.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.http.content.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.compression.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.forwardedheaders.*
import io.ktor.server.plugins.partialcontent.*
import io.ktor.server.request.path
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.util.*
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.rpc.krpc.ktor.server.Krpc
import kotlinx.rpc.krpc.ktor.server.KrpcRoute
import kotlinx.rpc.krpc.ktor.server.rpc
import kotlinx.rpc.krpc.serialization.json.json
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.rpc.ActionRpcService
import org.ensodai.avalonmediacard.contract.rpc.AdminRpcService
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.contract.rpc.PlaybackRpcService
import org.ensodai.avalonmediacard.contract.rpc.SduiRpcService
import org.ensodai.avalonmediacard.contract.rpc.StatsRpcService
import org.ensodai.avalonmediacard.contract.rpc.TelemetryRpcService
import org.ensodai.avalonmediacard.contract.rpc.UserSettingsRpcService
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.database.DatabaseFactory
import org.ensodai.avalonmediacard.di.koinPlugin
import org.ensodai.avalonmediacard.feature.catalog.application.MediaCountryBackfillWorker
import org.ensodai.avalonmediacard.feature.catalog.application.MediaKeywordsEnrichmentWorker
import org.ensodai.avalonmediacard.feature.stats.api.StatsRpcServiceImpl
import org.ensodai.avalonmediacard.feature.sync.application.EpisodeNotificationSyncWorker
import org.ensodai.avalonmediacard.feature.watchparty.api.WatchPartyRpcServiceImpl
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.routes.configureStatusPages
import org.ensodai.avalonmediacard.routes.imageProxyRoutes
import org.ensodai.avalonmediacard.routes.streamProxyRoutes
import org.ensodai.avalonmediacard.rpc.*
import org.ensodai.avalonmediacard.security.RequestOriginResolver
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.security.StreamTokenService
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.ktor.ext.getKoin
import org.koin.ktor.ext.inject


fun main() {
    val port = EnvHelper.getEnv("PORT")?.toIntOrNull() ?: 8080
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

val RpcSessionContextKey = AttributeKey<RpcSessionContext>("RpcSessionContext")

fun KrpcRoute.getOrCreateSessionContext(): RpcSessionContext {
    return call.attributes.computeIfAbsent(RpcSessionContextKey) {
        RpcSessionContext()
    }
}

fun Application.module() = module(isolatedKoin = false)

fun Application.module(isolatedKoin: Boolean) {
    // Инициализация базы данных и запуск Flyway
    DatabaseFactory.init()

    // Инициализация Koin
    koinPlugin(isolated = isolatedKoin)

    val userRepository by inject<UserRepository>()
    val systemSettingsRepository by inject<SystemSettingsRepository>()
    val pluginManager by inject<PluginManager>()
    val keywordsWorker by inject<MediaKeywordsEnrichmentWorker>()
    val countryBackfillWorker by inject<MediaCountryBackfillWorker>()
    val episodeNotificationSyncWorker by inject<EpisodeNotificationSyncWorker>()
    val streamTokenService by inject<StreamTokenService>()
    val safeProxyHttpClient by inject<HttpClient>(named("safeProxyHttpClient"))
    val watchRoomSessionManager by inject<WatchRoomSessionManager>()
    val backgroundWorkerSupervisor by inject<BackgroundWorkerSupervisor>()

    monitor.subscribe(ApplicationStopping) {
        log.info("Application stopping: stopping workers and flushing active watch rooms...")
        keywordsWorker.stop()
        countryBackfillWorker.stop()
        episodeNotificationSyncWorker.stop()
        runBlocking {
            try {
                watchRoomSessionManager.flushAllSessions()
            } catch (e: Exception) {
                log.error("Failed to flush watch rooms on shutdown: ${e.message}", e)
            }
            backgroundWorkerSupervisor.shutdownAndDrain()
        }
    }

    val adminUsername = EnvHelper.getEnv("ADMIN_USERNAME") ?: "admin"
    val adminPassword = EnvHelper.getEnv("ADMIN_PASSWORD") ?: "admin"
    if (adminUsername.isNotBlank() && adminPassword.isNotBlank()) {
        runBlocking {
            try {
                userRepository.createAdminIfNotExists(adminUsername, adminPassword)
            } catch (e: Exception) {
                log.error("Не удалось инициализировать администратора: ${e.message}", e)
            }
        }
    }

    // Настройка CORS
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.Range)
        allowHeader(HttpHeaders.IfRange)
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Head)
        exposeHeader(HttpHeaders.ContentRange)
        exposeHeader(HttpHeaders.AcceptRanges)
        exposeHeader(HttpHeaders.ContentLength)
        maxAgeInSeconds = 86400 // Кеш preflight на 24ч, чтобы не слать OPTIONS на каждый чанк
    }

    // Поддержка проксирования (Nginx, Caddy, Cloudflare)
    install(ForwardedHeaders)
    install(XForwardedHeaders)

    // Сжатие статики (Wasm, JS, JSON)
    install(Compression) {
        gzip {
            priority = 1.0
        }
        deflate {
            priority = 10.0
            minimumSize(1024)
        }
    }

    // Поддержка Range Requests (HTTP 206 Partial Content)
    install(PartialContent)
    configureStatusPages()

    install(WebSockets) {
        pingPeriodMillis = 10_000L
        timeoutMillis = 20_000L
        maxFrameSize = Long.MAX_VALUE
        masking = false
    }
    install(Krpc)

    routing {
        imageProxyRoutes(safeProxyHttpClient)
        streamProxyRoutes(streamTokenService, safeProxyHttpClient)

        val webDir = File(EnvHelper.getEnv("WEB_DIR") ?: "web")
        if (webDir.exists() && webDir.isDirectory) {
            staticFiles("/", webDir, index = "index.html") {
                preCompressed(CompressedFileType.GZIP)
                enableAutoHeadResponse()
                contentType { file ->
                    if (file.extension == "wasm") ContentType("application", "wasm") else null
                }
                modify { file, call ->
                    val name = file.name
                    when {
                        name == "index.html" -> {
                            call.response.headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
                            call.response.headers.append(HttpHeaders.Vary, "Accept-Encoding")
                            call.response.headers.append("X-Content-Type-Options", "nosniff")
                        }
                        name == "version.json" -> {
                            call.response.headers.append(HttpHeaders.CacheControl, "no-store, no-cache, must-revalidate")
                            call.response.headers.append("X-Content-Type-Options", "nosniff")
                        }
                        name in setOf("web.js", "styles.css", "hls.js", "dash.all.min.js") -> {
                            call.response.headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
                            call.response.headers.append(HttpHeaders.Vary, "Accept-Encoding")
                            call.response.headers.append("X-Content-Type-Options", "nosniff")
                        }
                        file.extension == "wasm" || name.matches(Regex("""^(?:.+[.-][0-9a-f]{8,}|[0-9a-f]{16,}|\d+)(?:\.chunk)?\.(wasm|js)$""")) -> {
                            call.response.headers.append(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
                            call.response.headers.append(HttpHeaders.Vary, "Accept-Encoding")
                            call.response.headers.append("X-Content-Type-Options", "nosniff")
                        }
                        else -> {
                            call.response.headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
                            call.response.headers.append("X-Content-Type-Options", "nosniff")
                        }
                    }
                }
                fallback { requestedPath, call ->
                    val fileName = requestedPath.substringAfterLast('/')
                    val hasFileExtension = fileName.contains('.')
                    if (hasFileExtension) {
                        call.respond(HttpStatusCode.NotFound)
                    } else {
                        val indexFile = File(webDir, "index.html")
                        if (indexFile.exists()) {
                            call.response.headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
                            call.response.headers.append(HttpHeaders.Vary, "Accept-Encoding")
                            call.response.headers.append("X-Content-Type-Options", "nosniff")
                            call.respondFile(indexFile)
                        } else {
                            call.respond(HttpStatusCode.NotFound)
                        }
                    }
                }
            }
        } else {
            get("/") {
                call.respondText("Avalon Media Card Server API (RPC is running)")
            }
        }

        rpc("/api/rpc") {
            val pm = application.getKoin().get<PluginManager>()
            rpcConfig {
                serialization {
                    json(Json(ContractJson) {
                        serializersModule = pm.serializersModule
                    })
                }
            }
            val sessionContext = getOrCreateSessionContext()
            sessionContext.requestOrigin = RequestOriginResolver.fromCall(call)

            registerService<AuthRpcService> {
                call.application.getKoin().get<AuthRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<SduiRpcService> {
                call.application.getKoin().get<SduiRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<ActionRpcService> {
                call.application.getKoin().get<ActionRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<AdminRpcService> {
                call.application.getKoin().get<AdminRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<TelemetryRpcService> {
                call.application.getKoin().get<TelemetryRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<PlaybackRpcService> {
                call.application.getKoin().get<PlaybackRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<UserSettingsRpcService> {
                call.application.getKoin().get<UserSettingsRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<StatsRpcService> {
                call.application.getKoin().get<StatsRpcServiceImpl> { parametersOf(sessionContext) }
            }
            registerService<WatchPartyRpcService> {
                call.application.getKoin().get<WatchPartyRpcServiceImpl> { parametersOf(sessionContext) }
            }
        }
    }

    // Запуск фоновых воркеров
    keywordsWorker.start()
    countryBackfillWorker.start()
    episodeNotificationSyncWorker.start()
    monitor.subscribe(ApplicationStopped) {
        pluginManager.destroyAll()
        DatabaseFactory.close()
    }
}