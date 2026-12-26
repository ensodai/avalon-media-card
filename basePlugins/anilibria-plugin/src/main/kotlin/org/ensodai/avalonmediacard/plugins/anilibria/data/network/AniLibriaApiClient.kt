package org.ensodai.avalonmediacard.plugins.anilibria.data.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import org.ensodai.avalonmediacard.contract.common.ExternalApiJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.anilibria.data.network.dto.AniLibriaReleaseDetailsDto
import org.ensodai.avalonmediacard.plugins.anilibria.data.network.dto.AniLibriaSearchReleaseDto

/**
 * **AniLibria REST API Client**
 */
class AniLibriaApiClient(
    private val httpClient: HttpClient,
    private val logger: PluginLogger,
    private val baseUrl: String = "https://anilibria.top"
) {
    private val json = ExternalApiJson

    suspend fun searchReleases(query: String): List<AniLibriaSearchReleaseDto> =
        suspendRunCatching {
            val response = httpClient.get("$baseUrl/api/v1/app/search/releases") {
                parameter("query", query)
                header(HttpHeaders.Accept, "application/json")
            }
            if (response.status.isSuccess()) {
                json.decodeFromString<List<AniLibriaSearchReleaseDto>>(response.bodyAsText())
            } else {
                logger.warn("AniLibria search failed with status: ${response.status}")
                emptyList()
            }
        }.onFailure { error ->
            logger.error("Error searching AniLibria releases for query: $query", error)
        }.getOrDefault(emptyList())

    suspend fun getReleaseDetails(releaseId: Long): AniLibriaReleaseDetailsDto? =
        suspendRunCatching {
            val response = httpClient.get("$baseUrl/api/v1/anime/releases/$releaseId") {
                header(HttpHeaders.Accept, "application/json")
            }
            if (response.status.isSuccess()) {
                json.decodeFromString<AniLibriaReleaseDetailsDto>(response.bodyAsText())
            } else {
                logger.warn("AniLibria get release $releaseId failed with status: ${response.status}")
                null
            }
        }.onFailure { error ->
            logger.error("Error getting AniLibria release details for id: $releaseId", error)
        }.getOrNull()
}
