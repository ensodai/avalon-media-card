package org.ensodai.avalonmediacard.domain.useCases.watchparty

import org.ensodai.avalonmediacard.domain.model.ReactionEmoji
import org.ensodai.avalonmediacard.domain.repository.WatchPartySessionRepository
import org.koin.core.annotation.Factory
import kotlin.uuid.Uuid

@Factory
class SendReactionUseCase(
    private val repository: WatchPartySessionRepository
) {
    suspend operator fun invoke(roomId: Uuid, emoji: ReactionEmoji): Boolean {
        return repository.sendReaction(roomId, emoji)
    }
}
