package org.ensodai.avalonmediacard.domain.repository

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.rpc.StreamPlaybackResult
import org.ensodai.avalonmediacard.domain.model.MediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalMediaSourceType
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.model.ProviderId

interface PlaybackRepository {
    suspend fun getPlaybackMetadata(
        key: MediaKey,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber,
        sourceType: OptionalMediaSourceType,
        sourceId: OptionalMediaSourceId
    ): PlaybackMetadataResult

    suspend fun getStreamUrl(
        key: MediaKey,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber,
        sourceType: OptionalMediaSourceType,
        sourceId: OptionalMediaSourceId
    ): StreamPlaybackResult

    suspend fun selectSource(
        key: MediaKey,
        providerId: ProviderId,
        sourceId: MediaSourceId,
        seasonNumber: OptionalSeasonNumber,
        episodeNumber: OptionalEpisodeNumber
    ): SourceSelectionResult

    suspend fun searchSources(
        key: MediaKey,
        forceRefresh: Boolean
    ): Boolean
}

