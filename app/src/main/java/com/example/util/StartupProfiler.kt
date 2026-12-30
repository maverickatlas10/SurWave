package com.example.util

import android.os.SystemClock
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight startup & loading milestone logger (tag: "SurWavePerf") for
 * real-device timing measurements with zero allocation overhead in steady state.
 */
object StartupProfiler {
    private const val TAG = "SurWavePerf"

    @Volatile
    private var appStartElapsedMs: Long = SystemClock.elapsedRealtime()
    private val loggedOnce = ConcurrentHashMap<String, Boolean>()

    fun markAppStart() {
        appStartElapsedMs = SystemClock.elapsedRealtime()
        loggedOnce.clear()
        log("app_start", 0L)
    }

    fun markOnce(milestone: String, extra: String = "") {
        if (loggedOnce.putIfAbsent(milestone, true) == null) {
            val delta = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(0L)
            log(milestone, delta, extra)
        }
    }

    fun recordDuration(operation: String, durationMs: Long, extra: String = "") {
        val sinceStart = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(0L)
        runCatching {
            Log.i(TAG, "$operation took ${durationMs}ms (t=${sinceStart}ms)${if (extra.isNotBlank()) " | $extra" else ""}")
        }
    }

    private fun log(milestone: String, elapsedMs: Long, extra: String = "") {
        runCatching {
            Log.i(TAG, "$milestone at t=${elapsedMs}ms${if (extra.isNotBlank()) " | $extra" else ""}")
        }
    }
}
