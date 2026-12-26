package org.ensodai.avalonmediacard.plugins.anilibria.domain.repository

import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaDetailsLookup
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaRelease
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaSearchQuery

/**
 * **AniLibria Domain Repository Interface**
 *
 * Defines domain operations for querying anime releases and episode streams.
 */
interface AniLibriaRepository {

    /**
     * Searches for anime releases matching the given query string.
     */
    suspend fun searchReleases(query: AniLibriaSearchQuery): List<AniLibriaRelease>

    /**
     * Fetches detailed information, episode list, and HLS stream links for a release.
     */
    suspend fun getReleaseDetails(releaseId: Long): AniLibriaDetailsLookup
}
