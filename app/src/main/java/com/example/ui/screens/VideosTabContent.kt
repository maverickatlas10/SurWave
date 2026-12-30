package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UnfoldMore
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.VideoItem
import com.example.data.source.VideoPermissionState
import com.example.data.util.TimeFormat
import com.example.data.util.VideoFolderSummary
import com.example.data.util.VideoLibraryHelpers
import com.example.data.util.VideoThumbnailLoader
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SurWave
import com.example.ui.theme.LocalAppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideosTabContent(
    videos: List<VideoItem>,
    hiddenVideosCount: Int,
    videoPermissionState: VideoPermissionState,
    videoFolderById: Map<String, String>,
    bottomContentPadding: Dp,
    onRequestVideoPermissionAndScan: () -> Unit,
    onScanVideoFolder: (Uri) -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onOpenHiddenFiles: () -> Unit,
    onHideVideo: (String) -> Unit,
    onDeleteVideo: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var folderMenuExpanded by remember { mutableStateOf(false) }
    var showFoldersSheet by remember { mutableStateOf(false) }
    var activeFolderFilter by remember { mutableStateOf<String?>(null) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        treeUri?.let(onScanVideoFolder)
    }

    // Separate real user videos from bundled demos so counts match real device libraries cleanly
    val userVideos = remember(videos) { videos.filterNot { it.isDemo } }
    val displaySource = remember(videos, userVideos, videoPermissionState) {
        if (userVideos.isNotEmpty()) userVideos
        else if (videoPermissionState != VideoPermissionState.NONE) emptyList()
        else emptyList()
    }

    val folders = remember(displaySource, videoFolderById) {
        VideoLibraryHelpers.buildFolderSummaries(displaySource, videoFolderById)
    }

    // Reset folder filter automatically if that folder disappears after a rescan/delete
    LaunchedEffect(folders) {
        val current = activeFolderFilter
        if (current != null && folders.none { it.name == current }) {
            activeFolderFilter = null
        }
    }

    val visibleVideos = remember(displaySource, activeFolderFilter, videoFolderById) {
        VideoLibraryHelpers.filterVideosByFolder(displaySource, activeFolderFilter, videoFolderById)
    }

    val needsPermissionPrompt = videoPermissionState == VideoPermissionState.NONE && userVideos.isEmpty()

    if (needsPermissionPrompt) {
        AllowAllVideosEmptyState(
            hiddenVideosCount = hiddenVideosCount,
            bottomContentPadding = bottomContentPadding,
            onAllowAll = onRequestVideoPermissionAndScan,
            onPickFolderManually = { folderPickerLauncher.launch(null) },
            onOpenHiddenFiles = onOpenHiddenFiles
        )
        return
    }

    // Fast-scroll handle visibility & dragging state
    var containerHeightPx by remember { mutableIntStateOf(0) }
    var isDraggingThumb by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var thumbVisible by remember { mutableStateOf(false) }

    val canFastScroll by remember(visibleVideos.size) {
        derivedStateOf { visibleVideos.size >= 8 }
    }
    val scrollFraction by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else {
                val visibleCount = gridState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                val maxFirst = (total - visibleCount).coerceAtLeast(1)
                (gridState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    LaunchedEffect(gridState.isScrollInProgress, isDraggingThumb, canFastScroll) {
        if (!canFastScroll) {
            thumbVisible = false
        } else if (gridState.isScrollInProgress || isDraggingThumb) {
            thumbVisible = true
        } else if (thumbVisible) {
            delay(1100L)
            thumbVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height }
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomContentPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Optional slim banner on Android 14+ when user selected "Allow limited access"
            if (videoPermissionState == VideoPermissionState.LIMITED) {
                item(
                    key = "limited_access_banner",
                    span = { GridItemSpan(2) },
                    contentType = "limited_banner"
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.glassSurface,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 2.dp)
                            .testTag("video_limited_access_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.limitedAccessBannerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRequestVideoPermissionAndScan,
                                modifier = Modifier.testTag("video_manage_access_button")
                            ) {
                                Text(
                                    text = strings.manageAccessLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accentText
                                )
                            }
                        }
                    }
                }
            }

            // Header row matching reference video: "54 videos" on left + Folder menu icon on right
            item(key = "videos_header", span = { GridItemSpan(2) }, contentType = "video_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (activeFolderFilter != null) {
                                "$activeFolderFilter · ${strings.videosCount(visibleVideos.size)}"
                            } else {
                                strings.videosCount(visibleVideos.size)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            IconButton(
                                onClick = { folderMenuExpanded = true },
                                modifier = Modifier.testTag("videos_folder_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = strings.browseVideoFoldersLabel,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = folderMenuExpanded,
                                onDismissRequest = { folderMenuExpanded = false },
                                containerColor = palette.sheetBg
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.browseVideoFoldersLabel, color = palette.textPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accentText)
                                    },
                                    onClick = {
                                        folderMenuExpanded = false
                                        showFoldersSheet = true
                                    },
                                    modifier = Modifier.testTag("videos_menu_browse_folders")
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.pickFolderManuallyLabel, color = palette.textPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, tint = palette.accentText)
                                    },
                                    onClick = {
                                        folderMenuExpanded = false
                                        folderPickerLauncher.launch(null)
                                    },
                                    modifier = Modifier.testTag("videos_menu_pick_folder")
                                )
                            }
                        }
                    }

                    if (activeFolderFilter != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .padding(top = 2.dp, bottom = 4.dp)
                                .clickable { activeFolderFilter = null }
                                .testTag("video_clear_folder_filter")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.allVideosChipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentText
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.clear,
                                    tint = palette.accentText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (visibleVideos.isEmpty()) {
                item(key = "videos_not_found", span = { GridItemSpan(2) }, contentType = "video_empty") {
                    VideoNotFoundEmptyState(
                        hasHiddenVideos = hiddenVideosCount > 0,
                        onOpenHiddenFiles = onOpenHiddenFiles,
                        onPickFolderManually = { folderPickerLauncher.launch(null) }
                    )
                }
            } else {
                gridItems(visibleVideos, key = { "vid_${it.id}" }, contentType = { "video_card" }) { video ->
                    LarkVideoGridCard(
                        video = video,
                        onClick = { onOpenVideo(video) },
                        onHide = { onHideVideo(video.id) },
                        onDelete = { onDeleteVideo(video.id) }
                    )
                }
            }
        }

        // Sleek draggable right-edge fast-scroll thumb matching video 00:07–00:10
        val density = LocalDensity.current
        val thumbHeightPx = with(density) { 46.dp.toPx() }
        val usableHeight = (containerHeightPx - thumbHeightPx - with(density) { (bottomContentPadding + 16.dp).toPx() })
            .coerceAtLeast(1f)
        val activeFraction = if (isDraggingThumb) dragFraction else scrollFraction
        val headerItemsCount = (if (videoPermissionState == VideoPermissionState.LIMITED) 1 else 0) + 1

        AnimatedVisibility(
            visible = thumbVisible && canFastScroll,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 4.dp)
                .offset { IntOffset(x = 0, y = (activeFraction * usableHeight).roundToInt()) }
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.sheetBg.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .width(34.dp)
                    .height(46.dp)
                    .pointerInput(visibleVideos.size, headerItemsCount, usableHeight) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDraggingThumb = true
                                dragFraction = scrollFraction
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragFraction + (dragAmount / usableHeight)).coerceIn(0f, 1f)
                                dragFraction = next
                                val targetIndex = VideoLibraryHelpers.fastScrollFractionToGridIndex(
                                    fraction = next,
                                    totalItems = visibleVideos.size,
                                    headerOffset = headerItemsCount
                                )
                                scope.launch { gridState.scrollToItem(targetIndex) }
                            },
                            onDragEnd = { isDraggingThumb = false },
                            onDragCancel = { isDraggingThumb = false }
                        )
                    }
                    .testTag("videos_fast_scroll_thumb")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        tint = palette.accentText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showFoldersSheet) {
        VideoFoldersBottomSheet(
            folders = folders,
            totalCount = displaySource.size,
            activeFolder = activeFolderFilter,
            onSelectAll = {
                activeFolderFilter = null
                showFoldersSheet = false
            },
            onSelectFolder = { name ->
                activeFolderFilter = name
                showFoldersSheet = false
            },
            onPickFolderManually = {
                showFoldersSheet = false
                folderPickerLauncher.launch(null)
            },
            onDismiss = { showFoldersSheet = false }
        )
    }
}

