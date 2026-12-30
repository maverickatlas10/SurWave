package com.example.data.model

import androidx.annotation.DrawableRes

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    BANGLA("bn", "বাংলা");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ThemeMode(val code: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code == code } ?: DARK
    }
}

enum class LibraryDensity(val code: String) {
    SMALL("small"),
    MEDIUM("medium"),
    BIG("big");

    companion object {
        fun fromCode(code: String?): LibraryDensity =
            entries.firstOrNull { it.code == code } ?: MEDIUM
    }
}

enum class CustomBgStyle(val code: String) {
    WALLPAPER("wallpaper"),
    SPOTLIGHT("spotlight");

    companion object {
        fun fromCode(code: String?): CustomBgStyle =
            entries.firstOrNull { it.code == code } ?: WALLPAPER
    }
}

enum class NotificationStyleMode(val code: String) {
    SYSTEM_MEDIA("system_media"),
    LIQUID_CRYSTAL("liquid_crystal");

    companion object {
        fun fromCode(code: String?): NotificationStyleMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM_MEDIA
    }
}

data class AccentPreset(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val colorHex: Long,
    val secondaryHex: Long,
    val darkBgHex: Long,
    val darkSurfaceHex: Long,
    val lightBgHex: Long,
    val lightSurfaceHex: Long
)

object AccentPresets {
    val ALL: List<AccentPreset> = listOf(
        // 1. Classic neutral charcoal (matches video white-ring default)
        AccentPreset(
            id = "classic",
            labelEn = "Classic",
            labelBn = "ক্লাসিক",
            colorHex = 0xFF3B82F6,
            secondaryHex = 0xFF10B981,
            darkBgHex = 0xFF0E1015,
            darkSurfaceHex = 0xFF181B22,
            lightBgHex = 0xFFF4F6FA,
            lightSurfaceHex = 0xFFFFFFFF
        ),
        // 2. Ocean Blue (matches video 0:15)
        AccentPreset(
            id = "blue",
            labelEn = "Ocean",
            labelBn = "ওশান",
            colorHex = 0xFF2196F3,
            secondaryHex = 0xFF38BDF8,
            darkBgHex = 0xFF08192B,
            darkSurfaceHex = 0xFF102A43,
            lightBgHex = 0xFFEAF4FF,
            lightSurfaceHex = 0xFFF8FBFF
        ),
        // 3. Emerald Green (matches video 0:16-0:17)
        AccentPreset(
            id = "teal",
            labelEn = "Emerald",
            labelBn = "এমেরাল্ড",
            colorHex = 0xFF10B981,
            secondaryHex = 0xFF34D399,
            darkBgHex = 0xFF081F17,
            darkSurfaceHex = 0xFF103226,
            lightBgHex = 0xFFEAFAF3,
            lightSurfaceHex = 0xFFF7FEFA
        ),
        // 4. Orchid / Magenta Pink (matches video 0:09-0:10 & 0:19)
        AccentPreset(
            id = "pink",
            labelEn = "Orchid",
            labelBn = "অর্কিড",
            colorHex = 0xFFD946EF,
            secondaryHex = 0xFFEC4899,
            darkBgHex = 0xFF220E28,
            darkSurfaceHex = 0xFF34163D,
            lightBgHex = 0xFFFCEBFF,
            lightSurfaceHex = 0xFFFFF7FF
        ),
        // 5. Sunset Coral / Orange (matches video 0:11-0:13)
        AccentPreset(
            id = "coral",
            labelEn = "Sunset",
            labelBn = "সানসেট",
            colorHex = 0xFFF48C63,
            secondaryHex = 0xFFFB923C,
            darkBgHex = 0xFF25150F,
            darkSurfaceHex = 0xFF382118,
            lightBgHex = 0xFFFFF1EB,
            lightSurfaceHex = 0xFFFFF9F6
        ),
        // 6. Deep Crimson Rose (matches video 0:14)
        AccentPreset(
            id = "crimson",
            labelEn = "Crimson",
            labelBn = "ক্রিমসন",
            colorHex = 0xFFF43F5E,
            secondaryHex = 0xFFFA2D55,
            darkBgHex = 0xFF280E14,
            darkSurfaceHex = 0xFF3D161F,
            lightBgHex = 0xFFFFECEF,
            lightSurfaceHex = 0xFFFFF7F8
        )
    )

