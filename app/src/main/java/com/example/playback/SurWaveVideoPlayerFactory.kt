package com.example.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

/**
 * Seeking accuracy profile for SurWave's Video Player:
 * - [FAST]: Closest keyframe sync (`CLOSEST_SYNC`) for snappy timeline drags, double-taps, and large files.
 * - [BACKWARD_SYNC]: Preceding keyframe (`PREVIOUS_SYNC`) for clean start/restart seeks.
 * - [EXACT]: Frame-accurate seeking strictly for precision A-B repeat boundaries.
 */
enum class VideoSeekPrecision {
    FAST,
    BACKWARD_SYNC,
    EXACT
}

/**
 * Shared hardened ExoPlayer factory for SurWave's Video Player and Floating Overlay:
 * - Uses NextLib's NextRenderersFactory (FFmpeg VIDEO + AUDIO + SUBTITLE decoders) alongside
 *   hardware MediaCodec decoders so MKV, MEV, AVI, MOV, WMV, WebM, MPEG-2/4, H.264, HEVC 10-bit,
 *   TS/M2TS, FLV, RMVB, DivX, Xvid, AC3, E-AC3, DTS, TrueHD, WMA, MP2, FLAC & legacy codecs play cleanly.
 * - Uses SeekParameters.CLOSEST_SYNC by default for responsive large-file seeking without decoder stalls.
 * - Uses a balanced DefaultLoadControl with a 15s keyframe-aligned back buffer so backward -10s double-taps
 *   resolve directly from RAM without re-reading local storage, and fast 1.0s/1.5s playback resume buffers.
 * - Defaults to EXTENSION_RENDERER_MODE_ON (hardware first, FFmpeg fallback) for low battery usage,
 *   and supports preferSoftware = true (EXTENSION_RENDERER_MODE_PREFER) for automatic one-shot fallback.
 */
@OptIn(UnstableApi::class)
object SurWaveVideoPlayerFactory {

    internal const val MIN_BUFFER_MS = 15_000
    internal const val MAX_BUFFER_MS = 45_000
    internal const val BUFFER_FOR_PLAYBACK_MS = 1_000
    internal const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 1_500
    internal const val BACK_BUFFER_MS = 15_000

    val SUPPORTED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "mev", "mov", "qt", "webm", "avi", "wmv",
        "mpeg", "mpg", "mpeg2", "mpg2", "mpe", "mpv", "mpeg4", "m2v", "m4v", "m2p",
        "ts", "m2ts", "mts", "trp", "tp", "mxf",
        "asf", "divx", "xvid", "vob", "tod", "mod", "dv",
        "flv", "f4v", "3gp", "3gpp", "3g2", "3gp2", "ogv", "ogm",
        "rm", "rmvb", "dat"
    )

    fun resolveSeekParameters(precision: VideoSeekPrecision): SeekParameters = when (precision) {
        VideoSeekPrecision.FAST -> SeekParameters.CLOSEST_SYNC
        VideoSeekPrecision.BACKWARD_SYNC -> SeekParameters.PREVIOUS_SYNC
        VideoSeekPrecision.EXACT -> SeekParameters.EXACT
    }

    internal fun buildOptimizedLoadControl(): DefaultLoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
            )
            .setBackBuffer(BACK_BUFFER_MS, /* retainBackBufferFromKeyframe = */ true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

    fun create(context: Context, preferSoftware: Boolean = false): ExoPlayer {
        val appContext = context.applicationContext
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS or
                    DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS
            )

        val renderersFactory = NextRenderersFactory(appContext)
            .setExtensionRendererMode(
                if (preferSoftware) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(FallbackAwareCodecSelector)

        val mediaSourceFactory = DefaultMediaSourceFactory(appContext, extractorsFactory)
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        return ExoPlayer.Builder(appContext, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(buildOptimizedLoadControl())
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekParameters(resolveSeekParameters(VideoSeekPrecision.FAST))
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
    }

    /**
     * Queries default MediaCodec decoders first, placing software decoders behind hardware ones
     * so hardware acceleration is used when available and legacy software decoders remain ready
     * for automatic fallback when a hardware decoder rejects older codecs/profiles.
     */
    private val FallbackAwareCodecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val primary = MediaCodecSelector.DEFAULT.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder
        )
        if (primary.isNotEmpty() || (!requiresSecureDecoder && !requiresTunnelingDecoder)) {
            orderHardwareFirst(primary)
        } else {
            // Retry without tunneling/secure constraints for legacy streams
            orderHardwareFirst(
                MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, false, false)
            )
        }
    }

    internal fun orderHardwareFirst(decoders: List<MediaCodecInfo>): List<MediaCodecInfo> {
        if (decoders.size <= 1) return decoders
        val (software, hardware) = decoders.partition { info ->
            val name = info.name.lowercase()
            name.startsWith("omx.google.") ||
                name.startsWith("c2.android.") ||
                name.contains(".sw.") ||
                name.contains("ffmpeg")
        }
        return hardware + software
    }

    fun resolveFormatLabel(displayName: String, mimeType: String): String {
        val ext = displayName.substringAfterLast('.', "").uppercase()
        return when {
            ext == "M2TS" || ext == "MTS" -> "M2TS"
            ext == "TS" || ext == "TRP" || ext == "TP" -> "TS"
            ext == "MEV" -> "MEV"
            ext == "MPEG" || ext == "MPG" || ext == "MPEG2" || ext == "MPG2" ||
                ext == "MPE" || ext == "MPV" || ext == "M2V" || ext == "M2P" ||
                ext == "VOB" || ext == "TOD" || ext == "MOD" -> "MPEG-2"
            ext == "MPEG4" || ext == "M4V" -> "MPEG-4"
            ext == "ASF" || ext == "WMV" -> "WMV"
            ext == "DIVX" || ext == "XVID" || ext == "AVI" -> "AVI"
            ext == "QT" || ext == "MOV" -> "MOV"
            ext == "3GP2" || ext == "3G2" || ext == "3GPP" || ext == "3GP" -> "3GP"
            ext.isNotBlank() && ext.length <= 5 -> ext
            mimeType.contains("matroska", true) || mimeType.contains("mkv", true) -> "MKV"
            mimeType.contains("webm", true) -> "WEBM"
            mimeType.contains("quicktime", true) -> "MOV"
            mimeType.contains("mp2t", true) -> "TS"
            mimeType.contains("mpeg", true) -> "MPEG-2"
            mimeType.contains("x-ms-wmv", true) || mimeType.contains("x-ms-asf", true) -> "WMV"
            mimeType.contains("x-msvideo", true) || mimeType.contains("avi", true) -> "AVI"
            mimeType.contains("divx", true) -> "AVI"
            mimeType.contains("3gpp", true) -> "3GP"
            mimeType.contains("realmedia", true) -> "RMVB"
            else -> "MP4"
        }
    }
}
