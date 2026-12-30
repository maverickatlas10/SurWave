package com.example.data.model

import java.util.Locale

enum class VideoScaleMode(val code: String) {
    FIT("fit"),
    FILL("fill"),
    CROP("crop"),
    STRETCH("stretch"),
    RATIO_16_9("16_9"),
    RATIO_4_3("4_3"),
    ORIGINAL("original");

    fun next(): VideoScaleMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromCode(code: String?): VideoScaleMode =
            entries.firstOrNull { it.code == code } ?: FIT
    }
}

data class VideoAbRepeatState(
    val pointAMs: Long? = null,
    val pointBMs: Long? = null
) {
    val isActive: Boolean
        get() = pointAMs != null && pointBMs != null && pointBMs > pointAMs

    val hasPointAOnly: Boolean
        get() = pointAMs != null && pointBMs == null

    fun nextStep(currentMs: Long, durationMs: Long): VideoAbRepeatState {
        val safePos = currentMs.coerceAtLeast(0L).let { pos ->
            if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
        }
        return when {
            pointAMs == null -> VideoAbRepeatState(pointAMs = safePos, pointBMs = null)
            pointBMs == null -> {
                val a = pointAMs
                val start = minOf(a, safePos)
                var end = maxOf(a, safePos)
                if (end - start < 500L) {
                    val maxDur = if (durationMs > 0L) durationMs else start + 5_000L
                    end = (start + 2_000L).coerceAtMost(maxDur)
                    if (end <= start) return VideoAbRepeatState()
                }
                VideoAbRepeatState(pointAMs = start, pointBMs = end)
            }
            else -> VideoAbRepeatState()
        }
    }

    fun shouldLoopBack(currentMs: Long): Long? {
        val a = pointAMs ?: return null
        val b = pointBMs ?: return null
        if (b <= a) return null
        return if (currentMs >= b) a else null
    }
}

data class VideoTechMeta(
    val width: Int = 0,
    val height: Int = 0,
    val bitrateBps: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val formatLabel: String = ""
) {
    val resolutionBadge: String
        get() = when {
            width >= 3800 || height >= 2100 -> "4K"
            width >= 2500 || height >= 1400 -> "2K"
            width >= 1900 || height >= 1000 -> "1080P"
            width >= 1200 || height >= 700 -> "720P"
            width >= 800 || height >= 480 -> "480P"
            height > 0 -> "${height}P"
            else -> ""
        }

    fun formatSummaryLine(fallbackResolution: String = "", fallbackFormat: String = ""): String {
        val parts = mutableListOf<String>()
        val res = resolutionBadge.ifBlank { fallbackResolution.trim() }
        if (res.isNotEmpty() && !res.equals("Unknown", ignoreCase = true)) {
            parts.add(res)
        }
        val br = formatBitrate(bitrateBps)
        if (br.isNotEmpty()) parts.add(br)
        val sz = formatBytes(fileSizeBytes)
        if (sz.isNotEmpty()) parts.add(sz)
        if (parts.isEmpty() && fallbackFormat.isNotBlank()) {
            parts.add(fallbackFormat.uppercase(Locale.US))
        }
        return parts.joinToString(" • ")
    }

    companion object {
        fun formatBitrate(bps: Long): String {
            if (bps <= 0L) return ""
            return if (bps >= 1_000_000L) {
                val mbps = bps / 1_000_000.0
                if (mbps >= 100.0) String.format(Locale.US, "%.0fMbps", mbps)
                else String.format(Locale.US, "%.1fMbps", mbps)
            } else {
                String.format(Locale.US, "%dkbps", (bps / 1000L).coerceAtLeast(1L))
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return ""
            val kb = 1024.0
            val mb = kb * 1024.0
            val gb = mb * 1024.0
            return when {
                bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
                bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
                bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
}
