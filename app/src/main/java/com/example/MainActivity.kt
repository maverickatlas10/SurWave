package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.LibraryTab
import com.example.data.model.MainTab
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.util.LibraryGrouper
import com.example.data.util.RingtoneHelper
import com.example.data.util.RingtoneResult
import com.example.playback.PlaybackEngineBridge
import com.example.ui.LibraryDetail
import com.example.ui.SurWaveViewModel
import com.example.ui.components.AmbientAuraBackground
import com.example.ui.components.LyricsSearchSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MultiSelectBottomBar
import com.example.ui.components.MultiSelectOptionsSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.TagEditorSheet
import com.example.ui.components.TrackOptionsSheet
import com.example.ui.screens.AudioEqualizerSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingOverlay
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepTimerSheet
import com.example.ui.screens.ThemeCustomizerScreen
import com.example.ui.screens.TrashBinSheet
import com.example.ui.screens.VideoPlayerOverlay
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import com.example.ui.theme.SurWaveTheme
import com.example.ui.theme.VioletGlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val expandFromFloatingTick = androidx.compose.runtime.mutableIntStateOf(0)
    private val openEqualizerTick = androidx.compose.runtime.mutableIntStateOf(0)
    private var pendingExternalUri: android.net.Uri? = null
    private var pendingExternalMime: String? = null
    private val externalMediaTick = androidx.compose.runtime.mutableIntStateOf(0)

    private fun captureExternalMediaIntent(incoming: Intent?) {
        if (incoming?.action == Intent.ACTION_VIEW) {
            val uri = incoming.data ?: return
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme == "content" || scheme == "file") {
                pendingExternalUri = uri
                pendingExternalMime = incoming.type
                externalMediaTick.intValue++
            }
        }
    }

    private fun consumeEqualizerIntent(incoming: Intent?) {
        if (incoming == null) return
        val fromAction = incoming.action == com.example.playback.PlaybackEngineBridge.ACTION_OPEN_EQUALIZER
        val fromExtra = incoming.getBooleanExtra(com.example.playback.PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER, false)
        if (fromAction || fromExtra) {
            openEqualizerTick.intValue++
            incoming.removeExtra(com.example.playback.PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER)
            if (fromAction) {
                incoming.action = Intent.ACTION_MAIN
                incoming.data = null
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(com.example.playback.FloatingVideoOverlayService.EXTRA_EXPAND_FROM_FLOATING, false) == true) {
            expandFromFloatingTick.intValue++
        }
        consumeEqualizerIntent(intent)
        captureExternalMediaIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            val viewModel: SurWaveViewModel = viewModel()
            val prefs by viewModel.prefs.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isLight = when (prefs.themeMode) {
                ThemeMode.LIGHT -> true
                ThemeMode.DARK -> false
                ThemeMode.SYSTEM -> !systemDark
            }

            val expandTick by expandFromFloatingTick
            LaunchedEffect(expandTick) {
                if (expandTick > 0) {
                    viewModel.consumeFloatingExpandHandoff()
                }
            }
            val eqTick by openEqualizerTick
            LaunchedEffect(eqTick) {
                if (eqTick > 0) {
                    viewModel.setEqualizerOpen(true)
                }
            }
            val extTick by externalMediaTick
            LaunchedEffect(extTick) {
                if (extTick > 0) {
                    val uri = pendingExternalUri
                    val mime = pendingExternalMime
                    pendingExternalUri = null
                    pendingExternalMime = null
                    if (uri != null) {
                        viewModel.handleExternalMediaUri(uri, mime)
                    }
                }
            }

            LaunchedEffect(isLight) {
                val style = if (isLight) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            SurWaveTheme(
                language = prefs.language,
                themeMode = prefs.themeMode,
                accentId = prefs.accentId
            ) {
                SurWaveRoot(viewModel = viewModel)
                LastCrashDialogIfPresent()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(com.example.playback.FloatingVideoOverlayService.EXTRA_EXPAND_FROM_FLOATING, false)) {
            expandFromFloatingTick.intValue++
        }
        consumeEqualizerIntent(intent)
        captureExternalMediaIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        com.example.playback.VideoPipController.updatePipMode(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && com.example.playback.VideoPipController.isVideoActive) {
            com.example.playback.VideoPipController.enterPipIfSupported(this)
        }
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val activeVideo = com.example.playback.VideoPipController.isVideoActive &&
            !com.example.playback.VideoPipController.isInPipMode.value
        if (activeVideo && (event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP ||
                event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                val dir = if (event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) 1 else -1
                if (com.example.playback.VideoHardwareKeyBridge.dispatchVolumeKey(dir)) {
                    return true
                }
            } else if (event.action == android.view.KeyEvent.ACTION_UP) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun LastCrashDialogIfPresent() {
    val context = LocalContext.current
    var crashReport by remember { mutableStateOf(com.example.util.CrashReporter.readLastCrash(context)) }
    val report = crashReport ?: return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {
            com.example.util.CrashReporter.clearLastCrash(context)
            crashReport = null
        },
        title = { Text("Last Crash Report") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = report,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    runCatching {
                        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("SurWave Crash Report", report))
                    }
                    com.example.util.CrashReporter.clearLastCrash(context)
                    crashReport = null
                }
            ) {
                Text("Copy & Close")
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    com.example.util.CrashReporter.clearLastCrash(context)
                    crashReport = null
                }
            ) {
                Text("Dismiss")
            }
        }
    )
}

