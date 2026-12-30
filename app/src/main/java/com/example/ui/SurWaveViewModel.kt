package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.SurWaveApp
import com.example.data.local.AppPrefsState
import com.example.data.model.AbRepeatState
import com.example.data.model.AlbumGroup
import com.example.data.model.AppLanguage
import com.example.data.model.ArtistGroup
import com.example.data.model.AudioFormatInfo
import com.example.data.model.AudioOutputBucket
import com.example.data.model.CustomBgStyle
import com.example.data.model.DeviceEqProfile
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState
import com.example.data.model.FolderGroup
import com.example.data.model.GroupSortOption
import com.example.data.model.LibraryDensity
import com.example.data.model.LibraryTab
import com.example.data.model.LrclibCandidate
import com.example.data.model.LyricLine
import com.example.data.model.LyricsSource
import com.example.data.model.LyricsSyncOffset
import com.example.data.model.MainTab
import com.example.data.model.NotificationStyleMode
import com.example.data.model.PlaylistSummary
import com.example.data.model.RepeatModeState
import com.example.data.model.ResolvedLyrics
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.model.VideoItem
import com.example.data.util.LibraryGrouper
import com.example.data.util.LrcParser
import com.example.playback.PlaybackEngineBridge
import com.example.playback.SurWavePlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f
)

sealed interface LibraryDetail {
    data class Album(val name: String) : LibraryDetail
    data class Artist(val name: String) : LibraryDetail
    data class Folder(val path: String, val name: String) : LibraryDetail
    data class Playlist(val playlistId: Long, val name: String) : LibraryDetail
    data object Favorites : LibraryDetail
    data object RecentlyPlayed : LibraryDetail
    data object MostPlayed : LibraryDetail
    data object WithLyrics : LibraryDetail
    data object HiddenFiles : LibraryDetail
}

