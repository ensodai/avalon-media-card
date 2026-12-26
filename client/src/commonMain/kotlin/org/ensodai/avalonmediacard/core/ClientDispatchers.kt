package org.ensodai.avalonmediacard.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Single creation point for client coroutine dispatchers, mirroring server `ServerDispatchers`.
 */
@Suppress("InjectDispatcher")
object ClientDispatchers {
    val default: CoroutineDispatcher = Dispatchers.Default
}
