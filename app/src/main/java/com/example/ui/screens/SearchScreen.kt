package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.Track
import com.example.data.util.LibraryGrouper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TrackListRow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    query: String,
    recentSearches: List<String>,
    tracks: List<Track>,
    activeTrackId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    selectedTrackIds: Set<String>,
    isMultiSelectMode: Boolean,
    bottomContentPadding: Dp,
    onQueryChange: (String) -> Unit,
    onCommitSearch: (String) -> Unit,
    onClearRecent: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleSelectTrack: (String) -> Unit,
    onStartMultiSelect: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenFolder: (String, String) -> Unit,
    videos: List<com.example.data.model.VideoItem> = emptyList(),
    onOpenVideo: (com.example.data.model.VideoItem) -> Unit = {},
    onClose: (() -> Unit)? = null,
    density: com.example.data.model.LibraryDensity = com.example.data.model.LibraryDensity.MEDIUM,
    customLyricsTrackIds: Set<String> = emptySet()
) {
    if (onClose != null) {
        BackHandler { onClose() }
    }
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val results = remember(tracks, query) { LibraryGrouper.filterTracks(tracks, query) }
    val matchingVideos = remember(videos, query) {
        val q = query.trim()
        if (q.isBlank()) emptyList()
        else videos.filter { !it.isDemo && it.title.contains(q, ignoreCase = true) }
    }
    val matchingAlbums = remember(tracks, query) {
        if (query.isBlank()) emptyList()
        else LibraryGrouper.groupAlbums(tracks).filter {
            it.name.contains(query.trim(), ignoreCase = true) ||
                it.artist.contains(query.trim(), ignoreCase = true)
        }
    }
    val matchingFolders = remember(tracks, query) {
        if (query.isBlank()) emptyList()
        else LibraryGrouper.groupFolders(tracks).filter {
            it.name.contains(query.trim(), ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (onClose != null) 8.dp else 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("search_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back,
                            tint = palette.textPrimary
                        )
                    }
                }
                Text(
                    text = strings.navSearch,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(strings.searchHint, color = palette.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onCommitSearch(query) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.glassSurface,
                    unfocusedContainerColor = palette.glassSurface,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.glassBorder,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("search_input")
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        if (query.isBlank()) {
            if (recentSearches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.recentSearches, style = MaterialTheme.typography.titleSmall, color = palette.textSecondary, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearRecent) {
                            Text(strings.clearAll, color = CrimsonRose)
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentSearches.forEach { term ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.glassSurface,
                                border = BorderStroke(1.dp, palette.glassBorder),
                                modifier = Modifier.clickable { onQueryChange(term) }
                            ) {
                                Text(term, color = palette.textPrimary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }

            item {
                Text(strings.quickPicks, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(8.dp))
            }
            items(tracks.take(12), key = { "search_pick_${it.id}" }, contentType = { "track_row" }) { track ->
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
                            else onPlayTrack(track, tracks)
                        },
                        onLongClick = { onStartMultiSelect(track.id) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onMoreClick = { onOpenTrackOptions(track) }
                    )
                }
            }
        } else {
            if (results.isEmpty() && matchingVideos.isEmpty() && matchingAlbums.isEmpty() && matchingFolders.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyStateCard(Icons.Rounded.Search, strings.noResultsTitle, strings.noResultsSubtitle)
                    }
                }
            } else {
                // 1. SONGS
                if (results.isNotEmpty()) {
                    item {
                        Text(strings.tabSongs, style = MaterialTheme.typography.titleSmall, color = palette.accentText, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    }
                    items(results, key = { "sr_${it.id}" }, contentType = { "track_row" }) { track ->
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
                                    else {
                                        onCommitSearch(query)
                                        onPlayTrack(track, results)
                                    }
                                },
                                onLongClick = { onStartMultiSelect(track.id) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onMoreClick = { onOpenTrackOptions(track) }
                            )
                        }
                    }
                }

                // 2. VIDEOS
                if (matchingVideos.isNotEmpty()) {
                    item {
                        Text(strings.tabVideos, style = MaterialTheme.typography.titleSmall, color = palette.secondary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    }
                    items(matchingVideos, key = { "sv_${it.id}" }, contentType = { "video_row" }) { video ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.glassSurface)
                                .clickable {
                                    onCommitSearch(query)
                                    onOpenVideo(video)
                                }
                                .padding(10.dp)
                                .testTag("search_video_${video.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SearchVideoThumbnail(
                                video = video,
                                modifier = Modifier
                                    .size(width = 68.dp, height = 40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    text = com.example.data.util.VideoLibraryHelpers.formatVideoMetaLine(
                                        video.resolutionLabel,
                                        com.example.data.util.TimeFormat.formatDuration(video.durationMs)
                                    ),
                                    color = palette.textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 3. ALBUMS
                if (matchingAlbums.isNotEmpty()) {
                    item {
                        Text(strings.tabAlbums, style = MaterialTheme.typography.titleSmall, color = ElectricTeal, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    }
                    items(matchingAlbums, key = { "sa_${it.name}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.glassSurface)
                                .clickable {
                                    onCommitSearch(query)
                                    onOpenAlbum(album.name)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Album, contentDescription = null, tint = CrimsonRose)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(album.name, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                                Text(album.artist, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // 4. FOLDERS
                if (matchingFolders.isNotEmpty()) {
                    item {
                        Text(strings.tabFolders, style = MaterialTheme.typography.titleSmall, color = AmberGold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    }
                    items(matchingFolders, key = { "sf_${it.path}" }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.glassSurface)
                                .clickable {
                                    onCommitSearch(query)
                                    onOpenFolder(folder.path, folder.name)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = AmberGold)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(folder.name, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchVideoThumbnail(
    video: com.example.data.model.VideoItem,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val palette = SurWave.colors
    val cached = remember(video.uri) { com.example.data.util.VideoThumbnailLoader.getCached(video.uri) }
    val bitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = cached, key1 = video.uri) {
        if (value == null) value = com.example.data.util.VideoThumbnailLoader.load(context, video.uri)
    }
    Box(
        modifier = modifier.background(if (palette.isDark) androidx.compose.ui.graphics.Color(0xFF1F2329) else palette.glassSurface)
    ) {
        val bmp = bitmap
        if (bmp != null) {
            androidx.compose.foundation.Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = video.title,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.align(Alignment.Center).size(16.dp)
            )
        }
    }
}
