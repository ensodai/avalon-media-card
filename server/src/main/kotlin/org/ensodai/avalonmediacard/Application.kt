package org.ensodai.avalonmediacard

import io.ktor.client.HttpClient
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.engine.embeddedServer
import io.ktor.server.http.content.CompressedFileType
import io.ktor.server.http.content.staticFiles
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.compression.Compression
import io.ktor.server.plugins.compression.deflate
import io.ktor.server.plugins.compression.gzip
import io.ktor.server.plugins.compression.minimumSize
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.forwardedheaders.ForwardedHeaders
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.partialcontent.PartialContent
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondText
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.util.AttributeKey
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
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.repository.createAdminIfNotExists
import org.ensodai.avalonmediacard.routes.configureStatusPages
import org.ensodai.avalonmediacard.routes.imageProxyRoutes
import org.ensodai.avalonmediacard.routes.streamProxyRoutes
import org.ensodai.avalonmediacard.rpc.ActionRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.AdminRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.AuthRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.PlaybackRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.SduiRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.TelemetryRpcServiceImpl
import org.ensodai.avalonmediacard.rpc.UserSettingsRpcServiceImpl
import org.ensodai.avalonmediacard.security.RequestOriginResolver
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.security.StreamTokenService
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.ktor.ext.getKoin
import org.koin.ktor.ext.inject

private const val DEFAULT_SERVER_PORT = 8080
private const val CORS_MAX_AGE_SECONDS = 86_400L
private const val DEFLATE_MIN_SIZE_BYTES = 1024L
private const val DEFLATE_PRIORITY = 10.0
private const val WS_PING_PERIOD_MS = 10_000L
private const val WS_TIMEOUT_MS = 20_000L
private val UNCACHEABLE_WEB_ASSETS = setOf("web.js", "styles.css", "hls.js", "dash.all.min.js")
private val HASHED_CHUNK_REGEX =
    Regex("""^(?:.+[.-][0-9a-f]{8,}|[0-9a-f]{16,}|\d+)(?:\.chunk)?\.(wasm|js)$""")

fun main() {
    val port = EnvHelper.getEnv("PORT")?.toIntOrNull() ?: DEFAULT_SERVER_PORT
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

val RpcSessionContextKey = AttributeKey<RpcSessionContext>("RpcSessionContext")

fun KrpcRoute.getOrCreateSessionContext(): RpcSessionContext =
    call.attributes.computeIfAbsent(RpcSessionContextKey) { RpcSessionContext() }

fun Application.module() = module(isolatedKoin = false)

fun Application.module(isolatedKoin: Boolean) {
    DatabaseFactory.init()
    koinPlugin(isolated = isolatedKoin)

    val userRepository by inject<UserRepository>()
    val pluginManager by inject<PluginManager>()
    val keywordsWorker by inject<MediaKeywordsEnrichmentWorker>()
    val countryBackfillWorker by inject<MediaCountryBackfillWorker>()
    val episodeNotificationSyncWorker by inject<EpisodeNotificationSyncWorker>()
    val streamTokenService by inject<StreamTokenService>()
    val safeProxyHttpClient by inject<HttpClient>(named("safeProxyHttpClient"))
    val watchRoomSessionManager by inject<WatchRoomSessionManager>()
    val backgroundWorkerSupervisor by inject<BackgroundWorkerSupervisor>()

    registerShutdownHooks(
        keywordsWorker,
        countryBackfillWorker,
        episodeNotificationSyncWorker,
        watchRoomSessionManager,
        backgroundWorkerSupervisor,
        pluginManager
    )
    ensureDefaultAdmin(userRepository)
    installHttpAndRpcPlugins()

    routing {
        imageProxyRoutes(safeProxyHttpClient)
        streamProxyRoutes(streamTokenService, safeProxyHttpClient)
        configureStaticWebRoutes()
        configureRpcEndpoint()
    }

    keywordsWorker.start()
    countryBackfillWorker.start()
    episodeNotificationSyncWorker.start()
}

private fun Application.registerShutdownHooks(
    keywordsWorker: MediaKeywordsEnrichmentWorker,
    countryBackfillWorker: MediaCountryBackfillWorker,
    episodeNotificationSyncWorker: EpisodeNotificationSyncWorker,
    watchRoomSessionManager: WatchRoomSessionManager,
    backgroundWorkerSupervisor: BackgroundWorkerSupervisor,
    pluginManager: PluginManager
) {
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
    monitor.subscribe(ApplicationStopped) {
        pluginManager.destroyAll()
        DatabaseFactory.close()
    }
}

private fun Application.ensureDefaultAdmin(userRepository: UserRepository) {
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
}

private fun Application.installHttpAndRpcPlugins() {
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
        maxAgeInSeconds = CORS_MAX_AGE_SECONDS
    }
    install(ForwardedHeaders)
    install(XForwardedHeaders)
    install(Compression) {
        gzip { priority = 1.0 }
        deflate {
            priority = DEFLATE_PRIORITY
            minimumSize(DEFLATE_MIN_SIZE_BYTES)
        }
    }
    install(PartialContent)
    configureStatusPages()
    install(WebSockets) {
        pingPeriodMillis = WS_PING_PERIOD_MS
        timeoutMillis = WS_TIMEOUT_MS
        maxFrameSize = Long.MAX_VALUE
        masking = false
    }
    install(Krpc)
}