    fun byId(id: String?): AccentPreset =
        ALL.firstOrNull { it.id == id } ?: ALL.first()
}

enum class LibraryTab {
    VIDEOS, SONGS, FOLDERS, ARTISTS, ALBUMS
}

enum class SortOption {
    TITLE, ARTIST, DURATION, RECENT
}

enum class GroupSortOption {
    NEWEST, MOST_PLAYED, A_TO_Z, MOST_COUNT
}

enum class MainTab {
    HOME, LIBRARY, PLAYLISTS
}

enum class RepeatModeState {
    OFF, ALL, ONE
}

data class AbRepeatState(
    val startMs: Long? = null,
    val endMs: Long? = null
) {
    val isActive: Boolean get() = startMs != null && endMs != null && endMs > startMs
}

data class AudioFormatInfo(
    val codecLabel: String = "",
    val sampleRateHz: Int = 0,
    val bitrateBps: Int = 0,
    val channelCount: Int = 0,
    val isFloatPcm: Boolean = false
) {
    val sampleRateKhz: String
        get() = if (sampleRateHz > 0) {
            val khz = sampleRateHz / 1000.0
            if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
        } else ""

    val bitrateKbps: String
        get() = if (bitrateBps > 0) "${bitrateBps / 1000} kbps" else ""

    val isHiRes: Boolean
        get() = sampleRateHz >= 48_000 ||
            bitrateBps >= 500_000 ||
            codecLabel.contains("FLAC", true) ||
            codecLabel.contains("WAV", true) ||
            codecLabel.contains("PCM", true) ||
            codecLabel.contains("ALAC", true)

    fun badgeText(fallback: String = ""): String {
        val parts = buildList {
            if (codecLabel.isNotBlank()) add(codecLabel) else if (fallback.isNotBlank()) add(fallback)
            if (sampleRateHz >= 44_100) add(sampleRateKhz)
            if (isFloatPcm) add("Hi-Res")
        }
        return parts.joinToString(" • ")
    }
}

data class Track(
    val id: String,
    val title: String,
    val titleBn: String = title,
    val artist: String,
    val artistBn: String = artist,
    val album: String,
    val albumArtist: String = artist,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val uri: String,
    val artworkUri: String? = null,
    @DrawableRes val artworkRes: Int? = null,
    val primaryGlowHex: Long = 0xFFFA2D55,
    val secondaryGlowHex: Long = 0xFF00D4B4,
    val isDemo: Boolean = false,
    val dateAddedSec: Long = 0L,
    val genre: String = "",
    val formatLabel: String = "WAV",
    val defaultLyricsLrc: String = "",
    val filePath: String = ""
) {
    fun localizedTitle(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) titleBn else title

    fun localizedArtist(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) artistBn else artist

    val hasBuiltInLyrics: Boolean get() = defaultLyricsLrc.isNotBlank()
}

data class VideoItem(
    val id: String,
    val title: String,
    val uri: String,
    val durationMs: Long = 0L,
    val formatLabel: String = "MP4",
    val resolutionLabel: String = "720P",
    @DrawableRes val thumbnailRes: Int? = null,
    val isDemo: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

data class AlbumGroup(
    val name: String,
    val artist: String,
    val tracks: List<Track>,
    val artworkUri: String? = null,
    @DrawableRes val artworkRes: Int? = null,
    val primaryGlowHex: Long = 0xFFFA2D55,
    val secondaryGlowHex: Long = 0xFF7C5CFF
)

data class ArtistGroup(
    val name: String,
    val nameBn: String = name,
    val tracks: List<Track>,
    val albumCount: Int,
    val artworkUri: String? = null,
    @DrawableRes val artworkRes: Int? = null,
    val primaryGlowHex: Long = 0xFF00D4B4
)

data class FolderGroup(
    val name: String,
    val path: String,
    val tracks: List<Track>
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

enum class LyricsSource(val badgeLabel: String) {
    NONE(""),
    CUSTOM("Custom"),
    DEMO("Demo"),
    EMBEDDED_SYLT("ID3"),
    EMBEDDED_USLT("ID3"),
    EMBEDDED_TAG("ID3"),
    LOCAL_LRC("LRC"),
    LOCAL_SUBTITLE("SUB"),
    LOCAL_TXT("TXT"),
    ONLINE_LRCLIB("Online")
}

data class ResolvedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val rawText: String = "",
    val isSynchronized: Boolean = false,
    val source: LyricsSource = LyricsSource.NONE
)

data class LrclibCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Double,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val score: Int = 0
) {
    val isSynchronized: Boolean get() = !syncedLyrics.isNullOrBlank()
    val bestContent: String get() = syncedLyrics?.takeIf { it.isNotBlank() } ?: plainLyrics.orEmpty()
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackIds: List<String>,
    val coverUri: String? = null,
    @DrawableRes val coverRes: Int? = null
)

