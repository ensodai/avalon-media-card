package org.ensodai.avalonmediacard.data.rpc

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.rpc.RpcClient
import kotlinx.rpc.krpc.client.KrpcClient
import kotlinx.rpc.krpc.ktor.client.installKrpc
import kotlinx.rpc.krpc.ktor.client.rpc
import kotlinx.rpc.krpc.ktor.client.rpcConfig
import kotlinx.rpc.krpc.serialization.json.json
import kotlinx.rpc.withService
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.data.serialization.SduiClientSerializersModule

private const val WS_PING_INTERVAL_MS = 15_000L

open class RpcConnectionManager(
    private val tokenStorage: TokenStorage,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
) {
    private val logger = AppLogging.logger("RpcConnectionManager")

    private val serverUrl: String
        get() = tokenStorage.cachedServerUrl?.takeIf { it.isNotBlank() } ?: platformServerUrl

    private val httpClient = HttpClient {
        installKrpc()
        install(WebSockets) {
            pingIntervalMillis = WS_PING_INTERVAL_MS
        }
    }

    private var rpcClient: RpcClient? = null
    private val mutex = Mutex()

    private val mutableConnectionState = MutableStateFlow<RpcConnectionState>(RpcConnectionState.Idle)
    open val connectionState: StateFlow<RpcConnectionState> = mutableConnectionState.asStateFlow()

    val reconnectSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        scope.launch {
            suspendRunCatching { getActiveClient() }.let { }
        }
    }

    suspend fun getClient(): RpcClient = getActiveClient()

    open suspend fun getActiveClient(): RpcClient {
        val current = rpcClient
        if (current != null && isClientConnected(current, mutableConnectionState.value)) {
            return current
        }
        return mutex.withLock {
            val existing = rpcClient
            if (existing != null && isClientConnected(existing, mutableConnectionState.value)) {
                return@withLock existing
            }
            if (existing != null) {
                safelyCloseRpcClient(existing, logger)
                rpcClient = null
            }
            connectAndAuthenticateLocked()
        }
    }

    private suspend fun connectAndAuthenticateLocked(): RpcClient {
        mutableConnectionState.value = RpcConnectionState.Connecting
        val client = suspendRunCatching {
            createRpcClient()
        }.getOrElse { e ->
            logger.e(e) { "🔴 Failed to open WebSocket connection: ${e.message.orEmpty()}" }
            mutableConnectionState.value = RpcConnectionState.Error(e.message ?: "Connection error")
            throw e
        }

        val hasToken = authenticateIfStoredToken(client)
        attachCompletionHook(client)

        val old = rpcClient
        rpcClient = client
        if (old != null && old !== client) {
            safelyCloseRpcClient(old, logger)
        }
        mutableConnectionState.value = RpcConnectionState.Connected
        logger.i { "🟢 RPC Connection ESTABLISHED and READY! (hasToken=$hasToken)" }
        return client
    }

    private suspend fun authenticateIfStoredToken(client: RpcClient): Boolean {
        val token = tokenStorage.cachedToken
        if (token.isNullOrBlank()) {
            logger.d { "Connected as guest (anonymous RPC channel)." }
            return false
        }
        mutableConnectionState.value = RpcConnectionState.Authenticating
        logger.d { "Token found locally. Authenticating inside channel..." }
        suspendRunCatching {
            val authResponse = client.withService<AuthRpcService>().authenticate(token)
            if (authResponse == null || !authResponse.success) {
                logger.w { "Token rejected by server as invalid. Clearing stored token." }
                tokenStorage.clearToken()
            } else {
                tokenStorage.saveToken(
                    token = token,
                    role = authResponse.role,
                    userId = authResponse.userId,
                    username = authResponse.username
                )
                logger.d { "Channel successfully authenticated!" }
            }
        }.onFailure { e ->
            logger.w(e) { "Transient network error during auth: ${e.message.orEmpty()}. Keeping stored token." }
            safelyCloseRpcClient(client, logger)
            mutableConnectionState.value = RpcConnectionState.Error(e.message ?: "Auth error")
            throw e
        }
        return true
    }

    private fun attachCompletionHook(client: RpcClient) {
        if (client !is CoroutineScope) return
        client.coroutineContext.job.invokeOnCompletion { cause ->
            scope.launch {
                mutex.withLock {
                    if (rpcClient === client) {
                        val reason = cause?.message ?: "normal"
                        logger.w { "Active RPC client closed ($reason). Resetting rpcClient." }
                        rpcClient = null
                        mutableConnectionState.value = RpcConnectionState.Idle
                    }
                }
            }
        }
    }

    fun start() {
        logger.d { "🚀 Start called -> warming up connection..." }
        scope.launch {
            suspendRunCatching { getActiveClient() }.let { }
        }
    }

    fun disconnect() {
        logger.d { "🛑 Disconnect called -> clearing connection..." }
        invalidate()
    }

    fun triggerInstantReconnect() {
        logger.d { "⚡ Triggering instant 0ms reconnect!" }
        invalidate()
        reconnectSignal.tryEmit(Unit)
        scope.launch {
            suspendRunCatching { getActiveClient() }.let { }
        }
    }

    fun invalidate() {
        val old = rpcClient
        rpcClient = null
        mutableConnectionState.value = RpcConnectionState.Idle
        safelyCloseRpcClient(old, logger)
    }

    fun clearConnection() {
        invalidate()
    }

    protected open suspend fun createRpcClient(): RpcClient {
        logger.d { "Connecting RPC socket to $serverUrl" }
        return httpClient.rpc {
            url(serverUrl)
            rpcConfig {
                serialization {
                    json(
                        Json {
                            serializersModule = SduiClientSerializersModule
                            ignoreUnknownKeys = true
                            classDiscriminator = "type"
                        }
                    )
                }
            }
        }
    }

}

private fun isClientConnected(client: RpcClient?, state: RpcConnectionState): Boolean =
    client != null &&
        (client as? CoroutineScope)?.isActive != false &&
        state is RpcConnectionState.Connected

fun RpcConnectionManager.forceReconnect() = triggerInstantReconnect()

fun RpcConnectionManager.onAppForeground() = triggerInstantReconnect()

fun RpcConnectionManager.onNetworkAvailable() = triggerInstantReconnect()

fun RpcConnectionManager.notifyStreamFailure(e: Throwable) {
    AppLogging.logger("RpcConnectionManager").w(e) {
        "⚠️ Stream failure reported: ${e.message.orEmpty()}. Reconnecting..."
    }
    triggerInstantReconnect()
}

private fun safelyCloseRpcClient(client: RpcClient?, logger: org.ensodai.avalonmediacard.contract.logging.AppLogger) {
    if (client == null) return
    try {
        if (client is AutoCloseable) client.close()
        (client as? KrpcClient)?.close()
    } catch (e: IllegalStateException) {
        logger.w(e) { "Failed to close RPC client: ${e.message.orEmpty()}" }
    } catch (e: UnsupportedOperationException) {
        logger.w(e) { "Failed to close RPC client: ${e.message.orEmpty()}" }
    }
}
