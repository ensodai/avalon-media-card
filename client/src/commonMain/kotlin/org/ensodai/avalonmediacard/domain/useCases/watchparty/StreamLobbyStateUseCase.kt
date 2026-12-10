package org.ensodai.avalonmediacard.domain.useCases.watchparty

import kotlinx.coroutines.flow.Flow
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.domain.repository.WatchPartySessionRepository
import org.koin.core.annotation.Factory
import kotlin.uuid.Uuid

@Factory
class StreamLobbyStateUseCase(
    private val repository: WatchPartySessionRepository
) {
    operator fun invoke(roomId: Uuid): Flow<LobbyEvent> {
        return repository.streamLobbyState(roomId)
    }
}
