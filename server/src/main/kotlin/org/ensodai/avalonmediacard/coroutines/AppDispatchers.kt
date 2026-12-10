package org.ensodai.avalonmediacard.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.core.annotation.Single


/**
 * Централизованный контракт корутинных диспетчеров сервера.
 * Изолирует пулы потоков для записи в БД, чтения из БД, плагинов и стриминга медиа.
 */
interface AppDispatchers {
    val dbWrite: CoroutineDispatcher
    val dbRead: CoroutineDispatcher
    val pluginIo: CoroutineDispatcher
    val mediaIo: CoroutineDispatcher
    val default: CoroutineDispatcher
}

/**
 * Единая точка создания стандартных серверных диспетчеров.
 */
@Suppress("InjectDispatcher")
object ServerDispatchers : AppDispatchers {
    override val dbWrite: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1, "sqlite-writer")
    override val dbRead: CoroutineDispatcher = Dispatchers.IO
    override val pluginIo: CoroutineDispatcher = Dispatchers.IO
    override val mediaIo: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

/**
 * Koin-биндинг для инъекции [AppDispatchers] в сервисы, воркеры и репозитории.
 */
@Single(binds = [AppDispatchers::class])
class DefaultAppDispatchers : AppDispatchers by ServerDispatchers
