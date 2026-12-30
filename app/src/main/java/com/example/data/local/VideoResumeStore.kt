package com.example.data.local

import android.content.Context
import com.example.data.model.VideoScaleMode

/**
 * Instant synchronous local store for video playback resume positions and preferred
 * scaling/loop settings. Avoids Room schema migrations and eliminates frame-0 jump on resume.
 */
object VideoResumeStore {
    private const val PREFS_NAME = "surwave_video_resume"
    private const val KEY_PREFIX_POS = "pos_"
    private const val KEY_PREFIX_DUR = "dur_"
    private const val KEY_SCALE_MODE = "preferred_scale_mode"
    private const val KEY_LOOP_ENABLED = "preferred_loop_enabled"
    private const val MIN_RESUME_MS = 1_500L
    private const val END_CLEAR_MARGIN_MS = 3_000L
    private const val END_CLEAR_RATIO = 0.98f

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePosition(context: Context, videoKey: String, positionMs: Long, durationMs: Long) {
        if (videoKey.isBlank()) return
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val nearEnd = safeDur > 5_000L && (
            (safeDur - safePos) <= END_CLEAR_MARGIN_MS ||
                safePos.toFloat() / safeDur.toFloat() >= END_CLEAR_RATIO
            )
        runCatching {
            val editor = prefs(context).edit()
            if (safePos < MIN_RESUME_MS || nearEnd) {
                editor.remove(KEY_PREFIX_POS + videoKey)
                editor.remove(KEY_PREFIX_DUR + videoKey)
            } else {
                editor.putLong(KEY_PREFIX_POS + videoKey, safePos)
                if (safeDur > 0L) editor.putLong(KEY_PREFIX_DUR + videoKey, safeDur)
            }
            editor.apply()
        }
    }

    fun getResumePosition(context: Context, videoKey: String): Long {
        if (videoKey.isBlank()) return 0L
        return runCatching {
            val p = prefs(context)
            val pos = p.getLong(KEY_PREFIX_POS + videoKey, 0L).coerceAtLeast(0L)
            val dur = p.getLong(KEY_PREFIX_DUR + videoKey, 0L).coerceAtLeast(0L)
            if (pos < MIN_RESUME_MS) return 0L
            if (dur > 5_000L && ((dur - pos) <= END_CLEAR_MARGIN_MS || pos.toFloat() / dur.toFloat() >= END_CLEAR_RATIO)) {
                return 0L
            }
            pos
        }.getOrDefault(0L)
    }

    fun clearPosition(context: Context, videoKey: String) {
        if (videoKey.isBlank()) return
        runCatching {
            prefs(context).edit()
                .remove(KEY_PREFIX_POS + videoKey)
                .remove(KEY_PREFIX_DUR + videoKey)
                .apply()
        }
    }

    fun saveScaleMode(context: Context, mode: VideoScaleMode) {
        runCatching { prefs(context).edit().putString(KEY_SCALE_MODE, mode.code).apply() }
    }

    fun getScaleMode(context: Context): VideoScaleMode =
        runCatching { VideoScaleMode.fromCode(prefs(context).getString(KEY_SCALE_MODE, null)) }
            .getOrDefault(VideoScaleMode.FIT)

    fun saveLoopEnabled(context: Context, enabled: Boolean) {
        runCatching { prefs(context).edit().putBoolean(KEY_LOOP_ENABLED, enabled).apply() }
    }

    fun getLoopEnabled(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_LOOP_ENABLED, false) }.getOrDefault(false)
}
