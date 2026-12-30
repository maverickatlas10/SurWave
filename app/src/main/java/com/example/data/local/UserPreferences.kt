package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.emptyPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.AudioOutputBucket
import com.example.data.model.CustomBgStyle
import com.example.data.model.DeviceEqProfile
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState
import com.example.data.model.GroupSortOption
import com.example.data.model.LibraryDensity
import com.example.data.model.LibraryTab
import com.example.data.model.LyricsSyncOffset
import com.example.data.model.NotificationStyleMode
import com.example.data.model.RepeatModeState
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.surWavePrefs: DataStore<Preferences> by preferencesDataStore(name = "surwave_prefs")

data class AppPrefsState(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentId: String = "crimson",
    val libraryDensity: LibraryDensity = LibraryDensity.MEDIUM,
    val useGridView: Boolean = false,
    val albumsUseGridView: Boolean = true,
    val artistsUseGridView: Boolean = false,
    val customBgUri: String? = null,
    val customBgOpacity: Float = 0.60f,
    val customBgStyle: CustomBgStyle = CustomBgStyle.WALLPAPER,
    val userName: String = "",
    val userAvatarUri: String? = null,
    val topArtistsCustom: List<String> = emptyList(),
    val topAlbumsCustom: List<String> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val videoSeekSeconds: Int = 10,
    val glowIntensity: Float = 0.65f,
    val stopOnTaskRemove: Boolean = true,
    val hiResFloatOutput: Boolean = true,
    val notificationStyleMode: NotificationStyleMode = NotificationStyleMode.SYSTEM_MEDIA,
    val visualizerEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val totalPlaytimeMs: Long = 0L,
    val eqEnabled: Boolean = false,
    val eqPresetId: String = "normal",
    val eqBands: List<Int> = List(10) { 0 },
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val autoEqPerDeviceEnabled: Boolean = true,
    val deviceEqProfiles: Map<AudioOutputBucket, DeviceEqProfile> = emptyMap(),
    val crossfadeDurationSec: Int = 0,
    val crossfadeOnManualSkip: Boolean = true,
    val adaptiveAudioBufferEnabled: Boolean = true,
    val sleepTimerShakeToExtend: Boolean = true,
    val lyricsSyncOffsetsMs: Map<String, Long> = emptyMap(),
    val stereoBalance: Float = 0f,
    val monoAudioEnabled: Boolean = false,
    val skipSilenceEnabled: Boolean = false,
    val loudnessNormEnabled: Boolean = false,
    val minAudioDurationSec: Int = 0,
    val excludedAudioFolders: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList(),
    val permissionBannerDismissed: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val sortOption: SortOption = SortOption.RECENT,
    val groupSortOption: GroupSortOption = GroupSortOption.A_TO_Z,
    val groupSortAscending: Boolean = true,
    val lastLibraryTab: LibraryTab = LibraryTab.SONGS,
    val lastTrackId: String? = null,
    val lastPositionMs: Long = 0L,
    val savedVideoFolderUris: List<String> = emptyList()
)

class UserPreferences(private val context: Context) {

    // Synchronous tiny bootstrap cache so saved theme/language/accent render on frame 0 with zero flicker
    private val bootCache by lazy {
        context.applicationContext.getSharedPreferences("surwave_theme_boot", Context.MODE_PRIVATE)
    }

