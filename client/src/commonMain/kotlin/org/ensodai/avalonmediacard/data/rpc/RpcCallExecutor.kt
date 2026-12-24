package org.ensodai.avalonmediacard.data.rpc

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.isActive
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import kotlin.math.min
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

private val NETWORK_ERROR_MARKERS = listOf(
    "Client cancelled",
    "RpcClient was cancelled",
    "Parent job is",
    "ClosedReceiveChannelException",
    "Broken pipe",
    "Connection reset",
    "SocketTimeout",
    "ConnectException"
)

private val NETWORK_CLASS_MARKERS = listOf(
    "ClosedReceiveChannelException",
    "SocketTimeoutException",
    "IOException"
)

open class RpcCallExecutor(
    private val manager: RpcConnectionManager
) {
    private val logger = AppLogging.logger("RpcCallExecutor")

    suspend fun <S : Any, R> execute(
        method: String,
        maxAttempts: Int = 3,
        getService: suspend () -> S,
        block: suspend S.() -> R
    ): R {
        var attempt = 0
        var currentBackoff = 300L
        val maxBackoff = 5000L
        val start = Clock.System.now()

        while (currentCoroutineContext().isActive) {
            attempt++
            logger.d { "--> $method (attempt $attempt/$maxAttempts)" }
            try {
                val result = getService().block()
                val durationMs = (Clock.System.now() - start).inWholeMilliseconds
                logger.d { "<-- $method [${durationMs}ms] (attempt $attempt)" }
                return result
            } catch (e: Exception) {
                currentBackoff = handleAttemptFailure(
                    method, attempt, maxAttempts, currentBackoff, maxBackoff, start, e
                )
            }
        }

        throw CancellationException("RpcCallExecutor scope was cancelled during $method")
    }

    @Suppress("LongParameterList")
    private suspend fun handleAttemptFailure(
        method: String,
        attempt: Int,
        maxAttempts: Int,
        currentBackoff: Long,
        maxBackoff: Long,
        start: kotlin.time.Instant,
        e: Exception
    ): Long {
        if (e is CancellationException && (!currentCoroutineContext().isActive || !isNetworkCancellation(e))) {
            val durationMs = (Clock.System.now() - start).inWholeMilliseconds
            logger.d { "<-- $method CANCELLED by caller scope [${durationMs}ms]" }
            throw e
        }
        if (!isNetworkCancellation(e) || isTerminalError(e) || attempt >= maxAttempts) {
            val durationMs = (Clock.System.now() - start).inWholeMilliseconds
            logger.e(e) { "<-- $method FAILED permanently [${durationMs}ms]: ${e.message.orEmpty()}" }
            throw e
        }
        logger.w(e) {
            "⚠️ Network drop during $method (attempt $attempt/$maxAttempts, error: ${e.message.orEmpty()}). Retrying..."
        }
        manager.invalidate()
        val jitter = Random.nextLong(0, 100)
        delay((currentBackoff + jitter).coerceAtMost(maxBackoff).milliseconds)
        return (currentBackoff * 2).coerceAtMost(maxBackoff)
    }

    /**
     * Выполняет потоковый RPC-вызов (Flow) с прозрачным авто-реконнектом при сетевых сбоях.
     * Не перезапускает поток, если отмена вызвана закрытием скоупа вызывающего кода (UI lifecycle).
     */
    fun <S : Any, T> executeFlow(
        streamName: String,
        getService: suspend () -> S,
        block: suspend S.() -> Flow<T>
    ): Flow<T> {
        return flow {
            val service = getService()
            val upstreamFlow = service.block()
            emitAll(upstreamFlow)
        }.retryWhen { cause, attempt ->
            if (cause is CancellationException && !isNetworkCancellation(cause)) {
                return@retryWhen false
            }
            logger.w(cause) { "⚠️ $streamName stream failed (attempt $attempt). Notifying failure & retrying..." }
            manager.notifyStreamFailure(cause)
            val backoffMs = min(1000L * (attempt + 1), 5000L)
            delay(backoffMs.milliseconds)
            true
        }
    }

    /**
     * Распознавание сетевых сбоев сокета (в отличие от намеренной отмены пользовательского интерфейса).
     */
    open fun isNetworkCancellation(e: Throwable): Boolean {
        val message = e.message.orEmpty()
        val className = e::class.simpleName.orEmpty()
        return NETWORK_ERROR_MARKERS.any { message.contains(it, ignoreCase = true) } ||
            NETWORK_CLASS_MARKERS.any { className.contains(it, ignoreCase = true) }
    }

    /**
     * Проверка на терминальные ошибки, которые нет смысла повторять.
     */
    open fun isTerminalError(e: Throwable): Boolean {
        val message = e.message.orEmpty()
        return message.contains("400 Bad Request", ignoreCase = true) ||
            message.contains("403 Forbidden", ignoreCase = true) ||
            message.contains("404 Not Found", ignoreCase = true)
    }
}
