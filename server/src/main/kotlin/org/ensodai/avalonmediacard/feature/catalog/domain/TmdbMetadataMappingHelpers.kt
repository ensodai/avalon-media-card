package org.ensodai.avalonmediacard.feature.catalog.domain

import org.ensodai.avalonmediacard.contract.model.ActorMetadata
import org.ensodai.avalonmediacard.contract.model.FilmographyCredit
import org.ensodai.avalonmediacard.contract.model.ProductionCompanyMetadata
import org.ensodai.avalonmediacard.contract.model.RelatedMediaMetadata
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TrailerMetadata
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCompanyResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCrewResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPersonCreditsResponse

private const val MAX_CAST_MEMBERS = 15

internal fun TmdbDetails.extractCast(): List<ActorMetadata> =
    (credits as? DomainOptional.Present)?.value?.cast?.sortedBy { it.order }?.take(MAX_CAST_MEMBERS)?.map { actor ->
        ActorMetadata(
            name = actor.name,
            originalName = actor.originalName ?: actor.name,
            character = actor.character,
            profileUrl = actor.profilePath.toProxyImageUrl("w185"),
            id = actor.id.toString()
        )
    }.orEmpty()

internal fun TmdbDetails.extractTrailers(): List<TrailerMetadata> =
    (videos as? DomainOptional.Present)?.value?.results?.filter { it.site == "YouTube" }?.map { video ->
        TrailerMetadata(
            name = video.name,
            videoUrl = "https://www.youtube.com/watch?v=${video.key}",
            type = video.type
        )
    }.orEmpty()

@JvmInline
internal value class RelatedMediaPrefix(val value: String)

@JvmInline
private value class CreditDepartment(val value: String)

@JvmInline
private value class CreditJobName(val value: String)

internal fun List<TmdbMovieDto>.toRelatedMedia(prefix: RelatedMediaPrefix): List<RelatedMediaMetadata> = map { item ->
    RelatedMediaMetadata(
        mediaId = "${prefix.value}${item.id}",
        title = item.title ?: item.name.orEmpty(),
        posterUrl = item.posterPath.toProxyImageUrl("w342")
    )
}

internal sealed interface OptionalDirectorCrew {
    data object Absent : OptionalDirectorCrew
    data class Present(val crew: TmdbCrewResponse) : OptionalDirectorCrew
}

internal fun TmdbDetails.extractDirector(): OptionalDirectorCrew {
    val crew = (credits as? DomainOptional.Present)?.value?.crew ?: return OptionalDirectorCrew.Absent
    val match = crew.firstOrNull { it.job == "Director" }
        ?: crew.firstOrNull { it.job == "Creator" }
        ?: crew.firstOrNull { it.job == "Executive Producer" }
    return match?.let(OptionalDirectorCrew::Present) ?: OptionalDirectorCrew.Absent
}

internal fun List<TmdbCompanyResponse>.toProductionCompanies(): List<ProductionCompanyMetadata> = map { company ->
    ProductionCompanyMetadata(
        id = company.id,
        name = company.name,
        logoUrl = company.logoPath.toProxyImageUrl("w200")
    )
}

internal fun TmdbDetails.Show.extractSeasons(): List<SeasonMetadata> = detail.seasons.map { season ->
    SeasonMetadata(
        id = season.id.toString(),
        seasonNumber = season.seasonNumber,
        name = season.name ?: "Season ${season.seasonNumber}",
        overview = season.overview,
        posterUrl = season.posterPath.toProxyImageUrl("w342"),
        episodeCount = season.episodeCount ?: 0,
        airDate = season.airDate
    )
}

internal fun TmdbDetails.buildLocalizedPosters(): Map<String, String> {
    val localized = mutableMapOf<String, String>()
    (images as? DomainOptional.Present)?.value?.posters?.forEach { img ->
        val url = img.filePath.toProxyImageUrl("w342") ?: return@forEach
        val lang = img.iso639?.lowercase()?.trim()
        val key = if (lang.isNullOrEmpty() || lang == "xx") "original" else lang
        localized.putIfAbsent(key, url)
    }
    (posterPath as? DomainOptional.Present)?.value?.value?.toProxyImageUrl("w342")
        ?.let { localized.putIfAbsent("auto", it) }
    return localized
}

internal fun TmdbDetails.buildLocalizedOverviews(): Map<String, String> {
    val localized = mutableMapOf<String, String>()
    (translations as? DomainOptional.Present)?.value?.translations?.forEach { item ->
        val lang = item.iso639?.lowercase()?.trim()
        val text = item.data?.overview?.trim()
        if (!lang.isNullOrBlank() && !text.isNullOrBlank()) {
            localized.putIfAbsent(lang, text)
        }
    }
    (overview as? DomainOptional.Present)?.value?.value?.trim()?.takeIf { it.isNotBlank() }
        ?.let { localized.putIfAbsent("auto", it) }
    return localized
}

internal fun TmdbPersonCreditsResponse.toFilmographyCredits(): List<FilmographyCredit> {
    val result = mutableListOf<FilmographyCredit>()
    result += mapCrewCredits(setOf("Director"), CreditDepartment("Directing"), CreditJobName("Director"))
    result += mapCrewCredits(
        setOf("Writer", "Screenplay", "Story"),
        CreditDepartment("Writing"),
        CreditJobName("Writer")
    )
    result += mapCrewCredits(
        setOf("Producer", "Executive Producer"),
        CreditDepartment("Production"),
        CreditJobName("Producer")
    )
    result += cast.sortedByDescending { it.voteAverage ?: 0.0 }.distinctBy { it.id }.map { movie ->
        FilmographyCredit(
            mediaId = movie.id.toString(),
            title = movie.title ?: movie.name.orEmpty(),
            posterUrl = movie.posterPath.toProxyImageUrl("w342"),
            releaseDate = null,
            mediaType = movie.mediaType.orEmpty(),
            department = "Acting",
            jobOrCharacter = movie.character ?: if (movie.mediaType == "tv") "TV" else "Movie"
        )
    }
    return result
}

private fun TmdbPersonCreditsResponse.mapCrewCredits(
    jobs: Set<String>,
    department: CreditDepartment,
    fallbackJob: CreditJobName
): List<FilmographyCredit> = crew
    .filter { it.job in jobs }
    .sortedByDescending { it.voteAverage ?: 0.0 }
    .distinctBy { it.id }
    .map { movie ->
        FilmographyCredit(
            mediaId = movie.id.toString(),
            title = movie.title ?: movie.name.orEmpty(),
            posterUrl = movie.posterPath.toProxyImageUrl("w342"),
            releaseDate = null,
            mediaType = movie.mediaType.orEmpty(),
            department = department.value,
            jobOrCharacter = movie.job ?: fallbackJob.value
        )
    }
