package com.example.playback

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure helper + lifecycle coordinator for native Android Picture-in-Picture (zero overlay permission needed).
 * Keeps aspect ratio safely clamped inside Android's [1:2.39 .. 2.39:1] requirement.
 */
object VideoPipController {
    private const val MIN_RATIO = 0.42f
    private const val MAX_RATIO = 2.39f

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    @Volatile
    var isVideoActive: Boolean = false

    @Volatile
    var videoWidth: Int = 16

    @Volatile
    var videoHeight: Int = 9

    fun updatePipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun isPipSupported(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        }.getOrDefault(false)
    }

    fun computeSafeAspectRatio(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val raw = width.toFloat() / height.toFloat()
        return when {
            raw < MIN_RATIO -> Rational(42, 100)
            raw > MAX_RATIO -> Rational(239, 100)
            else -> {
                val scaledW = (raw * 100f).toInt().coerceIn(42, 239)
                Rational(scaledW, 100)
            }
        }
    }

    fun enterPipIfSupported(
        activity: Activity,
        width: Int = videoWidth,
        height: Int = videoHeight
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (!isPipSupported(activity)) return false
        return runCatching {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(computeSafeAspectRatio(width, height))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(isVideoActive)
            }
            activity.enterPictureInPictureMode(builder.build())
        }.getOrDefault(false)
    }

    fun syncAutoEnterParams(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (!isPipSupported(activity)) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(computeSafeAspectRatio(videoWidth, videoHeight))
                .setAutoEnterEnabled(isVideoActive)
                .build()
            activity.setPictureInPictureParams(params)
        }
    }
}
