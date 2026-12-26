package org.ensodai.avalonmediacard.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Single creation point for JVM desktop I/O coroutine dispatchers.
 */
@Suppress("InjectDispatcher")
object DesktopDispatchers {
    val io: CoroutineDispatcher = Dispatchers.IO
}
