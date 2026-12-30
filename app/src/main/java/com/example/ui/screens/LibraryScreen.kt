package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.FolderGroup
import com.example.data.model.GroupSortOption
import com.example.data.model.LibraryDensity
import com.example.data.model.LibraryTab
import com.example.data.model.PlaylistSummary
import com.example.data.model.SortOption
import com.example.data.model.Track
import com.example.data.model.VideoItem
import com.example.data.util.LibraryGrouper
import com.example.data.util.TimeFormat
import com.example.ui.LibraryDetail
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassSurfaceBox
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackListRow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurWave
import com.example.ui.theme.VioletGlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val orderedTabs = listOf(
    LibraryTab.VIDEOS,
    LibraryTab.SONGS,
    LibraryTab.FOLDERS,
    LibraryTab.ARTISTS,
    LibraryTab.ALBUMS
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    tracks: List<Track>,
    hiddenTracks: List<Track>,
    hiddenVideos: List<VideoItem> = emptyList(),
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    tracksWithLyrics: List<Track>,
    playCountMap: Map<String, Int>,
    customLyricsTrackIds: Set<String>,
    videos: List<VideoItem>,
    playlists: List<PlaylistSummary>,
    favoriteIds: Set<String>,
    selectedTrackIds: Set<String>,
    isMultiSelectMode: Boolean,
    selectedLibraryTab: LibraryTab,
    sortOption: SortOption,
    groupSortOption: GroupSortOption,
    groupSortAscending: Boolean,
    density: LibraryDensity,
    useGridView: Boolean,
    albumsUseGridView: Boolean = true,
    artistsUseGridView: Boolean = false,
    libraryDetail: LibraryDetail?,
    activeTrackId: String?,
    isPlaying: Boolean,
    bottomContentPadding: Dp,
    onSelectLibraryTab: (LibraryTab) -> Unit,
    onSetSortOption: (SortOption) -> Unit,
    onSetGroupSortOption: (GroupSortOption) -> Unit,
    onToggleGridView: (Boolean) -> Unit,
    onToggleAlbumsGridView: (Boolean) -> Unit = {},
    onToggleArtistsGridView: (Boolean) -> Unit = {},
    onOpenDetail: (LibraryDetail) -> Unit,
    onCloseDetail: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onAddTracksToQueue: (List<Track>) -> Unit = {},
    onToggleSelectTrack: (String) -> Unit,
    onStartMultiSelect: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTrackOptions: (Track, Long?) -> Unit,
    onUnhideTrack: (String) -> Unit,
    onHideVideo: (String) -> Unit = {},
    onUnhideVideo: (String) -> Unit = {},
    onUnhideAll: () -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onImportVideoUris: (List<Uri>) -> Unit,
    onScanVideoFolder: (Uri) -> Unit,
    onScanVideosAuto: () -> Unit = {},
    videoPermissionState: com.example.data.source.VideoPermissionState = com.example.data.source.VideoPermissionState.NONE,
    videoFolderById: Map<String, String> = emptyMap(),
    onRequestVideoPermissionAndScan: () -> Unit = onScanVideosAuto,
    onDeleteVideo: (String) -> Unit,
    onRequestAudioScan: () -> Unit,
    preSortedTracks: List<Track>? = null,
    preGroupedAlbums: List<AlbumGroup>? = null,
    preGroupedArtists: List<ArtistGroup>? = null,
    preGroupedFolders: List<FolderGroup>? = null,
    isRefreshing: Boolean = false,
    onRefreshLibrary: () -> Unit = onRequestAudioScan,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    if (libraryDetail != null) {
        LibraryDetailView(
            detail = libraryDetail,
            tracks = tracks,
            hiddenTracks = hiddenTracks,
            hiddenVideos = hiddenVideos,
            recentlyPlayed = recentlyPlayed,
            mostPlayed = mostPlayed,
            tracksWithLyrics = tracksWithLyrics,
            customLyricsTrackIds = customLyricsTrackIds,
            playlists = playlists,
            favoriteIds = favoriteIds,
            selectedTrackIds = selectedTrackIds,
            isMultiSelectMode = isMultiSelectMode,
            density = density,
            activeTrackId = activeTrackId,
            isPlaying = isPlaying,
            bottomContentPadding = bottomContentPadding,
            onBack = onCloseDetail,
            onPlayTrack = onPlayTrack,
            onShufflePlay = onShufflePlay,
            onToggleSelectTrack = onToggleSelectTrack,
            onStartMultiSelect = onStartMultiSelect,
            onToggleFavorite = onToggleFavorite,
            onOpenTrackOptions = onOpenTrackOptions,
            onUnhideTrack = onUnhideTrack,
            onUnhideVideo = onUnhideVideo,
            onUnhideAll = onUnhideAll,
            onRenamePlaylist = onRenamePlaylist,
            onDeletePlaylist = onDeletePlaylist
        )
        return
    }

    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = SurWave.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sortMenuOpen by remember { mutableStateOf(false) }
    var showGroupSortSheet by remember { mutableStateOf(false) }

    val initialPage = orderedTabs.indexOf(selectedLibraryTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { orderedTabs.size })
    val tabListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val latestSelectedTab by rememberUpdatedState(selectedLibraryTab)

    // Single source of truth for tab highlight color = live pager page (zero lag, zero desync across all 5 tabs!)
    val activeTabIndex = pagerState.targetPage.coerceIn(0, orderedTabs.lastIndex)
    val activeTab = orderedTabs[activeTabIndex]

    // Auto-scroll chip strip so the active tab is always visible (index mapping accounts for divider item at 1)
    LaunchedEffect(activeTabIndex) {
        val chipIndex = if (activeTabIndex == 0) 0 else activeTabIndex + 1
        runCatching { tabListState.animateScrollToItem(chipIndex) }
    }

    // Only scroll pager from external ViewModel changes when user is NOT actively swiping
    LaunchedEffect(selectedLibraryTab) {
        val target = orderedTabs.indexOf(selectedLibraryTab)
        if (target >= 0 && !pagerState.isScrollInProgress && pagerState.settledPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    // Sync settled page back into ViewModel using rememberUpdatedState so closure is never stale
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val tab = orderedTabs.getOrNull(page)
                if (tab != null && tab != latestSelectedTab) {
                    onSelectLibraryTab(tab)
                }
            }
    }

    val sortedTracks = preSortedTracks ?: remember(tracks, sortOption) { LibraryGrouper.sortTracks(tracks, sortOption) }
    val albums = preGroupedAlbums ?: remember(tracks, groupSortOption, groupSortAscending, playCountMap) {
        LibraryGrouper.groupAlbums(tracks, groupSortOption, groupSortAscending, playCountMap)
    }
    val artists = preGroupedArtists ?: remember(tracks, groupSortOption, groupSortAscending, playCountMap) {
        LibraryGrouper.groupArtists(tracks, groupSortOption, groupSortAscending, playCountMap)
    }
    val folders = preGroupedFolders ?: remember(tracks) { LibraryGrouper.groupFolders(tracks) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.navLibrary,
                style = MaterialTheme.typography.displaySmall,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )

            // Corner actions matching Screenshot_20261223_004348_3275025f.jpg: [Search] [Sort By] [Settings]
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.testTag("library_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = strings.navSearch,
                    tint = palette.textPrimary
                )
            }
            Box {
                IconButton(
                    onClick = {
                        if (selectedLibraryTab == LibraryTab.ARTISTS || selectedLibraryTab == LibraryTab.ALBUMS) {
                            showGroupSortSheet = true
                        } else {
                            sortMenuOpen = true
                        }
                    },
                    modifier = Modifier.testTag("sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort",
                        tint = palette.textPrimary
                    )
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    containerColor = palette.sheetBg
                ) {
                    listOf(
                        SortOption.RECENT to strings.sortRecent,
                        SortOption.TITLE to strings.sortTitle,
                        SortOption.ARTIST to strings.sortArtist,
                        SortOption.DURATION to strings.sortDuration
                    ).forEach { (opt, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    label,
                                    color = if (opt == sortOption) palette.accent else palette.textPrimary
                                )
                            },
                            onClick = {
                                onSetSortOption(opt)
                                sortMenuOpen = false
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("library_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.settingsTitle,
                    tint = palette.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Scrollable Tab Strip synced with HorizontalPager: [Videos] | [Songs] [Folders] [Artists] [Albums]
        val musicTabs = listOf(
            LibraryTab.SONGS to strings.tabSongs,
            LibraryTab.FOLDERS to strings.tabFolders,
            LibraryTab.ARTISTS to strings.tabArtists,
            LibraryTab.ALBUMS to strings.tabAlbums
        )
        LazyRow(
            state = tabListState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                val isVideoSelected = activeTab == LibraryTab.VIDEOS
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isVideoSelected) palette.accent else palette.glassSurface,
                    border = BorderStroke(1.dp, if (isVideoSelected) palette.accent else palette.glassBorder),
                    modifier = Modifier
                        .clickable {
                            onSelectLibraryTab(LibraryTab.VIDEOS)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        }
                        .testTag("library_tab_videos")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SmartDisplay,
                            contentDescription = strings.tabVideos,
                            tint = if (isVideoSelected) palette.onAccent else palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.tabVideos,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isVideoSelected) palette.onAccent else palette.textPrimary
                        )
                    }
                }
            }
            item {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(22.dp)
                        .background(palette.glassBorder)
                )
            }
            items(musicTabs, key = { it.first.name }) { (tab, label) ->
                val selected = tab == activeTab
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) palette.accent else palette.glassSurface,
                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.glassBorder),
                    modifier = Modifier
                        .clickable {
                            onSelectLibraryTab(tab)
                            val targetIdx = orderedTabs.indexOf(tab)
                            if (targetIdx >= 0) scope.launch { pagerState.animateScrollToPage(targetIdx) }
                        }
                        .testTag("library_tab_${tab.name.lowercase()}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.onAccent else palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Chrome-style Pull-to-Refresh wrapping the Swipeable HorizontalPager
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefreshLibrary,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (orderedTabs[page]) {
                LibraryTab.VIDEOS -> {
                    VideosTabContent(
                        videos = videos,
                        hiddenVideosCount = hiddenVideos.size,
                        videoPermissionState = videoPermissionState,
                        videoFolderById = videoFolderById,
                        bottomContentPadding = bottomContentPadding,
                        onRequestVideoPermissionAndScan = onRequestVideoPermissionAndScan,
                        onScanVideoFolder = onScanVideoFolder,
                        onOpenVideo = onOpenVideo,
                        onOpenHiddenFiles = { onOpenDetail(LibraryDetail.HiddenFiles) },
                        onHideVideo = onHideVideo,
                        onDeleteVideo = onDeleteVideo
                    )
                }

                LibraryTab.SONGS -> {
                    SongsTabContent(
                        tracks = sortedTracks,
                        favoriteIds = favoriteIds,
                        customLyricsTrackIds = customLyricsTrackIds,
                        selectedTrackIds = selectedTrackIds,
                        isMultiSelectMode = isMultiSelectMode,
                        density = density,
                        useGridView = useGridView,
                        activeTrackId = activeTrackId,
                        isPlaying = isPlaying,
                        bottomContentPadding = bottomContentPadding,
                        onPlayTrack = onPlayTrack,
                        onShufflePlay = onShufflePlay,
                        onToggleSelectTrack = onToggleSelectTrack,
                        onStartMultiSelect = onStartMultiSelect,
                        onToggleFavorite = onToggleFavorite,
                        onOpenTrackOptions = { onOpenTrackOptions(it, null) },
                        onToggleGridView = { onToggleGridView(!useGridView) },
                        onRequestAudioScan = onRequestAudioScan
                    )
                }

                LibraryTab.FOLDERS -> {
                    FoldersTabContent(
                        folders = folders,
                        hiddenCount = hiddenTracks.size + hiddenVideos.size,
                        bottomContentPadding = bottomContentPadding,
                        onOpenFolder = { path, name -> onOpenDetail(LibraryDetail.Folder(path, name)) },
                        onOpenHidden = { onOpenDetail(LibraryDetail.HiddenFiles) }
                    )
                }

                LibraryTab.ARTISTS -> {
                    ArtistsTabContent(
                        artists = artists,
                        useGridView = artistsUseGridView,
                        languageCode = language.code,
                        bottomContentPadding = bottomContentPadding,
                        onOpenArtist = { onOpenDetail(LibraryDetail.Artist(it)) },
                        onOpenSort = { showGroupSortSheet = true },
                        onToggleGridView = { onToggleArtistsGridView(!artistsUseGridView) }
                    )
                }

                LibraryTab.ALBUMS -> {
                    AlbumsTabContent(
                        albums = albums,
                        useGridView = albumsUseGridView,
                        bottomContentPadding = bottomContentPadding,
                        onOpenAlbum = { onOpenDetail(LibraryDetail.Album(it)) },
                        onPlayAlbum = { alb -> alb.tracks.firstOrNull()?.let { onPlayTrack(it, alb.tracks) } },
                        onShuffleAlbum = { alb -> onShufflePlay(alb.tracks) },
                        onAddAlbumToQueue = { alb -> onAddTracksToQueue(alb.tracks) },
                        onOpenSort = { showGroupSortSheet = true },
                        onToggleGridView = { onToggleAlbumsGridView(!albumsUseGridView) }
                    )
                }
            }
        }
        }
    }

    if (showGroupSortSheet) {
        val sortTitle = if (selectedLibraryTab == LibraryTab.ARTISTS) strings.artistsSortTitle else strings.albumsSortTitle
        ModalBottomSheet(
            onDismissRequest = { showGroupSortSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.sheetBg,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(sortTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                listOf(
                    GroupSortOption.NEWEST to strings.sortNewest,
                    GroupSortOption.MOST_PLAYED to strings.sortMostPlayed,
                    GroupSortOption.A_TO_Z to strings.sortAZ,
                    GroupSortOption.MOST_COUNT to strings.sortMostCount
                ).forEach { (opt, label) ->
                    val active = groupSortOption == opt
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) palette.accent.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                onSetGroupSortOption(opt)
                                showGroupSortSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (active) palette.accentText else palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (active) {
                            Icon(
                                imageVector = if (groupSortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongsTabContent(
    tracks: List<Track>,
    favoriteIds: Set<String>,
    customLyricsTrackIds: Set<String>,
    selectedTrackIds: Set<String>,
    isMultiSelectMode: Boolean,
    density: LibraryDensity,
    useGridView: Boolean,
    activeTrackId: String?,
    isPlaying: Boolean,
    bottomContentPadding: Dp,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onToggleSelectTrack: (String) -> Unit,
    onStartMultiSelect: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onToggleGridView: () -> Unit,
    onRequestAudioScan: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = SurWave.colors

    if (tracks.isEmpty()) {
        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            EmptyStateCard(
                icon = Icons.Rounded.LibraryMusic,
                title = strings.emptyLibraryTitle,
                subtitle = strings.emptyLibrarySubtitle,
                actionLabel = strings.scanAction,
                onAction = onRequestAudioScan
            )
        }
        return
    }

    if (useGridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomContentPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(2) }) {
                ShuffleAllRow(
                    count = tracks.size,
                    useGridView = useGridView,
                    isMultiSelectMode = isMultiSelectMode,
                    onClick = { onShufflePlay(tracks) },
                    onToggleGridView = onToggleGridView,
                    onStartMultiSelect = { onStartMultiSelect(null) }
                )
            }
            gridItems(tracks, key = { "sg_${it.id}" }, contentType = { "song_grid" }) { track ->
                val active = track.id == activeTrackId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) palette.accent.copy(alpha = 0.14f) else palette.glassSurface)
                        .clickable {
                            if (isMultiSelectMode) onToggleSelectTrack(track.id)
                            else onPlayTrack(track, tracks)
                        }
                        .padding(8.dp)
                ) {
                    TrackArtwork(
                        artworkRes = track.artworkRes,
                        artworkUri = track.artworkUri,
                        fallbackColor = Color(track.primaryGlowHex),
                        contentDescription = track.localizedTitle(language),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                        Text(
                            text = track.localizedTitle(language),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) palette.accentText else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.localizedArtist(language),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = bottomContentPadding)
        ) {
            item(key = "shuffle_all_header", contentType = "header") {
                Box(modifier = Modifier.padding(horizontal = 6.dp)) {
                    ShuffleAllRow(
                        count = tracks.size,
                        useGridView = useGridView,
                        isMultiSelectMode = isMultiSelectMode,
                        onClick = { onShufflePlay(tracks) },
                        onToggleGridView = onToggleGridView,
                        onStartMultiSelect = { onStartMultiSelect(null) }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            items(tracks, key = { "lib_song_${it.id}" }, contentType = { "track_row" }) { track ->
                TrackListRow(
                    track = track,
                    isActive = track.id == activeTrackId,
                    isPlaying = isPlaying && track.id == activeTrackId,
                    isFavorite = favoriteIds.contains(track.id),
                    density = density,
                    hasLyrics = track.hasBuiltInLyrics || track.id in customLyricsTrackIds,
                    isMultiSelectMode = isMultiSelectMode,
                    isSelected = selectedTrackIds.contains(track.id),
                    showActions = false,
                    onClick = {
                        if (isMultiSelectMode) onToggleSelectTrack(track.id)
                        else onPlayTrack(track, tracks)
                    },
                    onLongClick = { onStartMultiSelect(track.id) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onMoreClick = { onOpenTrackOptions(track) }
                )
            }
        }
    }
}

@Composable
private fun ShuffleAllRow(
    count: Int,
    @Suppress("UNUSED_PARAMETER") useGridView: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleGridView: () -> Unit,
    onStartMultiSelect: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 0.dp, top = 6.dp, bottom = 6.dp)
            .testTag("shuffle_all_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = strings.shuffleAll, tint = palette.accent, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(strings.shuffleAll, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
            Text(strings.songsCount(count), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        IconButton(
            onClick = onStartMultiSelect,
            modifier = Modifier.testTag("library_multiselect_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Checklist,
                contentDescription = strings.multiSelect,
                tint = if (isMultiSelectMode) SuccessGreen else palette.textSecondary
            )
        }
    }
}

@Composable
private fun FoldersTabContent(
    folders: List<com.example.data.model.FolderGroup>,
    hiddenCount: Int,
    bottomContentPadding: Dp,
    onOpenFolder: (String, String) -> Unit,
    onOpenHidden: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val folderAccent = palette.accentText

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(folders, key = { "folder_${it.path}" }, contentType = { "folder_card" }) { folder ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.glassSurface)
                    .clickable { onOpenFolder(folder.path, folder.name) }
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = folderAccent, modifier = Modifier.size(26.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(folder.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(strings.songsCount(folder.tracks.size), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
                val previewNames = folder.tracks.take(2)
                if (previewNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    previewNames.forEach { t ->
                        Text(
                            text = "• ${t.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom "View hidden files" button matching Lark video (1:05)!
        item(key = "view_hidden_btn") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.glassSurface,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier
                        .clickable(onClick = onOpenHidden)
                        .testTag("view_hidden_files_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hiddenCount > 0) "${strings.viewHiddenFiles} ($hiddenCount)" else strings.viewHiddenFiles,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistsTabContent(
    artists: List<com.example.data.model.ArtistGroup>,
    useGridView: Boolean,
    languageCode: String,
    bottomContentPadding: Dp,
    onOpenArtist: (String) -> Unit,
    onOpenSort: () -> Unit = {},
    onToggleGridView: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    Column(modifier = Modifier.fillMaxSize()) {
        // Dedicated Artists header bar: count | [Sort] | [List/Grid]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.artistsCount(artists.size),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenSort,
                modifier = Modifier.testTag("artists_sort_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "Sort",
                    tint = palette.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(palette.divider)
            )
            IconButton(
                onClick = onToggleGridView,
                modifier = Modifier.testTag("artists_view_toggle")
            ) {
                Icon(
                    imageVector = if (useGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (useGridView) "List" else "Grid",
                    tint = palette.textPrimary
                )
            }
        }

        AnimatedContent(
            targetState = useGridView,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "artists_view_mode",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { gridMode ->
            if (gridMode) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItems(artists, key = { "art_g_${it.name}" }, contentType = { "artist_grid" }) { artist ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(palette.glassSurface)
                                .clickable { onOpenArtist(artist.name) }
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TrackArtwork(
                                artist.artworkRes,
                                artist.artworkUri,
                                Color(artist.primaryGlowHex),
                                artist.name,
                                Modifier.size(96.dp).clip(CircleShape),
                                48.dp,
                                decodeSizePx = 320
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (languageCode == "bn") artist.nameBn else artist.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.songsCount(artist.tracks.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(artists, key = { "artist_${it.name}" }, contentType = { "artist_row" }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.glassSurface)
                                .clickable { onOpenArtist(artist.name) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                artist.artworkRes,
                                artist.artworkUri,
                                Color(artist.primaryGlowHex),
                                artist.name,
                                Modifier.size(54.dp).clip(CircleShape),
                                27.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (languageCode == "bn") artist.nameBn else artist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${strings.albumsCount(artist.albumCount)} • ${strings.songsCount(artist.tracks.size)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumsTabContent(
    albums: List<com.example.data.model.AlbumGroup>,
    useGridView: Boolean,
    bottomContentPadding: Dp,
    onOpenAlbum: (String) -> Unit,
    onPlayAlbum: (com.example.data.model.AlbumGroup) -> Unit = {},
    onShuffleAlbum: (com.example.data.model.AlbumGroup) -> Unit = {},
    onAddAlbumToQueue: (com.example.data.model.AlbumGroup) -> Unit = {},
    onOpenSort: () -> Unit = {},
    onToggleGridView: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    var optionsAlbum by remember { mutableStateOf<com.example.data.model.AlbumGroup?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar matching reference screenshot: "6 Albums" | [Sort] | [List/Grid]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.albumsCount(albums.size),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenSort,
                modifier = Modifier.testTag("albums_sort_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "Sort",
                    tint = palette.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(palette.divider)
            )
            IconButton(
                onClick = onToggleGridView,
                modifier = Modifier.testTag("albums_view_toggle")
            ) {
                Icon(
                    imageVector = if (useGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (useGridView) "List" else "Grid",
                    tint = palette.textPrimary
                )
            }
        }

        AnimatedContent(
            targetState = useGridView,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "albums_view_mode",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { gridMode ->
        if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                gridItems(albums, key = { "alb_g_${it.name}" }, contentType = { "album_grid" }) { album ->
                    val cardShape = RoundedCornerShape(24.dp)
                    val albumGlow = Color(album.primaryGlowHex)
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.95f)
                            .clip(cardShape)
                            .background(albumGlow.copy(alpha = 0.22f))
                            .clickable { onOpenAlbum(album.name) }
                            .testTag("album_card_${album.name}")
                    ) {
                        val cardW = maxWidth
                        val cardH = maxHeight

                        // Full-bleed crisp album artwork (high-res decode for sharp liquid-crystal cards)
                        TrackArtwork(
                            album.artworkRes,
                            album.artworkUri,
                            albumGlow,
                            album.name,
                            Modifier.fillMaxSize(),
                            0.dp,
                            decodeSizePx = 512
                        )

                        // Bottom liquid-crystal frosted slab refracting the real artwork beneath it
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.37f)
                                .align(Alignment.BottomCenter)
                                .clipToBounds()
                        ) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                // Align a full-size blurred duplicate of the artwork strictly underneath the slab
                                Box(
                                    modifier = Modifier
                                        .requiredSize(cardW, cardH)
                                        .align(Alignment.BottomCenter)
                                        .blur(
                                            radius = 24.dp,
                                            edgeTreatment = BlurredEdgeTreatment.Rectangle
                                        )
                                ) {
                                    TrackArtwork(
                                        album.artworkRes,
                                        album.artworkUri,
                                        albumGlow,
                                        null,
                                        Modifier.fillMaxSize(),
                                        0.dp,
                                        decodeSizePx = 512
                                    )
                                }
                            } else {
                                // Frosted translucent fallback for Android 11 and below
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to albumGlow.copy(alpha = 0.48f),
                                                0.55f to albumGlow.copy(alpha = 0.34f),
                                                1.0f to Color(0xFF1A1416).copy(alpha = 0.72f)
                                            )
                                        )
                                )
                            }

                            // Liquid-crystal milky glass refraction wash & contrast glaze
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.White.copy(alpha = 0.14f),
                                            0.22f to albumGlow.copy(alpha = 0.18f),
                                            0.65f to Color.Black.copy(alpha = 0.34f),
                                            1.0f to Color.Black.copy(alpha = 0.56f)
                                        )
                                    )
                            )

                            // Crisp specular glass seam where clear artwork meets frosted crystal slab
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .align(Alignment.TopCenter)
                                    .background(
                                        Brush.horizontalGradient(
                                            0.0f to Color.White.copy(alpha = 0.08f),
                                            0.25f to Color.White.copy(alpha = 0.28f),
                                            0.75f to Color.White.copy(alpha = 0.28f),
                                            1.0f to Color.White.copy(alpha = 0.08f)
                                        )
                                    )
                            )

                            // Text + circular outlined 3-dot menu button inside the liquid-crystal pane
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 13.dp, end = 3.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(1.dp))
                                    Text(
                                        text = strings.songsCount(album.tracks.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.80f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                // Full 48.dp touch target; circular crystal-outlined 3-dot sits cleanly inside
                                IconButton(
                                    onClick = { optionsAlbum = album },
                                    modifier = Modifier.testTag("album_more_${album.name}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(29.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .border(
                                                width = 1.25.dp,
                                                color = Color.White.copy(alpha = 0.88f),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = strings.options,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Glossy top-to-bottom specular liquid-crystal outer shell rim
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.White.copy(alpha = 0.30f),
                                        0.45f to Color.White.copy(alpha = 0.08f),
                                        1.0f to Color.White.copy(alpha = 0.22f)
                                    ),
                                    shape = cardShape
                                )
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(albums, key = { "album_${it.name}" }, contentType = { "album_row" }) { album ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.glassSurface)
                            .clickable { onOpenAlbum(album.name) }
                            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            album.artworkRes,
                            album.artworkUri,
                            Color(album.primaryGlowHex),
                            album.name,
                            Modifier.size(58.dp),
                            14.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                album.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${album.artist} • ${strings.songsCount(album.tracks.size)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { optionsAlbum = album },
                            modifier = Modifier.testTag("album_row_more_${album.name}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = strings.options,
                                tint = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
        }
    }

    optionsAlbum?.let { album ->
        ModalBottomSheet(
            onDismissRequest = { optionsAlbum = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.sheetBg,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        album.artworkRes,
                        album.artworkUri,
                        Color(album.primaryGlowHex),
                        album.name,
                        Modifier.size(52.dp),
                        12.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = album.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${album.artist} • ${strings.songsCount(album.tracks.size)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                listOf(
                    Triple(Icons.Rounded.PlayArrow, strings.albumPlayAll) {
                        optionsAlbum = null
                        onPlayAlbum(album)
                    },
                    Triple(Icons.Rounded.Shuffle, strings.albumShuffle) {
                        optionsAlbum = null
                        onShuffleAlbum(album)
                    },
                    Triple(Icons.Rounded.QueueMusic, strings.albumAddToQueue) {
                        optionsAlbum = null
                        onAddAlbumToQueue(album)
                    },
                    Triple(Icons.Rounded.LibraryMusic, strings.albumOpen) {
                        optionsAlbum = null
                        onOpenAlbum(album.name)
                    }
                ).forEach { (icon, label, action) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = action)
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryDetailView(
    detail: LibraryDetail,
    tracks: List<Track>,
    hiddenTracks: List<Track>,
    hiddenVideos: List<VideoItem> = emptyList(),
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    tracksWithLyrics: List<Track>,
    customLyricsTrackIds: Set<String>,
    playlists: List<PlaylistSummary>,
    favoriteIds: Set<String>,
    selectedTrackIds: Set<String>,
    isMultiSelectMode: Boolean,
    density: LibraryDensity,
    activeTrackId: String?,
    isPlaying: Boolean,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onToggleSelectTrack: (String) -> Unit,
    onStartMultiSelect: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTrackOptions: (Track, Long?) -> Unit,
    onUnhideTrack: (String) -> Unit,
    onUnhideVideo: (String) -> Unit = {},
    onUnhideAll: () -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit
) {
    BackHandler { onBack() }

    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    var showRenameDialog by remember { mutableStateOf(false) }

    val playlistObj = if (detail is LibraryDetail.Playlist) playlists.firstOrNull { it.id == detail.playlistId } else null

    val title = when (detail) {
        is LibraryDetail.Album -> detail.name
        is LibraryDetail.Artist -> detail.name
        is LibraryDetail.Folder -> detail.name
        is LibraryDetail.Playlist -> playlistObj?.name ?: detail.name
        LibraryDetail.Favorites -> strings.likedSongs
        LibraryDetail.RecentlyPlayed -> strings.recentlyPlayed
        LibraryDetail.MostPlayed -> strings.mostPlayed
        LibraryDetail.WithLyrics -> strings.withLyrics
        LibraryDetail.HiddenFiles -> strings.hiddenFilesLabel
    }

    val filtered = remember(detail, tracks, hiddenTracks, recentlyPlayed, mostPlayed, tracksWithLyrics, playlists, favoriteIds) {
        val map = tracks.associateBy { it.id }
        when (detail) {
            is LibraryDetail.Album -> tracks.filter { it.album == detail.name }
            is LibraryDetail.Artist -> tracks.filter { it.artist == detail.name }
            is LibraryDetail.Folder -> tracks.filter { it.folderPath == detail.path }
            is LibraryDetail.Playlist -> playlistObj?.trackIds?.mapNotNull { map[it] } ?: emptyList()
            LibraryDetail.Favorites -> tracks.filter { favoriteIds.contains(it.id) }
            LibraryDetail.RecentlyPlayed -> recentlyPlayed
            LibraryDetail.MostPlayed -> mostPlayed
            LibraryDetail.WithLyrics -> tracksWithLyrics
            LibraryDetail.HiddenFiles -> hiddenTracks
        }
    }

    val isHiddenScreen = detail is LibraryDetail.HiddenFiles
    val leadTrack = filtered.firstOrNull()
    val removablePlaylistId = (detail as? LibraryDetail.Playlist)?.playlistId

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = palette.textPrimary)
                }
                Text(title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (detail is LibraryDetail.Playlist && playlistObj != null) {
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = strings.renamePlaylist, tint = palette.textSecondary)
                    }
                    IconButton(onClick = { onDeletePlaylist(playlistObj.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deletePlaylist, tint = DangerRed)
                    }
                } else if (isHiddenScreen && (filtered.isNotEmpty() || hiddenVideos.isNotEmpty())) {
                    TextButton(onClick = onUnhideAll, modifier = Modifier.testTag("unhide_all_button")) {
                        Text(strings.unhideAll, color = palette.accentText)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (leadTrack != null && !isHiddenScreen) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(leadTrack.artworkRes, leadTrack.artworkUri, Color(leadTrack.primaryGlowHex), title, Modifier.size(84.dp), 18.dp)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, maxLines = 2)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(strings.songsCount(filtered.size), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPlayTrack(filtered.first(), filtered) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.playAll, maxLines = 1)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.glassSurface,
                        border = BorderStroke(1.dp, palette.glassBorder),
                        modifier = Modifier.weight(1f).clickable { onShufflePlay(filtered) }
                    ) {
                        Row(modifier = Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.shuffleAll, color = palette.textPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        if (if (isHiddenScreen) filtered.isEmpty() && hiddenVideos.isEmpty() else filtered.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                    EmptyStateCard(
                        icon = when (detail) {
                            LibraryDetail.Favorites -> Icons.Rounded.Favorite
                            LibraryDetail.HiddenFiles -> Icons.Rounded.VisibilityOff
                            else -> Icons.Rounded.QueueMusic
                        },
                        title = when (detail) {
                            LibraryDetail.Favorites -> strings.emptyFavoritesTitle
                            LibraryDetail.HiddenFiles -> strings.noHiddenTitle
                            else -> strings.emptyPlaylistTitle
                        },
                        subtitle = when (detail) {
                            LibraryDetail.Favorites -> strings.emptyFavoritesSubtitle
                            LibraryDetail.HiddenFiles -> strings.noHiddenSubtitle
                            else -> strings.emptyPlaylistSubtitle
                        }
                    )
                }
            }
        } else if (isHiddenScreen) {
            items(filtered, key = { "hidden_${it.id}" }) { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.glassSurface)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(track.artworkRes, track.artworkUri, Color(track.primaryGlowHex), track.title, Modifier.size(48.dp), 10.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${track.artist} • ${track.formatLabel}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accent.copy(alpha = 0.16f),
                        modifier = Modifier.clickable { onUnhideTrack(track.id) }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Visibility, contentDescription = strings.unhideTrack, tint = palette.accentText, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.unhideTrack, style = MaterialTheme.typography.labelSmall, color = palette.accentText)
                        }
                    }
                }
            }
            items(hiddenVideos, key = { "hidden_vid_${it.id}" }) { video ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.glassSurface)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(palette.accent.copy(alpha = 0.45f), palette.secondary.copy(alpha = 0.35f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(video.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (video.durationMs > 0L) TimeFormat.formatDuration(video.durationMs) else strings.tabVideos,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accent.copy(alpha = 0.16f),
                        modifier = Modifier.clickable { onUnhideVideo(video.id) }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Visibility, contentDescription = strings.unhideTrack, tint = palette.accentText, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.unhideTrack, style = MaterialTheme.typography.labelSmall, color = palette.accentText)
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { "detail_${it.id}" }, contentType = { "track_row" }) { track ->
                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                    TrackListRow(
                        track = track,
                        isActive = track.id == activeTrackId,
                        isPlaying = isPlaying && track.id == activeTrackId,
                        isFavorite = favoriteIds.contains(track.id),
                        density = density,
                        hasLyrics = track.hasBuiltInLyrics || track.id in customLyricsTrackIds,
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = selectedTrackIds.contains(track.id),
                        onClick = {
                            if (isMultiSelectMode) onToggleSelectTrack(track.id)
                            else onPlayTrack(track, filtered)
                        },
                        onLongClick = { onStartMultiSelect(track.id) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onMoreClick = { onOpenTrackOptions(track, removablePlaylistId) }
                    )
                }
            }
        }
    }

    if (showRenameDialog && playlistObj != null) {
        PlaylistNameDialog(
            title = strings.renamePlaylist,
            confirmLabel = strings.save,
            initialName = playlistObj.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRenamePlaylist(playlistObj.id, newName)
                showRenameDialog = false
            }
        )
    }
}