@Composable
private fun AllowAllVideosEmptyState(
    hiddenVideosCount: Int,
    bottomContentPadding: Dp,
    onAllowAll: () -> Unit,
    onPickFolderManually: () -> Unit,
    onOpenHiddenFiles: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .padding(bottom = bottomContentPadding),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Stacked tilted preview cards echoing reference video 00:01
            Box(
                modifier = Modifier
                    .width(210.dp)
                    .height(112.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier
                        .offset(x = (-42).dp, y = 4.dp)
                        .rotate(-9f)
                        .size(width = 86.dp, height = 66.dp)
                ) {
                    Box(
                        modifier = Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    palette.secondary.copy(alpha = 0.55f),
                                    palette.accent.copy(alpha = 0.25f)
                                )
                            )
                        )
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier
                        .offset(x = 42.dp, y = 4.dp)
                        .rotate(9f)
                        .size(width = 86.dp, height = 66.dp)
                ) {
                    Box(
                        modifier = Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    palette.accent.copy(alpha = 0.50f),
                                    palette.secondary.copy(alpha = 0.30f)
                                )
                            )
                        )
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.sheetBg,
                    border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(width = 112.dp, height = 82.dp)
                        .shadow(10.dp, RoundedCornerShape(16.dp))
                ) {
                    Box(
                        modifier = Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    palette.accent.copy(alpha = 0.36f),
                                    palette.secondary.copy(alpha = 0.38f)
                                )
                            )
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = strings.allowAllVideosTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.allowAllVideosSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onAllowAll,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                modifier = Modifier.testTag("allow_all_videos_button")
            ) {
                Text(
                    text = strings.allowAllButtonLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = onPickFolderManually,
                modifier = Modifier.testTag("videos_empty_pick_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreateNewFolder,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.pickFolderManuallyLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentText
                )
            }

            if (hiddenVideosCount > 0) {
                TextButton(
                    onClick = onOpenHiddenFiles,
                    modifier = Modifier.testTag("videos_view_hidden_button")
                ) {
                    Text(
                        text = strings.viewHiddenFilesLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoNotFoundEmptyState(
    hasHiddenVideos: Boolean,
    onOpenHiddenFiles: () -> Unit,
    onPickFolderManually: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 72.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.glassSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(width = 76.dp, height = 56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = palette.textSecondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = strings.videoNotFoundTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = if (hasHiddenVideos) onOpenHiddenFiles else onPickFolderManually,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            modifier = Modifier.testTag("video_not_found_action_button")
        ) {
            Text(
                text = if (hasHiddenVideos) strings.viewHiddenFilesLabel else strings.pickFolderManuallyLabel,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun LarkVideoGridCard(
    video: VideoItem,
    onClick: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    var menuOpen by remember(video.id) { mutableStateOf(false) }

    val thumbShape = remember { RoundedCornerShape(12.dp) }
    val metaLine = remember(video.resolutionLabel, video.durationMs) {
        VideoLibraryHelpers.formatVideoMetaLine(
            resolutionLabel = video.resolutionLabel,
            durationText = TimeFormat.formatDuration(video.durationMs)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(thumbShape)
            .clickable(onClick = onClick)
            .testTag("video_item_${video.id}")
    ) {
        // Clean borderless 16:9 thumbnail (no play button overlay clutter!)
        VideoFrameThumbnail(
            video = video,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("video_menu_${video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = strings.options,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = palette.sheetBg
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.hideTrack, color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = palette.accentText)
                        },
                        onClick = {
                            menuOpen = false
                            onHide()
                        }
                    )
                    if (!video.isDemo) {
                        DropdownMenuItem(
                            text = { Text(strings.delete, color = DangerRed) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = DangerRed)
                            },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFrameThumbnail(
    video: VideoItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = SurWave.colors

    val cachedBitmap = remember(video.uri) { VideoThumbnailLoader.getCached(video.uri) }
    val loadedBitmap by produceState<Bitmap?>(initialValue = cachedBitmap, key1 = video.uri, key2 = video.thumbnailRes) {
        if (video.thumbnailRes != null) {
            value = null
            return@produceState
        }
        if (value == null) {
            value = VideoThumbnailLoader.load(context, video.uri)
        }
    }
    val imageAlpha by animateFloatAsState(
        targetValue = if (loadedBitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "video_thumb_alpha"
    )

    Box(
        modifier = modifier.background(
            if (palette.isDark) Color(0xFF1F2329) else palette.glassSurface
        )
    ) {
        if (video.thumbnailRes != null) {
            Image(
                painter = painterResource(video.thumbnailRes),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap!!.asImageBitmap(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(imageAlpha)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoFoldersBottomSheet(
    folders: List<VideoFolderSummary>,
    totalCount: Int,
    activeFolder: String?,
    onSelectAll: () -> Unit,
    onSelectFolder: (String) -> Unit,
    onPickFolderManually: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.sheetBg,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.videoFoldersSheetTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onPickFolderManually,
                    modifier = Modifier.testTag("video_folders_sheet_pick_manual")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        tint = palette.accentText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.pickFolderManuallyLabel, color = palette.accentText)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "all_videos_row") {
                    val selected = activeFolder == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) palette.accent.copy(alpha = 0.16f) else palette.glassSurface,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSelectAll)
                            .testTag("video_folder_item_all")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.allVideosChipLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = strings.videosCount(totalCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                items(folders, key = { "vfolder_${it.name}" }) { folder ->
                    val selected = activeFolder == folder.name
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) palette.accent.copy(alpha = 0.16f) else palette.glassSurface,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFolder(folder.name) }
                            .testTag("video_folder_item_${folder.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VideoFrameThumbnail(
                                video = folder.previewVideo,
                                modifier = Modifier
                                    .size(width = 72.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.videosCount(folder.count),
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