    fun readBootSnapshot(): AppPrefsState {
        return runCatching {
            val rawBands = bootCache.getString("eq_bands", null)
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.map { it.coerceIn(-1200, 1200) }
            AppPrefsState(
                language = AppLanguage.fromCode(bootCache.getString("language_code", null)),
                themeMode = ThemeMode.fromCode(bootCache.getString("theme_mode", null)),
                accentId = bootCache.getString("accent_id", "crimson") ?: "crimson",
                libraryDensity = LibraryDensity.fromCode(bootCache.getString("library_density", null)),
                useGridView = bootCache.getBoolean("use_grid_view", false),
                albumsUseGridView = bootCache.getBoolean("albums_use_grid", true),
                artistsUseGridView = bootCache.getBoolean("artists_use_grid", false),
                glowIntensity = bootCache.getFloat("glow_intensity", 0.65f).coerceIn(0f, 1f),
                customBgUri = bootCache.getString("custom_bg_uri", null),
                customBgOpacity = bootCache.getFloat("custom_bg_opacity", 0.60f).coerceIn(0f, 1f),
                customBgStyle = CustomBgStyle.fromCode(bootCache.getString("custom_bg_style", null)),
                eqEnabled = bootCache.getBoolean("eq_enabled", false),
                eqPresetId = bootCache.getString("eq_preset_id", "normal") ?: "normal",
                eqBands = EqPresets.normalizeToTen(rawBands.orEmpty()),
                bassBoost = bootCache.getInt("bass_boost", 0).coerceIn(0, 1000),
                virtualizer = bootCache.getInt("virtualizer", 0).coerceIn(0, 1000),
                autoEqPerDeviceEnabled = bootCache.getBoolean("auto_eq_per_device", true),
                deviceEqProfiles = readBootDeviceEqProfiles(),
                crossfadeDurationSec = bootCache.getInt("crossfade_duration_sec", 0).coerceIn(0, 8),
                crossfadeOnManualSkip = bootCache.getBoolean("crossfade_manual_skip", true),
                adaptiveAudioBufferEnabled = bootCache.getBoolean("adaptive_audio_buffer", true),
                sleepTimerShakeToExtend = bootCache.getBoolean("sleep_shake_extend", true),
                stereoBalance = bootCache.getFloat("stereo_balance", 0f).coerceIn(-1f, 1f),
                monoAudioEnabled = bootCache.getBoolean("mono_audio_enabled", false),
                skipSilenceEnabled = bootCache.getBoolean("skip_silence_enabled", false),
                loudnessNormEnabled = bootCache.getBoolean("loudness_norm_enabled", false),
                minAudioDurationSec = bootCache.getInt("min_audio_duration_sec", 0).coerceIn(0, 600),
                notificationStyleMode = if (!bootCache.getBoolean("notif_style_default_migrated_v1", false)) {
                    NotificationStyleMode.SYSTEM_MEDIA
                } else {
                    NotificationStyleMode.fromCode(bootCache.getString("notification_style_mode", null))
                }
            )
        }.getOrDefault(AppPrefsState())
    }

    private fun readBootDeviceEqProfiles(): Map<AudioOutputBucket, DeviceEqProfile> = buildMap {
        AudioOutputBucket.entries.forEach { bucket ->
            DeviceEqProfile.deserialize(bootCache.getString("device_eq_${bucket.code}", null))?.let {
                put(bucket, it)
            }
        }
    }

