package org.ensodai.avalonmediacard.domain.useCases.watchparty

import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.domain.repository.WatchPartySessionRepository
import org.koin.core.annotation.Factory
import kotlin.uuid.Uuid

@Factory
class SendPlaybackCommandUseCase(
    private val repository: WatchPartySessionRepository
) {
    suspend operator fun invoke(roomId: Uuid, command: RoomPlaybackCommand): Boolean {
        return repository.sendPlaybackCommand(roomId, command)
    }
}
