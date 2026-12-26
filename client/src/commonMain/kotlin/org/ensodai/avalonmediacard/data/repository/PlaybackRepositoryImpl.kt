package org.ensodai.avalonmediacard.data.repository

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.contract.rpc.PlaybackRpcService
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.rpc.StreamPlaybackResult
import org.ensodai.avalonmediacard.domain.model.MediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceType
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.model.ProviderId
import org.ensodai.avalonmediacard.domain.repository.PlaybackRepository
import org.koin.core.annotation.Single

@Single
class PlaybackRepositoryImpl(
    private val playbackRpcService: PlaybackRpcService
) : PlaybackRepository {

    override suspend fun getPlaybackMetadata(
        key: MediaKey,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber,
        sourceType: OptionalMediaSourceType,
        sourceId: OptionalMediaSourceId
    ): PlaybackMetadataResult {
        return playbackRpcService.getPlaybackMetadata(
            key,
            (seasonNumber as? OptionalSeasonNumber.Present)?.value,
            (episodeNumber as? OptionalEpisodeNumber.Present)?.value,
            (sourceType as? OptionalMediaSourceType.Present)?.value?.value,
            (sourceId as? OptionalMediaSourceId.Present)?.value?.value
        )
    }

    override suspend fun getStreamUrl(
        key: MediaKey,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber,
        sourceType: OptionalMediaSourceType,
        sourceId: OptionalMediaSourceId
    ): StreamPlaybackResult {
        return playbackRpcService.getStreamUrl(
            key,
            (seasonNumber as? OptionalSeasonNumber.Present)?.value,
            (episodeNumber as? OptionalEpisodeNumber.Present)?.value,
            (sourceType as? OptionalMediaSourceType.Present)?.value?.value,
            (sourceId as? OptionalMediaSourceId.Present)?.value?.value
        )
    }

    override suspend fun selectSource(
        key: MediaKey,
        providerId: ProviderId,
        sourceId: MediaSourceId,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber
    ): SourceSelectionResult {
        return playbackRpcService.selectSource(
            key,
            providerId.value,
            sourceId.value,
            (seasonNumber as? OptionalSeasonNumber.Present)?.value,
            (episodeNumber as? OptionalEpisodeNumber.Present)?.value
        )
    }

    override suspend fun searchSources(
        key: MediaKey,
        forceRefresh: Boolean
    ): Boolean {
        return playbackRpcService.searchSources(key, forceRefresh)
    }
}

