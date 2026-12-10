package org.ensodai.avalonmediacard.core.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.common.util.Log
import androidx.media3.exoplayer.Renderer
import android.os.Handler
import com.homesoft.exo.extractor.AviExtractorsFactory
import org.ensodai.avalonmediacard.contract.logging.AppLogging

@androidx.annotation.OptIn(UnstableApi::class)
object TorExoPlayerFactory {

    private val logger = AppLogging.logger("TorExoPlayerFactory")

    private const val MIN_BUFFER_MS = 60_000
    private const val MAX_BUFFER_MS = 120_000
    private const val BUFFER_FOR_PLAYBACK_MS = 2_000
    private const val BUFFER_FOR_REBUFFER_MS = 5_000
    private const val TARGET_BUFFER_BYTES = 120 * 1024 * 1024
    private const val EXTENSION_RENDERER_PREFERRED = 2
    private const val NETWORK_TIMEOUT_MS = 30_000
    private const val MIN_RETRY_COUNT = 5

    fun create(context: Context): ExoPlayer {
        val isFfmpegAvailable = androidx.media3.decoder.ffmpeg.FfmpegLibrary.isAvailable()
        val ffmpegVersion =
            if (isFfmpegAvailable) androidx.media3.decoder.ffmpeg.FfmpegLibrary.getVersion() else "N/A"
        logger.d { "FFmpeg Native Check: isAvailable=$isFfmpegAvailable, version=$ffmpegVersion" }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, BUFFER_FOR_PLAYBACK_MS, BUFFER_FOR_REBUFFER_MS)
            .setTargetBufferBytes(TARGET_BUFFER_BYTES)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(NETWORK_TIMEOUT_MS)
            .setReadTimeoutMs(NETWORK_TIMEOUT_MS)

        val mediaSourceFactory = DefaultMediaSourceFactory(context, AviExtractorsFactory())
            .setDataSourceFactory(DefaultDataSource.Factory(context, httpDataSourceFactory))
            .setLoadErrorHandlingPolicy(
                androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(MIN_RETRY_COUNT)
            )

        val player = ExoPlayer.Builder(context, buildRenderersFactory(context))
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()

        player.setSeekParameters(SeekParameters.EXACT)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        player.setAudioAttributes(audioAttributes, true)
        return player
    }

    private fun buildRenderersFactory(context: Context): DefaultRenderersFactory =
        object : DefaultRenderersFactory(context) {
            override fun buildVideoRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                eventHandler: Handler,
                eventListener: VideoRendererEventListener,
                allowedVideoJoiningTimeMs: Long,
                out: ArrayList<Renderer>
            ) {
                val customCodecSelector = MediaCodecSelector { mimeType, requiresSecure, requiresTunnel ->
                    val targetMimeType = if (mimeType == MimeTypes.VIDEO_DOLBY_VISION) {
                        Log.i("TorExoPlayerFactory", "Downgrading Dolby Vision to HEVC (HDR10)")
                        MimeTypes.VIDEO_H265
                    } else {
                        mimeType
                    }
                    MediaCodecUtil.getDecoderInfos(targetMimeType, requiresSecure, requiresTunnel)
                }
                super.buildVideoRenderers(
                    context,
                    extensionRendererMode,
                    customCodecSelector,
                    enableDecoderFallback,
                    eventHandler,
                    eventListener,
                    allowedVideoJoiningTimeMs,
                    out
                )
            }
        }.apply {
            setExtensionRendererMode(EXTENSION_RENDERER_PREFERRED)
            setEnableDecoderFallback(true)
        }
}