data class EqPreset(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val bandLevelsMb: List<Int>,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0
)

data class EqualizerState(
    val enabled: Boolean = false,
    val presetId: String = "normal",
    val bandLevelsMb: List<Int> = List(10) { 0 },
    val bandFrequenciesHz: List<Int> = EqPresets.FREQUENCIES_10_HZ,
    val minBandLevelMb: Int = -1200,
    val maxBandLevelMb: Int = 1200,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val isHardwareSupported: Boolean = true,
    val outputDeviceName: String = "64-bit 10-Band DSP + Limiter"
)

object EqPresets {
    val FREQUENCIES_10_HZ: List<Int> = listOf(31, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    // Professionally voiced 10-band curves (31 Hz–16 kHz, millibels: 100 mB = 1.0 dB, range -1200..+1200)
    val ALL: List<EqPreset> = listOf(
        // Primary 2x2 Boosters
        EqPreset("custom", "Custom", "কাস্টম", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0), 0, 0),
        EqPreset("bass_booster", "Bass booster", "বাস বুস্টার", listOf(800, 700, 500, 200, -50, -100, -100, 0, 50, 50), 650, 100),
        EqPreset("vocal_booster", "Vocal booster", "ভোকাল বুস্টার", listOf(-300, -250, -150, 150, 450, 600, 550, 300, 50, -150), 0, 140),
        EqPreset("treble_booster", "Treble booster", "ট্রেবল বুস্টার", listOf(-150, -100, -50, 0, 50, 200, 400, 600, 750, 800), 0, 200),
        // Genre Presets (2x6 grid)
        EqPreset("normal", "Normal", "নরমাল", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0), 0, 0),
        EqPreset("pop", "Pop", "পপ", listOf(-100, 150, 350, 400, 250, 0, -100, 100, 250, 300), 180, 220),
        EqPreset("hiphop", "HipHop", "হিপহপ", listOf(650, 550, 250, 0, -200, -150, 150, 300, 400, 300), 550, 180),
        EqPreset("rock", "Rock", "রক", listOf(500, 400, 150, -200, -300, 50, 300, 500, 600, 500), 300, 260),
        EqPreset("electronic", "Electronic", "ইলেকট্রনিক", listOf(600, 500, 150, -100, -250, 100, 300, 450, 600, 650), 480, 380),
        EqPreset("heavy_metal", "Heavy metal", "হেভি মেটাল", listOf(450, 350, 100, -250, -350, -100, 250, 500, 650, 500), 360, 250),
        EqPreset("rnb", "R&B", "আরএন্ডবি", listOf(450, 600, 350, 50, -200, 100, 250, 200, 300, 350), 420, 260),
        EqPreset("folk", "Folk", "ফোক", listOf(200, 150, 50, 150, 350, 250, 150, 200, 300, 150), 100, 200),
        EqPreset("dance", "Dance", "ড্যান্স", listOf(650, 500, 200, -50, -150, 150, 350, 450, 500, 400), 500, 340),
        EqPreset("jazz", "Jazz", "জ্যাজ", listOf(350, 250, 100, 150, -200, -150, 100, 250, 350, 400), 180, 420),
        EqPreset("classic", "Classic", "ক্লাসিক", listOf(400, 300, 150, 50, -150, -150, 50, 250, 400, 450), 120, 500),
        EqPreset("latin", "Latin", "ল্যাটিন", listOf(450, 300, 100, -100, -200, 100, 250, 400, 500, 400), 320, 300)
    )

    fun interpolateToCount(levels10: List<Int>, targetCount: Int): List<Int> {
        if (levels10.isEmpty() || targetCount <= 0) return emptyList()
        if (levels10.size == targetCount) return levels10
        if (targetCount == 1) return listOf(levels10.average().toInt())
        return (0 until targetCount).map { i ->
            val pos = i.toFloat() * (levels10.size - 1) / (targetCount - 1)
            val lo = pos.toInt().coerceIn(0, levels10.lastIndex)
            val hi = (lo + 1).coerceIn(0, levels10.lastIndex)
            val frac = pos - lo
            (levels10[lo] * (1f - frac) + levels10[hi] * frac).toInt()
        }
    }

    /**
     * Accurately maps the 10-band curve (31Hz–16kHz) onto any device's actual hardware DSP
     * center frequencies using logarithmic frequency interpolation (prevents muddy/shifted EQ).
     */
    fun mapToCenterFreqs(levels10: List<Int>, hardwareCenterFreqHz: List<Int>): List<Int> {
        if (hardwareCenterFreqHz.isEmpty()) return emptyList()
        val norm = normalizeToTen(levels10)
        val logRefs = FREQUENCIES_10_HZ.map { kotlin.math.ln(it.toDouble()) }
        return hardwareCenterFreqHz.map { hz ->
            val safeHz = hz.coerceIn(FREQUENCIES_10_HZ.first(), FREQUENCIES_10_HZ.last())
            val logTarget = kotlin.math.ln(safeHz.toDouble())
            var lo = 0
            while (lo < logRefs.lastIndex - 1 && logRefs[lo + 1] < logTarget) lo++
            val hi = (lo + 1).coerceAtMost(logRefs.lastIndex)
            val span = (logRefs[hi] - logRefs[lo]).coerceAtLeast(1e-6)
            val frac = ((logTarget - logRefs[lo]) / span).coerceIn(0.0, 1.0)
            (norm[lo] * (1.0 - frac) + norm[hi] * frac).toInt()
        }
    }

    fun normalizeToTen(raw: List<Int>): List<Int> =
        if (raw.size == 10) raw else interpolateToCount(raw.ifEmpty { List(10) { 0 } }, 10)
}

