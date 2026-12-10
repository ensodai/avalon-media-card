package org.ensodai.avalonmediacard.domain.useCases.watchparty

import org.ensodai.avalonmediacard.domain.repository.WatchPartySessionRepository
import org.koin.core.annotation.Factory
import kotlin.uuid.Uuid

@Factory
class TriggerStartPlaybackUseCase(
    private val repository: WatchPartySessionRepository
) {
    suspend operator fun invoke(roomId: Uuid): Boolean {
        return repository.triggerStartPlayback(roomId)
    }
}
