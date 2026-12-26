package org.ensodai.avalonmediacard.plugins.lampac.domain.usecase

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
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacImdbId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacLanguageCode
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalImdbId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalInt
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalLanguage
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalLong
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSeason
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacText
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacBalancerQuery
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacMediaLookupIds
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacMediaLookupTitles
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacRepository
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacStreamQuery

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
    suspend fun execute(key: MediaKey): List<MediaStream> {
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure {
                context.logger.warn("Lampac: Failed to fetch TMDB metadata for $key: ${it.message.orEmpty()}")
            }
            .getOrNull() ?: return emptyList()
        val rawTitle = metadata.title.trim()
        if (rawTitle.isBlank()) return emptyList()
        val title = LampacText(rawTitle)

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
        title: LampacText
    ): List<LampacBalancer> {
        val originalLang = when (metadata.animeSubType) {
            AnimeSubType.JAPANESE_ANIME -> LampacOptionalLanguage.Present(LampacLanguageCode("ja"))
            AnimeSubType.CHINESE_DONGHUA -> LampacOptionalLanguage.Present(LampacLanguageCode("zh"))
            AnimeSubType.KOREAN_AENI -> LampacOptionalLanguage.Present(LampacLanguageCode("ko"))
            AnimeSubType.ANIME_INSPIRED, AnimeSubType.NOT_ANIME -> LampacOptionalLanguage.Absent
        }
        val yearOpt = resolveYear(metadata)
        val rawBalancers = repository.getAvailableBalancers(
            LampacBalancerQuery(
                titles = buildTitles(title, metadata, yearOpt),
                ids = buildIds(key, metadata),
                isSerial = key.type == EntityType.TV,
                isAnime = metadata.isAnime,
                originalLanguage = originalLang
            )
        )
        // Исключаем некаталогизированные видеохостинги (VK, Rutube) ради точных метаданных
        val filtered = rawBalancers.filterNot { it.id.value == "vkmovie" || it.id.value == "rutubemovie" }
        if (filtered.isEmpty()) {
            val yearLabel = when (yearOpt) {
                is LampacOptionalInt.Present -> yearOpt.value.toString()
                LampacOptionalInt.Absent -> ""
            }
            context.logger.info("Lampac: No curated balancers found for '${title.value}' ($yearLabel)")
        }
        return filtered
    }

    private suspend fun searchMovieStreams(
        key: MediaKey,
        balancers: List<LampacBalancer>,
        title: LampacText,
        metadata: MediaMetadata
    ): List<MediaStream> = coroutineScope {
        val titles = buildTitles(title, metadata, resolveYear(metadata))
        val ids = buildIds(key, metadata)

        balancers.map { balancer ->
            async {
                val streamInfos = repository.getMovieStreams(LampacStreamQuery(balancer.id, titles, ids))
                streamInfos.firstOrNull()?.let { defaultStream ->
                    buildMovieMediaStream(key, balancer, title, metadata, streamInfos, defaultStream)
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun buildMovieMediaStream(
        key: MediaKey,
        balancer: LampacBalancer,
        title: LampacText,
        metadata: MediaMetadata,
        streamInfos: List<LampacStreamInfo>,
        defaultStream: LampacStreamInfo
    ): MediaStream {
        val combinedAudioTracks = combineMovieAudioTracks(balancer, streamInfos, defaultStream)
        val singleNameOpt = combinedAudioTracks.firstOrNull()?.name
            ?.takeIf { it.isNotBlank() }
            ?.let { LampacOptionalText.Present(LampacText(it)) }
            ?: LampacOptionalText.Absent
        val voicesLabel = formatVoicesCountLabel(combinedAudioTracks.size, singleNameOpt).value
        val isDirect = defaultStream.streamUrl.value.contains(".mp4", ignoreCase = true)
        return MediaStream(
            id = "lampac_movie_${balancer.id.value}_${key.id}",
            title = "${title.value}$voicesLabel",
            url = defaultStream.streamUrl.value,
            type = if (isDirect) StreamType.DirectUrl else StreamType.Hls,
            quality = defaultStream.media.qualities.firstOrNull()?.label ?: "1080p",
            format = if (isDirect) "MP4" else "HLS",
            videoCodec = "H.264",
            sourceName = balancer.name.value,
            durationSeconds = metadata.runtime?.let { it * SECONDS_PER_MINUTE },
            isMapped = true,
            episodeName = "${balancer.name.value}$voicesLabel",
            episodePosterUrl = metadata.posterUrl,
            audioTracks = combinedAudioTracks,
            qualityVariants = defaultStream.media.qualities,
            subtitleTracks = defaultStream.media.subtitles,
            subFilterId = "balancer_${balancer.id.value}",
            subFilterLabel = balancer.name.value
        )
    }

    private fun combineMovieAudioTracks(
        balancer: LampacBalancer,
        streamInfos: List<LampacStreamInfo>,
        defaultStream: LampacStreamInfo
    ): List<AudioTrack> = if (streamInfos.size > 1) {
        streamInfos.mapIndexed { idx, info ->
            val label = (info.translation as? LampacOptionalText.Present)?.text?.value
                ?: "${balancer.name.value} #${idx + 1}"
            AudioTrack(id = "$idx", name = label, isDefault = idx == 0, url = info.streamUrl.value)
        }
    } else {
        defaultStream.media.audioTracks
    }

    private suspend fun searchSeriesStreams(
        key: MediaKey,
        balancers: List<LampacBalancer>,
        title: LampacText,
        metadata: MediaMetadata
    ): List<MediaStream> = coroutineScope {
        val titles = buildTitles(title, metadata, resolveYear(metadata))
        val ids = buildIds(key, metadata)

        balancers.map { balancer ->
            async {
                val seasons = repository.getSeasons(LampacStreamQuery(balancer.id, titles, ids))
                seasons.map { season -> buildSeriesSeasonStream(key, balancer, title, metadata, season) }
            }
        }.awaitAll().flatten().sortedWith(compareBy({ it.seasonNumber ?: SEASON_SORT_FALLBACK }, { it.sourceName }))
    }

    private fun buildSeriesSeasonStream(
        key: MediaKey,
        balancer: LampacBalancer,
        title: LampacText,
        metadata: MediaMetadata,
        season: LampacSeason
    ): MediaStream {
        val seasonNum = season.seasonNumber
        val audioTracks = season.voices.map { v ->
            AudioTrack(id = "${balancer.id.value}_${v.id.value}", name = v.name.value, isDefault = v.isActive)
        }
        val singleNameOpt = season.voices.firstOrNull()?.name
            ?.takeIf { it.value.isNotBlank() }
            ?.let(LampacOptionalText::Present)
            ?: LampacOptionalText.Absent
        val voicesLabel = formatVoicesCountLabel(season.voices.size, singleNameOpt).value
        val tmdbSeason = metadata.seasons.find { it.seasonNumber == seasonNum }
        val epTotal = tmdbSeason?.episodeCount
        val quality = (season.maxQuality as? LampacOptionalText.Present)?.text?.value ?: "1080p"
        return MediaStream(
            id = "lampac_season_${key.id}_${seasonNum}_${balancer.id.value}",
            title = "${title.value} • $seasonNum сезон$voicesLabel",
            url = season.url.value,
            type = StreamType.Hls,
            quality = quality,
            format = "HLS",
            videoCodec = "H.264",
            sourceName = balancer.name.value,
            isMapped = true,
            seasonNumber = seasonNum,
            episodeNumber = null,
            episodesCount = epTotal ?: 1,
            episodesTotal = epTotal,
            episodeName = "${balancer.name.value}$voicesLabel",
            episodePosterUrl = tmdbSeason?.posterUrl ?: metadata.posterUrl,
            audioTracks = audioTracks,
            subFilterId = "season_$seasonNum",
            subFilterLabel = "$seasonNum сезон"
        )
    }

    private fun resolveYear(metadata: MediaMetadata): LampacOptionalInt =
        metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
            ?.let(LampacOptionalInt::Present)
            ?: LampacOptionalInt.Absent

    private fun buildTitles(
        title: LampacText,
        metadata: MediaMetadata,
        year: LampacOptionalInt
    ): LampacMediaLookupTitles {
        val orig = metadata.originalTitle?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { LampacOptionalText.Present(LampacText(it)) }
            ?: LampacOptionalText.Absent
        return LampacMediaLookupTitles(title = title, originalTitle = orig, year = year)
    }

    private fun buildIds(key: MediaKey, metadata: MediaMetadata): LampacMediaLookupIds {
        val tmdb = key.id.substringAfterLast(":").toLongOrNull()
            ?.let(LampacOptionalLong::Present)
            ?: LampacOptionalLong.Absent
        val imdb = metadata.imdbId?.takeIf { it.isNotBlank() }
            ?.let { LampacOptionalImdbId.Present(LampacImdbId(it)) }
            ?: LampacOptionalImdbId.Absent
        return LampacMediaLookupIds(tmdbId = tmdb, imdbId = imdb, kinopoiskId = LampacOptionalLong.Absent)
    }

    private fun formatVoicesCountLabel(count: Int, singleName: LampacOptionalText): LampacText = LampacText(
        when {
            count > 1 -> " ($count ${pluralizeVoices(count).value})"
            count == 1 && singleName is LampacOptionalText.Present && singleName.text.value.isNotBlank() ->
                " (${singleName.text.value})"
            else -> ""
        }
    )

    private fun pluralizeVoices(count: Int): LampacText {
        val rem10 = count % PLURAL_BASE_DECIMAL
        val rem100 = count % PLURAL_BASE_CENTURY
        return LampacText(
            when {
                rem100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> "озвучек"
                rem10 == 1 -> "озвучка"
                rem10 in PLURAL_FEW_START..PLURAL_FEW_END -> "озвучки"
                else -> "озвучек"
            }
        )
    }
}
