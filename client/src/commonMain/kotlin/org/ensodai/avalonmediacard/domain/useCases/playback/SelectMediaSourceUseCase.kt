package org.ensodai.avalonmediacard.domain.useCases.playback

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.domain.model.MediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.model.ProviderId
import org.ensodai.avalonmediacard.domain.repository.PlaybackRepository
import org.koin.core.annotation.Factory

@Factory
class SelectMediaSourceUseCase(
    private val repository: PlaybackRepository
) {
    suspend operator fun invoke(
        key: MediaKey,
        providerId: ProviderId,
        sourceId: MediaSourceId,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber
    ): SourceSelectionResult {
        return repository.selectSource(key, providerId, sourceId, seasonNumber, episodeNumber)
    }
}

