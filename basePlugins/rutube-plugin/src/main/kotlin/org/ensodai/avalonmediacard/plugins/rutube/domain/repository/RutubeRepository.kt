package org.ensodai.avalonmediacard.plugins.rutube.domain.repository

import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeAuthorId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalDuration
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfoLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem

/**
 * **Rutube Domain Repository Interface**
 *
 * Defines operations for querying videos and extracting HLS video streams.
 */
interface RutubeRepository {

    suspend fun searchVideos(
        query: RutubeQuery,
        duration: RutubeOptionalDuration,
        limit: Int,
        page: Int
    ): List<RutubeVideoItem>

    suspend fun getAuthorVideos(authorId: RutubeAuthorId, limit: Int): List<RutubeVideoItem>

    suspend fun getStreamInfo(videoId: RutubeVideoId): RutubeStreamInfoLookup
}