private fun Routing.configureStaticWebRoutes() {
    val webDir = File(EnvHelper.getEnv("WEB_DIR") ?: "web")
    if (!webDir.exists() || !webDir.isDirectory) {
        get("/") {
            call.respondText("Avalon Media Card Server API (RPC is running)")
        }
        return
    }
    staticFiles("/", webDir, index = "index.html") {
        preCompressed(CompressedFileType.GZIP)
        enableAutoHeadResponse()
        contentType { file -> if (file.extension == "wasm") ContentType("application", "wasm") else null }
        modify { file, call -> applyStaticCacheHeaders(file, call) }
        fallback { requestedPath, call -> serveSpaFallback(webDir, requestedPath, call) }
    }
}

private fun applyStaticCacheHeaders(file: File, call: io.ktor.server.application.ApplicationCall) {
    val name = file.name
    val headers = call.response.headers
    when {
        name == "version.json" ->
            headers.append(HttpHeaders.CacheControl, "no-store, no-cache, must-revalidate")
        name == "index.html" || name in UNCACHEABLE_WEB_ASSETS -> {
            headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
            headers.append(HttpHeaders.Vary, "Accept-Encoding")
        }
        file.extension == "wasm" || name.matches(HASHED_CHUNK_REGEX) -> {
            headers.append(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
            headers.append(HttpHeaders.Vary, "Accept-Encoding")
        }
        else -> headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
    }
    headers.append("X-Content-Type-Options", "nosniff")
}

private suspend fun serveSpaFallback(
    webDir: File,
    requestedPath: String,
    call: io.ktor.server.application.ApplicationCall
) {
    val fileName = requestedPath.substringAfterLast('/')
    val indexFile = File(webDir, "index.html")
    if (!fileName.contains('.') && indexFile.exists()) {
        call.response.headers.append(HttpHeaders.CacheControl, "no-cache, must-revalidate")
        call.response.headers.append(HttpHeaders.Vary, "Accept-Encoding")
        call.response.headers.append("X-Content-Type-Options", "nosniff")
        call.respondFile(indexFile)
    } else {
        call.respond(HttpStatusCode.NotFound)
    }
}

private fun Routing.configureRpcEndpoint() {
    rpc("/api/rpc") {
        val pm = call.application.getKoin().get<PluginManager>()
        rpcConfig {
            serialization {
                json(Json(ContractJson) { serializersModule = pm.serializersModule; classDiscriminator = "type" })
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
