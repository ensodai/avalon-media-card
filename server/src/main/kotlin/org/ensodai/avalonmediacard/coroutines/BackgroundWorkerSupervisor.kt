package org.ensodai.avalonmediacard.coroutines

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory


private val DEFAULT_DRAIN_TIMEOUT = 10.seconds

/**
 * Централизованный супервизор фоновых воркеров и асинхронных задач сервера.
 * Обеспечивает структурированное завершение работы и дренирование задач при остановке Ktor.
 */
@Single
class BackgroundWorkerSupervisor(
    private val appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(BackgroundWorkerSupervisor::class.java)
    private val supervisorJob = SupervisorJob()
    private val exceptionHandler = CoroutineExceptionHandler { ctx, throwable ->
        if (throwable !is CancellationException) {
            val workerName = ctx[CoroutineName]?.name ?: "unnamed"
            logger.error("Uncaught exception in background coroutine [{}]", workerName, throwable)
        }
    }

    val scope: CoroutineScope = CoroutineScope(supervisorJob + appDispatchers.default + exceptionHandler)

    fun launchWorker(
        name: String,
        dispatcher: CoroutineDispatcher = appDispatchers.pluginIo,
        block: suspend CoroutineScope.() -> Unit
    ): Job = scope.launch(dispatcher + CoroutineName(name), block = block)

    suspend fun shutdownAndDrain(timeout: Duration = DEFAULT_DRAIN_TIMEOUT) {
        val activeChildren = supervisorJob.children.toList()
        if (activeChildren.isEmpty()) return

        logger.info("Draining {} background worker jobs...", activeChildren.size)
        supervisorJob.cancelChildren()
        val completed = withTimeoutOrNull(timeout) {
            activeChildren.joinAll()
            true
        } ?: false

        if (!completed) {
            logger.warn("Timed out after {} while draining background worker jobs", timeout)
        } else {
            logger.info("All background worker jobs drained cleanly.")
        }
    }
}