@OptIn(ExperimentalCoroutinesApi::class)
class SurWaveViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SurWaveApp
    val repository = app.repository
    private val persistScope = app.appScope

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var playJob: Job? = null
    private var eqSaveJob: Job? = null
    private var glowSaveJob: Job? = null
    private var lastSavedPositionMs: Long = 0L
    private var lastPositionSaveWallMs: Long = 0L
    @Volatile private var prefsLoaded: Boolean = false
    @Volatile private var restoredLastTrackOnce: Boolean = false
    @Volatile private var cachedTrackMap: Map<String, Track> = emptyMap()
    private var cachedQueueIds: List<String> = emptyList()
    private var cachedQueueTracks: List<Track> = emptyList()
    private var isWindowedQueue: Boolean = false

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedLibraryTab = MutableStateFlow(LibraryTab.SONGS)
    val selectedLibraryTab: StateFlow<LibraryTab> = _selectedLibraryTab.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.RECENT)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _groupSortOption = MutableStateFlow(GroupSortOption.A_TO_Z)
    val groupSortOption: StateFlow<GroupSortOption> = _groupSortOption.asStateFlow()

    private val _groupSortAscending = MutableStateFlow(true)
    val groupSortAscending: StateFlow<Boolean> = _groupSortAscending.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _libraryDetail = MutableStateFlow<LibraryDetail?>(null)
    val libraryDetail: StateFlow<LibraryDetail?> = _libraryDetail.asStateFlow()

    private val _isNowPlayingOpen = MutableStateFlow(false)
    val isNowPlayingOpen: StateFlow<Boolean> = _isNowPlayingOpen.asStateFlow()

    private val _isLandscapeVinylForced = MutableStateFlow(false)
    val isLandscapeVinylForced: StateFlow<Boolean> = _isLandscapeVinylForced.asStateFlow()

    private val _activeVideo = MutableStateFlow<VideoItem?>(null)
    val activeVideo: StateFlow<VideoItem?> = _activeVideo.asStateFlow()

    private val _videoLaunchPositionMs = MutableStateFlow(-1L)
    val videoLaunchPositionMs: StateFlow<Long> = _videoLaunchPositionMs.asStateFlow()

    private val _videoLaunchSpeed = MutableStateFlow(1.0f)
    val videoLaunchSpeed: StateFlow<Float> = _videoLaunchSpeed.asStateFlow()

    private val _videoLaunchLoop = MutableStateFlow<Boolean?>(null)
    val videoLaunchLoop: StateFlow<Boolean?> = _videoLaunchLoop.asStateFlow()

    private val _videoLaunchAbRepeat = MutableStateFlow(com.example.data.model.VideoAbRepeatState())
    val videoLaunchAbRepeat: StateFlow<com.example.data.model.VideoAbRepeatState> = _videoLaunchAbRepeat.asStateFlow()

    private val _isEqualizerOpen = MutableStateFlow(false)
    val isEqualizerOpen: StateFlow<Boolean> = _isEqualizerOpen.asStateFlow()

    private val _isQueueOpen = MutableStateFlow(false)
    val isQueueOpen: StateFlow<Boolean> = _isQueueOpen.asStateFlow()

    private val _isSleepTimerOpen = MutableStateFlow(false)
    val isSleepTimerOpen: StateFlow<Boolean> = _isSleepTimerOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isThemeCustomizerOpen = MutableStateFlow(false)
    val isThemeCustomizerOpen: StateFlow<Boolean> = _isThemeCustomizerOpen.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _tagEditorTracks = MutableStateFlow<List<Track>>(emptyList())
    val tagEditorTracks: StateFlow<List<Track>> = _tagEditorTracks.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isRefreshingLibrary = MutableStateFlow(false)
    val isRefreshingLibrary: StateFlow<Boolean> = _isRefreshingLibrary.asStateFlow()

    // Core playback state WITHOUT rapidly ticking positionMs -> kills 95% of UI recompositions!
    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    // Isolated high-frequency progress stream read ONLY inside scrubber & mini-player progress bar!
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _abRepeat = MutableStateFlow(AbRepeatState())
    val abRepeat: StateFlow<AbRepeatState> = _abRepeat.asStateFlow()

    // Advanced Multi-Select (persists across categories & lists!)
    private val _selectedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedTrackIds: StateFlow<Set<String>> = _selectedTrackIds.asStateFlow()

    private val _isMultiSelectMode = MutableStateFlow(false)
    val isMultiSelectMode: StateFlow<Boolean> = _isMultiSelectMode.asStateFlow()

    private val bootSnapshot: AppPrefsState = repository.preferences.readBootSnapshot()
    private val _liveEqState = MutableStateFlow<EqualizerState?>(null)
    private val _lyricsOffsetsOverlay = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _viewModeOverrides = MutableStateFlow(ViewModeOverrides())

    val prefs: StateFlow<AppPrefsState> = combine(
        repository.preferences.prefsFlow,
        _viewModeOverrides
    ) { persisted, overrides ->
        overrides.applyTo(persisted)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = bootSnapshot
    )

    val hasAudioPermission: StateFlow<Boolean> = repository.hasAudioPermission
    val hasVideoPermission: StateFlow<Boolean> = repository.hasVideoPermission
    val videoPermissionState: StateFlow<com.example.data.source.VideoPermissionState> = repository.videoPermissionState
    val videoFolderById: StateFlow<Map<String, String>> = repository.videoFolderById
    val trashedItems: StateFlow<List<com.example.data.local.TrashedMediaItem>> = repository.trashedItems

    val unfilteredVisibleTracks: StateFlow<List<Track>> = repository.unfilteredVisibleTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val allTracks: StateFlow<List<Track>> = repository.allTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val availableAudioFolders: StateFlow<List<Pair<String, String>>> = unfilteredVisibleTracks
        .map { tracks ->
            tracks.asSequence()
                .filter { it.folderPath.isNotBlank() }
                .map { it.folderPath to it.folderName.ifBlank { it.folderPath.substringAfterLast('/') } }
                .distinctBy { com.example.data.model.LibraryFilterHelper.normalizeFolderPath(it.first) }
                .sortedBy { it.second.lowercase() }
                .toList()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val hiddenByFilterCount: StateFlow<Int> = combine(
        unfilteredVisibleTracks,
        prefs.map { it.minAudioDurationSec to it.excludedAudioFolders }.distinctUntilChanged()
    ) { tracks, pair ->
        com.example.data.model.LibraryFilterHelper.countHiddenTracks(tracks, pair.first, pair.second)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val hiddenTracks: StateFlow<List<Track>> = repository.hiddenTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val hiddenVideos: StateFlow<List<VideoItem>> = repository.hiddenVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allVideos: StateFlow<List<VideoItem>> = repository.allVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet()
    )

    val playlists: StateFlow<List<PlaylistSummary>> = repository.playlists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val playCountMap: StateFlow<Map<String, Int>> = repository.playCountMap.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val customLyricsTrackIds: StateFlow<Set<String>> = repository.trackIdsWithCustomLyrics.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    private val _cachedOnlineLyricsIds = MutableStateFlow<Set<String>>(emptySet())
    private val _localIndexedLyricsIds = MutableStateFlow<Set<String>>(emptySet())
    private var lyricsIndexJob: Job? = null

    /**
     * Unified source of truth for LYRICS badge & "With Lyrics" smart collection:
     * built-in demo lyrics + Room custom lyrics + cached online LRCLIB + indexed embedded/sidecar files.
     */
    val lyricsTrackIds: StateFlow<Set<String>> = combine(
        allTracks,
        customLyricsTrackIds,
        _cachedOnlineLyricsIds,
        _localIndexedLyricsIds
    ) { tracks, customIds, onlineIds, localIds ->
        buildSet(tracks.size.coerceAtMost(64) + customIds.size + onlineIds.size + localIds.size) {
            for (t in tracks) {
                if (t.hasBuiltInLyrics) add(t.id)
            }
            addAll(customIds)
            addAll(onlineIds)
            addAll(localIds)
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val tracksWithLyrics: StateFlow<List<Track>> = combine(
        allTracks,
        lyricsTrackIds
    ) { tracks, allIds ->
        tracks.filter { it.id in allIds }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentlyPlayed: StateFlow<List<Track>> = combine(
        repository.historyIds,
        allTracks
    ) { historyIds, tracks ->
        val map = tracks.associateBy { it.id }
        historyIds.mapNotNull { map[it] }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val mostPlayed: StateFlow<List<Track>> = combine(
        repository.mostPlayedIds,
        allTracks
    ) { ids, tracks ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Precomputed off the main thread so fast scrolling & tab switches stay smooth at 60/120fps
    val sortedTracks: StateFlow<List<Track>> = combine(
        allTracks,
        sortOption
    ) { tracks, sort ->
        LibraryGrouper.sortTracks(tracks, sort)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val albumGroups: StateFlow<List<AlbumGroup>> = combine(
        allTracks,
        groupSortOption,
        groupSortAscending,
        playCountMap
    ) { tracks, sort, asc, counts ->
        LibraryGrouper.groupAlbums(tracks, sort, asc, counts)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val artistGroups: StateFlow<List<ArtistGroup>> = combine(
        allTracks,
        groupSortOption,
        groupSortAscending,
        playCountMap
    ) { tracks, sort, asc, counts ->
        LibraryGrouper.groupArtists(tracks, sort, asc, counts)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val folderGroups: StateFlow<List<FolderGroup>> = allTracks.map { tracks ->
        LibraryGrouper.groupFolders(tracks)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val sleepRemainingMs: StateFlow<Long> = PlaybackEngineBridge.sleepRemainingMs
    val sleepEndOfTrack: StateFlow<Boolean> = PlaybackEngineBridge.sleepEndOfTrack
    val audioFormatInfo: StateFlow<AudioFormatInfo> = PlaybackEngineBridge.audioFormatInfo

    val equalizerState: StateFlow<EqualizerState> = combine(
        prefs,
        PlaybackEngineBridge.eqHardwareInfo,
        _liveEqState
    ) { p, hw, live ->
        if (live != null) {
            live.copy(
                minBandLevelMb = -1200,
                maxBandLevelMb = 1200,
                isHardwareSupported = hw.isHardwareSupported,
                outputDeviceName = hw.outputDeviceName
            )
        } else {
            EqualizerState(
                enabled = p.eqEnabled,
                presetId = p.eqPresetId,
                bandLevelsMb = EqPresets.normalizeToTen(p.eqBands).map { it.coerceIn(-1200, 1200) },
                bandFrequenciesHz = EqPresets.FREQUENCIES_10_HZ,
                minBandLevelMb = -1200,
                maxBandLevelMb = 1200,
                bassBoost = p.bassBoost.coerceIn(0, 1000),
                virtualizer = p.virtualizer.coerceIn(0, 1000),
                isHardwareSupported = hw.isHardwareSupported,
                outputDeviceName = hw.outputDeviceName
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = EqualizerState(
            enabled = bootSnapshot.eqEnabled,
            presetId = bootSnapshot.eqPresetId,
            bandLevelsMb = EqPresets.normalizeToTen(bootSnapshot.eqBands).map { it.coerceIn(-1200, 1200) },
            bandFrequenciesHz = EqPresets.FREQUENCIES_10_HZ,
            minBandLevelMb = -1200,
            maxBandLevelMb = 1200,
            bassBoost = bootSnapshot.bassBoost.coerceIn(0, 1000),
            virtualizer = bootSnapshot.virtualizer.coerceIn(0, 1000)
        )
    )

    private val _lyricsRefreshTick = MutableStateFlow(0)

    val resolvedLyrics: StateFlow<ResolvedLyrics> = combine(
        playerState.map { it.currentTrack }.distinctUntilChanged { a, b ->
            a?.id == b?.id && a?.uri == b?.uri && a?.filePath == b?.filePath && a?.title == b?.title && a?.artist == b?.artist
        },
        _lyricsRefreshTick
    ) { track, _ -> track }
        .flatMapLatest { track ->
            if (track == null) {
                flowOf(ResolvedLyrics())
            } else {
                repository.observeTrackLyrics(track.id).flatMapLatest { customLrc ->
                    flow {
                        val localResolved = repository.resolveLyricsLocalFirst(track, customLrc)
                        syncDiscoveredLyricsBadge(track, localResolved.source)
                        emit(localResolved)
                        if (localResolved.lines.isEmpty() && !track.isDemo) {
                            val onlineResolved = repository.tryFetchOnlineLyrics(track)
                            if (onlineResolved != null && onlineResolved.lines.isNotEmpty()) {
                                syncDiscoveredLyricsBadge(track, onlineResolved.source)
                                emit(onlineResolved)
                            }
                        }
                    }
                }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ResolvedLyrics()
        )

    val currentTrackLyrics: StateFlow<List<LyricLine>> = resolvedLyrics
        .map { it.lines }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val currentTrackRawLrc: StateFlow<String> = resolvedLyrics
        .map { it.rawText }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val currentLyricsSource: StateFlow<LyricsSource> = resolvedLyrics
        .map { it.source }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = LyricsSource.NONE
        )

    val currentLyricsSynced: StateFlow<Boolean> = resolvedLyrics
        .map { it.isSynchronized }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    private var currentQueueSnapshot: List<Track> = emptyList()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _cachedOnlineLyricsIds.value = runCatching { repository.getCachedOnlineLyricsTrackIds() }
                .getOrDefault(emptySet())
            _localIndexedLyricsIds.value = runCatching { repository.getCachedLocalLyricsTrackIds() }
                .getOrDefault(emptySet())
        }
        viewModelScope.launch {
            runCatching { repository.refreshLocalAudio() }
            if (bootSnapshot.savedVideoFolderUris.isNotEmpty()) {
                runCatching { repository.rescanSavedVideoFolders() }
            }
        }
        // Load true persisted prefs BEFORE syncing with MediaController so defaults never overwrite saved state
        viewModelScope.launch {
            runCatching { repository.preferences.migrateNotificationStyleDefaultIfNeeded() }
            val initial = runCatching { repository.preferences.prefsFlow.first() }
                .getOrDefault(bootSnapshot)
            repository.preferences.syncBootSnapshot(initial)
            _selectedLibraryTab.value = initial.lastLibraryTab
            _sortOption.value = initial.sortOption
            _groupSortOption.value = initial.groupSortOption
            _groupSortAscending.value = initial.groupSortAscending
            _playerState.value = _playerState.value.copy(
                shuffleEnabled = initial.shuffleEnabled,
                repeatMode = initial.repeatMode,
                playbackSpeed = initial.playbackSpeed
            )
            PlaybackEngineBridge.stopOnTaskRemove = initial.stopOnTaskRemove
            PlaybackEngineBridge.hiResFloatEnabled = initial.hiResFloatOutput
            PlaybackEngineBridge.notificationStyleMode = initial.notificationStyleMode
            PlaybackEngineBridge.autoEqPerDeviceEnabled = initial.autoEqPerDeviceEnabled
            PlaybackEngineBridge.crossfadeDurationSec = initial.crossfadeDurationSec
            PlaybackEngineBridge.crossfadeOnManualSkip = initial.crossfadeOnManualSkip
            PlaybackEngineBridge.adaptiveAudioBufferEnabled = initial.adaptiveAudioBufferEnabled
            PlaybackEngineBridge.sleepTimerShakeToExtend = initial.sleepTimerShakeToExtend
            PlaybackEngineBridge.deviceEqProfiles.putAll(initial.deviceEqProfiles)
            PlaybackEngineBridge.refreshBufferPolicy()
            prefsLoaded = true
            mediaController?.let { applySavedPlaybackPrefsToController(it, initial) }
            tryRestoreLastPlayedTrack(initial, allTracks.value)
        }
        viewModelScope.launch {
            prefs.collect { p ->
                if (!prefsLoaded) return@collect
                PlaybackEngineBridge.stopOnTaskRemove = p.stopOnTaskRemove
                PlaybackEngineBridge.hiResFloatEnabled = p.hiResFloatOutput
                PlaybackEngineBridge.notificationStyleMode = p.notificationStyleMode
                PlaybackEngineBridge.autoEqPerDeviceEnabled = p.autoEqPerDeviceEnabled
                PlaybackEngineBridge.crossfadeDurationSec = p.crossfadeDurationSec
                PlaybackEngineBridge.crossfadeOnManualSkip = p.crossfadeOnManualSkip
                PlaybackEngineBridge.adaptiveAudioBufferEnabled = p.adaptiveAudioBufferEnabled
                PlaybackEngineBridge.sleepTimerShakeToExtend = p.sleepTimerShakeToExtend
                PlaybackEngineBridge.deviceEqProfiles.putAll(p.deviceEqProfiles)
            }
        }
        viewModelScope.launch {
            _abRepeat.collect { ab ->
                PlaybackEngineBridge.abRepeatActive = ab.isActive
            }
        }
        viewModelScope.launch {
            PlaybackEngineBridge.autoEqSwitchedMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    _liveEqState.value = PlaybackEngineBridge.audioEffects.getCurrentState()
                    _snackbarMessage.value = msg
                    PlaybackEngineBridge.clearAutoEqSwitchedMessage()
                }
            }
        }
        viewModelScope.launch {
            PlaybackEngineBridge.sleepExtendedEvent.collect { ts ->
                if (ts > 0L) {
                    _snackbarMessage.value = if (prefs.value.language == AppLanguage.BANGLA) {
                        "+৫ মিনিট • স্লিপ টাইমার বাড়ানো হয়েছে"
                    } else {
                        "+5 min • Sleep timer extended"
                    }
                }
            }
        }
        viewModelScope.launch {
            PlaybackEngineBridge.playbackErrorMessage.collect { err ->
                if (!err.isNullOrBlank()) {
                    _snackbarMessage.value = err
                    PlaybackEngineBridge.clearPlaybackError()
                }
            }
        }
        viewModelScope.launch {
            allTracks.collect { updatedList ->
                val map = withContext(Dispatchers.Default) {
                    updatedList.associateBy { it.id }
                }
                cachedTrackMap = map
                if (prefsLoaded && !restoredLastTrackOnce && updatedList.isNotEmpty()) {
                    tryRestoreLastPlayedTrack(prefs.value, updatedList)
                }
                scheduleLyricsIndexing(updatedList)
                val activeId = _playerState.value.currentTrack?.id ?: return@collect
                val updated = map[activeId] ?: return@collect
                currentQueueSnapshot = currentQueueSnapshot.map { map[it.id] ?: it }
                cachedQueueTracks = cachedQueueTracks.map { map[it.id] ?: it }
                _playerState.value = _playerState.value.copy(
                    currentTrack = updated,
                    queue = _playerState.value.queue.map { map[it.id] ?: it }
                )
            }
        }
        connectMediaController()
        startPositionTicker()
    }

    private fun tryRestoreLastPlayedTrack(saved: AppPrefsState, tracks: List<Track>) {
        if (restoredLastTrackOnce || tracks.isEmpty()) return
        if (_playerState.value.currentTrack != null) {
            restoredLastTrackOnce = true
            return
        }
        val trackById = tracks.associateBy { it.id }
        val savedQueue = com.example.data.local.QueuePersistenceStore.loadSnapshot(app)
            ?.let { com.example.data.local.QueuePersistenceStore.pruneMissingTracks(it, trackById.keys) }
        if (savedQueue != null) {
            val restoredQueue = savedQueue.trackIds.mapNotNull { trackById[it] }
            val activeTrack = restoredQueue.getOrNull(savedQueue.activeIndex) ?: restoredQueue.firstOrNull()
            if (activeTrack != null) {
                restoredLastTrackOnce = true
                currentQueueSnapshot = restoredQueue
                val safePos = savedQueue.positionMs.coerceIn(0L, activeTrack.durationMs.coerceAtLeast(0L))
                _positionMs.value = safePos
                _playerState.value = _playerState.value.copy(
                    currentTrack = activeTrack,
                    queue = restoredQueue,
                    durationMs = activeTrack.durationMs,
                    shuffleEnabled = savedQueue.shuffleEnabled,
                    repeatMode = savedQueue.repeatMode,
                    playbackSpeed = saved.playbackSpeed
                )
                return
            }
        }
        val lastId = saved.lastTrackId ?: return
        val track = tracks.firstOrNull { it.id == lastId } ?: return
        restoredLastTrackOnce = true
        currentQueueSnapshot = tracks
        val safePos = saved.lastPositionMs.coerceIn(0L, track.durationMs.coerceAtLeast(0L))
        _positionMs.value = safePos
        _playerState.value = _playerState.value.copy(
            currentTrack = track,
            queue = tracks,
            durationMs = track.durationMs,
            shuffleEnabled = saved.shuffleEnabled,
            repeatMode = saved.repeatMode,
            playbackSpeed = saved.playbackSpeed
        )
    }

    private fun applySavedPlaybackPrefsToController(controller: MediaController, saved: AppPrefsState) {
        runCatching {
            if (controller.shuffleModeEnabled != saved.shuffleEnabled) {
                controller.shuffleModeEnabled = saved.shuffleEnabled
            }
            val targetRepeat = when (saved.repeatMode) {
                RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
                RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
                RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
            }
            if (controller.repeatMode != targetRepeat) {
                controller.repeatMode = targetRepeat
            }
            controller.setPlaybackSpeed(saved.playbackSpeed.coerceIn(0.5f, 2.0f))
        }
    }

    private fun connectMediaController() {
        runCatching {
            val token = SessionToken(app, ComponentName(app, SurWavePlaybackService::class.java))
            val future = MediaController.Builder(app, token).buildAsync()
            controllerFuture = future
            future.addListener({
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    if (prefsLoaded) {
                        applySavedPlaybackPrefsToController(controller, prefs.value)
                    }
                    attachControllerListener(controller)
                    syncFromController(controller)
                }
            }, ContextCompat.getMainExecutor(app))
        }
    }

    private fun attachControllerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncFromController(controller)
                if (!isPlaying && controller.mediaItemCount > 0) {
                    persistCurrentTrackProgress(controller, force = true)
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) = syncFromController(controller)
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _abRepeat.value = AbRepeatState()
                syncFromController(controller)
                val id = mediaItem?.mediaId
                if (!id.isNullOrBlank()) {
                    persistScope.launch {
                        runCatching {
                            repository.recordPlay(id)
                            repository.setLastPlayedTrack(id, 0L)
                        }
                    }
                    lastSavedPositionMs = 0L
                }
            }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                syncFromController(controller)
                // Only persist user/external changes AFTER initial DataStore load completes!
                if (prefsLoaded && prefs.value.shuffleEnabled != shuffleModeEnabled) {
                    persistScope.launch { runCatching { repository.setShuffleEnabled(shuffleModeEnabled) } }
                }
            }
            override fun onRepeatModeChanged(repeatMode: Int) {
                syncFromController(controller)
                if (!prefsLoaded) return
                val mapped = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    else -> RepeatModeState.OFF
                }
                if (prefs.value.repeatMode != mapped) {
                    persistScope.launch { runCatching { repository.setRepeatMode(mapped) } }
                }
            }
        })
    }

    private fun persistCurrentTrackProgress(controller: MediaController, force: Boolean = false) {
        val id = controller.currentMediaItem?.mediaId ?: return
        val pos = controller.currentPosition.coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        if (!force && (now - lastPositionSaveWallMs < 5_000L || kotlin.math.abs(pos - lastSavedPositionMs) < 1_500L)) {
            return
        }
        lastPositionSaveWallMs = now
        lastSavedPositionMs = pos
        persistScope.launch { runCatching { repository.setLastPlayedTrack(id, pos) } }
    }

    private fun syncFromController(controller: MediaController) {
        runCatching {
            val itemCount = controller.mediaItemCount
            if (itemCount == 0) {
                // Preserve restored paused track until user explicitly stops playback
                if (_playerState.value.currentTrack != null && !controller.isPlaying && restoredLastTrackOnce) {
                    return
                }
                currentQueueSnapshot = emptyList()
                cachedQueueIds = emptyList()
                cachedQueueTracks = emptyList()
                _playerState.value = PlayerUiState(
                    shuffleEnabled = prefs.value.shuffleEnabled,
                    repeatMode = prefs.value.repeatMode,
                    playbackSpeed = prefs.value.playbackSpeed
                )
                _positionMs.value = 0L
                _isNowPlayingOpen.value = false
                _isQueueOpen.value = false
                _isLandscapeVinylForced.value = false
                return
            }

            val trackMap = cachedTrackMap.ifEmpty { allTracks.value.associateBy { it.id } }
            val activeId = controller.currentMediaItem?.mediaId
            val resolvedTrack = activeId?.let { id ->
                trackMap[id] ?: currentQueueSnapshot.firstOrNull { it.id == id }
            } ?: _playerState.value.currentTrack

            // Fast queue equality check — avoids allocating/copying 500+ tracks on every skip/pause event!
            var queueChanged = itemCount != cachedQueueIds.size
            if (!queueChanged) {
                for (i in 0 until itemCount) {
                    if (controller.getMediaItemAt(i).mediaId != cachedQueueIds[i]) {
                        queueChanged = true
                        break
                    }
                }
            }
            val queue = if (queueChanged) {
                val newIds = ArrayList<String>(itemCount)
                val newTracks = ArrayList<Track>(itemCount)
                for (idx in 0 until itemCount) {
                    val id = controller.getMediaItemAt(idx).mediaId
                    newIds.add(id)
                    val t = trackMap[id] ?: currentQueueSnapshot.firstOrNull { it.id == id }
                    if (t != null) newTracks.add(t)
                }
                cachedQueueIds = newIds
                cachedQueueTracks = newTracks
                newTracks
            } else {
                cachedQueueTracks
            }

            val repeat = when (controller.repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                else -> RepeatModeState.OFF
            }

            val duration = controller.duration.takeIf { it > 0L } ?: resolvedTrack?.durationMs ?: 0L
            _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
            val newState = PlayerUiState(
                currentTrack = resolvedTrack,
                queue = queue,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                durationMs = duration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeat,
                playbackSpeed = controller.playbackParameters.speed
            )
            if (_playerState.value != newState) {
                _playerState.value = newState
            }
        }
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                val controller = mediaController
                if (controller != null && controller.mediaItemCount > 0 &&
                    (controller.isPlaying || controller.playbackState == Player.STATE_BUFFERING)
                ) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val ab = _abRepeat.value
                    if (ab.isActive && pos >= (ab.endMs ?: Long.MAX_VALUE)) {
                        controller.seekTo(ab.startMs ?: 0L)
                    }
                    // ONLY updates the isolated _positionMs flow! Zero whole-app recomposition!
                    _positionMs.value = pos
                    if (controller.isPlaying) {
                        persistCurrentTrackProgress(controller, force = false)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setDisplayTitle(title)
            .setArtist(artist)
            .setSubtitle(artist)
            .setAlbumTitle(album)
            .setAlbumArtist(albumArtist)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsBrowsable(false)
            .setIsPlayable(true)
        if (durationMs > 0L) {
            metadataBuilder.setDurationMs(durationMs)
        }
        val localArtUri = artworkUri
        val localArtRes = artworkRes
        val artworkBytes = when {
            !localArtUri.isNullOrBlank() -> runCatching {
                metadataBuilder.setArtworkUri(Uri.parse(localArtUri))
                com.example.playback.AlbumArtworkStyleHelper.getCachedArtworkBytes(localArtUri)
            }.getOrNull()
            localArtRes != null -> runCatching {
                val resUri = "android.resource://${app.packageName}/$localArtRes"
                metadataBuilder.setArtworkUri(Uri.parse(resUri))
                com.example.playback.AlbumArtworkStyleHelper.getOrEncodeResourceBytes(app, localArtRes, resUri)
            }.getOrNull()
            else -> com.example.playback.AlbumArtworkStyleHelper.getOrCreateDefaultArtworkBytes()
        }
        if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            metadataBuilder.setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun windowQueueForIpc(queue: List<Track>, startIndex: Int): Pair<List<Track>, Int> {
        val maxIpcItems = 250
        if (queue.size <= maxIpcItems) {
            isWindowedQueue = false
            return queue to startIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        }
        isWindowedQueue = true
        val half = maxIpcItems / 2
        val from = (startIndex - half).coerceIn(0, queue.size - maxIpcItems)
        val to = (from + maxIpcItems).coerceAtMost(queue.size)
        return queue.subList(from, to) to (startIndex - from).coerceIn(0, to - from - 1)
    }

    // Navigation & Sheets
    fun selectTab(tab: MainTab) { _selectedTab.value = tab }
    fun selectLibraryTab(tab: LibraryTab) {
        _selectedLibraryTab.value = tab
        persistScope.launch { runCatching { repository.setLastLibraryTab(tab) } }
    }
    fun setSortOption(option: SortOption) {
        _sortOption.value = option
        persistScope.launch { runCatching { repository.setSortOption(option) } }
    }
    fun setGroupSortOption(option: GroupSortOption) {
        val newAsc = if (_groupSortOption.value == option) {
            !_groupSortAscending.value
        } else {
            option == GroupSortOption.A_TO_Z
        }
        _groupSortOption.value = option
        _groupSortAscending.value = newAsc
        persistScope.launch { runCatching { repository.setGroupSort(option, newAsc) } }
    }
    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun commitSearch(query: String) { viewModelScope.launch { repository.addRecentSearch(query) } }
    fun clearRecentSearches() { viewModelScope.launch { repository.clearRecentSearches() } }
    fun openDetail(detail: LibraryDetail) { _libraryDetail.value = detail }
    fun closeDetail() { _libraryDetail.value = null }

    fun setNowPlayingOpen(open: Boolean) {
        _isNowPlayingOpen.value = open
        if (!open) {
            _isLandscapeVinylForced.value = false
            _isQueueOpen.value = false
        }
    }

    fun setLandscapeVinylForced(forced: Boolean) { _isLandscapeVinylForced.value = forced }
    fun openVideo(
        video: VideoItem,
        startPositionMs: Long = -1L,
        initialSpeed: Float = 1.0f,
        initialLoopEnabled: Boolean? = null,
        initialAbRepeat: com.example.data.model.VideoAbRepeatState = com.example.data.model.VideoAbRepeatState()
    ) {
        com.example.playback.VideoVolumeSessionManager.restoreIfNeeded(getApplication())
        com.example.playback.FloatingVideoBridge.stop(getApplication())
        mediaController?.pause()
        _videoLaunchPositionMs.value = startPositionMs
        _videoLaunchSpeed.value = initialSpeed.coerceIn(0.5f, 2.0f)
        _videoLaunchLoop.value = initialLoopEnabled
        _videoLaunchAbRepeat.value = initialAbRepeat
        _activeVideo.value = video
    }

    fun consumeFloatingExpandHandoff() {
        val handoff = com.example.playback.FloatingVideoBridge.pendingExpandHandoff ?: return
        com.example.playback.FloatingVideoBridge.pendingExpandHandoff = null
        val target = handoff.queue.getOrNull(handoff.currentIndex) ?: return
        openVideo(
            video = target,
            startPositionMs = handoff.startPositionMs,
            initialSpeed = handoff.playbackSpeed,
            initialLoopEnabled = handoff.loopEnabled,
            initialAbRepeat = handoff.abRepeat
        )
    }

    fun closeVideo() {
        com.example.playback.VideoVolumeSessionManager.restoreIfNeeded(getApplication())
        _activeVideo.value = null
        _videoLaunchPositionMs.value = -1L
        _videoLaunchAbRepeat.value = com.example.data.model.VideoAbRepeatState()
    }
    fun setEqualizerOpen(open: Boolean) {
        if (open) {
            val sessionId = PlaybackEngineBridge.currentAudioSessionId
            val refreshed = PlaybackEngineBridge.audioEffects.attachToSession(sessionId)
            PlaybackEngineBridge.updateEqHardwareInfo(refreshed)
        }
        _isEqualizerOpen.value = open
    }
    fun setQueueOpen(open: Boolean) { _isQueueOpen.value = open }
    fun setSleepTimerOpen(open: Boolean) { _isSleepTimerOpen.value = open }
    fun setSettingsOpen(open: Boolean) { _isSettingsOpen.value = open }
    fun setThemeCustomizerOpen(open: Boolean) { _isThemeCustomizerOpen.value = open }
    fun setSearchOpen(open: Boolean) { _isSearchOpen.value = open }
    fun openTagEditor(tracks: List<Track>) { if (tracks.isNotEmpty()) _tagEditorTracks.value = tracks }
    fun closeTagEditor() { _tagEditorTracks.value = emptyList() }
    fun consumeSnackbar() { _snackbarMessage.value = null }
    fun showMessage(msg: String) { _snackbarMessage.value = msg }

    // Playback Actions — shuffle = null preserves the user's current Shuffle mode!
    fun playTrack(track: Track, contextQueue: List<Track> = allTracks.value, shuffle: Boolean? = null, startPositionMs: Long = 0L) {
        com.example.playback.VideoVolumeSessionManager.restoreIfNeeded(getApplication())
        // Save long-track resume position of outgoing track if applicable
        _playerState.value.currentTrack?.let { prevTrack ->
            if (prevTrack.id != track.id && com.example.data.local.AudioBookmarkStore.isLongTrack(prevTrack.durationMs)) {
                com.example.data.local.AudioBookmarkStore.saveLongTrackResumePosition(
                    app, prevTrack.id, _positionMs.value, prevTrack.durationMs
                )
            }
        }
        val effectiveStartMs = if (startPositionMs > 0L) {
            startPositionMs
        } else {
            com.example.data.local.AudioBookmarkStore.getLongTrackResumePosition(app, track.id, track.durationMs)
        }
        val queue = if (contextQueue.isEmpty()) listOf(track) else contextQueue
        val rawIndex = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val (safeQueue, startIndex) = windowQueueForIpc(queue, rawIndex)
        currentQueueSnapshot = safeQueue
        restoredLastTrackOnce = true

        val effectiveShufflePre = shuffle ?: prefs.value.shuffleEnabled
        persistScope.launch {
            runCatching {
                com.example.data.local.QueuePersistenceStore.saveSnapshot(
                    app,
                    com.example.data.local.SavedQueueSnapshot(
                        trackIds = safeQueue.map { it.id },
                        activeIndex = startIndex,
                        shuffleEnabled = effectiveShufflePre,
                        repeatMode = prefs.value.repeatMode,
                        positionMs = effectiveStartMs
                    )
                )
            }
        }

        val controller = mediaController ?: run {
            connectMediaController()
            _playerState.value = _playerState.value.copy(
                currentTrack = track,
                queue = safeQueue,
                durationMs = track.durationMs,
                shuffleEnabled = effectiveShufflePre
            )
            return
        }
        val effectiveShuffle = shuffle ?: if (prefsLoaded) prefs.value.shuffleEnabled else controller.shuffleModeEnabled
        _abRepeat.value = AbRepeatState()
        _positionMs.value = effectiveStartMs.coerceAtLeast(0L)

        // Optimistic immediate UI update so tapping any song feels instantaneous
        _playerState.value = _playerState.value.copy(
            currentTrack = track,
            queue = safeQueue,
            durationMs = track.durationMs,
            shuffleEnabled = effectiveShuffle
        )

        playJob?.cancel()
        playJob = viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                if (!track.artworkUri.isNullOrBlank()) {
                    runCatching {
                        com.example.playback.AlbumArtworkStyleHelper.loadAndStyle(app, track.artworkUri)
                    }
                } else {
                    runCatching {
                        com.example.playback.AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
                    }
                }
                safeQueue.map { it.toMediaItem() }
            }
            val savedSpeed = prefs.value.playbackSpeed.coerceIn(0.5f, 2.0f)
            if (controller.shuffleModeEnabled != effectiveShuffle) {
                controller.shuffleModeEnabled = effectiveShuffle
            }
            if (shuffle != null) {
                persistScope.launch { runCatching { repository.setShuffleEnabled(shuffle) } }
            }
            runCatching {
                controller.setPlaybackSpeed(savedSpeed)
                controller.setMediaItems(items, startIndex, effectiveStartMs.coerceAtLeast(0L))
                controller.prepare()
                controller.play()
            }.onFailure {
                // Safe single-track fallback if IPC binder rejects a large queue
                runCatching {
                    val single = track.toMediaItem()
                    currentQueueSnapshot = listOf(track)
                    controller.setMediaItem(single, effectiveStartMs.coerceAtLeast(0L))
                    controller.prepare()
                    controller.play()
                }.onFailure { err ->
                    showMessage(err.localizedMessage ?: "Could not play this song")
                }
            }
        }
        persistScope.launch {
            runCatching {
                repository.recordPlay(track.id)
                repository.setLastPlayedTrack(track.id, startPositionMs.coerceAtLeast(0L))
            }
        }
    }

    fun shufflePlay(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        playTrack(tracks.random(), tracks, shuffle = true)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: run {
            connectMediaController()
            return
        }
        if (controller.mediaItemCount == 0) {
            val resumeTrack = _playerState.value.currentTrack
            if (resumeTrack != null) {
                val resumeQueue = currentQueueSnapshot.ifEmpty { allTracks.value }
                playTrack(resumeTrack, resumeQueue, startPositionMs = _positionMs.value)
                return
            }
            if (allTracks.value.isNotEmpty()) {
                playTrack(allTracks.value.first(), allTracks.value)
            }
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            com.example.playback.VideoVolumeSessionManager.restoreIfNeeded(getApplication())
            if (controller.playbackState == Player.STATE_ENDED) controller.seekTo(0L)
            controller.play()
        }
    }

    fun stopPlayback() {
        playJob?.cancel()
        PlaybackEngineBridge.cancelSleepTimer()
        _abRepeat.value = AbRepeatState()
        val controller = mediaController
        if (controller != null) {
            runCatching { controller.sendCustomCommand(PlaybackEngineBridge.CMD_STOP_PLAYBACK, Bundle.EMPTY) }
            runCatching {
                controller.playWhenReady = false
                controller.pause()
                controller.stop()
                controller.clearMediaItems()
            }
        }
        currentQueueSnapshot = emptyList()
        cachedQueueIds = emptyList()
        cachedQueueTracks = emptyList()
        restoredLastTrackOnce = false
        _positionMs.value = 0L
        _playerState.value = PlayerUiState(
            shuffleEnabled = prefs.value.shuffleEnabled,
            repeatMode = prefs.value.repeatMode,
            playbackSpeed = prefs.value.playbackSpeed
        )
        persistScope.launch { runCatching { repository.setLastPlayedTrack(null, 0L) } }
        _isNowPlayingOpen.value = false
        _isQueueOpen.value = false
        _isLandscapeVinylForced.value = false
    }

    fun skipNext() {
        mediaController?.let {
            val nextIdx = if (it.hasNextMediaItem()) it.nextMediaItemIndex else if (it.mediaItemCount > 0) 0 else -1
            if (nextIdx >= 0 &&
                it.isPlaying &&
                PlaybackEngineBridge.crossfadeDurationSec > 0 &&
                PlaybackEngineBridge.crossfadeOnManualSkip &&
                PlaybackEngineBridge.triggerCrossfade(
                    durationSecOverride = PlaybackEngineBridge.crossfadeDurationSec,
                    targetIndex = nextIdx
                )
            ) {
                return
            }
            if (it.hasNextMediaItem()) it.seekToNextMediaItem()
            else if (it.mediaItemCount > 0) it.seekTo(0, 0L)
            if (!it.isPlaying) it.play()
        }
    }

    fun triggerManualCrossfade() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount <= 1) return
        val nextIdx = if (controller.hasNextMediaItem()) controller.nextMediaItemIndex else 0
        if (!PlaybackEngineBridge.triggerCrossfade(
                durationSecOverride = null,
                targetIndex = nextIdx
            )
        ) {
            skipNext()
        }
    }

    fun skipPrevious() {
        mediaController?.let {
            if (it.currentPosition > 3_000L) {
                it.seekTo(0L)
            } else {
                val prevIdx = if (it.hasPreviousMediaItem()) it.previousMediaItemIndex
                else if (it.mediaItemCount > 0) it.mediaItemCount - 1 else -1
                if (prevIdx >= 0 &&
                    it.isPlaying &&
                    PlaybackEngineBridge.crossfadeDurationSec > 0 &&
                    PlaybackEngineBridge.crossfadeOnManualSkip &&
                    PlaybackEngineBridge.triggerCrossfade(
                        durationSecOverride = PlaybackEngineBridge.crossfadeDurationSec,
                        targetIndex = prevIdx
                    )
                ) {
                    return
                }
                if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
                else if (it.mediaItemCount > 0) it.seekTo(it.mediaItemCount - 1, 0L)
            }
            if (!it.isPlaying) it.play()
        }
    }

    fun seekToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        if (index == controller.currentMediaItemIndex) return
        _abRepeat.value = AbRepeatState()
        _positionMs.value = 0L
        controller.seekTo(index, 0L)
        if (!controller.isPlaying) {
            controller.play()
        }
        val id = controller.getMediaItemAt(index).mediaId
        if (id.isNotBlank()) {
            viewModelScope.launch { repository.recordPlay(id) }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _playerState.value.durationMs.coerceAtLeast(1L))
        mediaController?.seekTo(clamped)
        _positionMs.value = clamped
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _playerState.value = _playerState.value.copy(playbackSpeed = clamped)
        viewModelScope.launch { repository.setPlaybackSpeed(clamped) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until controller.mediaItemCount || toIndex !in 0 until controller.mediaItemCount) return
        controller.moveMediaItem(fromIndex, toIndex)
        syncFromController(controller)
    }

    fun removeQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.removeMediaItem(index)
        syncFromController(controller)
    }

    fun clearQueue() {
        stopPlayback()
    }

    fun toggleShuffle() {
        val controller = mediaController
        val next = !(controller?.shuffleModeEnabled ?: prefs.value.shuffleEnabled)
        controller?.shuffleModeEnabled = next
        _playerState.value = _playerState.value.copy(shuffleEnabled = next)
        persistScope.launch { runCatching { repository.setShuffleEnabled(next) } }
    }

    fun cycleRepeatMode() {
        val controller = mediaController
        val currentRepeat = controller?.repeatMode ?: when (prefs.value.repeatMode) {
            RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        }
        val next = when (currentRepeat) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        val nextEnum = when (next) {
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            else -> RepeatModeState.OFF
        }
        controller?.let {
            it.repeatMode = next
            syncFromController(it)
        }
        _playerState.value = _playerState.value.copy(repeatMode = nextEnum)
        persistScope.launch { runCatching { repository.setRepeatMode(nextEnum) } }
    }

    // A-B Repeat
    fun markAbRepeatPoint(ms: Long) {
        val current = _abRepeat.value
        _abRepeat.value = when {
            current.startMs == null -> AbRepeatState(startMs = ms, endMs = null)
            current.endMs == null && ms > current.startMs -> {
                seekTo(current.startMs)
                AbRepeatState(startMs = current.startMs, endMs = ms)
            }
            else -> AbRepeatState()
        }
    }

    fun setAbRepeatRange(startMs: Long, endMs: Long) {
        if (endMs > startMs) {
            _abRepeat.value = AbRepeatState(startMs = startMs, endMs = endMs)
            seekTo(startMs)
        }
    }

    fun clearAbRepeat() { _abRepeat.value = AbRepeatState() }

    fun playNextInQueue(track: Track, message: String) = playNextBatch(listOf(track), message)

    fun playNextBatch(tracks: List<Track>, message: String) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return
        if (controller.mediaItemCount == 0) {
            playTrack(tracks.first(), tracks)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        currentQueueSnapshot = (currentQueueSnapshot + tracks).distinctBy { it.id }
        viewModelScope.launch(Dispatchers.Default) {
            val items = tracks.map { it.toMediaItem() }
            launch(Dispatchers.Main.immediate) {
                controller.addMediaItems(insertIndex, items)
                syncFromController(controller)
            }
        }
        showMessage(message)
    }

    fun addToQueue(track: Track, message: String) = addBatchToQueue(listOf(track), message)

    fun addBatchToQueue(tracks: List<Track>, message: String) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return
        if (controller.mediaItemCount == 0) {
            playTrack(tracks.first(), tracks)
            return
        }
        currentQueueSnapshot = (currentQueueSnapshot + tracks).distinctBy { it.id }
        viewModelScope.launch(Dispatchers.Default) {
            val items = tracks.map { it.toMediaItem() }
            launch(Dispatchers.Main.immediate) {
                controller.addMediaItems(items)
                syncFromController(controller)
            }
        }
        showMessage(message)
    }

    // Advanced Multi-Select
    fun toggleTrackSelection(trackId: String) {
        _isMultiSelectMode.value = true
        val current = _selectedTrackIds.value.toMutableSet()
        if (!current.add(trackId)) current.remove(trackId)
        _selectedTrackIds.value = current
    }

    fun startMultiSelect(initialTrackId: String? = null) {
        _isMultiSelectMode.value = true
        if (initialTrackId != null) _selectedTrackIds.value = _selectedTrackIds.value + initialTrackId
    }

    fun clearMultiSelect() {
        _selectedTrackIds.value = emptySet()
        _isMultiSelectMode.value = false
    }

    fun selectAllVisible(visibleTracks: List<Track>) {
        _selectedTrackIds.value = _selectedTrackIds.value + visibleTracks.map { it.id }
    }

    fun deselectAllVisible(visibleTracks: List<Track>) {
        _selectedTrackIds.value = _selectedTrackIds.value - visibleTracks.map { it.id }.toSet()
    }

    fun invertSelectionVisible(visibleTracks: List<Track>) {
        val current = _selectedTrackIds.value.toMutableSet()
        visibleTracks.forEach { t -> if (!current.add(t.id)) current.remove(t.id) }
        _selectedTrackIds.value = current
    }

    fun selectInBetween(visibleTracks: List<Track>) {
        val selected = _selectedTrackIds.value
        val indices = visibleTracks.mapIndexedNotNull { idx, t -> if (t.id in selected) idx else null }
        if (indices.size < 2) return
        _selectedTrackIds.value = selected + visibleTracks.subList(indices.min(), indices.max() + 1).map { it.id }
    }

    fun selectedTracks(): List<Track> {
        val ids = _selectedTrackIds.value
        return allTracks.value.filter { it.id in ids }
    }

    fun setFavoriteBatch(trackIds: Collection<String>, favorite: Boolean) {
        viewModelScope.launch { trackIds.forEach { repository.setFavorite(it, favorite) } }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: Collection<String>, feedbackMsg: String) {
        viewModelScope.launch {
            trackIds.forEach { repository.addTrackToPlaylist(playlistId, it) }
            showMessage(feedbackMsg)
        }
    }

    // Hidden Tracks
    fun hideTrack(trackId: String, feedbackMsg: String) {
        viewModelScope.launch {
            repository.hideTrack(trackId)
            if (_playerState.value.currentTrack?.id == trackId) {
                skipNext()
            }
            showMessage(feedbackMsg)
        }
    }

    fun unhideTrack(trackId: String, feedbackMsg: String) {
        viewModelScope.launch {
            repository.unhideTrack(trackId)
            showMessage(feedbackMsg)
        }
    }

    fun hideVideo(videoId: String, feedbackMsg: String) {
        viewModelScope.launch {
            repository.hideVideo(videoId)
            showMessage(feedbackMsg)
        }
    }

    fun unhideVideo(videoId: String, feedbackMsg: String) {
        viewModelScope.launch {
            repository.unhideVideo(videoId)
            showMessage(feedbackMsg)
        }
    }

    fun unhideAllTracks(feedbackMsg: String) {
        viewModelScope.launch {
            repository.unhideAllTracks()
            showMessage(feedbackMsg)
        }
    }

    // Backup & Restore
    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(rawJson: String, okMsg: String, errMsg: String) {
        viewModelScope.launch {
            val ok = repository.importBackupJson(rawJson)
            showMessage(if (ok) okMsg else errMsg)
        }
    }

    // Library & Metadata Mutations
    fun refreshLocalAudio(reportVideoCount: Boolean = false, showToastFormat: ((Int) -> String)? = null) {
        viewModelScope.launch {
            _isRefreshingLibrary.value = true
            try {
                repository.clearLocalLyricsMissCache()
                repository.refreshLocalAudio()
                runCatching { repository.rescanSavedVideoFolders() }
                delay(250L)
                scheduleLyricsIndexing(allTracks.value, immediate = true)
                val count = if (reportVideoCount) {
                    allVideos.value.count { !it.isDemo }
                } else {
                    allTracks.value.count { !it.isDemo }
                }
                showToastFormat?.let { showMessage(it(count)) }
            } finally {
                _isRefreshingLibrary.value = false
            }
        }
    }

    fun scanVideosAuto(onResult: (Int) -> String) {
        viewModelScope.launch {
            _isRefreshingLibrary.value = true
            try {
                repository.refreshLocalAudio()
                runCatching { repository.rescanSavedVideoFolders() }
                delay(200L)
                val count = allVideos.value.count { !it.isDemo }
                showMessage(onResult(count))
            } catch (_: Throwable) {
                showMessage(onResult(0))
            } finally {
                _isRefreshingLibrary.value = false
            }
        }
    }

    fun scanVideoFolder(treeUri: Uri, onResult: (Int) -> String) {
        viewModelScope.launch {
            _isRefreshingLibrary.value = true
            try {
                val added = repository.scanVideoFolder(treeUri)
                showMessage(onResult(added))
            } catch (_: Throwable) {
                showMessage(onResult(0))
            } finally {
                _isRefreshingLibrary.value = false
            }
        }
    }

    fun importVideoUris(uris: List<Uri>, onResult: (Int) -> String) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isRefreshingLibrary.value = true
            try {
                val added = repository.importVideoUris(uris)
                showMessage(onResult(added))
            } catch (_: Throwable) {
                showMessage(onResult(0))
            } finally {
                _isRefreshingLibrary.value = false
            }
        }
    }

    fun handleExternalMediaUri(uri: Uri, mimeType: String?) {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "content" && scheme != "file") return
        val uriString = uri.toString()
        val resolvedMime = mimeType?.lowercase().orEmpty()

        viewModelScope.launch {
            val displayName = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                var name: String? = null
                runCatching {
                    app.contentResolver.query(
                        uri,
                        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                        null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst() && !cursor.isNull(0)) {
                            name = cursor.getString(0)
                        }
                    }
                }
                name?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment?.substringAfterLast('/')
                    ?: "Media"
            }
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val isVideo = resolvedMime.startsWith("video/") ||
                resolvedMime.contains("matroska") ||
                resolvedMime.contains("realmedia") ||
                ext in com.example.playback.SurWaveVideoPlayerFactory.SUPPORTED_VIDEO_EXTENSIONS

            val isAudio = !isVideo && (
                resolvedMime.startsWith("audio/") ||
                    resolvedMime.contains("ogg") ||
                    resolvedMime.contains("flac") ||
                    ext in setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "wma", "alac", "aiff", "ape", "amr", "mid", "midi")
                )

            if (isVideo) {
                val existing = allVideos.value.firstOrNull { it.uri == uriString }
                val targetVideo = existing ?: VideoItem(
                    id = "ext_vid_${uriString.hashCode()}",
                    title = displayName.substringBeforeLast('.').ifBlank { displayName },
                    uri = uriString,
                    durationMs = 0L,
                    formatLabel = com.example.playback.SurWaveVideoPlayerFactory.resolveFormatLabel(displayName, resolvedMime),
                    resolutionLabel = "HD",
                    thumbnailRes = null,
                    isDemo = false,
                    addedAt = System.currentTimeMillis()
                )
                openVideo(targetVideo)
            } else if (isAudio || resolvedMime.isBlank()) {
                val existing = allTracks.value.firstOrNull { it.uri == uriString }
                val targetTrack = existing ?: Track(
                    id = "ext_aud_${uriString.hashCode()}",
                    title = displayName.substringBeforeLast('.').ifBlank { displayName },
                    artist = "External Audio",
                    album = "Opened Files",
                    folderPath = "External",
                    folderName = "External",
                    durationMs = 0L,
                    uri = uriString,
                    artworkUri = null,
                    primaryGlowHex = 0xFF00D4FFL,
                    secondaryGlowHex = 0xFF7B61FFL,
                    isDemo = false,
                    formatLabel = ext.uppercase().ifBlank { "AUDIO" }
                )
                playTrack(targetTrack, listOf(targetTrack))
                setNowPlayingOpen(true)
            }
        }
    }

    fun dismissPermissionBanner() { viewModelScope.launch { repository.dismissPermissionBanner() } }
    fun toggleFavorite(trackId: String) { viewModelScope.launch { repository.toggleFavorite(trackId) } }
    fun createPlaylist(name: String) { viewModelScope.launch { repository.createPlaylist(name) } }
    fun createPlaylistAndAddTrack(name: String, trackId: String, feedbackMsg: String) =
        createPlaylistAndAddTracks(name, listOf(trackId), feedbackMsg)
    fun createPlaylistAndAddTracks(name: String, trackIds: Collection<String>, feedbackMsg: String) {
        viewModelScope.launch {
            val playlistId = repository.createPlaylist(name)
            if (playlistId > 0L) {
                trackIds.forEach { repository.addTrackToPlaylist(playlistId, it) }
                showMessage(feedbackMsg)
            }
        }
    }
    fun renamePlaylist(playlistId: Long, newName: String) { viewModelScope.launch { repository.renamePlaylist(playlistId, newName) } }
    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            val detail = _libraryDetail.value
            if (detail is LibraryDetail.Playlist && detail.playlistId == playlistId) _libraryDetail.value = null
        }
    }
    fun addTrackToPlaylist(playlistId: Long, trackId: String, feedbackMsg: String) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
            showMessage(feedbackMsg)
        }
    }
    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }
    fun saveCustomLyrics(trackId: String, lrcContent: String, feedbackMsg: String) {
        viewModelScope.launch {
            repository.saveCustomLyrics(trackId, lrcContent)
            _lyricsRefreshTick.value++
            showMessage(feedbackMsg)
        }
    }

    suspend fun searchLyricsOnline(query: String, targetTrack: Track): List<LrclibCandidate> =
        repository.searchLyricsOnline(query, targetTrack)

    fun isOnlineAvailable(): Boolean = repository.isNetworkAvailable()

    fun saveOnlineLyrics(trackId: String, content: String, isSynchronized: Boolean, feedbackMsg: String) {
        viewModelScope.launch {
            repository.cacheManualOnlineLyrics(trackId, content, isSynchronized)
            repository.saveCustomLyrics(trackId, content)
            _cachedOnlineLyricsIds.value = _cachedOnlineLyricsIds.value + trackId
            _lyricsRefreshTick.value++
            showMessage(feedbackMsg)
        }
    }

    private fun syncDiscoveredLyricsBadge(track: Track, source: LyricsSource) {
        when (source) {
            LyricsSource.EMBEDDED_SYLT,
            LyricsSource.EMBEDDED_USLT,
            LyricsSource.EMBEDDED_TAG,
            LyricsSource.LOCAL_LRC,
            LyricsSource.LOCAL_SUBTITLE,
            LyricsSource.LOCAL_TXT -> {
                if (track.id !in _localIndexedLyricsIds.value) {
                    _localIndexedLyricsIds.value = _localIndexedLyricsIds.value + track.id
                }
                persistScope.launch {
                    runCatching { repository.markLocalLyricsPresence(track, true) }
                }
            }
            LyricsSource.ONLINE_LRCLIB -> {
                if (track.id !in _cachedOnlineLyricsIds.value) {
                    _cachedOnlineLyricsIds.value = _cachedOnlineLyricsIds.value + track.id
                }
            }
            else -> Unit
        }
    }

    private fun scheduleLyricsIndexing(tracks: List<Track>, immediate: Boolean = false) {
        if (tracks.isEmpty()) return
        lyricsIndexJob?.cancel()
        lyricsIndexJob = viewModelScope.launch(Dispatchers.IO) {
            // Defer slightly on startup so initial Home/Library render stays silky smooth
            if (!immediate) delay(350L)
            val validIds = tracks.mapTo(HashSet(tracks.size)) { it.id }
            repository.lyricsIndexStore.pruneMissing(validIds)

            val onlineHits = runCatching { repository.getCachedOnlineLyricsTrackIds() }
                .getOrDefault(emptySet())
            if (onlineHits != _cachedOnlineLyricsIds.value) {
                _cachedOnlineLyricsIds.value = onlineHits
            }

            val existingHits = repository.lyricsIndexStore.getAllHitTrackIds()
            if (existingHits.isNotEmpty()) {
                _localIndexedLyricsIds.value = existingHits
            }

            val pendingBatch = LinkedHashMap<String, com.example.data.local.LyricsIndexEntry>(24)
            val newHits = HashSet<String>()
            val removedHits = HashSet<String>()
            val nowMs = System.currentTimeMillis()

            for (track in tracks) {
                if (track.isDemo || track.hasBuiltInLyrics) continue
                val sig = com.example.data.local.LyricsIndexStore.resolveTrackSignature(track)
                if (repository.lyricsIndexStore.getIfFresh(track.id, sig) != null) continue

                val hasLocal = repository.hasLocalEmbeddedOrSidecarLyrics(track)
                pendingBatch[track.id] = com.example.data.local.LyricsIndexEntry(
                    signature = sig,
                    hasLocalLyrics = hasLocal,
                    updatedAtMs = nowMs
                )
                if (hasLocal) {
                    newHits.add(track.id)
                    removedHits.remove(track.id)
                } else if (track.id in existingHits) {
                    removedHits.add(track.id)
                }

                if (pendingBatch.size >= 16) {
                    repository.lyricsIndexStore.putBatch(pendingBatch)
                    pendingBatch.clear()
                    if (newHits.isNotEmpty() || removedHits.isNotEmpty()) {
                        _localIndexedLyricsIds.value = (_localIndexedLyricsIds.value + newHits) - removedHits
                        newHits.clear()
                        removedHits.clear()
                    }
                }
            }

            if (pendingBatch.isNotEmpty()) {
                repository.lyricsIndexStore.putBatch(pendingBatch)
            }
            if (newHits.isNotEmpty() || removedHits.isNotEmpty()) {
                _localIndexedLyricsIds.value = (_localIndexedLyricsIds.value + newHits) - removedHits
            }
        }
    }
    fun saveTagEdits(
        tracks: List<Track>,
        title: String?,
        artist: String?,
        album: String?,
        albumArtist: String?,
        genre: String?,
        coverUri: Uri?,
        feedbackMsg: String
    ) {
        viewModelScope.launch {
            repository.saveBatchTagOverrides(tracks, title, artist, album, albumArtist, genre, coverUri)
            closeTagEditor()
            showMessage(feedbackMsg)
        }
    }
    fun importVideo(uri: Uri, title: String, formatLabel: String, durationMs: Long = 0L) {
        viewModelScope.launch { repository.importVideo(uri, title, formatLabel, durationMs) }
    }
    fun deleteImportedVideo(id: String) { viewModelScope.launch { repository.deleteImportedVideo(id) } }

    fun onVideoDeleted(videoId: String, toast: String) {
        if (_activeVideo.value?.id == videoId) {
            _activeVideo.value = null
        }
        viewModelScope.launch {
            repository.deleteImportedVideo(videoId)
            showMessage(toast)
        }
    }

    fun onTrackDeleted(trackId: String, toast: String) {
        stopIfCurrentTrack(setOf(trackId))
        _selectedTrackIds.value = _selectedTrackIds.value - trackId
        viewModelScope.launch {
            repository.removeDeletedTrack(trackId)
            showMessage(toast)
        }
    }

    private fun stopIfCurrentTrack(trackIds: Set<String>) {
        val currentId = _playerState.value.currentTrack?.id ?: return
        if (currentId !in trackIds) return
        val mc = mediaController ?: return
        val idx = mc.currentMediaItemIndex
        if (mc.mediaItemCount > 1) {
            if (mc.hasNextMediaItem()) mc.seekToNextMediaItem() else mc.seekToPreviousMediaItem()
            mc.removeMediaItem(idx)
        } else {
            mc.stop()
            mc.clearMediaItems()
            _playerState.value = _playerState.value.copy(currentTrack = null, isPlaying = false)
        }
    }

    fun onItemsMovedToTrash(
        items: List<com.example.data.local.TrashedMediaItem>,
        toast: String
    ) {
        val ids = items.map { it.id }.toSet()
        if (_activeVideo.value?.id in ids) _activeVideo.value = null
        stopIfCurrentTrack(ids)
        _selectedTrackIds.value = _selectedTrackIds.value - ids
        if (_selectedTrackIds.value.isEmpty()) _isMultiSelectMode.value = false
        viewModelScope.launch {
            repository.recordTrashedItems(items)
            showMessage(toast)
        }
    }

    fun onItemsRestoredFromTrash(ids: Set<String>, toast: String) {
        viewModelScope.launch {
            repository.restoreTrashedEntries(ids)
            showMessage(toast)
        }
    }

    fun onItemsPermanentlyDeleted(ids: Set<String>, toast: String) {
        viewModelScope.launch {
            repository.removeTrashedEntries(ids)
            showMessage(toast)
        }
    }

    fun purgeExpiredTrash() {
        viewModelScope.launch {
            repository.purgeExpiredTrash()
        }
    }

    // 10-Band Equalizer & DSP (live overlay = 0ms slider/preset responsiveness, zero snapback)
    fun setEqEnabled(enabled: Boolean) {
        val current = _liveEqState.value ?: equalizerState.value
        applyAndSaveEq(current.copy(enabled = enabled), immediatePersist = true)
    }

    fun selectEqPreset(presetId: String) {
        val preset = EqPresets.ALL.firstOrNull { it.id == presetId } ?: return
        val current = _liveEqState.value ?: equalizerState.value
        val updated = current.copy(
            enabled = true,
            presetId = preset.id,
            bandLevelsMb = if (preset.id == "custom") current.bandLevelsMb else preset.bandLevelsMb,
            bassBoost = if (preset.id == "custom") current.bassBoost else preset.bassBoost,
            virtualizer = if (preset.id == "custom") current.virtualizer else preset.virtualizer
        )
        applyAndSaveEq(updated, immediatePersist = true)
    }

    fun resetEq() {
        val current = _liveEqState.value ?: equalizerState.value
        applyAndSaveEq(
            current.copy(
                enabled = true,
                presetId = "normal",
                bandLevelsMb = List(10) { 0 },
                bassBoost = 0,
                virtualizer = 0
            ),
            immediatePersist = true
        )
    }

    fun updateEqBand(index: Int, levelMb: Int) {
        val current = _liveEqState.value ?: equalizerState.value
        val mutable = EqPresets.normalizeToTen(current.bandLevelsMb).toMutableList()
        if (index in mutable.indices) {
            mutable[index] = levelMb.coerceIn(-1200, 1200)
        }
        applyAndSaveEq(current.copy(enabled = true, presetId = "custom", bandLevelsMb = mutable))
    }

    fun updateBassBoost(strength: Int) {
        val current = _liveEqState.value ?: equalizerState.value
        applyAndSaveEq(current.copy(enabled = true, bassBoost = strength.coerceIn(0, 1000)))
    }

    fun updateVirtualizer(strength: Int) {
        val current = _liveEqState.value ?: equalizerState.value
        applyAndSaveEq(current.copy(enabled = true, virtualizer = strength.coerceIn(0, 1000)))
    }

    private fun applyAndSaveEq(state: EqualizerState, immediatePersist: Boolean = false) {
        val clamped = state.copy(
            bandLevelsMb = EqPresets.normalizeToTen(state.bandLevelsMb).map { it.coerceIn(-1200, 1200) },
            minBandLevelMb = -1200,
            maxBandLevelMb = 1200,
            bassBoost = state.bassBoost.coerceIn(0, 1000),
            virtualizer = state.virtualizer.coerceIn(0, 1000)
        )
        _liveEqState.value = clamped
        PlaybackEngineBridge.notifyEqInteraction()
        PlaybackEngineBridge.audioEffects.applyState(clamped)
        val activeBucket = PlaybackEngineBridge.activeOutputBucket.value
        val profile = DeviceEqProfile.fromEqualizerState(clamped)
        if (prefs.value.autoEqPerDeviceEnabled) {
            PlaybackEngineBridge.deviceEqProfiles[activeBucket] = profile
        }
        eqSaveJob?.cancel()
        eqSaveJob = persistScope.launch {
            if (!immediatePersist) delay(120L)
            runCatching {
                repository.saveEqualizer(clamped)
                if (prefs.value.autoEqPerDeviceEnabled) {
                    repository.saveDeviceEqProfile(activeBucket, profile)
                }
            }
        }
    }

    fun setAutoEqPerDeviceEnabled(enabled: Boolean) {
        PlaybackEngineBridge.autoEqPerDeviceEnabled = enabled
        persistScope.launch { runCatching { repository.setAutoEqPerDeviceEnabled(enabled) } }
    }

    fun selectDeviceEqBucketPreview(bucket: AudioOutputBucket) {
        val saved = PlaybackEngineBridge.deviceEqProfiles[bucket] ?: prefs.value.deviceEqProfiles[bucket]
        val base = _liveEqState.value ?: equalizerState.value
        if (saved != null) {
            val next = saved.toEqualizerState(base)
            _liveEqState.value = next
            PlaybackEngineBridge.notifyEqInteraction()
            PlaybackEngineBridge.audioEffects.applyState(next)
            PlaybackEngineBridge.updateEqHardwareInfo(next)
        }
    }

    fun setCrossfadeConfig(durationSec: Int, onManualSkip: Boolean) {
        val safeSec = durationSec.coerceIn(0, 8)
        PlaybackEngineBridge.crossfadeDurationSec = safeSec
        PlaybackEngineBridge.crossfadeOnManualSkip = onManualSkip
        persistScope.launch { runCatching { repository.setCrossfadeConfig(safeSec, onManualSkip) } }
    }

    fun setAdaptiveAudioBufferEnabled(enabled: Boolean) {
        PlaybackEngineBridge.adaptiveAudioBufferEnabled = enabled
        PlaybackEngineBridge.refreshBufferPolicy()
        persistScope.launch { runCatching { repository.setAdaptiveAudioBufferEnabled(enabled) } }
    }

    fun setSleepTimerShakeToExtend(enabled: Boolean) {
        PlaybackEngineBridge.sleepTimerShakeToExtend = enabled
        persistScope.launch { runCatching { repository.setSleepTimerShakeToExtend(enabled) } }
    }

    fun setStereoBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        PlaybackEngineBridge.applyOutputChannelSettings(
            balance = clamped,
            mono = prefs.value.monoAudioEnabled,
            loudnessNorm = prefs.value.loudnessNormEnabled
        )
        persistScope.launch { runCatching { repository.setStereoBalance(clamped) } }
    }

    fun setMonoAudioEnabled(enabled: Boolean) {
        PlaybackEngineBridge.applyOutputChannelSettings(
            balance = prefs.value.stereoBalance,
            mono = enabled,
            loudnessNorm = prefs.value.loudnessNormEnabled
        )
        persistScope.launch { runCatching { repository.setMonoAudioEnabled(enabled) } }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        PlaybackEngineBridge.applySkipSilence(enabled)
        persistScope.launch { runCatching { repository.setSkipSilenceEnabled(enabled) } }
    }

    fun setLoudnessNormEnabled(enabled: Boolean) {
        PlaybackEngineBridge.applyOutputChannelSettings(
            balance = prefs.value.stereoBalance,
            mono = prefs.value.monoAudioEnabled,
            loudnessNorm = enabled
        )
        persistScope.launch { runCatching { repository.setLoudnessNormEnabled(enabled) } }
    }

    fun setMinAudioDurationSec(seconds: Int) {
        persistScope.launch { runCatching { repository.setMinAudioDurationSec(seconds) } }
    }

    fun toggleExcludedAudioFolder(folderPath: String) {
        val norm = com.example.data.model.LibraryFilterHelper.normalizeFolderPath(folderPath)
        val current = prefs.value.excludedAudioFolders
        val existingMatch = current.firstOrNull {
            com.example.data.model.LibraryFilterHelper.normalizeFolderPath(it) == norm
        }
        val next = if (existingMatch != null) current - existingMatch else current + folderPath
        persistScope.launch { runCatching { repository.setExcludedAudioFolders(next) } }
    }

    fun getBookmarksForTrack(trackId: String): List<com.example.data.model.AudioBookmark> =
        com.example.data.local.AudioBookmarkStore.getBookmarksForTrack(app, trackId)

    fun addBookmark(trackId: String, positionMs: Long, label: String): List<com.example.data.model.AudioBookmark> =
        com.example.data.local.AudioBookmarkStore.addBookmark(app, trackId, positionMs, label)

    fun removeBookmark(trackId: String, bookmarkId: String): List<com.example.data.model.AudioBookmark> =
        com.example.data.local.AudioBookmarkStore.removeBookmark(app, trackId, bookmarkId)

    fun playVideoAsAudio(video: VideoItem, positionMs: Long, toastMsg: String) {
        closeVideo()
        val audioTrack = Track(
            id = "video_audio_${video.id}",
            title = video.title,
            titleBn = video.title,
            artist = video.formatLabel.ifBlank { "Video Audio" },
            artistBn = video.formatLabel.ifBlank { "ভিডিও অডিও" },
            album = "SurWave Audio Mode",
            albumArtist = "SurWave",
            folderName = "Videos",
            folderPath = "",
            durationMs = video.durationMs,
            uri = video.uri,
            artworkUri = video.uri,
            artworkRes = video.thumbnailRes,
            isDemo = false,
            primaryGlowHex = 0xFF3B82F6L,
            secondaryGlowHex = 0xFF7C5CFFL,
            formatLabel = video.formatLabel.ifBlank { "AUDIO" }
        )
        playTrack(audioTrack, listOf(audioTrack), startPositionMs = positionMs.coerceAtLeast(0L))
        showMessage(toastMsg)
    }

    val currentLyricsOffsetMs: StateFlow<Long> = combine(
        _playerState.map { it.currentTrack?.id }.distinctUntilChanged(),
        prefs.map { it.lyricsSyncOffsetsMs }.distinctUntilChanged(),
        _lyricsOffsetsOverlay
    ) { trackId, persisted, overlay ->
        if (trackId.isNullOrBlank()) 0L
        else overlay[trackId] ?: persisted[trackId] ?: 0L
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = 0L
    )

    fun adjustCurrentLyricsOffset(deltaMs: Long) {
        val trackId = _playerState.value.currentTrack?.id ?: return
        val next = LyricsSyncOffset.step(currentLyricsOffsetMs.value, deltaMs)
        _lyricsOffsetsOverlay.update { it + (trackId to next) }
        persistScope.launch { runCatching { repository.setLyricsSyncOffsetMs(trackId, next) } }
    }

    fun resetCurrentLyricsOffset() {
        val trackId = _playerState.value.currentTrack?.id ?: return
        _lyricsOffsetsOverlay.update { it + (trackId to 0L) }
        persistScope.launch { runCatching { repository.setLyricsSyncOffsetMs(trackId, 0L) } }
    }

    // Sleep Timer
    fun startSleepTimerMinutes(minutes: Int) = PlaybackEngineBridge.startSleepTimer(minutes * 60_000L, endOfTrack = false)
    fun startSleepTimerEndOfTrack() = PlaybackEngineBridge.startSleepTimer(0L, endOfTrack = true)
    fun cancelSleepTimer() = PlaybackEngineBridge.cancelSleepTimer()

    // Theme & Settings — persisted via persistScope so writes survive immediate app exit
    fun setLanguage(language: AppLanguage) { persistScope.launch { runCatching { repository.setLanguage(language) } } }
    fun toggleLanguage() = setLanguage(if (prefs.value.language == AppLanguage.ENGLISH) AppLanguage.BANGLA else AppLanguage.ENGLISH)
    fun setThemeMode(mode: ThemeMode) { persistScope.launch { runCatching { repository.setThemeMode(mode) } } }
    fun toggleThemeMode() {
        val next = when (prefs.value.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
        }
        setThemeMode(next)
    }
    fun setAccentId(id: String) { persistScope.launch { runCatching { repository.setAccentId(id) } } }
    fun setLibraryDensity(density: LibraryDensity) { persistScope.launch { runCatching { repository.setLibraryDensity(density) } } }
    fun setUseGridView(grid: Boolean) {
        _viewModeOverrides.update { it.copy(songsUseGrid = grid) }
        persistScope.launch { runCatching { repository.setUseGridView(grid) } }
    }
    fun toggleUseGridView() = setUseGridView(!prefs.value.useGridView)

    fun setAlbumsUseGridView(grid: Boolean) {
        _viewModeOverrides.update { it.copy(albumsUseGrid = grid) }
        persistScope.launch { runCatching { repository.setAlbumsUseGridView(grid) } }
    }
    fun toggleAlbumsUseGridView() = setAlbumsUseGridView(!prefs.value.albumsUseGridView)

    fun setArtistsUseGridView(grid: Boolean) {
        _viewModeOverrides.update { it.copy(artistsUseGrid = grid) }
        persistScope.launch { runCatching { repository.setArtistsUseGridView(grid) } }
    }
    fun toggleArtistsUseGridView() = setArtistsUseGridView(!prefs.value.artistsUseGridView)
    fun setUserName(name: String) { persistScope.launch { runCatching { repository.setUserName(name) } } }
    fun setUserAvatar(uri: Uri) { persistScope.launch { runCatching { repository.persistUserAvatar(uri) } } }
    fun clearUserAvatar() { persistScope.launch { runCatching { repository.clearUserAvatar() } } }
    fun setTopArtistsCustom(names: List<String>) { persistScope.launch { runCatching { repository.setTopArtistsCustom(names) } } }
    fun setTopAlbumsCustom(names: List<String>) { persistScope.launch { runCatching { repository.setTopAlbumsCustom(names) } } }
    fun setVideoSeekSeconds(seconds: Int) { persistScope.launch { runCatching { repository.setVideoSeekSeconds(seconds) } } }
    fun pickCustomThemeBg(uri: Uri) { persistScope.launch { runCatching { repository.persistCustomThemeBg(uri) } } }
    fun saveCustomThemeBgConfig(uri: Uri?, existingUri: String?, opacity: Float, style: CustomBgStyle) {
        persistScope.launch {
            runCatching {
                val targetUri = if (uri != null) {
                    repository.copyThemeBgToCache(uri)
                } else {
                    existingUri
                }
                repository.setCustomBgConfig(targetUri, opacity, style)
            }
        }
    }
    fun clearCustomThemeBg() {
        persistScope.launch {
            runCatching {
                repository.setCustomBgConfig(null, prefs.value.customBgOpacity, prefs.value.customBgStyle)
            }
        }
    }
    fun setGlowIntensity(intensity: Float) {
        glowSaveJob?.cancel()
        glowSaveJob = persistScope.launch {
            delay(180L)
            runCatching { repository.setGlowIntensity(intensity) }
        }
    }
    fun setStopOnTaskRemove(enabled: Boolean) { persistScope.launch { runCatching { repository.setStopOnTaskRemove(enabled) } } }
    fun setHiResFloatOutput(enabled: Boolean) { persistScope.launch { runCatching { repository.setHiResFloatOutput(enabled) } } }
    fun setNotificationStyleMode(mode: NotificationStyleMode) {
        PlaybackEngineBridge.notificationStyleMode = mode
        PlaybackEngineBridge.requestNotificationRefresh()
        persistScope.launch { runCatching { repository.setNotificationStyleMode(mode) } }
    }
    fun setVisualizerEnabled(enabled: Boolean) { persistScope.launch { runCatching { repository.setVisualizerEnabled(enabled) } } }

    fun requiredAudioPermission(): String = repository.scanner.requiredAudioPermission()
    fun requiredVideoPermission(): String = repository.scanner.requiredVideoPermission()
    fun requiredVideoPermissions(): Array<String> = repository.scanner.requiredVideoPermissions()
    fun currentVideoPermissionState(): com.example.data.source.VideoPermissionState =
        repository.scanner.getVideoPermissionState()

    override fun onCleared() {
        mediaController?.let { persistCurrentTrackProgress(it, force = true) }
        playJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}

/**
 * Instant optimistic overlay for Library List/Grid switches so rapid taps and
 * in-flight DataStore emissions can never snap a tab back to its previous layout.
 */
data class ViewModeOverrides(
    val songsUseGrid: Boolean? = null,
    val albumsUseGrid: Boolean? = null,
    val artistsUseGrid: Boolean? = null
) {
    fun applyTo(base: AppPrefsState): AppPrefsState = base.copy(
        useGridView = songsUseGrid ?: base.useGridView,
        albumsUseGridView = albumsUseGrid ?: base.albumsUseGridView,
        artistsUseGridView = artistsUseGrid ?: base.artistsUseGridView
    )
}
