package org.ensodai.avalonmediacard.plugins.anilibria.data.repository

import org.ensodai.avalonmediacard.plugins.anilibria.data.network.AniLibriaApiClient
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaDetailsLookup
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaEpisode
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaHlsStreams
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalDouble
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalInt
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalText
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaRelease
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaReleaseDetails
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaReleaseNames
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaSearchQuery
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaTextValue
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaTitle
import org.ensodai.avalonmediacard.plugins.anilibria.domain.repository.AniLibriaRepository

/**
 * **AniLibria Repository Implementation**
 */
class AniLibriaRepositoryImpl(
    private val apiClient: AniLibriaApiClient,
    private val baseUrl: String = "https://anilibria.top"
) : AniLibriaRepository {

    override suspend fun searchReleases(query: AniLibriaSearchQuery): List<AniLibriaRelease> {
        val dtos = apiClient.searchReleases(query.value)
        return dtos.map { dto ->
            val posterSrc = dto.poster?.src ?: dto.poster?.preview ?: dto.poster?.thumbnail
            val fullPosterUrl = if (!posterSrc.isNullOrBlank() && !posterSrc.startsWith("http")) {
                "$baseUrl$posterSrc"
            } else {
                posterSrc
            }

            AniLibriaRelease(
                id = dto.id,
                names = AniLibriaReleaseNames(
                    titleRu = AniLibriaTitle(dto.name?.main.orEmpty()),
                    titleEn = dto.name?.english.toOptionalText(),
                    alias = dto.alias.toOptionalText()
                ),
                year = dto.year.toOptionalInt(),
                posterUrl = fullPosterUrl.toOptionalText(),
                episodesTotal = dto.episodesTotal.toOptionalInt()
            )
        }
    }

    override suspend fun getReleaseDetails(releaseId: Long): AniLibriaDetailsLookup {
        val dto = apiClient.getReleaseDetails(releaseId) ?: return AniLibriaDetailsLookup.NotFound
        val episodes = dto.episodes.map { epDto ->
            AniLibriaEpisode(
                id = epDto.id.toOptionalText(),
                ordinal = epDto.ordinal,
                name = epDto.name.toOptionalText(),
                durationSeconds = epDto.duration.toOptionalDouble(),
                streams = AniLibriaHlsStreams(
                    hls1080 = epDto.streams.hls1080.toOptionalText(),
                    hls720 = epDto.streams.hls720.toOptionalText(),
                    hls480 = epDto.streams.hls480.toOptionalText()
                )
            )
        }

        val details = AniLibriaReleaseDetails(
            id = dto.id,
            names = AniLibriaReleaseNames(
                titleRu = AniLibriaTitle(dto.name?.main.orEmpty()),
                titleEn = dto.name?.english.toOptionalText(),
                alias = dto.alias.toOptionalText()
            ),
            year = dto.year.toOptionalInt(),
            episodes = episodes
        )
        return AniLibriaDetailsLookup.Found(details)
    }
}

private fun String?.toOptionalText(): AniLibriaOptionalText =
    if (this != null) AniLibriaOptionalText.Present(AniLibriaTextValue(this)) else AniLibriaOptionalText.Absent

private fun Int?.toOptionalInt(): AniLibriaOptionalInt =
    if (this != null) AniLibriaOptionalInt.Present(this) else AniLibriaOptionalInt.Absent

private fun Double?.toOptionalDouble(): AniLibriaOptionalDouble =
    if (this != null) AniLibriaOptionalDouble.Present(this) else AniLibriaOptionalDouble.Absent