    fun syncBootSnapshot(state: AppPrefsState) {
        val tenBands = EqPresets.normalizeToTen(state.eqBands).map { it.coerceIn(-1200, 1200) }
        runCatching {
            bootCache.edit()
                .putString("language_code", state.language.code)
                .putString("theme_mode", state.themeMode.code)
                .putString("accent_id", state.accentId)
                .putString("library_density", state.libraryDensity.code)
                .putBoolean("use_grid_view", state.useGridView)
                .putBoolean("albums_use_grid", state.albumsUseGridView)
                .putBoolean("artists_use_grid", state.artistsUseGridView)
                .putFloat("glow_intensity", state.glowIntensity.coerceIn(0f, 1f))
                .putString("custom_bg_uri", state.customBgUri)
                .putFloat("custom_bg_opacity", state.customBgOpacity.coerceIn(0f, 1f))
                .putString("custom_bg_style", state.customBgStyle.code)
                .putBoolean("eq_enabled", state.eqEnabled)
                .putString("eq_preset_id", state.eqPresetId)
                .putString("eq_bands", tenBands.joinToString(","))
                .putInt("bass_boost", state.bassBoost.coerceIn(0, 1000))
                .putInt("virtualizer", state.virtualizer.coerceIn(0, 1000))
                .putBoolean("auto_eq_per_device", state.autoEqPerDeviceEnabled)
                .putInt("crossfade_duration_sec", state.crossfadeDurationSec.coerceIn(0, 8))
                .putBoolean("crossfade_manual_skip", state.crossfadeOnManualSkip)
                .putBoolean("adaptive_audio_buffer", state.adaptiveAudioBufferEnabled)
                .putBoolean("sleep_shake_extend", state.sleepTimerShakeToExtend)
                .putFloat("stereo_balance", state.stereoBalance.coerceIn(-1f, 1f))
                .putBoolean("mono_audio_enabled", state.monoAudioEnabled)
                .putBoolean("skip_silence_enabled", state.skipSilenceEnabled)
                .putBoolean("loudness_norm_enabled", state.loudnessNormEnabled)
                .putInt("min_audio_duration_sec", state.minAudioDurationSec.coerceIn(0, 600))
                .putString("notification_style_mode", state.notificationStyleMode.code)
                .apply {
                    state.deviceEqProfiles.forEach { (bucket, profile) ->
                        putString("device_eq_${bucket.code}", profile.serialize())
                    }
                }
                .apply()
        }
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val LIBRARY_DENSITY = stringPreferencesKey("library_density")
        val USE_GRID_VIEW = booleanPreferencesKey("use_grid_view")
        val ALBUMS_USE_GRID = booleanPreferencesKey("albums_use_grid")
        val ARTISTS_USE_GRID = booleanPreferencesKey("artists_use_grid")
        val CUSTOM_BG_URI = stringPreferencesKey("custom_bg_uri")
        val CUSTOM_BG_OPACITY = floatPreferencesKey("custom_bg_opacity")
        val CUSTOM_BG_STYLE = stringPreferencesKey("custom_bg_style")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_AVATAR_URI = stringPreferencesKey("user_avatar_uri")
        val TOP_ARTISTS_CUSTOM = stringPreferencesKey("top_artists_custom_sep")
        val TOP_ALBUMS_CUSTOM = stringPreferencesKey("top_albums_custom_sep")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val VIDEO_SEEK_SECONDS = intPreferencesKey("video_seek_seconds")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val STOP_ON_TASK_REMOVE = booleanPreferencesKey("stop_on_task_remove")
        val HI_RES_FLOAT_OUTPUT = booleanPreferencesKey("hi_res_float_output")
        val NOTIFICATION_STYLE_MODE = stringPreferencesKey("notification_style_mode")
        val NOTIF_STYLE_DEFAULT_MIGRATED = booleanPreferencesKey("notif_style_default_migrated_v1")
        val VISUALIZER_ENABLED = booleanPreferencesKey("visualizer_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val TOTAL_PLAYTIME_MS = longPreferencesKey("total_playtime_ms")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_ID = stringPreferencesKey("eq_preset_id")
        val EQ_BANDS = stringPreferencesKey("eq_bands_csv")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val AUTO_EQ_PER_DEVICE = booleanPreferencesKey("auto_eq_per_device")
        val DEVICE_EQ_SPEAKER = stringPreferencesKey("device_eq_speaker")
        val DEVICE_EQ_BLUETOOTH = stringPreferencesKey("device_eq_bluetooth")
        val DEVICE_EQ_WIRED = stringPreferencesKey("device_eq_wired")
        val CROSSFADE_DURATION_SEC = intPreferencesKey("crossfade_duration_sec")
        val CROSSFADE_MANUAL_SKIP = booleanPreferencesKey("crossfade_manual_skip")
        val ADAPTIVE_AUDIO_BUFFER = booleanPreferencesKey("adaptive_audio_buffer")
        val SLEEP_SHAKE_EXTEND = booleanPreferencesKey("sleep_shake_extend")
        val LYRICS_SYNC_OFFSETS_JSON = stringPreferencesKey("lyrics_sync_offsets_json")
        val STEREO_BALANCE = floatPreferencesKey("stereo_balance")
        val MONO_AUDIO_ENABLED = booleanPreferencesKey("mono_audio_enabled")
        val SKIP_SILENCE_ENABLED = booleanPreferencesKey("skip_silence_enabled")
        val LOUDNESS_NORM_ENABLED = booleanPreferencesKey("loudness_norm_enabled")
        val MIN_AUDIO_DURATION_SEC = intPreferencesKey("min_audio_duration_sec")
        val EXCLUDED_AUDIO_FOLDERS = stringPreferencesKey("excluded_audio_folders_sep")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_sep")
        val PERMISSION_DISMISSED = booleanPreferencesKey("permission_banner_dismissed")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val GROUP_SORT_OPTION = stringPreferencesKey("group_sort_option")
        val GROUP_SORT_ASCENDING = booleanPreferencesKey("group_sort_ascending")
        val LAST_LIBRARY_TAB = stringPreferencesKey("last_library_tab")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SAVED_VIDEO_FOLDER_URIS = stringPreferencesKey("saved_video_folder_uris_sep")
    }

    val prefsFlow: Flow<AppPrefsState> = context.surWavePrefs.data
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyPreferences())
        }
        .map { prefs ->
            try {
            val rawBands = prefs[Keys.EQ_BANDS]?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?: emptyList()
            val bands = EqPresets.normalizeToTen(rawBands)

            val searches = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()

            val customArtists = prefs[Keys.TOP_ARTISTS_CUSTOM]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()

            val customAlbums = prefs[Keys.TOP_ALBUMS_CUSTOM]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()

            val videoFolders = prefs[Keys.SAVED_VIDEO_FOLDER_URIS]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?: emptyList()

            AppPrefsState(
                language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
                themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE]),
                accentId = prefs[Keys.ACCENT_ID] ?: "crimson",
                libraryDensity = LibraryDensity.fromCode(prefs[Keys.LIBRARY_DENSITY]),
                useGridView = prefs[Keys.USE_GRID_VIEW] ?: false,
                albumsUseGridView = prefs[Keys.ALBUMS_USE_GRID] ?: true,
                artistsUseGridView = prefs[Keys.ARTISTS_USE_GRID] ?: false,
                customBgUri = prefs[Keys.CUSTOM_BG_URI],
                customBgOpacity = (prefs[Keys.CUSTOM_BG_OPACITY] ?: 0.60f).coerceIn(0f, 1f),
                customBgStyle = CustomBgStyle.fromCode(prefs[Keys.CUSTOM_BG_STYLE]),
                userName = prefs[Keys.USER_NAME].orEmpty(),
                userAvatarUri = prefs[Keys.USER_AVATAR_URI],
                topArtistsCustom = customArtists,
                topAlbumsCustom = customAlbums,
                shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
                videoSeekSeconds = (prefs[Keys.VIDEO_SEEK_SECONDS] ?: 10).coerceIn(5, 30),
                glowIntensity = (prefs[Keys.GLOW_INTENSITY] ?: 0.65f).coerceIn(0f, 1f),
                stopOnTaskRemove = prefs[Keys.STOP_ON_TASK_REMOVE] ?: true,
                hiResFloatOutput = prefs[Keys.HI_RES_FLOAT_OUTPUT] ?: true,
                notificationStyleMode = if (prefs[Keys.NOTIF_STYLE_DEFAULT_MIGRATED] != true) {
                    NotificationStyleMode.SYSTEM_MEDIA
                } else {
                    NotificationStyleMode.fromCode(prefs[Keys.NOTIFICATION_STYLE_MODE])
                },
                visualizerEnabled = prefs[Keys.VISUALIZER_ENABLED] ?: false,
                playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
                totalPlaytimeMs = prefs[Keys.TOTAL_PLAYTIME_MS] ?: 0L,
                eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
                eqPresetId = prefs[Keys.EQ_PRESET_ID] ?: "normal",
                eqBands = bands,
                bassBoost = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
                virtualizer = (prefs[Keys.VIRTUALIZER] ?: 0).coerceIn(0, 1000),
                autoEqPerDeviceEnabled = prefs[Keys.AUTO_EQ_PER_DEVICE] ?: true,
                deviceEqProfiles = buildMap {
                    DeviceEqProfile.deserialize(prefs[Keys.DEVICE_EQ_SPEAKER])?.let { put(AudioOutputBucket.SPEAKER, it) }
                    DeviceEqProfile.deserialize(prefs[Keys.DEVICE_EQ_BLUETOOTH])?.let { put(AudioOutputBucket.BLUETOOTH, it) }
                    DeviceEqProfile.deserialize(prefs[Keys.DEVICE_EQ_WIRED])?.let { put(AudioOutputBucket.WIRED, it) }
                },
                crossfadeDurationSec = (prefs[Keys.CROSSFADE_DURATION_SEC] ?: 0).coerceIn(0, 8),
                crossfadeOnManualSkip = prefs[Keys.CROSSFADE_MANUAL_SKIP] ?: true,
                adaptiveAudioBufferEnabled = prefs[Keys.ADAPTIVE_AUDIO_BUFFER] ?: true,
                sleepTimerShakeToExtend = prefs[Keys.SLEEP_SHAKE_EXTEND] ?: true,
                lyricsSyncOffsetsMs = parseLyricsOffsetsJson(prefs[Keys.LYRICS_SYNC_OFFSETS_JSON]),
                stereoBalance = (prefs[Keys.STEREO_BALANCE] ?: 0f).coerceIn(-1f, 1f),
                monoAudioEnabled = prefs[Keys.MONO_AUDIO_ENABLED] ?: false,
                skipSilenceEnabled = prefs[Keys.SKIP_SILENCE_ENABLED] ?: false,
                loudnessNormEnabled = prefs[Keys.LOUDNESS_NORM_ENABLED] ?: false,
                minAudioDurationSec = (prefs[Keys.MIN_AUDIO_DURATION_SEC] ?: 0).coerceIn(0, 600),
                excludedAudioFolders = prefs[Keys.EXCLUDED_AUDIO_FOLDERS]
                    ?.split("||")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.toSet()
                    ?: emptySet(),
                recentSearches = searches,
                permissionBannerDismissed = prefs[Keys.PERMISSION_DISMISSED] ?: false,
                repeatMode = runCatching {
                    prefs[Keys.REPEAT_MODE]?.let { RepeatModeState.valueOf(it) }
                }.getOrNull() ?: RepeatModeState.OFF,
                sortOption = runCatching {
                    prefs[Keys.SORT_OPTION]?.let { SortOption.valueOf(it) }
                }.getOrNull() ?: SortOption.RECENT,
                groupSortOption = runCatching {
                    prefs[Keys.GROUP_SORT_OPTION]?.let { GroupSortOption.valueOf(it) }
                }.getOrNull() ?: GroupSortOption.A_TO_Z,
                groupSortAscending = prefs[Keys.GROUP_SORT_ASCENDING] ?: true,
                lastLibraryTab = runCatching {
                    prefs[Keys.LAST_LIBRARY_TAB]?.let { LibraryTab.valueOf(it) }
                }.getOrNull() ?: LibraryTab.SONGS,
                lastTrackId = prefs[Keys.LAST_TRACK_ID]?.takeIf { it.isNotBlank() },
                lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                savedVideoFolderUris = videoFolders
            )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                AppPrefsState()
            }
        }

    suspend fun setLanguage(language: AppLanguage) {
        runCatching { bootCache.edit().putString("language_code", language.code).apply() }
        context.surWavePrefs.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        runCatching { bootCache.edit().putString("theme_mode", mode.code).apply() }
        context.surWavePrefs.edit { it[Keys.THEME_MODE] = mode.code }
    }

    suspend fun setAccentId(id: String) {
        runCatching { bootCache.edit().putString("accent_id", id).apply() }
        context.surWavePrefs.edit { it[Keys.ACCENT_ID] = id }
    }

    suspend fun setLibraryDensity(density: LibraryDensity) {
        runCatching { bootCache.edit().putString("library_density", density.code).apply() }
        context.surWavePrefs.edit { it[Keys.LIBRARY_DENSITY] = density.code }
    }

    suspend fun setUseGridView(grid: Boolean) {
        runCatching { bootCache.edit().putBoolean("use_grid_view", grid).apply() }
        context.surWavePrefs.edit { it[Keys.USE_GRID_VIEW] = grid }
    }

    suspend fun setAlbumsUseGridView(grid: Boolean) {
        runCatching { bootCache.edit().putBoolean("albums_use_grid", grid).apply() }
        context.surWavePrefs.edit { it[Keys.ALBUMS_USE_GRID] = grid }
    }

    suspend fun setArtistsUseGridView(grid: Boolean) {
        runCatching { bootCache.edit().putBoolean("artists_use_grid", grid).apply() }
        context.surWavePrefs.edit { it[Keys.ARTISTS_USE_GRID] = grid }
    }

    suspend fun setCustomBgUri(uri: String?) {
        runCatching { bootCache.edit().putString("custom_bg_uri", uri?.takeIf { it.isNotBlank() }).apply() }
        context.surWavePrefs.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.CUSTOM_BG_URI) else it[Keys.CUSTOM_BG_URI] = uri
        }
    }

    suspend fun setCustomBgConfig(uri: String?, opacity: Float, style: CustomBgStyle) {
        val safeOpacity = opacity.coerceIn(0f, 1f)
        runCatching {
            bootCache.edit()
                .putString("custom_bg_uri", uri?.takeIf { it.isNotBlank() })
                .putFloat("custom_bg_opacity", safeOpacity)
                .putString("custom_bg_style", style.code)
                .apply()
        }
        context.surWavePrefs.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.CUSTOM_BG_URI) else it[Keys.CUSTOM_BG_URI] = uri
            it[Keys.CUSTOM_BG_OPACITY] = safeOpacity
            it[Keys.CUSTOM_BG_STYLE] = style.code
        }
    }

    suspend fun setUserName(name: String) {
        context.surWavePrefs.edit { it[Keys.USER_NAME] = name.trim() }
    }

    suspend fun setUserAvatarUri(uri: String?) {
        context.surWavePrefs.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.USER_AVATAR_URI) else it[Keys.USER_AVATAR_URI] = uri
        }
    }

    suspend fun setTopArtistsCustom(names: List<String>) {
        context.surWavePrefs.edit {
            val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (clean.isEmpty()) it.remove(Keys.TOP_ARTISTS_CUSTOM)
            else it[Keys.TOP_ARTISTS_CUSTOM] = clean.joinToString("||")
        }
    }

    suspend fun setTopAlbumsCustom(names: List<String>) {
        context.surWavePrefs.edit {
            val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (clean.isEmpty()) it.remove(Keys.TOP_ALBUMS_CUSTOM)
            else it[Keys.TOP_ALBUMS_CUSTOM] = clean.joinToString("||")
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.surWavePrefs.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setVideoSeekSeconds(seconds: Int) {
        context.surWavePrefs.edit { it[Keys.VIDEO_SEEK_SECONDS] = seconds.coerceIn(5, 30) }
    }

    suspend fun setGlowIntensity(intensity: Float) {
        val safe = intensity.coerceIn(0f, 1f)
        runCatching { bootCache.edit().putFloat("glow_intensity", safe).apply() }
        context.surWavePrefs.edit { it[Keys.GLOW_INTENSITY] = safe }
    }

    suspend fun setStopOnTaskRemove(enabled: Boolean) {
        context.surWavePrefs.edit { it[Keys.STOP_ON_TASK_REMOVE] = enabled }
    }

    suspend fun setHiResFloatOutput(enabled: Boolean) {
        context.surWavePrefs.edit { it[Keys.HI_RES_FLOAT_OUTPUT] = enabled }
    }

    suspend fun setNotificationStyleMode(mode: NotificationStyleMode) {
        runCatching {
            bootCache.edit()
                .putString("notification_style_mode", mode.code)
                .putBoolean("notif_style_default_migrated_v1", true)
                .apply()
        }
        context.surWavePrefs.edit {
            it[Keys.NOTIFICATION_STYLE_MODE] = mode.code
            it[Keys.NOTIF_STYLE_DEFAULT_MIGRATED] = true
        }
    }

    suspend fun migrateNotificationStyleDefaultIfNeeded() {
        val alreadyMigrated = runCatching {
            bootCache.getBoolean("notif_style_default_migrated_v1", false)
        }.getOrDefault(false)
        context.surWavePrefs.edit { prefs ->
            if (prefs[Keys.NOTIF_STYLE_DEFAULT_MIGRATED] != true) {
                prefs[Keys.NOTIFICATION_STYLE_MODE] = NotificationStyleMode.SYSTEM_MEDIA.code
                prefs[Keys.NOTIF_STYLE_DEFAULT_MIGRATED] = true
            }
        }
        if (!alreadyMigrated) {
            runCatching {
                bootCache.edit()
                    .putString("notification_style_mode", NotificationStyleMode.SYSTEM_MEDIA.code)
                    .putBoolean("notif_style_default_migrated_v1", true)
                    .apply()
            }
        }
    }

    suspend fun setVisualizerEnabled(enabled: Boolean) {
        context.surWavePrefs.edit { it[Keys.VISUALIZER_ENABLED] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.surWavePrefs.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun addPlaytimeMs(deltaMs: Long) {
        if (deltaMs <= 0L) return
        context.surWavePrefs.edit {
            it[Keys.TOTAL_PLAYTIME_MS] = (it[Keys.TOTAL_PLAYTIME_MS] ?: 0L) + deltaMs
        }
    }

    suspend fun saveEqualizer(state: EqualizerState) {
        val ten = EqPresets.normalizeToTen(state.bandLevelsMb).map { it.coerceIn(-1200, 1200) }
        val bass = state.bassBoost.coerceIn(0, 1000)
        val virt = state.virtualizer.coerceIn(0, 1000)
        runCatching {
            bootCache.edit()
                .putBoolean("eq_enabled", state.enabled)
                .putString("eq_preset_id", state.presetId)
                .putString("eq_bands", ten.joinToString(","))
                .putInt("bass_boost", bass)
                .putInt("virtualizer", virt)
                .apply()
        }
        context.surWavePrefs.edit {
            it[Keys.EQ_ENABLED] = state.enabled
            it[Keys.EQ_PRESET_ID] = state.presetId
            it[Keys.EQ_BANDS] = ten.joinToString(",")
            it[Keys.BASS_BOOST] = bass
            it[Keys.VIRTUALIZER] = virt
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.surWavePrefs.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(clean) + current).take(6)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("||")
        }
    }

    suspend fun clearRecentSearches() {
        context.surWavePrefs.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun dismissPermissionBanner() {
        context.surWavePrefs.edit { it[Keys.PERMISSION_DISMISSED] = true }
    }

    suspend fun setRepeatMode(mode: RepeatModeState) {
        context.surWavePrefs.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setSortOption(option: SortOption) {
        context.surWavePrefs.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun setGroupSort(option: GroupSortOption, ascending: Boolean) {
        context.surWavePrefs.edit {
            it[Keys.GROUP_SORT_OPTION] = option.name
            it[Keys.GROUP_SORT_ASCENDING] = ascending
        }
    }

    suspend fun setLastLibraryTab(tab: LibraryTab) {
        context.surWavePrefs.edit { it[Keys.LAST_LIBRARY_TAB] = tab.name }
    }

    suspend fun setLastPlayedTrack(trackId: String?, positionMs: Long = 0L) {
        context.surWavePrefs.edit {
            if (trackId.isNullOrBlank()) {
                it.remove(Keys.LAST_TRACK_ID)
                it[Keys.LAST_POSITION_MS] = 0L
            } else {
                it[Keys.LAST_TRACK_ID] = trackId
                it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            }
        }
    }

    suspend fun setLastPositionMs(positionMs: Long) {
        context.surWavePrefs.edit { it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L) }
    }

    suspend fun addSavedVideoFolderUri(uri: String) {
        val clean = uri.trim()
        if (clean.isEmpty()) return
        context.surWavePrefs.edit { prefs ->
            val current = prefs[Keys.SAVED_VIDEO_FOLDER_URIS]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            val updated = (current + clean).distinct()
            prefs[Keys.SAVED_VIDEO_FOLDER_URIS] = updated.joinToString("||")
        }
    }

    suspend fun setAutoEqPerDeviceEnabled(enabled: Boolean) {
        runCatching { bootCache.edit().putBoolean("auto_eq_per_device", enabled).apply() }
        context.surWavePrefs.edit { it[Keys.AUTO_EQ_PER_DEVICE] = enabled }
    }

    suspend fun saveDeviceEqProfile(bucket: AudioOutputBucket, profile: DeviceEqProfile) {
        val encoded = profile.serialize()
        val key = when (bucket) {
            AudioOutputBucket.SPEAKER -> Keys.DEVICE_EQ_SPEAKER
            AudioOutputBucket.BLUETOOTH -> Keys.DEVICE_EQ_BLUETOOTH
            AudioOutputBucket.WIRED -> Keys.DEVICE_EQ_WIRED
        }
        runCatching { bootCache.edit().putString("device_eq_${bucket.code}", encoded).apply() }
        context.surWavePrefs.edit { it[key] = encoded }
    }

    suspend fun setCrossfadeConfig(durationSec: Int, onManualSkip: Boolean) {
        val safeSec = durationSec.coerceIn(0, 8)
        runCatching {
            bootCache.edit()
                .putInt("crossfade_duration_sec", safeSec)
                .putBoolean("crossfade_manual_skip", onManualSkip)
                .apply()
        }
        context.surWavePrefs.edit {
            it[Keys.CROSSFADE_DURATION_SEC] = safeSec
            it[Keys.CROSSFADE_MANUAL_SKIP] = onManualSkip
        }
    }

    suspend fun setAdaptiveAudioBufferEnabled(enabled: Boolean) {
        runCatching { bootCache.edit().putBoolean("adaptive_audio_buffer", enabled).apply() }
        context.surWavePrefs.edit { it[Keys.ADAPTIVE_AUDIO_BUFFER] = enabled }
    }

    suspend fun setSleepTimerShakeToExtend(enabled: Boolean) {
        runCatching { bootCache.edit().putBoolean("sleep_shake_extend", enabled).apply() }
        context.surWavePrefs.edit { it[Keys.SLEEP_SHAKE_EXTEND] = enabled }
    }

    suspend fun setLyricsSyncOffsetMs(trackId: String, offsetMs: Long) {
        if (trackId.isBlank()) return
        val clamped = LyricsSyncOffset.clamp(offsetMs)
        context.surWavePrefs.edit { prefs ->
            val map = parseLyricsOffsetsJson(prefs[Keys.LYRICS_SYNC_OFFSETS_JSON]).toMutableMap()
            if (clamped == 0L) {
                map.remove(trackId)
            } else {
                map[trackId] = clamped
            }
            if (map.isEmpty()) {
                prefs.remove(Keys.LYRICS_SYNC_OFFSETS_JSON)
            } else {
                val obj = JSONObject()
                map.forEach { (k, v) -> obj.put(k, v) }
                prefs[Keys.LYRICS_SYNC_OFFSETS_JSON] = obj.toString()
            }
        }
    }

    suspend fun setStereoBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        val snapped = if (kotlin.math.abs(clamped) < 0.03f) 0f else clamped
        runCatching { bootCache.edit().putFloat("stereo_balance", snapped).apply() }
        context.surWavePrefs.edit { it[Keys.STEREO_BALANCE] = snapped }
    }

    suspend fun setMonoAudioEnabled(enabled: Boolean) {
        runCatching { bootCache.edit().putBoolean("mono_audio_enabled", enabled).apply() }
        context.surWavePrefs.edit { it[Keys.MONO_AUDIO_ENABLED] = enabled }
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        runCatching { bootCache.edit().putBoolean("skip_silence_enabled", enabled).apply() }
        context.surWavePrefs.edit { it[Keys.SKIP_SILENCE_ENABLED] = enabled }
    }

    suspend fun setLoudnessNormEnabled(enabled: Boolean) {
        runCatching { bootCache.edit().putBoolean("loudness_norm_enabled", enabled).apply() }
        context.surWavePrefs.edit { it[Keys.LOUDNESS_NORM_ENABLED] = enabled }
    }

    suspend fun setMinAudioDurationSec(seconds: Int) {
        val safe = seconds.coerceIn(0, 600)
        runCatching { bootCache.edit().putInt("min_audio_duration_sec", safe).apply() }
        context.surWavePrefs.edit { it[Keys.MIN_AUDIO_DURATION_SEC] = safe }
    }

    suspend fun setExcludedAudioFolders(folders: Set<String>) {
        val clean = folders.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        context.surWavePrefs.edit {
            if (clean.isEmpty()) it.remove(Keys.EXCLUDED_AUDIO_FOLDERS)
            else it[Keys.EXCLUDED_AUDIO_FOLDERS] = clean.joinToString("||")
        }
    }

    private fun parseLyricsOffsetsJson(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                result[k] = LyricsSyncOffset.clamp(obj.optLong(k, 0L))
            }
            result
        }.getOrDefault(emptyMap())
    }
}
