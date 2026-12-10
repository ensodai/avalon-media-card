package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.ensodai.avalonmediacard.service.TorrServerKeepAlivePinger
import org.slf4j.LoggerFactory


/**
 * Управляет фоновым keep-alive пингом TorrServer для активной комнаты
 * и 45-секундным grace-period после отключения всех зрителей.
 */
internal class TorrServerKeepAliveTracker(
    private val roomId: Uuid,
    private val mode: RoomMode,
    private val scope: CoroutineScope,
    private val mutex: Mutex,
    private val torrServerPinger: TorrServerKeepAlivePinger?
) {
    private val logger = LoggerFactory.getLogger(TorrServerKeepAliveTracker::class.java)

    private var keepAliveJob: Job? = null
    private var graceJob: Job? = null

    /**
     * Переоценивает необходимость фонового пинга на основе текущего источника и онлайна.
     * Вызывающий обязан удерживать [mutex].
     */
    fun updateLocked(
        sourceType: String?,
        sourceId: String?,
        hostUserId: Uuid,
        isAnyoneOnline: () -> Boolean
    ) {
        val anyOnline = isAnyoneOnline()
        val isTorr = isTorrServerSource(sourceType, sourceId)
        val isGst = sourceType?.contains(GST_SOURCE_MARKER, ignoreCase = true) == true

        when {
            anyOnline && isTorr && !sourceId.isNullOrBlank() && torrServerPinger != null -> {
                startKeepAliveLocked(sourceId, hostUserId, isGst)
            }
            !anyOnline && isTorr && keepAliveJob?.isActive == true -> {
                scheduleGraceStopLocked(isAnyoneOnline)
            }
            !isTorr -> stopImmediatelyLocked()
        }
    }

    /**
     * Останавливает все активные задачи keep-alive и grace-period. Вызывающий обязан удерживать [mutex].
     */
    fun closeLocked() {
        graceJob?.cancel()
        graceJob = null
        keepAliveJob?.cancel()
        keepAliveJob = null
    }

    private fun startKeepAliveLocked(hash: String, hostUserId: Uuid, isGst: Boolean) {
        val pinger = torrServerPinger ?: return
        graceJob?.cancel()
        graceJob = null
        if (keepAliveJob?.isActive == true) return

        keepAliveJob = scope.launch {
            logger.info(
                "[TorrServerKeepAlive] Started for room {} (mode={}), sourceId={}, isGst={}",
                roomId,
                mode,
                hash,
                isGst
            )
            while (isActive) {
                suspendRunCatching {
                    pinger.ping(hash, hostUserId, if (isGst) true else null)
                }.onFailure { error ->
                    logger.debug("[TorrServerKeepAlive] Ping error: {}", error.message)
                }
                delay(PING_INTERVAL_MS)
            }
        }
    }

    private fun scheduleGraceStopLocked(isAnyoneOnline: () -> Boolean) {
        if (graceJob?.isActive == true) return
        logger.info(
            "[TorrServerKeepAlive] All viewers disconnected. " +
                "Starting 45s grace period for room {} before stopping ping",
            roomId
        )
        graceJob = scope.launch {
            delay(GRACE_PERIOD_MS)
            mutex.withLock {
                if (!isAnyoneOnline() && keepAliveJob != null) {
                    logger.info("[TorrServerKeepAlive] Grace period expired, stopping keepalive for room {}", roomId)
                    keepAliveJob?.cancel()
                    keepAliveJob = null
                }
            }
        }
    }

    private fun stopImmediatelyLocked() {
        graceJob?.cancel()
        graceJob = null
        if (keepAliveJob != null) {
            logger.info("[TorrServerKeepAlive] Stopped for room {} (not a TorrServer source)", roomId)
            keepAliveJob?.cancel()
            keepAliveJob = null
        }
    }

    private fun isTorrServerSource(type: String?, id: String?): Boolean {
        val matchesType = type?.contains(TORRSERVER_MARKER, ignoreCase = true) == true
        val matchesMagnet = id?.startsWith(MAGNET_PREFIX, ignoreCase = true) == true
        val matchesHash = id != null && id.length == INFO_HASH_LENGTH && id.all { it.isHexDigit() }
        return matchesType || matchesMagnet || matchesHash
    }

    private fun Char.isHexDigit(): Boolean = isDigit() || lowercaseChar() in 'a'..'f'

    private companion object {
        const val PING_INTERVAL_MS = 12_000L
        const val GRACE_PERIOD_MS = 45_000L
        const val INFO_HASH_LENGTH = 40
        const val TORRSERVER_MARKER = "torrserver"
        const val GST_SOURCE_MARKER = "gst"
        const val MAGNET_PREFIX = "magnet:"
    }
}
