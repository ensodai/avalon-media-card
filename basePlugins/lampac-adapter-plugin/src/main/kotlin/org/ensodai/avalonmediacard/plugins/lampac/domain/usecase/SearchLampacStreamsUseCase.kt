package org.ensodai.avalonmediacard.plugins.lampac.domain.usecase

import kotlin.uuid.Uuid
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.ensodai.avalonmediacard.contract.classification.AnimeSubType
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacBalancer
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSeason
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacRepository

private const val YEAR_PREFIX_LENGTH = 4
private const val SECONDS_PER_MINUTE = 60.0
private const val SEASON_SORT_FALLBACK = 99
private const val PLURAL_BASE_DECIMAL = 10
private const val PLURAL_BASE_CENTURY = 100
private const val PLURAL_TEEN_START = 11
private const val PLURAL_TEEN_END = 19
private const val PLURAL_FEW_START = 2
private const val PLURAL_FEW_END = 4

class SearchLampacStreamsUseCase(
    private val context: PluginContext,
    private val repository: LampacRepository
) {
    suspend fun execute(key: MediaKey, season: Int?, episode: Int?, userId: Uuid?): List<MediaStream> {
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure { context.logger.warn("Lampac: Failed to fetch TMDB metadata for $key: ${it.message}") }
            .getOrNull()
        val title = metadata?.title?.trim().orEmpty()
        if (title.isBlank() || metadata == null) return emptyList()

        val balancers = fetchCuratedBalancers(key, metadata, title)
        return when {
            balancers.isEmpty() -> emptyList()
            key.type == EntityType.TV -> searchSeriesStreams(key, balancers, title, metadata)
            else -> searchMovieStreams(key, balancers, title, metadata)
        }
    }

    private suspend fun fetchCuratedBalancers(
        key: MediaKey,
        metadata: MediaMetadata,
        title: String
    ): List<LampacBalancer> {
        val originalLang = when (metadata.animeSubType) {
            AnimeSubType.JAPANESE_ANIME -> "ja"
            AnimeSubType.CHINESE_DONGHUA -> "zh"
            AnimeSubType.KOREAN_AENI -> "ko"
            else -> null
        }
        val year = metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
        val rawBalancers = repository.getAvailableBalancers(
            title = title,
            originalTitle = metadata.originalTitle?.trim(),
            year = year,
            tmdbId = key.id.substringAfterLast(":").toLongOrNull(),
            imdbId = metadata.imdbId?.takeIf { it.isNotBlank() },
            isSerial = key.type == EntityType.TV,
            isAnime = metadata.isAnime,
            originalLanguage = originalLang
        )
        // Исключаем некаталогизированные видеохостинги (VK, Rutube) ради точных метаданных
        val filtered = rawBalancers.filterNot { it.id == "vkmovie" || it.id == "rutubemovie" }
        if (filtered.isEmpty()) {
            context.logger.info("Lampac: No curated balancers found for '$title' ($year)")
        }
        return filtered
    }

    private suspend fun searchMovieStreams(
        key: MediaKey,
        balancers: List<LampacBalancer>,
        title: String,
        metadata: MediaMetadata
    ): List<MediaStream> = coroutineScope {
        val year = metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
        val tmdbId = key.id.substringAfterLast(":").toLongOrNull()
        val imdbId = metadata.imdbId?.takeIf { it.isNotBlank() }

        balancers.map { balancer ->
            async {
                val streamInfos = repository.getMovieStreams(
                    balancer = balancer.id,
                    title = title,
                    originalTitle = metadata.originalTitle?.trim(),
                    year = year,
                    tmdbId = tmdbId,
                    imdbId = imdbId
                )
                streamInfos.firstOrNull()?.let { defaultStream ->
                    buildMovieMediaStream(key, balancer, title, metadata, streamInfos, defaultStream)
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun buildMovieMediaStream(
        key: MediaKey,
        balancer: LampacBalancer,
        title: String,
        metadata: MediaMetadata,
        streamInfos: List<LampacStreamInfo>,
        defaultStream: LampacStreamInfo
    ): MediaStream {
        val combinedAudioTracks = if (streamInfos.size > 1) {
            streamInfos.mapIndexed { idx, info ->
                AudioTrack(
                    id = "$idx",
                    name = info.translation ?: "${balancer.name} #${idx + 1}",
                    isDefault = idx == 0,
                    url = info.streamUrl
                )
            }
        } else {
            defaultStream.audioTracks
        }
        val voicesLabel = formatVoicesCountLabel(
            count = combinedAudioTracks.size,
            singleName = combinedAudioTracks.firstOrNull()?.name
        )
        val isDirect = defaultStream.streamUrl.contains(".mp4", ignoreCase = true)
        return MediaStream(
            id = "lampac_movie_${balancer.id}_${key.id}",
            title = "$title$voicesLabel",
            url = defaultStream.streamUrl,
            type = if (isDirect) StreamType.DirectUrl else StreamType.Hls,
            quality = defaultStream.qualities.firstOrNull()?.label ?: "1080p",
            format = if (isDirect) "MP4" else "HLS",
            videoCodec = "H.264",
            sourceName = balancer.name,
            durationSeconds = metadata.runtime?.let { it * SECONDS_PER_MINUTE },
            isMapped = true,
            episodeName = "${balancer.name}$voicesLabel",
            episodePosterUrl = metadata.posterUrl,
            audioTracks = combinedAudioTracks,
            qualityVariants = defaultStream.qualities,
            subtitleTracks = defaultStream.subtitles,
            subFilterId = "balancer_${balancer.id}",
            subFilterLabel = balancer.name
        )
    }

    private suspend fun searchSeriesStreams(
        key: MediaKey,
        balancers: List<LampacBalancer>,
        title: String,
        metadata: MediaMetadata
    ): List<MediaStream> = coroutineScope {
        val year = metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
        val tmdbId = key.id.substringAfterLast(":").toLongOrNull()
        val imdbId = metadata.imdbId?.takeIf { it.isNotBlank() }

        balancers.map { balancer ->
            async {
                val seasons = repository.getSeasons(
                    balancer = balancer.id,
                    title = title,
                    originalTitle = metadata.originalTitle?.trim(),
                    year = year,
                    tmdbId = tmdbId,
                    imdbId = imdbId
                )
                seasons.map { season -> buildSeriesSeasonStream(key, balancer, title, metadata, season) }
            }
        }.awaitAll().flatten().sortedWith(compareBy({ it.seasonNumber ?: SEASON_SORT_FALLBACK }, { it.sourceName }))
    }

    private fun buildSeriesSeasonStream(
        key: MediaKey,
        balancer: LampacBalancer,
        title: String,
        metadata: MediaMetadata,
        season: LampacSeason
    ): MediaStream {
        val seasonNum = season.seasonNumber
        val audioTracks = season.voices.map { v ->
            AudioTrack(id = "${balancer.id}_${v.id}", name = v.name, isDefault = v.isActive)
        }
        val voicesLabel = formatVoicesCountLabel(
            count = season.voices.size,
            singleName = season.voices.firstOrNull()?.name
        )
        val tmdbSeason = metadata.seasons.find { it.seasonNumber == seasonNum }
        val epTotal = tmdbSeason?.episodeCount
        return MediaStream(
            id = "lampac_season_${key.id}_${seasonNum}_${balancer.id}",
            title = "$title • $seasonNum сезон$voicesLabel",
            url = season.url,
            type = StreamType.Hls,
            quality = season.maxQuality ?: "1080p",
            format = "HLS",
            videoCodec = "H.264",
            sourceName = balancer.name,
            isMapped = true,
            seasonNumber = seasonNum,
            episodeNumber = null,
            episodesCount = epTotal ?: 1,
            episodesTotal = epTotal,
            episodeName = "${balancer.name}$voicesLabel",
            episodePosterUrl = tmdbSeason?.posterUrl ?: metadata.posterUrl,
            audioTracks = audioTracks,
            subFilterId = "season_$seasonNum",
            subFilterLabel = "$seasonNum сезон"
        )
    }

    private fun formatVoicesCountLabel(count: Int, singleName: String?): String = when {
        count > 1 -> " ($count ${pluralizeVoices(count)})"
        count == 1 && !singleName.isNullOrBlank() -> " ($singleName)"
        else -> ""
    }

    private fun pluralizeVoices(count: Int): String {
        val rem10 = count % PLURAL_BASE_DECIMAL
        val rem100 = count % PLURAL_BASE_CENTURY
        return when {
            rem100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> "озвучек"
            rem10 == 1 -> "озвучка"
            rem10 in PLURAL_FEW_START..PLURAL_FEW_END -> "озвучки"
            else -> "озвучек"
        }
    }
}
