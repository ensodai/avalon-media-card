package org.ensodai.avalonmediacard.domain.useCases.playback

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceType
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.repository.PlaybackRepository
import org.koin.core.annotation.Factory

@Factory
class GetPlaybackMetadataUseCase(
    private val repository: PlaybackRepository
) {
    suspend operator fun invoke(
        key: MediaKey,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber,
        sourceType: OptionalMediaSourceType,
        sourceId: OptionalMediaSourceId
    ): PlaybackMetadataResult {
        return repository.getPlaybackMetadata(key, seasonNumber, episodeNumber, sourceType, sourceId)
    }
}
