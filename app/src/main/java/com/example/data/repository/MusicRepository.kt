package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.local.FavoriteEntity
import com.example.data.local.HiddenTrackEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.LyricsEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SavedVideoEntity
import com.example.data.local.TrackTagOverrideEntity
import com.example.data.local.UserPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.CustomBgStyle
import com.example.data.model.EqualizerState
import com.example.data.model.GroupSortOption
import com.example.data.model.LibraryDensity
import com.example.data.model.LibraryTab
import com.example.data.model.PlaylistSummary
import com.example.data.model.RepeatModeState
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.model.VideoItem
import com.example.data.source.DemoTrackCatalog
import com.example.data.source.MediaStoreAudioScanner
import com.example.data.source.VideoFolderScanner
import com.example.data.source.VideoPermissionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class MusicRepository(
    context: Context,
    private val dao: MusicDao,
    val preferences: UserPreferences,
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val appContext = context.applicationContext
    val scanner = MediaStoreAudioScanner(appContext)
    val lyricsResolver = LyricsResolver(appContext)
    val lyricsIndexStore = com.example.data.local.LyricsIndexStore(appContext)
    private val libraryCache = com.example.data.local.LocalLibraryCache(appContext)

    private val demoTracks: List<Track> = DemoTrackCatalog.buildTracks(appContext)
    private val demoVideos: List<VideoItem> = DemoTrackCatalog.buildDemoVideos(appContext)
    companion object {
        const val HIDDEN_VIDEO_PREFIX = "video::"
    }

    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _localVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    @Volatile private var lastTracksFingerprint: Long = Long.MIN_VALUE
    @Volatile private var lastVideosFingerprint: Long = Long.MIN_VALUE
    @Volatile private var cacheLoaded: Boolean = false
    private val _hasAudioPermission = MutableStateFlow(scanner.hasAudioPermission())
    private val _videoPermissionState = MutableStateFlow(scanner.getVideoPermissionState())
    private val _hasVideoPermission = MutableStateFlow(_videoPermissionState.value != VideoPermissionState.NONE)
    private val _videoFolderById = MutableStateFlow<Map<String, String>>(emptyMap())

    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()
    val videoPermissionState: StateFlow<VideoPermissionState> = _videoPermissionState.asStateFlow()
    val hasVideoPermission: StateFlow<Boolean> = _hasVideoPermission.asStateFlow()
    val videoFolderById: StateFlow<Map<String, String>> = _videoFolderById.asStateFlow()

    private val cacheLoadJob: Job
    private val refreshMutex = Mutex()

    init {
        // Hydrate cached local index immediately on IO so Home Screen shows songs/artists/albums
        // without waiting for MediaStore scanning on subsequent launches.
        cacheLoadJob = appScope.launch(Dispatchers.IO) {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val cachedTracks = if (scanner.hasAudioPermission()) libraryCache.loadTracks() else emptyList()
            if (cachedTracks.isNotEmpty()) {
                lastTracksFingerprint = com.example.data.local.LocalLibraryCache.fingerprintTracks(cachedTracks)
                _localTracks.value = cachedTracks
            }
            val cachedVideos = if (scanner.hasVideoPermission()) libraryCache.loadVideos() else null
            if (cachedVideos != null && cachedVideos.videos.isNotEmpty()) {
                lastVideosFingerprint = com.example.data.local.LocalLibraryCache.fingerprintVideos(cachedVideos.videos)
                _localVideos.value = cachedVideos.videos
                _videoFolderById.value = cachedVideos.folderByVideoId
            }
            cacheLoaded = true
            com.example.util.StartupProfiler.recordDuration(
                "local_cache_load",
                android.os.SystemClock.elapsedRealtime() - t0,
                "tracks=${cachedTracks.size} videos=${cachedVideos?.videos?.size ?: 0}"
            )
            if (cachedTracks.isNotEmpty()) {
                com.example.util.StartupProfiler.markOnce("home_cache_ready", "tracks=${cachedTracks.size}")
            }
        }
    }

    private val _trashedItems = MutableStateFlow(com.example.data.local.TrashBinStore.loadAll(appContext))
    val trashedItems: StateFlow<List<com.example.data.local.TrashedMediaItem>> = _trashedItems.asStateFlow()

    private val trashedIds: Flow<Set<String>> = _trashedItems.map { list ->
        list.map { it.id }.toSet()
    }

    private val mergedUnfilteredTracks: Flow<List<Track>> = combine(
        _localTracks,
        dao.observeTagOverrides()
    ) { local, overrides ->
        val overrideMap = overrides.associateBy { it.trackId }
        (local + demoTracks).map { track ->
            val ov = overrideMap[track.id] ?: return@map track
            track.copy(
                title = ov.title?.takeIf { it.isNotBlank() } ?: track.title,
                titleBn = ov.title?.takeIf { it.isNotBlank() } ?: track.titleBn,
                artist = ov.artist?.takeIf { it.isNotBlank() } ?: track.artist,
                artistBn = ov.artist?.takeIf { it.isNotBlank() } ?: track.artistBn,
                album = ov.album?.takeIf { it.isNotBlank() } ?: track.album,
                albumArtist = ov.albumArtist?.takeIf { it.isNotBlank() } ?: track.albumArtist,
                genre = ov.genre?.takeIf { it.isNotBlank() } ?: track.genre,
                artworkUri = ov.coverUri ?: track.artworkUri,
                artworkRes = if (ov.coverUri != null) null else track.artworkRes
            )
        }
    }.flowOn(Dispatchers.Default)

    private val rawHiddenIds: Flow<Set<String>> = dao.observeHiddenTrackIds().map { it.toSet() }

    val hiddenTrackIds: Flow<Set<String>> = rawHiddenIds.map { ids ->
        ids.filterNot { it.startsWith(HIDDEN_VIDEO_PREFIX) }.toSet()
    }

    val hiddenVideoIds: Flow<Set<String>> = rawHiddenIds.map { ids ->
        ids.filter { it.startsWith(HIDDEN_VIDEO_PREFIX) }
            .map { it.removePrefix(HIDDEN_VIDEO_PREFIX) }
            .toSet()
    }

    val unfilteredVisibleTracks: Flow<List<Track>> = combine(
        mergedUnfilteredTracks,
        hiddenTrackIds,
        trashedIds
    ) { tracks, hidden, trashed ->
        if (hidden.isEmpty() && trashed.isEmpty()) tracks
        else tracks.filterNot { it.id in hidden || it.id in trashed }
    }.flowOn(Dispatchers.Default)

    val allTracks: Flow<List<Track>> = combine(
        unfilteredVisibleTracks,
        preferences.prefsFlow.map { it.minAudioDurationSec to it.excludedAudioFolders }.distinctUntilChanged()
    ) { tracks, filterPair ->
        com.example.data.model.LibraryFilterHelper.filterTracks(
            tracks = tracks,
            minDurationSec = filterPair.first,
            excludedFolders = filterPair.second
        )
    }.flowOn(Dispatchers.Default)

    val hiddenTracks: Flow<List<Track>> = combine(
        mergedUnfilteredTracks,
        hiddenTrackIds
    ) { tracks, hidden ->
        tracks.filter { it.id in hidden }
    }.flowOn(Dispatchers.Default)

    private val mergedUnfilteredVideos: Flow<List<VideoItem>> = combine(
        _localVideos,
        dao.observeSavedVideos()
    ) { local, saved ->
        val savedItems = saved.map { entity ->
            VideoItem(
                id = entity.id,
                title = entity.title,
                uri = entity.uri,
                durationMs = entity.durationMs,
                formatLabel = entity.formatLabel,
                resolutionLabel = "HD",
                thumbnailRes = null,
                isDemo = false,
                addedAt = entity.addedAt
            )
        }
        val combined = local + savedItems + demoVideos
        combined.distinctBy { it.uri }
    }.flowOn(Dispatchers.Default)

    val allVideos: Flow<List<VideoItem>> = combine(
        mergedUnfilteredVideos,
        hiddenVideoIds,
        trashedIds
    ) { videos, hidden, trashed ->
        if (hidden.isEmpty() && trashed.isEmpty()) videos
        else videos.filterNot { it.id in hidden || it.id in trashed }
    }.flowOn(Dispatchers.Default)

    val hiddenVideos: Flow<List<VideoItem>> = combine(
        mergedUnfilteredVideos,
        hiddenVideoIds
    ) { videos, hidden ->
        videos.filter { it.id in hidden }
    }.flowOn(Dispatchers.Default)

    val favoriteIds: Flow<Set<String>> = dao.observeFavoriteIds().map { it.toSet() }

    val historyEntries: Flow<List<HistoryEntity>> = dao.observeHistory()

    val historyIds: Flow<List<String>> = historyEntries.map { rows -> rows.map { it.trackId } }

    val mostPlayedIds: Flow<List<String>> = historyEntries.map { rows ->
        rows.sortedByDescending { it.playCount }.map { it.trackId }
    }

    val playCountMap: Flow<Map<String, Int>> = historyEntries.map { rows ->
        rows.associate { it.trackId to it.playCount }
    }

    val trackIdsWithCustomLyrics: Flow<Set<String>> = dao.observeTrackIdsWithCustomLyrics().map { it.toSet() }

    val playlists: Flow<List<PlaylistSummary>> = combine(
        dao.observePlaylists(),
        allTracks
    ) { rawPlaylists, tracks ->
        val trackMap = tracks.associateBy { it.id }
        rawPlaylists.map { item ->
            val orderedIds = item.trackRefs
                .sortedBy { it.position }
                .map { it.trackId }
            val coverTrack = orderedIds.firstNotNullOfOrNull { trackMap[it] }
            PlaylistSummary(
                id = item.playlist.id,
                name = item.playlist.name,
                createdAt = item.playlist.createdAt,
                trackIds = orderedIds,
                coverUri = coverTrack?.artworkUri,
                coverRes = coverTrack?.artworkRes
            )
        }
    }.flowOn(Dispatchers.Default)

    suspend fun refreshLocalAudio() {
        // Let the fast local cache finish hydrating before hitting MediaStore IPC (zero cold-start contention)
        cacheLoadJob.join()
        // Single-flight guard: skip duplicate concurrent full scans from startup/resume/permission callbacks
        if (!refreshMutex.tryLock()) return
        try {
            coroutineScope {
                val granted = scanner.hasAudioPermission()
                val videoPermState = scanner.getVideoPermissionState()
                val videoGranted = videoPermState != VideoPermissionState.NONE
                _hasAudioPermission.value = granted
                _videoPermissionState.value = videoPermState
                _hasVideoPermission.value = videoGranted

                val audioJob = async(Dispatchers.IO) {
                    if (granted) {
                val t0 = android.os.SystemClock.elapsedRealtime()
                val hadTracks = _localTracks.value.isNotEmpty()
                val scanned = scanner.scanDeviceAudio(
                    firstBatchSize = 24,
                    onFirstBatch = if (!hadTracks) {
                        { batch ->
                            if (_localTracks.value.isEmpty()) {
                                _localTracks.value = batch
                                com.example.util.StartupProfiler.markOnce(
                                    "home_first_incremental_batch",
                                    "tracks=${batch.size}"
                                )
                            }
                        }
                    } else null
                )
                val fp = com.example.data.local.LocalLibraryCache.fingerprintTracks(scanned)
                val changed = fp != lastTracksFingerprint
                if (changed) {
                    lastTracksFingerprint = fp
                    _localTracks.value = scanned
                    libraryCache.saveTracks(scanned)
                    lyricsResolver.clearAllCaches()
                }
                com.example.util.StartupProfiler.recordDuration(
                    "mediastore_audio_scan",
                    android.os.SystemClock.elapsedRealtime() - t0,
                    "tracks=${scanned.size} changed=$changed"
                )
            } else {
                lastTracksFingerprint = Long.MIN_VALUE
                _localTracks.value = emptyList()
            }
        }

        val videoJob = async(Dispatchers.IO) {
            if (videoGranted) {
                val t0 = android.os.SystemClock.elapsedRealtime()
                val scanResult = scanner.scanDeviceVideosWithFolders()
                val fp = com.example.data.local.LocalLibraryCache.fingerprintVideos(scanResult.videos)
                val changed = fp != lastVideosFingerprint
                if (changed) {
                    lastVideosFingerprint = fp
                    _localVideos.value = scanResult.videos
                    _videoFolderById.value = scanResult.folderByVideoId
                    libraryCache.saveVideos(scanResult.videos, scanResult.folderByVideoId)
                }
                com.example.util.StartupProfiler.recordDuration(
                    "mediastore_video_scan",
                    android.os.SystemClock.elapsedRealtime() - t0,
                    "videos=${scanResult.videos.size} changed=$changed"
                )
            } else {
                lastVideosFingerprint = Long.MIN_VALUE
                _localVideos.value = emptyList()
                _videoFolderById.value = emptyMap()
            }
        }

                audioJob.await()
                videoJob.await()
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    suspend fun toggleFavorite(trackId: String) {
        if (dao.isFavorite(trackId)) {
            dao.removeFavorite(trackId)
        } else {
            dao.addFavorite(FavoriteEntity(trackId = trackId))
        }
    }

    suspend fun setFavorite(trackId: String, favorite: Boolean) {
        if (favorite) dao.addFavorite(FavoriteEntity(trackId = trackId))
        else dao.removeFavorite(trackId)
    }

    suspend fun hideTrack(trackId: String) {
        dao.hideTrack(HiddenTrackEntity(trackId = trackId))
    }

    suspend fun unhideTrack(trackId: String) {
        dao.unhideTrack(trackId)
    }

    suspend fun hideVideo(videoId: String) {
        dao.hideTrack(HiddenTrackEntity(trackId = "$HIDDEN_VIDEO_PREFIX$videoId"))
    }

    suspend fun unhideVideo(videoId: String) {
        dao.unhideTrack("$HIDDEN_VIDEO_PREFIX$videoId")
    }

    suspend fun unhideAllTracks() {
        dao.clearAllHidden()
    }

    suspend fun recordPlay(trackId: String) {
        val existing = dao.getHistory(trackId)
        dao.upsertHistory(
            HistoryEntity(
                trackId = trackId,
                lastPlayedAt = System.currentTimeMillis(),
                playCount = (existing?.playCount ?: 0) + 1
            )
        )
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        return dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            dao.renamePlaylist(playlistId, clean)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.clearPlaylistTracks(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        val pos = dao.nextPlaylistPosition(playlistId)
        dao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = trackId,
                position = pos
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    fun observeTrackLyrics(trackId: String): Flow<String?> = dao.observeLyrics(trackId)

    suspend fun saveCustomLyrics(trackId: String, lrcContent: String) {
        dao.saveLyrics(LyricsEntity(trackId = trackId, lrcContent = lrcContent.trim()))
        lyricsResolver.invalidateTrack(trackId)
    }

    suspend fun resolveLyricsLocalFirst(track: Track, customLrc: String?) =
        lyricsResolver.resolveLocalFirst(track, customLrc)

    suspend fun tryFetchOnlineLyrics(track: Track) =
        lyricsResolver.tryFetchOnlineIfMissing(track)

    suspend fun searchLyricsOnline(query: String, targetTrack: Track) =
        lyricsResolver.searchOnlineManual(query, targetTrack)

    fun cacheManualOnlineLyrics(trackId: String, content: String, isSynchronized: Boolean) =
        lyricsResolver.cacheManualOnlineSelection(trackId, content, isSynchronized)

    fun isNetworkAvailable(): Boolean = lyricsResolver.isNetworkAvailable()

    fun getCachedOnlineLyricsTrackIds(): Set<String> = lyricsResolver.getCachedOnlineFoundTrackIds()

    fun getCachedLocalLyricsTrackIds(): Set<String> = lyricsIndexStore.getAllHitTrackIds()

    suspend fun hasLocalEmbeddedOrSidecarLyrics(track: Track): Boolean =
        lyricsResolver.hasLocalEmbeddedOrSidecarLyrics(track)

    fun markLocalLyricsPresence(track: Track, hasLyrics: Boolean) {
        val sig = com.example.data.local.LyricsIndexStore.resolveTrackSignature(track)
        lyricsIndexStore.putSingle(track.id, sig, hasLyrics)
    }

    fun clearLocalLyricsMissCache() {
        lyricsResolver.clearAllCaches()
        lyricsIndexStore.clearMisses()
    }

    suspend fun saveBatchTagOverrides(
        tracks: List<Track>,
        title: String?,
        artist: String?,
        album: String?,
        albumArtist: String?,
        genre: String?,
        pickedCoverUri: Uri?
    ) = withContext(Dispatchers.IO) {
        val savedCoverUriString: String? = pickedCoverUri?.let { uri ->
            runCatching {
                val coversDir = File(appContext.filesDir, "custom_covers").apply { mkdirs() }
                val outFile = File(coversDir, "cover_${UUID.randomUUID()}.jpg")
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                Uri.fromFile(outFile).toString()
            }.getOrNull()
        }

        val isSingle = tracks.size == 1
        tracks.forEach { track ->
            val existing = dao.getTagOverride(track.id)
            val newTitle = if (isSingle) title?.trim()?.takeIf { it.isNotEmpty() } else existing?.title
            val newArtist = artist?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.artist
            val newAlbum = album?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.album
            val newAlbumArtist = albumArtist?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.albumArtist
            val newGenre = genre?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.genre
            val newCover = savedCoverUriString ?: existing?.coverUri

            dao.upsertTagOverride(
                TrackTagOverrideEntity(
                    trackId = track.id,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    albumArtist = newAlbumArtist,
                    genre = newGenre,
                    coverUri = newCover
                )
            )

            if (!track.isDemo && track.uri.startsWith("content://")) {
                runCatching {
                    val values = ContentValues().apply {
                        if (isSingle && !newTitle.isNullOrBlank()) put(MediaStore.Audio.Media.TITLE, newTitle)
                        if (!newArtist.isNullOrBlank()) put(MediaStore.Audio.Media.ARTIST, newArtist)
                        if (!newAlbum.isNullOrBlank()) put(MediaStore.Audio.Media.ALBUM, newAlbum)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !newAlbumArtist.isNullOrBlank()) {
                            put(MediaStore.Audio.Media.ALBUM_ARTIST, newAlbumArtist)
                        }
                    }
                    if (values.size() > 0) {
                        appContext.contentResolver.update(Uri.parse(track.uri), values, null, null)
                    }
                }
            }
        }
    }

    suspend fun copyThemeBgToCache(pickedUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.filesDir, "theme_bg").apply { mkdirs() }
            val outFile = File(dir, "custom_bg_${System.currentTimeMillis()}.jpg")
            appContext.contentResolver.openInputStream(pickedUri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(outFile).toString()
        }.getOrNull()
    }

    suspend fun persistCustomThemeBg(pickedUri: Uri): String? = withContext(Dispatchers.IO) {
        copyThemeBgToCache(pickedUri)?.also { uriStr ->
            preferences.setCustomBgUri(uriStr)
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "SurWave")
        root.put("version", 3)
        root.put("exportedAt", System.currentTimeMillis())

        val favArr = JSONArray()
        dao.getAllFavoriteIds().forEach { favArr.put(it) }
        root.put("favorites", favArr)

        val hiddenArr = JSONArray()
        dao.getAllHiddenTrackIds().forEach { hiddenArr.put(it) }
        root.put("hidden", hiddenArr)

        val playlistsArr = JSONArray()
        dao.getAllPlaylistsOnce().forEach { pw ->
            val obj = JSONObject()
            obj.put("name", pw.playlist.name)
            val ids = JSONArray()
            pw.trackRefs.sortedBy { it.position }.forEach { ids.put(it.trackId) }
            obj.put("tracks", ids)
            playlistsArr.put(obj)
        }
        root.put("playlists", playlistsArr)

        val lyricsArr = JSONArray()
        dao.getAllLyricsOnce().forEach { lrc ->
            lyricsArr.put(JSONObject().apply {
                put("trackId", lrc.trackId)
                put("lrc", lrc.lrcContent)
            })
        }
        root.put("lyrics", lyricsArr)
        root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            root.optJSONArray("favorites")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) dao.addFavorite(FavoriteEntity(trackId = id))
                }
            }
            root.optJSONArray("hidden")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) dao.hideTrack(HiddenTrackEntity(trackId = id))
                }
            }
            root.optJSONArray("playlists")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    val pid = dao.insertPlaylist(PlaylistEntity(name = name))
                    val tracks = obj.optJSONArray("tracks") ?: continue
                    for (j in 0 until tracks.length()) {
                        val tid = tracks.optString(j)
                        if (tid.isNotBlank()) {
                            dao.insertPlaylistTrack(PlaylistTrackEntity(pid, tid, j))
                        }
                    }
                }
            }
            root.optJSONArray("lyrics")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tid = obj.optString("trackId")
                    val lrc = obj.optString("lrc")
                    if (tid.isNotBlank() && lrc.isNotBlank()) {
                        dao.saveLyrics(LyricsEntity(tid, lrc))
                        lyricsResolver.invalidateTrack(tid)
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importVideo(uri: Uri, title: String, formatLabel: String, durationMs: Long) {
        val uriStr = uri.toString()
        val existing = dao.getAllSavedVideoUris()
        if (uriStr in existing) return
        dao.insertSavedVideo(
            SavedVideoEntity(
                id = "vid_${UUID.randomUUID()}",
                title = title.ifBlank { "Video" },
                uri = uriStr,
                durationMs = durationMs,
                formatLabel = formatLabel.uppercase().ifBlank { "MP4" }
            )
        )
    }

    suspend fun importVideoUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext 0
        val existing = dao.getAllSavedVideoUris().toMutableSet()
        var added = 0
        for (uri in uris) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            if (uriStr in existing) continue
            val meta = VideoFolderScanner.extractMetadataAsync(appContext, uri)
            dao.insertSavedVideo(
                SavedVideoEntity(
                    id = "vid_${UUID.randomUUID()}",
                    title = meta.title.ifBlank { "Video" },
                    uri = uriStr,
                    durationMs = meta.durationMs,
                    formatLabel = meta.formatLabel.uppercase().ifBlank { "MP4" }
                )
            )
            existing.add(uriStr)
            added++
        }
        added
    }

    suspend fun scanVideoFolder(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        preferences.addSavedVideoFolderUri(treeUri.toString())
        val scanned = VideoFolderScanner.scanTreeUri(appContext, treeUri)
        if (scanned.isEmpty()) return@withContext 0
        val existing = dao.getAllSavedVideoUris().toMutableSet()
        var added = 0
        for (item in scanned) {
            val uriStr = item.uri.toString()
            if (uriStr in existing) continue
            dao.insertSavedVideo(
                SavedVideoEntity(
                    id = "vid_${UUID.randomUUID()}",
                    title = item.title.ifBlank { "Video" },
                    uri = uriStr,
                    durationMs = item.durationMs,
                    formatLabel = item.formatLabel.uppercase().ifBlank { "MP4" }
                )
            )
            existing.add(uriStr)
            added++
        }
        added
    }

    suspend fun rescanSavedVideoFolders(): Int = withContext(Dispatchers.IO) {
        val folderUris = runCatching { preferences.prefsFlow.first().savedVideoFolderUris }
            .getOrDefault(emptyList())
        if (folderUris.isEmpty()) return@withContext 0
        val existing = dao.getAllSavedVideoUris().toMutableSet()
        var added = 0
        for (uriStr in folderUris) {
            val treeUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: continue
            val scanned = VideoFolderScanner.scanTreeUri(appContext, treeUri)
            for (item in scanned) {
                val itemUri = item.uri.toString()
                if (itemUri in existing) continue
                dao.insertSavedVideo(
                    SavedVideoEntity(
                        id = "vid_${UUID.randomUUID()}",
                        title = item.title.ifBlank { "Video" },
                        uri = itemUri,
                        durationMs = item.durationMs,
                        formatLabel = item.formatLabel.uppercase().ifBlank { "MP4" }
                    )
                )
                existing.add(itemUri)
                added++
            }
        }
        added
    }

    suspend fun deleteImportedVideo(id: String) {
        dao.deleteSavedVideo(id)
        _localVideos.value = _localVideos.value.filterNot { it.id == id }
        _videoFolderById.value = _videoFolderById.value - id
    }

    suspend fun removeDeletedTrack(id: String) {
        _localTracks.value = _localTracks.value.filterNot { it.id == id }
        runCatching { dao.removeFavorite(id) }
        runCatching { dao.unhideTrack(id) }
    }

    suspend fun recordTrashedItems(items: List<com.example.data.local.TrashedMediaItem>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val updated = com.example.data.local.TrashBinStore.addItems(appContext, items)
        _trashedItems.value = updated
        val ids = items.map { it.id }.toSet()
        _localTracks.value = _localTracks.value.filterNot { it.id in ids }
        _localVideos.value = _localVideos.value.filterNot { it.id in ids }
        _videoFolderById.value = _videoFolderById.value - ids
    }

    suspend fun removeTrashedEntries(ids: Set<String>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val updated = com.example.data.local.TrashBinStore.removeByIds(appContext, ids)
        _trashedItems.value = updated
        ids.forEach { id ->
            runCatching { dao.deleteSavedVideo(id) }
            runCatching { dao.removeFavorite(id) }
            runCatching { dao.unhideTrack(id) }
        }
    }

    suspend fun restoreTrashedEntries(ids: Set<String>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val updated = com.example.data.local.TrashBinStore.removeByIds(appContext, ids)
        _trashedItems.value = updated
        // Refresh local MediaStore scan so restored system-trashed files immediately reappear
        refreshLocalAudio()
    }

    suspend fun purgeExpiredTrash() = withContext(Dispatchers.IO) {
        val current = com.example.data.local.TrashBinStore.loadAll(appContext)
        val (active, expired) = com.example.data.local.TrashBinStore.partitionExpired(current)
        if (expired.isNotEmpty()) {
            expired.forEach { item ->
                if (!item.isSystemTrashed) {
                    com.example.data.util.MediaDeleteHelper.trySilentDelete(appContext, item.uri)
                }
                runCatching { dao.deleteSavedVideo(item.id) }
            }
            com.example.data.local.TrashBinStore.saveAll(appContext, active)
            _trashedItems.value = active
        }
    }

    suspend fun persistUserAvatar(pickedUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.filesDir, "profile").apply { mkdirs() }
            val outFile = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            appContext.contentResolver.openInputStream(pickedUri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(outFile).toString().also { uriStr ->
                preferences.setUserAvatarUri(uriStr)
            }
        }.getOrNull()
    }

    suspend fun clearUserAvatar() = preferences.setUserAvatarUri(null)
    suspend fun setTopArtistsCustom(names: List<String>) = preferences.setTopArtistsCustom(names)
    suspend fun setTopAlbumsCustom(names: List<String>) = preferences.setTopAlbumsCustom(names)
    suspend fun setShuffleEnabled(enabled: Boolean) = preferences.setShuffleEnabled(enabled)
    suspend fun setVideoSeekSeconds(seconds: Int) = preferences.setVideoSeekSeconds(seconds)

    suspend fun setLanguage(language: AppLanguage) = preferences.setLanguage(language)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setAccentId(id: String) = preferences.setAccentId(id)
    suspend fun setLibraryDensity(density: LibraryDensity) = preferences.setLibraryDensity(density)
    suspend fun setUseGridView(grid: Boolean) = preferences.setUseGridView(grid)
    suspend fun setAlbumsUseGridView(grid: Boolean) = preferences.setAlbumsUseGridView(grid)
    suspend fun setArtistsUseGridView(grid: Boolean) = preferences.setArtistsUseGridView(grid)
    suspend fun setCustomBgUri(uri: String?) = preferences.setCustomBgUri(uri)
    suspend fun setCustomBgConfig(uri: String?, opacity: Float, style: CustomBgStyle) =
        preferences.setCustomBgConfig(uri, opacity, style)
    suspend fun setUserName(name: String) = preferences.setUserName(name)
    suspend fun setGlowIntensity(intensity: Float) = preferences.setGlowIntensity(intensity)
    suspend fun setStopOnTaskRemove(enabled: Boolean) = preferences.setStopOnTaskRemove(enabled)
    suspend fun setHiResFloatOutput(enabled: Boolean) = preferences.setHiResFloatOutput(enabled)
    suspend fun setNotificationStyleMode(mode: com.example.data.model.NotificationStyleMode) =
        preferences.setNotificationStyleMode(mode)
    suspend fun setVisualizerEnabled(enabled: Boolean) = preferences.setVisualizerEnabled(enabled)
    suspend fun setPlaybackSpeed(speed: Float) = preferences.setPlaybackSpeed(speed)
    suspend fun addPlaytimeMs(deltaMs: Long) = preferences.addPlaytimeMs(deltaMs)
    suspend fun saveEqualizer(state: EqualizerState) = preferences.saveEqualizer(state)
    suspend fun setAutoEqPerDeviceEnabled(enabled: Boolean) = preferences.setAutoEqPerDeviceEnabled(enabled)
    suspend fun saveDeviceEqProfile(
        bucket: com.example.data.model.AudioOutputBucket,
        profile: com.example.data.model.DeviceEqProfile
    ) = preferences.saveDeviceEqProfile(bucket, profile)
    suspend fun setCrossfadeConfig(durationSec: Int, onManualSkip: Boolean) =
        preferences.setCrossfadeConfig(durationSec, onManualSkip)
    suspend fun setAdaptiveAudioBufferEnabled(enabled: Boolean) =
        preferences.setAdaptiveAudioBufferEnabled(enabled)
    suspend fun setSleepTimerShakeToExtend(enabled: Boolean) =
        preferences.setSleepTimerShakeToExtend(enabled)
    suspend fun setLyricsSyncOffsetMs(trackId: String, offsetMs: Long) =
        preferences.setLyricsSyncOffsetMs(trackId, offsetMs)
    suspend fun setStereoBalance(balance: Float) =
        preferences.setStereoBalance(balance)
    suspend fun setMonoAudioEnabled(enabled: Boolean) =
        preferences.setMonoAudioEnabled(enabled)
    suspend fun setSkipSilenceEnabled(enabled: Boolean) =
        preferences.setSkipSilenceEnabled(enabled)
    suspend fun setLoudnessNormEnabled(enabled: Boolean) =
        preferences.setLoudnessNormEnabled(enabled)
    suspend fun setMinAudioDurationSec(seconds: Int) =
        preferences.setMinAudioDurationSec(seconds)
    suspend fun setExcludedAudioFolders(folders: Set<String>) =
        preferences.setExcludedAudioFolders(folders)
    suspend fun addRecentSearch(query: String) = preferences.addRecentSearch(query)
    suspend fun clearRecentSearches() = preferences.clearRecentSearches()
    suspend fun dismissPermissionBanner() = preferences.dismissPermissionBanner()
    suspend fun setRepeatMode(mode: RepeatModeState) = preferences.setRepeatMode(mode)
    suspend fun setSortOption(option: SortOption) = preferences.setSortOption(option)
    suspend fun setGroupSort(option: GroupSortOption, ascending: Boolean) = preferences.setGroupSort(option, ascending)
    suspend fun setLastLibraryTab(tab: LibraryTab) = preferences.setLastLibraryTab(tab)
    suspend fun setLastPlayedTrack(trackId: String?, positionMs: Long = 0L) =
        preferences.setLastPlayedTrack(trackId, positionMs)
    suspend fun setLastPositionMs(positionMs: Long) = preferences.setLastPositionMs(positionMs)
}
