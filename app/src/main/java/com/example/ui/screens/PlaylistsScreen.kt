package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.LibraryDensity
import com.example.data.model.PlaylistSummary
import com.example.data.model.Track
import com.example.ui.LibraryDetail
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackListRow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import com.example.ui.theme.VioletGlow

/**
 * Dedicated Playlists main menu tab (3rd bottom bar item beside Home & Library):
 * - Create custom playlists effortlessly
 * - Smart collections (Liked songs, Recently played, Most played, With Lyrics)
 * - Open any custom playlist to play, shuffle, rename, delete, or add any songs via multi-song picker!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    allTracks: List<Track>,
    playlists: List<PlaylistSummary>,
    favoriteIds: Set<String>,
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    tracksWithLyrics: List<Track>,
    customLyricsTrackIds: Set<String>,
    density: LibraryDensity,
    activeTrackId: String?,
    isPlaying: Boolean,
    selectedTrackIds: Set<String>,
    isMultiSelectMode: Boolean,
    bottomContentPadding: Dp,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddTracksToPlaylist: (Long, List<String>) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onToggleSelectTrack: (String) -> Unit,
    onStartMultiSelect: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTrackOptions: (Track, Long?) -> Unit,
    onOpenSmartCollection: (LibraryDetail) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = SurWave.colors

    var showCreateDialog by remember { mutableStateOf(false) }
    var activePlaylistId by remember { mutableStateOf<Long?>(null) }
    var showAddSongsSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val activePlaylist = activePlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    if (activePlaylist != null) {
        BackHandler { activePlaylistId = null }
        val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }
        val playlistTracks = remember(activePlaylist, trackMap) {
            activePlaylist.trackIds.mapNotNull { trackMap[it] }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { activePlaylistId = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = palette.textPrimary)
                    }
                    Text(
                        text = activePlaylist.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = strings.renamePlaylist, tint = palette.textSecondary)
                    }
                    IconButton(onClick = {
                        onDeletePlaylist(activePlaylist.id)
                        activePlaylistId = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deletePlaylist, tint = DangerRed)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (playlistTracks.isNotEmpty()) {
                        Button(
                            onClick = { onPlayTrack(playlistTracks.first(), playlistTracks) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.playAll, color = Color.White, maxLines = 1)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.glassSurface,
                            border = BorderStroke(1.dp, palette.glassBorder),
                            modifier = Modifier.weight(1f).clickable { onShufflePlay(playlistTracks) }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shuffleAll.substringBefore(" "), color = palette.textPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clickable { showAddSongsSheet = true }
                            .testTag("playlist_add_songs_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = strings.addSongsToPlaylist, tint = palette.accent, modifier = Modifier.size(18.dp))
                            if (playlistTracks.isEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addSongsToPlaylist, color = palette.accent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (playlistTracks.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.QueueMusic,
                            title = strings.emptyPlaylistTitle,
                            subtitle = strings.emptyPlaylistSubtitle,
                            actionLabel = strings.addSongsToPlaylist,
                            onAction = { showAddSongsSheet = true }
                        )
                    }
                }
            } else {
                items(playlistTracks, key = { "pl_t_${it.id}" }, contentType = { "track_row" }) { track ->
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
                                else onPlayTrack(track, playlistTracks)
                            },
                            onLongClick = { onStartMultiSelect(track.id) },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onMoreClick = { onOpenTrackOptions(track, activePlaylist.id) }
                        )
                    }
                }
            }
        }

        if (showAddSongsSheet) {
            val pickedIds = remember(activePlaylist) { mutableStateListOf<String>() }
            val existingSet = remember(activePlaylist) { activePlaylist.trackIds.toSet() }
            ModalBottomSheet(
                onDismissRequest = { showAddSongsSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = palette.sheetBg,
                contentColor = palette.textPrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 24.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.addSongsToPlaylist,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (pickedIds.isNotEmpty()) {
                                    onAddTracksToPlaylist(activePlaylist.id, pickedIds.toList())
                                }
                                showAddSongsSheet = false
                            },
                            enabled = pickedIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("confirm_add_songs_button")
                        ) {
                            Text("${strings.save} (${pickedIds.size})", color = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(allTracks.filterNot { it.id in existingSet }, key = { "pick_${it.id}" }) { track ->
                            val selected = track.id in pickedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) palette.accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        if (selected) pickedIds.remove(track.id)
                                        else pickedIds.add(track.id)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArtwork(
                                    track.artworkRes,
                                    track.artworkUri,
                                    Color(track.primaryGlowHex),
                                    track.title,
                                    Modifier.size(44.dp),
                                    10.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.localizedTitle(language), style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.localizedArtist(language), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) palette.accent else palette.glassSurfaceStrong),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showRenameDialog) {
            PlaylistNameDialog(
                title = strings.renamePlaylist,
                confirmLabel = strings.save,
                initialName = activePlaylist.name,
                onDismiss = { showRenameDialog = false },
                onConfirm = { newName ->
                    onRenamePlaylist(activePlaylist.id, newName)
                    showRenameDialog = false
                }
            )
        }
        return
    }

    // Main Playlists Tab View
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "pl_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.navPlaylists,
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("playlists_new_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.newPlaylist, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        item(key = "smart_header") {
            Text(
                text = strings.smartPlaylistsLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item(key = "smart_grid") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartCollectionCard(
                        icon = Icons.Rounded.Favorite,
                        title = strings.likedSongs,
                        countLabel = strings.songsCount(favoriteIds.size),
                        tint = CrimsonRose,
                        onClick = { onOpenSmartCollection(LibraryDetail.Favorites) },
                        modifier = Modifier.weight(1f)
                    )
                    SmartCollectionCard(
                        icon = Icons.Rounded.History,
                        title = strings.recentlyPlayed,
                        countLabel = strings.songsCount(recentlyPlayed.size),
                        tint = ElectricTeal,
                        onClick = { onOpenSmartCollection(LibraryDetail.RecentlyPlayed) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartCollectionCard(
                        icon = Icons.Rounded.TrendingUp,
                        title = strings.mostPlayed,
                        countLabel = strings.songsCount(mostPlayed.size),
                        tint = AmberGold,
                        onClick = { onOpenSmartCollection(LibraryDetail.MostPlayed) },
                        modifier = Modifier.weight(1f)
                    )
                    SmartCollectionCard(
                        icon = Icons.Rounded.Lyrics,
                        title = strings.withLyrics,
                        countLabel = strings.songsCount(tracksWithLyrics.size),
                        tint = VioletGlow,
                        onClick = { onOpenSmartCollection(LibraryDetail.WithLyrics) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        item(key = "custom_header") {
            Text(
                text = strings.myPlaylistsLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        if (playlists.isEmpty()) {
            item(key = "empty_custom_pl") {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.QueueMusic,
                        title = strings.newPlaylist,
                        subtitle = strings.emptyPlaylistSubtitle,
                        actionLabel = strings.create,
                        onAction = { showCreateDialog = true }
                    )
                }
            }
        } else {
            items(playlists, key = { "custom_pl_${it.id}" }, contentType = { "playlist_row" }) { playlist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.glassSurface)
                        .clickable { activePlaylistId = playlist.id }
                        .padding(12.dp)
                        .testTag("playlist_card_${playlist.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        playlist.coverRes,
                        playlist.coverUri,
                        palette.accent,
                        playlist.name,
                        Modifier.size(54.dp),
                        14.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.songsCount(playlist.trackIds.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(onClick = {
                        val map = allTracks.associateBy { it.id }
                        val list = playlist.trackIds.mapNotNull { map[it] }
                        if (list.isNotEmpty()) onPlayTrack(list.first(), list)
                        else activePlaylistId = playlist.id
                    }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = strings.playAll, tint = palette.accent)
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = strings.newPlaylist,
            confirmLabel = strings.create,
            initialName = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun SmartCollectionCard(
    icon: ImageVector,
    title: String,
    countLabel: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SurWave.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.glassSurface)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.65f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1
            )
        }
    }
}