@Composable
private fun SurWaveRoot(viewModel: SurWaveViewModel) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val scope = rememberCoroutineScope()

    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedLibraryTab by viewModel.selectedLibraryTab.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val groupSortOption by viewModel.groupSortOption.collectAsStateWithLifecycle()
    val groupSortAscending by viewModel.groupSortAscending.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val libraryDetail by viewModel.libraryDetail.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val hiddenTracks by viewModel.hiddenTracks.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val hiddenVideos by viewModel.hiddenVideos.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val tracksWithLyrics by viewModel.tracksWithLyrics.collectAsStateWithLifecycle()
    val playCountMap by viewModel.playCountMap.collectAsStateWithLifecycle()
    val customLyricsTrackIds by viewModel.lyricsTrackIds.collectAsStateWithLifecycle()
    val preSortedTracks by viewModel.sortedTracks.collectAsStateWithLifecycle()
    val preGroupedAlbums by viewModel.albumGroups.collectAsStateWithLifecycle()
    val preGroupedArtists by viewModel.artistGroups.collectAsStateWithLifecycle()
    val preGroupedFolders by viewModel.folderGroups.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val hasVideoPermission by viewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val videoPermissionState by viewModel.videoPermissionState.collectAsStateWithLifecycle()
    val videoFolderById by viewModel.videoFolderById.collectAsStateWithLifecycle()
    // NOTE: positionMs is intentionally NOT collected here — passed as a StateFlow to prevent whole-UI recompositions!
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val audioFormatInfo by viewModel.audioFormatInfo.collectAsStateWithLifecycle()
    val abRepeat by viewModel.abRepeat.collectAsStateWithLifecycle()
    val lyrics by viewModel.currentTrackLyrics.collectAsStateWithLifecycle()
    val rawLrc by viewModel.currentTrackRawLrc.collectAsStateWithLifecycle()
    val lyricsSource by viewModel.currentLyricsSource.collectAsStateWithLifecycle()
    val isLyricsSynced by viewModel.currentLyricsSynced.collectAsStateWithLifecycle()
    val currentLyricsOffsetMs by viewModel.currentLyricsOffsetMs.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val activeOutputBucket by PlaybackEngineBridge.activeOutputBucket.collectAsStateWithLifecycle()
    val sleepRemainingMs by viewModel.sleepRemainingMs.collectAsStateWithLifecycle()
    val sleepEndOfTrack by viewModel.sleepEndOfTrack.collectAsStateWithLifecycle()
    val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
    val isLandscapeVinylForced by viewModel.isLandscapeVinylForced.collectAsStateWithLifecycle()
    val activeVideo by viewModel.activeVideo.collectAsStateWithLifecycle()
    val videoLaunchPositionMs by viewModel.videoLaunchPositionMs.collectAsStateWithLifecycle()
    val videoLaunchSpeed by viewModel.videoLaunchSpeed.collectAsStateWithLifecycle()
    val videoLaunchLoop by viewModel.videoLaunchLoop.collectAsStateWithLifecycle()
    val videoLaunchAbRepeat by viewModel.videoLaunchAbRepeat.collectAsStateWithLifecycle()
    val isEqualizerOpen by viewModel.isEqualizerOpen.collectAsStateWithLifecycle()
    val isQueueOpen by viewModel.isQueueOpen.collectAsStateWithLifecycle()
    val isSleepTimerOpen by viewModel.isSleepTimerOpen.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val isThemeCustomizerOpen by viewModel.isThemeCustomizerOpen.collectAsStateWithLifecycle()
    val isSearchOpen by viewModel.isSearchOpen.collectAsStateWithLifecycle()
    val tagEditorTracks by viewModel.tagEditorTracks.collectAsStateWithLifecycle()
    val selectedTrackIds by viewModel.selectedTrackIds.collectAsStateWithLifecycle()
    val isMultiSelectMode by viewModel.isMultiSelectMode.collectAsStateWithLifecycle()
    val isRefreshingLibrary by viewModel.isRefreshingLibrary.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val trashedItems by viewModel.trashedItems.collectAsStateWithLifecycle()

    var optionsTarget by remember { mutableStateOf<Pair<Track, Long?>?>(null) }
    var onlineLyricsSearchTarget by remember { mutableStateOf<Track?>(null) }
    var bookmarksTarget by remember { mutableStateOf<Track?>(null) }
    val availableAudioFolders by viewModel.availableAudioFolders.collectAsStateWithLifecycle()
    val hiddenByFilterCount by viewModel.hiddenByFilterCount.collectAsStateWithLifecycle()
    var showMultiOptionsSheet by remember { mutableStateOf(false) }
    var showTrashBinSheet by remember { mutableStateOf(false) }
    var pendingTrashItems by remember { mutableStateOf<List<com.example.data.local.TrashedMediaItem>?>(null) }
    var pendingRestoreItems by remember { mutableStateOf<List<com.example.data.local.TrashedMediaItem>?>(null) }
    var pendingPermDeleteItems by remember { mutableStateOf<List<com.example.data.local.TrashedMediaItem>?>(null) }
    var confirmSoftTrashItems by remember { mutableStateOf<List<com.example.data.local.TrashedMediaItem>?>(null) }
    var confirmPermDeleteItem by remember { mutableStateOf<com.example.data.local.TrashedMediaItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.purgeExpiredTrash()
    }

    val mediaConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val toTrash = pendingTrashItems
        val toRestore = pendingRestoreItems
        val toPermDelete = pendingPermDeleteItems
        pendingTrashItems = null
        pendingRestoreItems = null
        pendingPermDeleteItems = null
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            when {
                !toTrash.isNullOrEmpty() -> {
                    viewModel.onItemsMovedToTrash(toTrash, strings.movedToTrashToast(toTrash.size))
                }
                !toRestore.isNullOrEmpty() -> {
                    viewModel.onItemsRestoredFromTrash(
                        toRestore.map { it.id }.toSet(),
                        strings.restoredFromTrashToast
                    )
                }
                !toPermDelete.isNullOrEmpty() -> {
                    viewModel.onItemsPermanentlyDeleted(
                        toPermDelete.map { it.id }.toSet(),
                        strings.permanentlyDeletedToast
                    )
                }
            }
        }
    }

    fun buildTrashedFromTrack(track: Track, isSystem: Boolean): com.example.data.local.TrashedMediaItem {
        val now = System.currentTimeMillis()
        return com.example.data.local.TrashedMediaItem(
            id = track.id,
            uri = track.uri,
            title = track.title,
            subtitle = track.artist,
            mediaType = com.example.data.local.TrashedMediaType.AUDIO,
            durationMs = track.durationMs,
            formatLabel = track.formatLabel,
            trashedAtMs = now,
            expiresAtMs = now + com.example.data.local.TrashBinStore.RETENTION_MS,
            isSystemTrashed = isSystem
        )
    }

    fun buildTrashedFromVideo(video: com.example.data.model.VideoItem, isSystem: Boolean): com.example.data.local.TrashedMediaItem {
        val now = System.currentTimeMillis()
        return com.example.data.local.TrashedMediaItem(
            id = video.id,
            uri = video.uri,
            title = video.title,
            subtitle = video.resolutionLabel,
            mediaType = com.example.data.local.TrashedMediaType.VIDEO,
            durationMs = video.durationMs,
            formatLabel = video.formatLabel,
            trashedAtMs = now,
            expiresAtMs = now + com.example.data.local.TrashBinStore.RETENTION_MS,
            isSystemTrashed = isSystem
        )
    }

    val performMoveToTrashBatch: (List<com.example.data.local.TrashedMediaItem>) -> Unit = { items ->
        if (items.isNotEmpty()) {
            val uris = items.map { it.uri }
            when (val outcome = com.example.data.util.MediaDeleteHelper.requestMoveToTrashBatch(context, uris)) {
                is com.example.data.util.MediaDeleteOutcome.NeedsUserConsent -> {
                    pendingRestoreItems = null
                    pendingPermDeleteItems = null
                    pendingTrashItems = items.map { it.copy(isSystemTrashed = true) }
                    mediaConsentLauncher.launch(
                        androidx.activity.result.IntentSenderRequest.Builder(outcome.intentSender).build()
                    )
                }
                is com.example.data.util.MediaDeleteOutcome.Deleted -> {
                    viewModel.onItemsMovedToTrash(
                        items.map { it.copy(isSystemTrashed = false) },
                        strings.movedToTrashToast(items.size)
                    )
                }
                is com.example.data.util.MediaDeleteOutcome.Failed -> {
                    viewModel.showMessage(strings.deleteFailedToast)
                }
            }
        }
    }

    val requestMoveTracksToTrash: (List<Track>) -> Unit = { tracks ->
        val eligible = tracks.filterNot { it.isDemo }
        if (eligible.isNotEmpty()) {
            val uris = eligible.map { it.uri }
            val systemTrash = com.example.data.util.MediaDeleteHelper.isSystemTrashSupportedForUris(uris)
            val entries = eligible.map { buildTrashedFromTrack(it, systemTrash) }
            if (systemTrash) {
                performMoveToTrashBatch(entries)
            } else {
                confirmSoftTrashItems = entries
            }
        }
    }

    val requestMoveVideoToTrash: (String) -> Unit = { videoId ->
        val targetVideo = allVideos.firstOrNull { it.id == videoId }
        if (targetVideo != null && !targetVideo.isDemo) {
            val systemTrash = com.example.data.util.MediaDeleteHelper.isSystemTrashSupportedForUris(listOf(targetVideo.uri))
            val entries = listOf(buildTrashedFromVideo(targetVideo, systemTrash))
            if (systemTrash) {
                performMoveToTrashBatch(entries)
            } else {
                confirmSoftTrashItems = entries
            }
        }
    }

    val requestRestoreTrashItems: (List<com.example.data.local.TrashedMediaItem>) -> Unit = { items ->
        if (items.isNotEmpty()) {
            val sysItems = items.filter { it.isSystemTrashed }
            if (sysItems.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                when (val outcome = com.example.data.util.MediaDeleteHelper.requestRestoreFromTrashBatch(context, sysItems.map { it.uri })) {
                    is com.example.data.util.MediaDeleteOutcome.NeedsUserConsent -> {
                        pendingTrashItems = null
                        pendingPermDeleteItems = null
                        pendingRestoreItems = items
                        mediaConsentLauncher.launch(
                            androidx.activity.result.IntentSenderRequest.Builder(outcome.intentSender).build()
                        )
                    }
                    else -> {
                        viewModel.onItemsRestoredFromTrash(
                            items.map { it.id }.toSet(),
                            strings.restoredFromTrashToast
                        )
                    }
                }
            } else {
                viewModel.onItemsRestoredFromTrash(
                    items.map { it.id }.toSet(),
                    strings.restoredFromTrashToast
                )
            }
        }
    }

    val requestPermanentDeleteTrashItems: (List<com.example.data.local.TrashedMediaItem>) -> Unit = { items ->
        if (items.isNotEmpty()) {
            val uris = items.map { it.uri }
            when (val outcome = com.example.data.util.MediaDeleteHelper.requestPermanentDeleteBatch(context, uris)) {
                is com.example.data.util.MediaDeleteOutcome.NeedsUserConsent -> {
                    pendingTrashItems = null
                    pendingRestoreItems = null
                    pendingPermDeleteItems = items
                    mediaConsentLauncher.launch(
                        androidx.activity.result.IntentSenderRequest.Builder(outcome.intentSender).build()
                    )
                }
                is com.example.data.util.MediaDeleteOutcome.Deleted -> {
                    viewModel.onItemsPermanentlyDeleted(
                        items.map { it.id }.toSet(),
                        strings.permanentlyDeletedToast
                    )
                }
                is com.example.data.util.MediaDeleteOutcome.Failed -> {
                    // Remove stale/missing Trash records cleanly
                    viewModel.onItemsPermanentlyDeleted(
                        items.map { it.id }.toSet(),
                        strings.permanentlyDeletedToast
                    )
                }
            }
        }
    }

    BackHandler(enabled = isMultiSelectMode && !isNowPlayingOpen && activeVideo == null && !isThemeCustomizerOpen && !isSearchOpen && !isSettingsOpen) {
        viewModel.clearMultiSelect()
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocalAudio { count -> strings.rescanDone(count) }
    }

    val videoPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.scanVideosAuto { count ->
            if (count > 0) strings.videoScanDone(count) else strings.noNewVideosFound
        }
    }

    val requestAudioScan = {
        val perms = buildList {
            add(viewModel.requiredAudioPermission())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionsLauncher.launch(perms)
    }

    val launchVideoPermissionDialog: () -> Unit = {
        val perms = buildList {
            addAll(viewModel.requiredVideoPermissions())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.distinct().toTypedArray()
        videoPermissionsLauncher.launch(perms)
    }

    val runAutoVideoScan: () -> Unit = {
        val permState = viewModel.currentVideoPermissionState()
        if (permState == com.example.data.source.VideoPermissionState.NONE) {
            launchVideoPermissionDialog()
        } else {
            viewModel.scanVideosAuto { count ->
                if (count > 0) strings.videoScanDone(count) else strings.noNewVideosFound
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(playerState.isPlaying) {
        if (playerState.isPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // JSON Backup & Restore launchers (zero broad storage permissions!)
    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            scope.launch {
                val ok = runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.isSuccess
                if (ok) viewModel.showMessage(strings.backupSuccess)
                else viewModel.showMessage(strings.restoreError)
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val raw = runCatching {
                context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) {
                viewModel.importBackupJson(raw, strings.restoreSuccess, strings.restoreError)
            } else {
                viewModel.showMessage(strings.restoreError)
            }
        }
    }

    val openVideosSection = {
        viewModel.setNowPlayingOpen(false)
        viewModel.selectTab(MainTab.LIBRARY)
        viewModel.closeDetail()
        viewModel.selectLibraryTab(LibraryTab.VIDEOS)
    }

    val openHiddenFilesSection = {
        viewModel.setNowPlayingOpen(false)
        viewModel.selectTab(MainTab.LIBRARY)
        viewModel.selectLibraryTab(LibraryTab.FOLDERS)
        viewModel.openDetail(LibraryDetail.HiddenFiles)
    }

    val handleSetAsRingtone: (Track) -> Unit = { track ->
        when (RingtoneHelper.setTrackAsRingtone(context, track)) {
            is RingtoneResult.Success -> viewModel.showMessage(strings.ringtoneSetSuccess)
            is RingtoneResult.NeedsPermission -> {
                viewModel.showMessage(strings.ringtonePermissionHint)
                runCatching { context.startActivity(RingtoneHelper.openWriteSettingsIntent(context)) }
            }
            is RingtoneResult.Error -> viewModel.showMessage(strings.ringtoneError)
        }
    }

    val handleShareTrack: (Track) -> Unit = { track ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist} [${track.formatLabel}] • SurWave")
        }
        runCatching { context.startActivity(Intent.createChooser(shareIntent, strings.share)) }
    }

    val visibleTracks = remember(
        isMultiSelectMode, selectedTab, selectedLibraryTab, libraryDetail, isSearchOpen, allTracks,
        preSortedTracks, recentlyPlayed, mostPlayed, tracksWithLyrics, hiddenTracks, playlists, favoriteIds, searchQuery
    ) {
        if (!isMultiSelectMode) {
            emptyList()
        } else if (isSearchOpen) {
            LibraryGrouper.filterTracks(allTracks, searchQuery)
        } else when (selectedTab) {
            MainTab.HOME -> {
                if (recentlyPlayed.isNotEmpty()) recentlyPlayed + allTracks.filterNot { r -> recentlyPlayed.any { it.id == r.id } }
                else allTracks
            }
            MainTab.PLAYLISTS -> allTracks
            MainTab.LIBRARY -> when (val detail = libraryDetail) {
                is LibraryDetail.Album -> allTracks.filter { it.album == detail.name }
                is LibraryDetail.Artist -> allTracks.filter { it.artist == detail.name }
                is LibraryDetail.Folder -> allTracks.filter { it.folderPath == detail.path }
                is LibraryDetail.Favorites -> allTracks.filter { it.id in favoriteIds }
                LibraryDetail.RecentlyPlayed -> recentlyPlayed
                LibraryDetail.MostPlayed -> mostPlayed
                LibraryDetail.WithLyrics -> tracksWithLyrics
                LibraryDetail.HiddenFiles -> hiddenTracks
                is LibraryDetail.Playlist -> {
                    val ids = playlists.firstOrNull { it.id == detail.playlistId }?.trackIds?.toSet().orEmpty()
                    allTracks.filter { it.id in ids }
                }
                null -> if (selectedLibraryTab == LibraryTab.SONGS) preSortedTracks else emptyList()
            }
        }
    }

    val primaryGlow = playerState.currentTrack?.let { Color(it.primaryGlowHex) } ?: palette.accent
    val secondaryGlow = playerState.currentTrack?.let { Color(it.secondaryGlowHex) } ?: VioletGlow

    AmbientAuraBackground(
        primaryColor = primaryGlow,
        secondaryColor = secondaryGlow,
        intensity = prefs.glowIntensity,
        customBgUri = prefs.customBgUri,
        customBgOpacity = prefs.customBgOpacity,
        customBgStyle = prefs.customBgStyle
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 600.dp
            val hasMiniPlayer = playerState.currentTrack != null && !isMultiSelectMode
            val bottomContentPadding = when {
                isMultiSelectMode -> 212.dp
                hasMiniPlayer -> 182.dp
                else -> 108.dp
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = palette.background.copy(alpha = 0.88f),
                        contentColor = palette.textPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(24.dp))
                        val navItems = listOf(
                            Triple(MainTab.HOME, strings.navHome, Icons.Rounded.Home to Icons.Outlined.Home),
                            Triple(MainTab.LIBRARY, strings.navLibrary, Icons.Rounded.LibraryMusic to Icons.Outlined.LibraryMusic),
                            Triple(MainTab.PLAYLISTS, strings.navPlaylists, Icons.Rounded.QueueMusic to Icons.Outlined.QueueMusic)
                        )
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = palette.onAccent,
                                    selectedTextColor = palette.textPrimary,
                                    indicatorColor = palette.accent.copy(alpha = 0.90f),
                                    unselectedIconColor = palette.textSecondary,
                                    unselectedTextColor = palette.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180))) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "main_tab_transition"
                    ) { activeTab ->
                        when (activeTab) {
                        MainTab.HOME -> {
                            HomeScreen(
                                tracks = allTracks,
                                recentlyPlayed = recentlyPlayed,
                                mostPlayed = mostPlayed,
                                playCountMap = playCountMap,
                                userName = prefs.userName,
                                userAvatarUri = prefs.userAvatarUri,
                                topArtistsCustom = prefs.topArtistsCustom,
                                topAlbumsCustom = prefs.topAlbumsCustom,
                                hasAudioPermission = hasAudioPermission,
                                permissionBannerDismissed = prefs.permissionBannerDismissed,
                                bottomContentPadding = bottomContentPadding,
                                onSaveUserName = {
                                    viewModel.setUserName(it)
                                    viewModel.showMessage(strings.nameSavedToast)
                                },
                                onPickUserAvatar = { viewModel.setUserAvatar(it) },
                                onClearUserAvatar = { viewModel.clearUserAvatar() },
                                onSaveTopArtistsCustom = { viewModel.setTopArtistsCustom(it) },
                                onSaveTopAlbumsCustom = { viewModel.setTopAlbumsCustom(it) },
                                onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                                onShufflePlay = { viewModel.shufflePlay(it) },
                                onOpenHistory = {
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.openDetail(LibraryDetail.RecentlyPlayed)
                                },
                                onOpenLastAdded = {
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.closeDetail()
                                    viewModel.selectLibraryTab(LibraryTab.SONGS)
                                    viewModel.setSortOption(com.example.data.model.SortOption.RECENT)
                                },
                                onOpenMostPlayed = {
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.openDetail(LibraryDetail.MostPlayed)
                                },
                                onOpenAllArtists = {
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.closeDetail()
                                    viewModel.selectLibraryTab(LibraryTab.ARTISTS)
                                },
                                onOpenAllAlbums = {
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.closeDetail()
                                    viewModel.selectLibraryTab(LibraryTab.ALBUMS)
                                },
                                onOpenArtist = { artistName ->
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.selectLibraryTab(LibraryTab.ARTISTS)
                                    viewModel.openDetail(LibraryDetail.Artist(artistName))
                                },
                                onOpenAlbum = { albumName ->
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.selectLibraryTab(LibraryTab.ALBUMS)
                                    viewModel.openDetail(LibraryDetail.Album(albumName))
                                },
                                onRequestAudioScan = requestAudioScan,
                                onDismissScanBanner = { viewModel.dismissPermissionBanner() }
                            )
                        }

                        MainTab.LIBRARY -> {
                            LibraryScreen(
                                tracks = allTracks,
                                hiddenTracks = hiddenTracks,
                                hiddenVideos = hiddenVideos,
                                recentlyPlayed = recentlyPlayed,
                                mostPlayed = mostPlayed,
                                tracksWithLyrics = tracksWithLyrics,
                                playCountMap = playCountMap,
                                customLyricsTrackIds = customLyricsTrackIds,
                                videos = allVideos,
                                playlists = playlists,
                                favoriteIds = favoriteIds,
                                selectedTrackIds = selectedTrackIds,
                                isMultiSelectMode = isMultiSelectMode,
                                selectedLibraryTab = selectedLibraryTab,
                                sortOption = sortOption,
                                groupSortOption = groupSortOption,
                                groupSortAscending = groupSortAscending,
                                density = prefs.libraryDensity,
                                useGridView = prefs.useGridView,
                                albumsUseGridView = prefs.albumsUseGridView,
                                artistsUseGridView = prefs.artistsUseGridView,
                                libraryDetail = libraryDetail,
                                activeTrackId = playerState.currentTrack?.id,
                                isPlaying = playerState.isPlaying,
                                bottomContentPadding = bottomContentPadding,
                                onSelectLibraryTab = { viewModel.selectLibraryTab(it) },
                                onSetSortOption = { viewModel.setSortOption(it) },
                                onSetGroupSortOption = { viewModel.setGroupSortOption(it) },
                                onToggleGridView = { viewModel.setUseGridView(it) },
                                onToggleAlbumsGridView = { viewModel.setAlbumsUseGridView(it) },
                                onToggleArtistsGridView = { viewModel.setArtistsUseGridView(it) },
                                onOpenDetail = { viewModel.openDetail(it) },
                                onCloseDetail = { viewModel.closeDetail() },
                                onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                                onShufflePlay = { viewModel.shufflePlay(it) },
                                onAddTracksToQueue = { viewModel.addBatchToQueue(it, strings.addedToQueue) },
                                onToggleSelectTrack = { viewModel.toggleTrackSelection(it) },
                                onStartMultiSelect = { viewModel.startMultiSelect(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onOpenTrackOptions = { t, pid -> optionsTarget = t to pid },
                                onUnhideTrack = { viewModel.unhideTrack(it, strings.trackUnhiddenToast) },
                                onHideVideo = { viewModel.hideVideo(it, strings.trackHiddenToast) },
                                onUnhideVideo = { viewModel.unhideVideo(it, strings.trackUnhiddenToast) },
                                onUnhideAll = { viewModel.unhideAllTracks(strings.trackUnhiddenToast) },
                                onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onOpenVideo = { viewModel.openVideo(it) },
                                onImportVideoUris = { uris ->
                                    viewModel.importVideoUris(uris) { added ->
                                        if (added > 0) strings.videosImportedToast(added) else strings.noNewVideosFound
                                    }
                                },
                                onScanVideoFolder = { treeUri ->
                                    viewModel.scanVideoFolder(treeUri) { added ->
                                        if (added > 0) strings.videoScanDone(added) else strings.noNewVideosFound
                                    }
                                },
                                onScanVideosAuto = runAutoVideoScan,
                                videoPermissionState = videoPermissionState,
                                videoFolderById = videoFolderById,
                                onRequestVideoPermissionAndScan = launchVideoPermissionDialog,
                                onDeleteVideo = requestMoveVideoToTrash,
                                onRequestAudioScan = requestAudioScan,
                                preSortedTracks = preSortedTracks,
                                preGroupedAlbums = preGroupedAlbums,
                                preGroupedArtists = preGroupedArtists,
                                preGroupedFolders = preGroupedFolders,
                                isRefreshing = isRefreshingLibrary,
                                onRefreshLibrary = {
                                    if (selectedLibraryTab == LibraryTab.VIDEOS) {
                                        runAutoVideoScan()
                                    } else if (hasAudioPermission) {
                                        viewModel.refreshLocalAudio { count -> strings.rescanDone(count) }
                                    } else {
                                        requestAudioScan()
                                    }
                                },
                                onOpenSearch = { viewModel.setSearchOpen(true) },
                                onOpenSettings = { viewModel.setSettingsOpen(true) }
                            )
                        }

                        MainTab.PLAYLISTS -> {
                            PlaylistsScreen(
                                allTracks = allTracks,
                                playlists = playlists,
                                favoriteIds = favoriteIds,
                                recentlyPlayed = recentlyPlayed,
                                mostPlayed = mostPlayed,
                                tracksWithLyrics = tracksWithLyrics,
                                customLyricsTrackIds = customLyricsTrackIds,
                                density = prefs.libraryDensity,
                                activeTrackId = playerState.currentTrack?.id,
                                isPlaying = playerState.isPlaying,
                                selectedTrackIds = selectedTrackIds,
                                isMultiSelectMode = isMultiSelectMode,
                                bottomContentPadding = bottomContentPadding,
                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onAddTracksToPlaylist = { pid, ids ->
                                    viewModel.addTracksToPlaylist(pid, ids, strings.addSongsDone(ids.size))
                                },
                                onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                                onShufflePlay = { viewModel.shufflePlay(it) },
                                onToggleSelectTrack = { viewModel.toggleTrackSelection(it) },
                                onStartMultiSelect = { viewModel.startMultiSelect(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onOpenTrackOptions = { t, pid -> optionsTarget = t to pid },
                                onOpenSmartCollection = { detail ->
                                    viewModel.selectTab(MainTab.LIBRARY)
                                    viewModel.openDetail(detail)
                                }
                            )
                        }
                    }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Transparent)
                    ) {
                        AnimatedVisibility(
                            visible = isMultiSelectMode,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            MultiSelectBottomBar(
                                selectedCount = selectedTrackIds.size,
                                onOptions = { showMultiOptionsSheet = true },
                                onSelectAll = { viewModel.selectAllVisible(visibleTracks) },
                                onDeselectAll = { viewModel.deselectAllVisible(visibleTracks) },
                                onSelectInBetween = { viewModel.selectInBetween(visibleTracks) },
                                onInvert = { viewModel.invertSelectionVisible(visibleTracks) },
                                onClose = { viewModel.clearMultiSelect() },
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .then(if (isExpanded) Modifier.navigationBarsPadding() else Modifier)
                            )
                        }

                        AnimatedVisibility(
                            visible = playerState.currentTrack != null && !isMultiSelectMode,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            playerState.currentTrack?.let { current ->
                                MiniPlayerBar(
                                    track = current,
                                    queue = if (playerState.queue.isNotEmpty()) playerState.queue else listOf(current),
                                    isPlaying = playerState.isPlaying,
                                    positionMsFlow = viewModel.positionMs,
                                    durationMs = playerState.durationMs,
                                    onOpenNowPlaying = { viewModel.setNowPlayingOpen(true) },
                                    onSelectQueueIndex = { viewModel.seekToQueueIndex(it) },
                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                    onNext = { viewModel.skipNext() },
                                    onStopClose = { viewModel.stopPlayback() },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .then(if (isExpanded) Modifier.navigationBarsPadding() else Modifier)
                                )
                            }
                        }

                        if (!isExpanded) {
                            val navBorder = remember(palette.glassBorderBright, palette.glassBorderFade) {
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(
                                        palette.glassBorderBright,
                                        palette.glassBorderFade,
                                        palette.glassBorderBright.copy(alpha = palette.glassBorderBright.alpha * 0.6f)
                                    )
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(30.dp),
                                color = palette.navBarBg,
                                border = BorderStroke(1.dp, navBorder),
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp
                                ) {
                                    val navItems = listOf(
                                        Triple(MainTab.HOME, strings.navHome, Icons.Rounded.Home to Icons.Outlined.Home),
                                        Triple(MainTab.LIBRARY, strings.navLibrary, Icons.Rounded.LibraryMusic to Icons.Outlined.LibraryMusic),
                                        Triple(MainTab.PLAYLISTS, strings.navPlaylists, Icons.Rounded.QueueMusic to Icons.Outlined.QueueMusic)
                                    )
                                    navItems.forEach { (tab, label, icons) ->
                                        val selected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) icons.first else icons.second,
                                                    contentDescription = label
                                                )
                                            },
                                            label = { Text(label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = palette.onAccent,
                                                selectedTextColor = palette.textPrimary,
                                                indicatorColor = palette.accent.copy(alpha = 0.90f),
                                                unselectedIconColor = palette.textSecondary,
                                                unselectedTextColor = palette.textSecondary
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                bottom = when {
                                    isMultiSelectMode -> 196.dp
                                    hasMiniPlayer -> 156.dp
                                    else -> 92.dp
                                },
                                start = 16.dp,
                                end = 16.dp
                            )
                    )
                }
            }

            // Full-Screen Search Overlay (opened from Library top-right corner)
            AnimatedVisibility(
                visible = isSearchOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SearchScreen(
                    query = searchQuery,
                    recentSearches = prefs.recentSearches,
                    tracks = allTracks,
                    activeTrackId = playerState.currentTrack?.id,
                    isPlaying = playerState.isPlaying,
                    favoriteIds = favoriteIds,
                    selectedTrackIds = selectedTrackIds,
                    isMultiSelectMode = isMultiSelectMode,
                    bottomContentPadding = if (hasMiniPlayer) 112.dp else 32.dp,
                    onQueryChange = { viewModel.updateSearchQuery(it) },
                    onCommitSearch = { viewModel.commitSearch(it) },
                    onClearRecent = { viewModel.clearRecentSearches() },
                    onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                    onToggleSelectTrack = { viewModel.toggleTrackSelection(it) },
                    onStartMultiSelect = { viewModel.startMultiSelect(it) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onOpenTrackOptions = { t -> optionsTarget = t to null },
                    onOpenAlbum = { albumName ->
                        viewModel.setSearchOpen(false)
                        viewModel.selectTab(MainTab.LIBRARY)
                        viewModel.selectLibraryTab(LibraryTab.ALBUMS)
                        viewModel.openDetail(LibraryDetail.Album(albumName))
                    },
                    onOpenFolder = { path, name ->
                        viewModel.setSearchOpen(false)
                        viewModel.selectTab(MainTab.LIBRARY)
                        viewModel.selectLibraryTab(LibraryTab.FOLDERS)
                        viewModel.openDetail(LibraryDetail.Folder(path, name))
                    },
                    videos = allVideos,
                    onOpenVideo = { video ->
                        viewModel.setSearchOpen(false)
                        viewModel.openVideo(video)
                    },
                    onClose = { viewModel.setSearchOpen(false) },
                    density = prefs.libraryDensity,
                    customLyricsTrackIds = customLyricsTrackIds
                )
            }

            // Full-Screen Lark-style Now Playing Overlay
            AnimatedVisibility(
                visible = isNowPlayingOpen && playerState.currentTrack != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                val activeId = playerState.currentTrack?.id
                NowPlayingOverlay(
                    playerState = playerState,
                    positionMsFlow = viewModel.positionMs,
                    audioFormatInfo = audioFormatInfo,
                    lyrics = lyrics,
                    rawLrc = rawLrc,
                    abRepeat = abRepeat,
                    isFavorite = activeId != null && favoriteIds.contains(activeId),
                    visualizerEnabled = prefs.visualizerEnabled,
                    glowIntensity = prefs.glowIntensity,
                    forceLandscapeVinyl = isLandscapeVinylForced,
                    onSetForceLandscapeVinyl = { viewModel.setLandscapeVinylForced(it) },
                    onDismiss = { viewModel.setNowPlayingOpen(false) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onStopPlayback = { viewModel.stopPlayback() },
                    onSkipNext = { viewModel.skipNext() },
                    onSkipPrevious = { viewModel.skipPrevious() },
                    onSelectQueueIndex = { viewModel.seekToQueueIndex(it) },
                    onSeekTo = { viewModel.seekTo(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onCycleRepeat = { viewModel.cycleRepeatMode() },
                    onMarkAbRepeat = { viewModel.markAbRepeatPoint(it) },
                    onSetAbRange = { start, end -> viewModel.setAbRepeatRange(start, end) },
                    onClearAbRepeat = { viewModel.clearAbRepeat() },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onOpenEqualizer = { viewModel.setEqualizerOpen(true) },
                    onOpenQueue = { viewModel.setQueueOpen(true) },
                    onOpenVideos = openVideosSection,
                    onOpenTrackOptions = { t -> optionsTarget = t to null },
                    onSaveLyrics = { trackId, content ->
                        viewModel.saveCustomLyrics(trackId, content, strings.lyricsSaved)
                    },
                    onShowMessage = { viewModel.showMessage(it) },
                    lyricsSource = lyricsSource,
                    isLyricsSynced = isLyricsSynced,
                    onOpenOnlineLyricsSearch = {
                        playerState.currentTrack?.let { onlineLyricsSearchTarget = it }
                    },
                    lyricsOffsetMs = currentLyricsOffsetMs,
                    onAdjustLyricsOffset = { viewModel.adjustCurrentLyricsOffset(it) },
                    onResetLyricsOffset = { viewModel.resetCurrentLyricsOffset() },
                    canCrossfade = playerState.queue.size > 1,
                    onTriggerManualCrossfade = { viewModel.triggerManualCrossfade() }
                )
            }

            // Full-Screen Lark-style Settings Overlay
            AnimatedVisibility(
                visible = isSettingsOpen,
                enter = slideInVertically { it / 6 } + fadeIn(),
                exit = slideOutVertically { it / 6 } + fadeOut()
            ) {
                val localCount = allTracks.count { !it.isDemo }
                val demoCount = allTracks.count { it.isDemo }
                SettingsScreen(
                    language = prefs.language,
                    themeMode = prefs.themeMode,
                    accentId = prefs.accentId,
                    density = prefs.libraryDensity,
                    userName = prefs.userName,
                    userAvatarUri = prefs.userAvatarUri,
                    glowIntensity = prefs.glowIntensity,
                    stopOnTaskRemove = prefs.stopOnTaskRemove,
                    hiResFloatOutput = prefs.hiResFloatOutput,
                    notificationStyleMode = prefs.notificationStyleMode,
                    playbackSpeed = playerState.playbackSpeed,
                    totalPlaytimeMs = prefs.totalPlaytimeMs,
                    sleepRemainingMs = sleepRemainingMs,
                    sleepEndOfTrack = sleepEndOfTrack,
                    hiddenCount = hiddenTracks.size + hiddenVideos.size,
                    trashedCount = trashedItems.size,
                    localCount = localCount,
                    demoCount = demoCount,
                    savedVideoFolderCount = prefs.savedVideoFolderUris.size,
                    onDismiss = { viewModel.setSettingsOpen(false) },
                    onSelectLanguage = { viewModel.setLanguage(it) },
                    onSaveUserName = {
                        viewModel.setUserName(it)
                        viewModel.showMessage(strings.nameSavedToast)
                    },
                    onPickUserAvatar = { viewModel.setUserAvatar(it) },
                    onClearUserAvatar = { viewModel.clearUserAvatar() },
                    onOpenThemeCustomizer = { viewModel.setThemeCustomizerOpen(true) },
                    onOpenSleepTimer = { viewModel.setSleepTimerOpen(true) },
                    onOpenHiddenFiles = openHiddenFilesSection,
                    onOpenTrashBin = {
                        viewModel.purgeExpiredTrash()
                        showTrashBinSheet = true
                    },
                    onExportBackup = { backupExportLauncher.launch("surwave_backup.json") },
                    onImportBackup = { backupImportLauncher.launch(arrayOf("application/json", "text/*")) },
                    onGlowChange = { viewModel.setGlowIntensity(it) },
                    onStopOnCloseChange = { viewModel.setStopOnTaskRemove(it) },
                    onHiResFloatChange = { viewModel.setHiResFloatOutput(it) },
                    onNotificationStyleModeChange = { viewModel.setNotificationStyleMode(it) },
                    onSpeedChange = { viewModel.setPlaybackSpeed(it) },
                    onRescanAudio = {
                        if (hasAudioPermission) {
                            viewModel.refreshLocalAudio { count -> strings.rescanDone(count) }
                        } else {
                            requestAudioScan()
                        }
                    },
                    onScanVideosAuto = runAutoVideoScan,
                    onScanVideoFolder = { treeUri ->
                        viewModel.scanVideoFolder(treeUri) { added ->
                            if (added > 0) strings.videoScanDone(added) else strings.noNewVideosFound
                        }
                    },
                    onImportVideoUris = { uris ->
                        viewModel.importVideoUris(uris) { added ->
                            if (added > 0) strings.videosImportedToast(added) else strings.noNewVideosFound
                        }
                    },
                    onShowMessage = { viewModel.showMessage(it) },
                    previewTrack = playerState.currentTrack ?: allTracks.firstOrNull(),
                    previewIsPlaying = playerState.isPlaying,
                    previewPositionMs = viewModel.positionMs.collectAsStateWithLifecycle().value,
                    previewDurationMs = playerState.durationMs,
                    onPreviewTogglePlayPause = { viewModel.togglePlayPause() },
                    onPreviewPrev = { viewModel.skipPrevious() },
                    onPreviewNext = { viewModel.skipNext() },
                    crossfadeDurationSec = prefs.crossfadeDurationSec,
                    crossfadeOnManualSkip = prefs.crossfadeOnManualSkip,
                    adaptiveAudioBufferEnabled = prefs.adaptiveAudioBufferEnabled,
                    onCrossfadeChange = { durationSec, manualSkip ->
                        viewModel.setCrossfadeConfig(durationSec, manualSkip)
                    },
                    onAdaptiveBufferChange = { viewModel.setAdaptiveAudioBufferEnabled(it) },
                    onTriggerManualCrossfade = { viewModel.triggerManualCrossfade() },
                    minAudioDurationSec = prefs.minAudioDurationSec,
                    excludedAudioFolders = prefs.excludedAudioFolders,
                    availableAudioFolders = availableAudioFolders,
                    hiddenByFilterCount = hiddenByFilterCount,
                    onSelectMinDuration = { viewModel.setMinAudioDurationSec(it) },
                    onToggleExcludedFolder = { viewModel.toggleExcludedAudioFolder(it) }
                )
            }

            // Full-Screen Interactive Theme Customizer
            AnimatedVisibility(
                visible = isThemeCustomizerOpen,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                ThemeCustomizerScreen(
                    themeMode = prefs.themeMode,
                    accentId = prefs.accentId,
                    density = prefs.libraryDensity,
                    useGridView = prefs.useGridView,
                    customBgUri = prefs.customBgUri,
                    customBgOpacity = prefs.customBgOpacity,
                    customBgStyle = prefs.customBgStyle,
                    sampleTracks = allTracks.take(6),
                    onDismiss = { viewModel.setThemeCustomizerOpen(false) },
                    onSelectThemeMode = { viewModel.setThemeMode(it) },
                    onSelectAccent = { viewModel.setAccentId(it) },
                    onSelectDensity = { viewModel.setLibraryDensity(it) },
                    onToggleGridView = { viewModel.setUseGridView(it) },
                    onSaveBackgroundConfig = { uri, existing, opacity, style ->
                        viewModel.saveCustomThemeBgConfig(uri, existing, opacity, style)
                    },
                    onClearBackground = { viewModel.clearCustomThemeBg() }
                )
            }

            // Full-Screen Video Player Overlay
            AnimatedVisibility(
                visible = activeVideo != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                activeVideo?.let { video ->
                    VideoPlayerOverlay(
                        video = video,
                        videoQueue = allVideos,
                        initialPositionMs = videoLaunchPositionMs,
                        initialSpeed = videoLaunchSpeed,
                        initialLoopEnabled = videoLaunchLoop,
                        initialAbRepeat = videoLaunchAbRepeat,
                        seekIntervalSeconds = prefs.videoSeekSeconds,
                        onSelectVideo = { nextVideo -> viewModel.openVideo(nextVideo) },
                        onChangeSeekInterval = { viewModel.setVideoSeekSeconds(it) },
                        onPlayAsAudio = { v, posMs ->
                            viewModel.playVideoAsAudio(v, posMs, strings.switchedToAudioMsg)
                        },
                        onShowMessage = { viewModel.showMessage(it) },
                        onDismiss = { viewModel.closeVideo() }
                    )
                }
            }
        }
    }

    // Bottom Sheets
    if (isEqualizerOpen) {
        AudioEqualizerSheet(
            state = eqState,
            currentTrack = playerState.currentTrack,
            isPlaying = playerState.isPlaying,
            positionMsFlow = viewModel.positionMs,
            durationMs = playerState.durationMs,
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onDismiss = { viewModel.setEqualizerOpen(false) },
            onToggleEnabled = { viewModel.setEqEnabled(it) },
            onSelectPreset = { viewModel.selectEqPreset(it) },
            onBandChange = { idx, mb -> viewModel.updateEqBand(idx, mb) },
            onBassBoostChange = { viewModel.updateBassBoost(it) },
            onVirtualizerChange = { viewModel.updateVirtualizer(it) },
            onReset = { viewModel.resetEq() },
            activeOutputBucket = activeOutputBucket,
            autoEqEnabled = prefs.autoEqPerDeviceEnabled,
            onToggleAutoEq = { viewModel.setAutoEqPerDeviceEnabled(it) },
            onSelectDeviceBucket = { viewModel.selectDeviceEqBucketPreview(it) },
            stereoBalance = prefs.stereoBalance,
            monoAudioEnabled = prefs.monoAudioEnabled,
            skipSilenceEnabled = prefs.skipSilenceEnabled,
            loudnessNormEnabled = prefs.loudnessNormEnabled,
            onStereoBalanceChange = { viewModel.setStereoBalance(it) },
            onToggleMonoAudio = { viewModel.setMonoAudioEnabled(it) },
            onToggleSkipSilence = { viewModel.setSkipSilenceEnabled(it) },
            onToggleLoudnessNorm = { viewModel.setLoudnessNormEnabled(it) }
        )
    }

    if (isQueueOpen) {
        QueueBottomSheet(
            currentTrack = playerState.currentTrack,
            queue = playerState.queue,
            isPlaying = playerState.isPlaying,
            shuffleEnabled = playerState.shuffleEnabled,
            repeatMode = playerState.repeatMode,
            onDismiss = { viewModel.setQueueOpen(false) },
            onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
            onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
            onRemoveItem = { idx -> viewModel.removeQueueItem(idx) },
            onClearQueue = { viewModel.clearQueue() },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onCycleRepeat = { viewModel.cycleRepeatMode() }
        )
    }

    if (isSleepTimerOpen) {
        SleepTimerSheet(
            sleepRemainingMs = sleepRemainingMs,
            sleepEndOfTrack = sleepEndOfTrack,
            onDismiss = { viewModel.setSleepTimerOpen(false) },
            onStartMinutes = { viewModel.startSleepTimerMinutes(it) },
            onStartEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
            onCancelTimer = { viewModel.cancelSleepTimer() },
            shakeToExtendEnabled = prefs.sleepTimerShakeToExtend,
            onToggleShakeToExtend = { viewModel.setSleepTimerShakeToExtend(it) }
        )
    }


    optionsTarget?.let { (track, removablePlaylistId) ->
        TrackOptionsSheet(
            track = track,
            isFavorite = favoriteIds.contains(track.id),
            playlists = playlists,
            visualizerEnabled = prefs.visualizerEnabled,
            playbackSpeed = playerState.playbackSpeed,
            removablePlaylistId = removablePlaylistId,
            onDismiss = { optionsTarget = null },
            onToggleFavorite = { viewModel.toggleFavorite(track.id) },
            onPlayNext = { viewModel.playNextInQueue(track, strings.addedToQueue) },
            onAddToQueue = { viewModel.addToQueue(track, strings.addedToQueue) },
            onAddToPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, track.id, strings.addedToPlaylist(playlist.name))
            },
            onCreatePlaylistWithTrack = { newName ->
                viewModel.createPlaylistAndAddTrack(
                    name = newName,
                    trackId = track.id,
                    feedbackMsg = strings.addedToPlaylist(newName)
                )
            },
            onRemoveFromPlaylist = removablePlaylistId?.let { pid ->
                { viewModel.removeTrackFromPlaylist(pid, track.id) }
            },
            onSetAsRingtone = { handleSetAsRingtone(track) },
            onEditTags = { viewModel.openTagEditor(listOf(track)) },
            onOpenEqualizer = { viewModel.setEqualizerOpen(true) },
            onOpenSleepTimer = { viewModel.setSleepTimerOpen(true) },
            onToggleVisualizer = { viewModel.setVisualizerEnabled(it) },
            onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
            onShare = { handleShareTrack(track) },
            onHideTrack = { viewModel.hideTrack(track.id, strings.trackHiddenToast) },
            onDeleteTrack = if (!track.isDemo) ({ requestMoveTracksToTrash(listOf(track)) }) else null,
            onSearchLyricsOnline = { onlineLyricsSearchTarget = track },
            onOpenBookmarks = { bookmarksTarget = track }
        )
    }

    bookmarksTarget?.let { bmTrack ->
        val isCurrent = playerState.currentTrack?.id == bmTrack.id
        val currentPos by viewModel.positionMs.collectAsStateWithLifecycle()
        var bmList by remember(bmTrack.id) {
            mutableStateOf(viewModel.getBookmarksForTrack(bmTrack.id))
        }
        com.example.ui.components.BookmarksSheet(
            trackTitle = bmTrack.localizedTitle(prefs.language),
            trackDurationMs = bmTrack.durationMs,
            currentPositionMs = if (isCurrent) currentPos else 0L,
            bookmarks = bmList,
            onAddBookmark = { pos, label ->
                bmList = viewModel.addBookmark(bmTrack.id, pos, label)
            },
            onJumpToBookmark = { pos ->
                if (isCurrent) {
                    viewModel.seekTo(pos)
                } else {
                    viewModel.playTrack(bmTrack, allTracks, startPositionMs = pos)
                }
            },
            onDeleteBookmark = { bmId ->
                bmList = viewModel.removeBookmark(bmTrack.id, bmId)
            },
            onDismiss = { bookmarksTarget = null }
        )
    }

    confirmSoftTrashItems?.let { itemsToTrash ->
        val displayTitle = if (itemsToTrash.size == 1) itemsToTrash.first().title else strings.trashCountLabel(itemsToTrash.size)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmSoftTrashItems = null },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.moveToTrashLabel) },
            text = { Text("${strings.deleteConfirmMessage(displayTitle)}\n${strings.trashBinSubtitle}") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        confirmSoftTrashItems = null
                        performMoveToTrashBatch(itemsToTrash)
                    }
                ) {
                    Text(strings.moveToTrashLabel, color = com.example.ui.theme.DangerRed)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmSoftTrashItems = null }) {
                    Text(strings.cancel, color = palette.textPrimary)
                }
            }
        )
    }

    confirmPermDeleteItem?.let { itemToDelete ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmPermDeleteItem = null },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deletePermanentlyLabel) },
            text = { Text(strings.deleteConfirmMessage(itemToDelete.title)) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        confirmPermDeleteItem = null
                        requestPermanentDeleteTrashItems(listOf(itemToDelete))
                    }
                ) {
                    Text(strings.deletePermanentlyLabel, color = com.example.ui.theme.DangerRed)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmPermDeleteItem = null }) {
                    Text(strings.cancel, color = palette.textPrimary)
                }
            }
        )
    }

    if (showTrashBinSheet) {
        TrashBinSheet(
            items = trashedItems,
            onRestoreItem = { item -> requestRestoreTrashItems(listOf(item)) },
            onDeletePermanently = { item ->
                if (com.example.data.util.MediaDeleteHelper.isSystemTrashSupportedForUris(listOf(item.uri))) {
                    requestPermanentDeleteTrashItems(listOf(item))
                } else {
                    confirmPermDeleteItem = item
                }
            },
            onEmptyTrash = {
                if (trashedItems.isNotEmpty()) {
                    requestPermanentDeleteTrashItems(trashedItems.toList())
                }
            },
            onDismiss = { showTrashBinSheet = false }
        )
    }

    if (showMultiOptionsSheet) {
        val selectedTracks = viewModel.selectedTracks()
        MultiSelectOptionsSheet(
            selectedTracks = selectedTracks,
            playlists = playlists,
            onDismiss = { showMultiOptionsSheet = false },
            onShuffleSelected = {
                viewModel.shufflePlay(selectedTracks)
                viewModel.clearMultiSelect()
            },
            onPlayNextSelected = {
                viewModel.playNextBatch(selectedTracks, strings.addedToQueue)
                viewModel.clearMultiSelect()
            },
            onAddToQueueSelected = {
                viewModel.addBatchToQueue(selectedTracks, strings.addedToQueue)
                viewModel.clearMultiSelect()
            },
            onAddToPlaylist = { playlist ->
                viewModel.addTracksToPlaylist(
                    playlist.id,
                    selectedTracks.map { it.id },
                    strings.addedToPlaylist(playlist.name)
                )
                viewModel.clearMultiSelect()
            },
            onCreatePlaylistWithTracks = { newName ->
                viewModel.createPlaylistAndAddTracks(
                    newName,
                    selectedTracks.map { it.id },
                    strings.addedToPlaylist(newName)
                )
                viewModel.clearMultiSelect()
            },
            onAddFavorites = {
                viewModel.setFavoriteBatch(selectedTracks.map { it.id }, true)
                viewModel.clearMultiSelect()
            },
            onRemoveFavorites = {
                viewModel.setFavoriteBatch(selectedTracks.map { it.id }, false)
                viewModel.clearMultiSelect()
            },
            onEditTags = {
                viewModel.openTagEditor(selectedTracks)
                viewModel.clearMultiSelect()
            },
            onShareSelected = {
                val text = buildString {
                    appendLine("SurWave Playlist:")
                    selectedTracks.forEachIndexed { idx, t ->
                        appendLine("${idx + 1}. ${t.title} — ${t.artist} [${t.formatLabel}]")
                    }
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text.trim())
                }
                runCatching {
                    context.startActivity(Intent.createChooser(shareIntent, strings.share))
                }
                viewModel.clearMultiSelect()
            },
            onDeleteSelected = {
                requestMoveTracksToTrash(selectedTracks)
                viewModel.clearMultiSelect()
            }
        )
    }

    if (tagEditorTracks.isNotEmpty()) {
        TagEditorSheet(
            tracks = tagEditorTracks,
            onDismiss = { viewModel.closeTagEditor() },
            onSave = { title, artist, album, albumArtist, genre, coverUri ->
                viewModel.saveTagEdits(
                    tracks = tagEditorTracks,
                    title = title,
                    artist = artist,
                    album = album,
                    albumArtist = albumArtist,
                    genre = genre,
                    coverUri = coverUri,
                    feedbackMsg = strings.tagsSaved
                )
            }
        )
    }

    onlineLyricsSearchTarget?.let { target ->
        LyricsSearchSheet(
            track = target,
            isOnlineAvailable = { viewModel.isOnlineAvailable() },
            onSearch = { query, t -> viewModel.searchLyricsOnline(query, t) },
            onSelectCandidate = { candidate ->
                viewModel.saveOnlineLyrics(
                    trackId = target.id,
                    content = candidate.bestContent,
                    isSynchronized = candidate.isSynchronized,
                    feedbackMsg = strings.lyricsSavedOnlineToast
                )
            },
            onDismiss = { onlineLyricsSearchTarget = null }
        )
    }
}