enum class AudioOutputBucket(val code: String, val labelEn: String, val labelBn: String) {
    SPEAKER("speaker", "Speaker", "স্পিকার"),
    BLUETOOTH("bluetooth", "Bluetooth", "ব্লুটুথ"),
    WIRED("wired", "Wired", "হেডফোন");

    fun label(language: AppLanguage): String = if (language == AppLanguage.BANGLA) labelBn else labelEn

    companion object {
        fun fromCode(code: String?): AudioOutputBucket =
            entries.firstOrNull { it.code == code } ?: SPEAKER
    }
}

data class DeviceEqProfile(
    val enabled: Boolean = false,
    val presetId: String = "normal",
    val bandLevelsMb: List<Int> = List(10) { 0 },
    val bassBoost: Int = 0,
    val virtualizer: Int = 0
) {
    fun serialize(): String {
        val bands = EqPresets.normalizeToTen(bandLevelsMb).joinToString(",") { it.coerceIn(-1200, 1200).toString() }
        val safePreset = presetId.replace("|", "").ifBlank { "normal" }
        return "${if (enabled) 1 else 0}|$safePreset|$bands|${bassBoost.coerceIn(0, 1000)}|${virtualizer.coerceIn(0, 1000)}"
    }

    fun toEqualizerState(base: EqualizerState = EqualizerState()): EqualizerState = base.copy(
        enabled = enabled,
        presetId = presetId,
        bandLevelsMb = EqPresets.normalizeToTen(bandLevelsMb).map { it.coerceIn(-1200, 1200) },
        bassBoost = bassBoost.coerceIn(0, 1000),
        virtualizer = virtualizer.coerceIn(0, 1000)
    )

    companion object {
        fun fromEqualizerState(state: EqualizerState): DeviceEqProfile = DeviceEqProfile(
            enabled = state.enabled,
            presetId = state.presetId,
            bandLevelsMb = EqPresets.normalizeToTen(state.bandLevelsMb).map { it.coerceIn(-1200, 1200) },
            bassBoost = state.bassBoost.coerceIn(0, 1000),
            virtualizer = state.virtualizer.coerceIn(0, 1000)
        )

        fun deserialize(raw: String?): DeviceEqProfile? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split("|")
            if (parts.size < 5) return null
            val enabled = parts[0] == "1" || parts[0].equals("true", ignoreCase = true)
            val presetId = parts[1].ifBlank { "normal" }
            val bands = parts[2].split(",").mapNotNull { it.trim().toIntOrNull() }
                .map { it.coerceIn(-1200, 1200) }
            val bass = (parts[3].toIntOrNull() ?: 0).coerceIn(0, 1000)
            val virt = (parts[4].toIntOrNull() ?: 0).coerceIn(0, 1000)
            return DeviceEqProfile(
                enabled = enabled,
                presetId = presetId,
                bandLevelsMb = EqPresets.normalizeToTen(bands),
                bassBoost = bass,
                virtualizer = virt
            )
        }
    }
}

