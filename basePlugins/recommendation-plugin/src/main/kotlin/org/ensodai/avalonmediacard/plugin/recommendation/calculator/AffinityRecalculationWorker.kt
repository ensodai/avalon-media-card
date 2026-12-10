package org.ensodai.avalonmediacard.plugin.recommendation.calculator

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

private const val PENDING_USERS_BATCH_SIZE = 20
private const val USER_DELAY_MS = 100
private const val RECALCULATION_INTERVAL_HOURS = 24

class AffinityRecalculationWorker(
    private val context: PluginContext,
    private val calculator: AffinityVectorCalculator
) {
    private var job: Job? = null

    fun start() {
        if (job != null) return
        context.logger.info("Starting AffinityRecalculationWorker background loop...")

        job = context.scope.launch {
            while (isActive) {
                runRecalculationCycle()
                delay(RECALCULATION_INTERVAL_HOURS.hours)
            }
        }
    }

    private suspend fun CoroutineScope.runRecalculationCycle() {
        try {
            val processedUsers = mutableSetOf<Uuid>()
            processAllPendingUsers(processedUsers)
            context.logger.info(
                "All pending affinity vectors processed (${processedUsers.size} users). Sleeping for 24h..."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            context.logger.error("Error in affinity recalculation loop", e)
        }
    }

    private suspend fun CoroutineScope.processAllPendingUsers(processedUsers: MutableSet<Uuid>) {
        while (isActive) {
            val pendingUsers = context.affinityStore.getPendingUsers(limit = PENDING_USERS_BATCH_SIZE)
                .filter { it !in processedUsers }
            if (pendingUsers.isEmpty()) break

            context.logger.info("Worker found ${pendingUsers.size} pending users to check")
            for (userId in pendingUsers) {
                if (!isActive) break
                processedUsers.add(userId)
                calculator.recalculateVector(userId)
                delay(USER_DELAY_MS.milliseconds)
            }
        }
    }

    fun stop() {
        context.logger.info("Stopping AffinityRecalculationWorker...")
        job?.cancel()
        job = null
    }
}