object LyricsSyncOffset {
    const val STEP_MS = 100L
    const val MAX_OFFSET_MS = 15_000L

    fun clamp(offsetMs: Long): Long = offsetMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)

    fun step(currentMs: Long, deltaMs: Long): Long = clamp(currentMs + deltaMs)

    fun formatLabel(offsetMs: Long): String {
        val tenths = (clamp(offsetMs) / 100L).toInt()
        if (tenths == 0) return "0.0s"
        val sign = if (tenths > 0) "+" else "-"
        val absTenths = kotlin.math.abs(tenths)
        return "$sign${absTenths / 10}.${absTenths % 10}s"
    }
}

data class AudioBookmark(
    val id: String,
    val trackId: String,
    val positionMs: Long,
    val label: String = "",
    val createdAtMs: Long = 0L
)

object LibraryFilterHelper {
    val DURATION_PRESETS_SEC = listOf(0, 15, 30, 60, 120)

    fun normalizeFolderPath(path: String): String =
        path.trim().trimEnd('/').lowercase()

    fun shouldIncludeTrack(
        durationMs: Long,
        folderPath: String,
        minDurationSec: Int,
        excludedFolders: Set<String>
    ): Boolean {
        if (minDurationSec > 0 && durationMs > 0L && durationMs < minDurationSec * 1000L) {
            return false
        }
        if (excludedFolders.isNotEmpty() && folderPath.isNotBlank()) {
            val normalizedTrackFolder = normalizeFolderPath(folderPath)
            val isExcluded = excludedFolders.any { raw ->
                val excl = normalizeFolderPath(raw)
                excl.isNotEmpty() && (normalizedTrackFolder == excl || normalizedTrackFolder.startsWith("$excl/"))
            }
            if (isExcluded) return false
        }
        return true
    }

    fun filterTracks(
        tracks: List<Track>,
        minDurationSec: Int,
        excludedFolders: Set<String>
    ): List<Track> {
        if (minDurationSec <= 0 && excludedFolders.isEmpty()) return tracks
        return tracks.filter { track ->
            shouldIncludeTrack(track.durationMs, track.folderPath, minDurationSec, excludedFolders)
        }
    }

    fun countHiddenTracks(
        tracks: List<Track>,
        minDurationSec: Int,
        excludedFolders: Set<String>
    ): Int {
        if (minDurationSec <= 0 && excludedFolders.isEmpty()) return 0
        return tracks.count { track ->
            !shouldIncludeTrack(track.durationMs, track.folderPath, minDurationSec, excludedFolders)
        }
    }

    fun formatStereoBalanceLabel(balance: Float): String {
        val pct = (balance.coerceIn(-1f, 1f) * 100f).toInt()
        return when {
            kotlin.math.abs(pct) < 3 -> "C"
            pct < 0 -> "L ${-pct}%"
            else -> "R $pct%"
        }
    }
}
