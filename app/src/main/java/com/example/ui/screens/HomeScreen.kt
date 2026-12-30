package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.Track
import com.example.data.util.LibraryGrouper
import com.example.ui.components.GlassSurfaceBox
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave

/**
 * Editorial Retro Music-inspired Home screen matching Screenshot_2026_1223_204702_2efc9e64.jpg:
 * - Clean centered two-tone brand title ("SurWave") with NO Search/Settings clutter on Home
 * - Welcome greeting with circular profile badge
 * - 2x2 Quick Action rounded pills (History | Last added / Most played | Shuffle)
 * - Suggestions bento collage (tall New Music Mix + 2 stacked + big featured + horizontal strip)
 * - Top artists (circular avatars), Top albums (rounded square), Recent artists, Recent albums
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    tracks: List<Track>,
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    playCountMap: Map<String, Int>,
    userName: String,
    userAvatarUri: String? = null,
    topArtistsCustom: List<String> = emptyList(),
    topAlbumsCustom: List<String> = emptyList(),
    hasAudioPermission: Boolean,
    permissionBannerDismissed: Boolean,
    bottomContentPadding: Dp,
    onSaveUserName: (String) -> Unit,
    onPickUserAvatar: (Uri) -> Unit = {},
    onClearUserAvatar: () -> Unit = {},
    onSaveTopArtistsCustom: (List<String>) -> Unit = {},
    onSaveTopAlbumsCustom: (List<String>) -> Unit = {},
    onPlayTrack: (Track, List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLastAdded: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onOpenAllArtists: () -> Unit,
    onOpenAllAlbums: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onRequestAudioScan: () -> Unit,
    onDismissScanBanner: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = SurWave.colors

    var suggestionSeed by remember { mutableIntStateOf(0) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showEditArtistsSheet by remember { mutableStateOf(false) }
    var showEditAlbumsSheet by remember { mutableStateOf(false) }
    var draftName by remember(userName) { mutableStateOf(userName) }
    val displayName = userName.ifBlank {
        if (language.code == "bn") "আপনার নাম" else "User Name"
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onPickUserAvatar)
    }

    if (tracks.isNotEmpty()) {
        com.example.util.StartupProfiler.markOnce("home_first_visible_tracks", "count=${tracks.size}")
    }

    val suggestedTracks = remember(tracks, suggestionSeed) {
        if (tracks.isEmpty()) emptyList()
        else {
            val offset = (suggestionSeed * 3) % tracks.size
            (tracks.drop(offset) + tracks.take(offset)).take(10)
        }
    }

    val homeSections by produceState(
        initialValue = HomeDerivedSections(),
        key1 = Triple(tracks, playCountMap, recentlyPlayed)
    ) {
        value = withContext(Dispatchers.Default) {
            if (tracks.isEmpty()) {
                HomeDerivedSections()
            } else {
                val artists = LibraryGrouper.groupArtists(
                    tracks = tracks,
                    sortOption = com.example.data.model.GroupSortOption.MOST_PLAYED,
                    ascending = false,
                    playCounts = playCountMap
                ).ifEmpty { LibraryGrouper.groupArtists(tracks) }
                val albums = LibraryGrouper.groupAlbums(
                    tracks = tracks,
                    sortOption = com.example.data.model.GroupSortOption.MOST_PLAYED,
                    ascending = false,
                    playCounts = playCountMap
                ).ifEmpty { LibraryGrouper.groupAlbums(tracks) }
                val recentSource = if (recentlyPlayed.isNotEmpty()) recentlyPlayed else tracks.sortedByDescending { it.dateAddedSec }
                val rArtists = LibraryGrouper.groupArtists(recentSource).take(10)
                val rAlbums = LibraryGrouper.groupAlbums(recentSource).take(10)
                HomeDerivedSections(
                    allArtists = artists,
                    allAlbums = albums,
                    recentArtists = rArtists,
                    recentAlbums = rAlbums
                )
            }
        }
        if (value.allArtists.isNotEmpty()) {
            com.example.util.StartupProfiler.markOnce("home_top_artists_ready", "count=${value.allArtists.size}")
        }
    }

    val allArtistsGrouped = homeSections.allArtists
    val allAlbumsGrouped = homeSections.allAlbums
    val recentArtists = homeSections.recentArtists
    val recentAlbums = homeSections.recentAlbums

    val topArtists = remember(allArtistsGrouped, topArtistsCustom) {
        if (topArtistsCustom.isEmpty()) {
            allArtistsGrouped.take(10)
        } else {
            val byName = allArtistsGrouped.associateBy { it.name }
            val pinned = topArtistsCustom.mapNotNull { byName[it] }
            val rest = allArtistsGrouped.filter { it.name !in topArtistsCustom }
            (pinned + rest).take(10)
        }
    }

    val topAlbums = remember(allAlbumsGrouped, topAlbumsCustom) {
        if (topAlbumsCustom.isEmpty()) {
            allAlbumsGrouped.take(10)
        } else {
            val byName = allAlbumsGrouped.associateBy { it.name }
            val pinned = topAlbumsCustom.mapNotNull { byName[it] }
            val rest = allAlbumsGrouped.filter { it.name !in topAlbumsCustom }
            (pinned + rest).take(10)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomContentPadding)
    ) {
        // Clean two-tone centered app title (matches Retro Music top header; NO Search/Settings here!)
        item(key = "home_brand_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = palette.textPrimary, fontWeight = FontWeight.Medium)) {
                            append("Sur")
                        }
                        withStyle(SpanStyle(color = palette.accentText, fontWeight = FontWeight.Bold)) {
                            append("Wave")
                        }
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Clean Welcome Greeting directly on ambient background (no glass pill)
        item(key = "home_welcome") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        draftName = userName
                        showEditNameDialog = true
                    }
                    .padding(vertical = 6.dp)
                    .testTag("home_welcome_edit_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(54.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!userAvatarUri.isNullOrBlank()) {
                        AsyncImage(
                            model = userAvatarUri,
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(2.dp, palette.accent.copy(alpha = 0.7f), CircleShape)
                        )
                    } else if (userName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(2.dp, palette.accentText.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = userName.trim().take(1).uppercase(),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = palette.accentText
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = strings.editNameTitle,
                            tint = palette.accentText,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.welcomeLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textSecondary,
                        letterSpacing = 0.2.sp
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayName,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 29.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = strings.editNameTitle,
                            tint = palette.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            if (showEditNameDialog) {
                AlertDialog(
                    onDismissRequest = { showEditNameDialog = false },
                    containerColor = palette.sheetBg,
                    titleContentColor = palette.textPrimary,
                    title = { Text(strings.editNameTitle) },
                    text = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Profile Photo Picker Preview (zero-permission Android Photo Picker)
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent.copy(alpha = 0.16f))
                                    .border(2.dp, palette.accent.copy(alpha = 0.65f), CircleShape)
                                    .clickable {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("edit_profile_avatar_preview"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!userAvatarUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = userAvatarUri,
                                        contentDescription = displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = strings.changePhotoLabel,
                                        tint = palette.accentText,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("change_profile_photo_button")
                                ) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.changePhotoLabel, color = palette.accentText, style = MaterialTheme.typography.labelMedium)
                                }
                                if (!userAvatarUri.isNullOrBlank()) {
                                    TextButton(
                                        onClick = onClearUserAvatar,
                                        modifier = Modifier.testTag("remove_profile_photo_button")
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.removePhotoLabel, color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = draftName,
                                onValueChange = { if (it.length <= 28) draftName = it },
                                placeholder = { Text(strings.userNameHint, color = palette.textMuted) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.glassBorder,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    cursorColor = palette.accent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_user_name_input")
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                onSaveUserName(draftName.trim())
                                showEditNameDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("save_user_name_button")
                        ) {
                            Text(strings.save, color = palette.onAccent, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showEditNameDialog = false }) {
                            Text(strings.cancel, color = palette.textSecondary)
                        }
                    }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 2x2 Quick Action Rounded Pill Grid (History | Last added / Most played | Shuffle)
        item(key = "home_quick_grid") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeQuickPill(
                        icon = Icons.Rounded.History,
                        label = strings.historyLabel,
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f).testTag("home_pill_history")
                    )
                    HomeQuickPill(
                        icon = Icons.Rounded.LibraryAdd,
                        label = strings.lastAddedLabel,
                        onClick = onOpenLastAdded,
                        modifier = Modifier.weight(1f).testTag("home_pill_last_added")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeQuickPill(
                        icon = Icons.Rounded.TrendingUp,
                        label = strings.mostPlayed,
                        onClick = onOpenMostPlayed,
                        modifier = Modifier.weight(1f).testTag("home_pill_most_played")
                    )
                    HomeQuickPill(
                        icon = Icons.Rounded.Shuffle,
                        label = strings.shuffleAll.substringBefore(" ").ifBlank { "Shuffle" },
                        onClick = { onShufflePlay(tracks) },
                        modifier = Modifier.weight(1f).testTag("home_pill_shuffle")
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Optional local audio permission banner
        if (!hasAudioPermission && !permissionBannerDismissed) {
            item(key = "home_scan_banner") {
                GlassSurfaceBox(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = palette.accent.copy(alpha = 0.08f),
                    borderColor = palette.accent.copy(alpha = 0.28f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.scanBannerTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                                Text(strings.scanBannerSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onDismissScanBanner) {
                                Text(strings.dismissAction, color = palette.textSecondary)
                            }
                            Button(
                                onClick = onRequestAudioScan,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("scan_audio_button")
                            ) {
                                Text(strings.scanAction, color = palette.onAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }

        // Suggestions Bento Collage + Horizontal Thumbnails Strip
        if (suggestedTracks.isNotEmpty()) {
            item(key = "home_suggestions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.suggestionsLabel,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { suggestionSeed += 1 },
                        modifier = Modifier.testTag("home_refresh_suggestions")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = palette.accentText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // Bento Grid Row: [Bold Editorial New Music Mix] [2 stacked squares] [Big square]
                val t0 = suggestedTracks.getOrNull(0)
                val t1 = suggestedTracks.getOrNull(1)
                val t2 = suggestedTracks.getOrNull(2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left Tall Mix Card — matches reference: subtle dark/tinted rounded card with bold accent display title
                    Box(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.elevated.copy(alpha = if (palette.isDark) 0.72f else 0.90f))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        palette.accent.copy(alpha = if (palette.isDark) 0.16f else 0.14f),
                                        palette.accent.copy(alpha = if (palette.isDark) 0.08f else 0.06f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.18f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { onShufflePlay(suggestedTracks) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = strings.newMusicMixLabel,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 31.sp,
                            letterSpacing = (-0.5).sp,
                            color = palette.accentText
                        )
                    }

                    // Middle Column: 2 Stacked Squares
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (t0 != null) {
                            TrackArtwork(
                                artworkRes = t0.artworkRes,
                                artworkUri = t0.artworkUri,
                                fallbackColor = Color(t0.primaryGlowHex),
                                contentDescription = t0.localizedTitle(language),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clickable { onPlayTrack(t0, tracks) },
                                cornerRadius = 14.dp,
                                decodeSizePx = 144
                            )
                        }
                        if (t1 != null) {
                            TrackArtwork(
                                artworkRes = t1.artworkRes,
                                artworkUri = t1.artworkUri,
                                fallbackColor = Color(t1.primaryGlowHex),
                                contentDescription = t1.localizedTitle(language),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clickable { onPlayTrack(t1, tracks) },
                                cornerRadius = 14.dp,
                                decodeSizePx = 144
                            )
                        }
                    }

                    // Right Big Square Cover
                    if (t2 != null) {
                        TrackArtwork(
                            artworkRes = t2.artworkRes,
                            artworkUri = t2.artworkUri,
                            fallbackColor = Color(t2.primaryGlowHex),
                            contentDescription = t2.localizedTitle(language),
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                                .clickable { onPlayTrack(t2, tracks) },
                            cornerRadius = 18.dp,
                            decodeSizePx = 256
                        )
                    }
                }

                // Bottom Horizontal Thumbnails Strip
                val stripTracks = suggestedTracks.drop(3).ifEmpty { suggestedTracks }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(stripTracks, key = { "sug_strip_${it.id}" }) { track ->
                        TrackArtwork(
                            artworkRes = track.artworkRes,
                            artworkUri = track.artworkUri,
                            fallbackColor = Color(track.primaryGlowHex),
                            contentDescription = track.localizedTitle(language),
                            modifier = Modifier
                                .size(66.dp)
                                .clickable { onPlayTrack(track, tracks) },
                            cornerRadius = 14.dp,
                            decodeSizePx = 144
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Top Artists (large circular avatars + Edit button)
        if (topArtists.isNotEmpty()) {
            item(key = "home_top_artists") {
                HomeSectionRow(
                    title = strings.topArtistsLabel,
                    onArrowClick = onOpenAllArtists,
                    onEditClick = { showEditArtistsSheet = true },
                    editTestTag = "edit_top_artists_button"
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(topArtists, key = { "ta_${it.name}" }) { artist ->
                        HomeArtistCircleCard(
                            artist = artist,
                            languageCode = language.code,
                            onClick = { onOpenArtist(artist.name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Top Albums (large rounded square covers + Edit button)
        if (topAlbums.isNotEmpty()) {
            item(key = "home_top_albums") {
                HomeSectionRow(
                    title = strings.topAlbumsLabel,
                    onArrowClick = onOpenAllAlbums,
                    onEditClick = { showEditAlbumsSheet = true },
                    editTestTag = "edit_top_albums_button"
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(topAlbums, key = { "talb_${it.name}" }) { album ->
                        HomeAlbumSquareCard(album = album, onClick = { onOpenAlbum(album.name) })
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Recent Artists
        if (recentArtists.isNotEmpty()) {
            item(key = "home_recent_artists") {
                HomeSectionRow(strings.recentArtistsLabel, onOpenAllArtists)
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(recentArtists, key = { "ra_${it.name}" }) { artist ->
                        HomeArtistCircleCard(
                            artist = artist,
                            languageCode = language.code,
                            onClick = { onOpenArtist(artist.name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Recent Albums
        if (recentAlbums.isNotEmpty()) {
            item(key = "home_recent_albums") {
                HomeSectionRow(strings.recentAlbumsLabel, onOpenAllAlbums)
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(recentAlbums, key = { "ralb_${it.name}" }) { album ->
                        HomeAlbumSquareCard(album = album, onClick = { onOpenAlbum(album.name) })
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showEditArtistsSheet) {
        TopSectionEditorSheet(
            title = strings.editTopArtists,
            allItems = allArtistsGrouped.map {
                EditableTopItem(
                    key = it.name,
                    label = if (language.code == "bn") it.nameBn else it.name,
                    subtitle = strings.songsCount(it.tracks.size),
                    artworkRes = it.artworkRes,
                    artworkUri = it.artworkUri,
                    glowHex = it.primaryGlowHex,
                    circular = true
                )
            },
            initialPinned = topArtistsCustom,
            onDismiss = { showEditArtistsSheet = false },
            onSave = {
                onSaveTopArtistsCustom(it)
                showEditArtistsSheet = false
            }
        )
    }

    if (showEditAlbumsSheet) {
        TopSectionEditorSheet(
            title = strings.editTopAlbums,
            allItems = allAlbumsGrouped.map {
                EditableTopItem(
                    key = it.name,
                    label = it.name,
                    subtitle = it.artist,
                    artworkRes = it.artworkRes,
                    artworkUri = it.artworkUri,
                    glowHex = it.primaryGlowHex,
                    circular = false
                )
            },
            initialPinned = topAlbumsCustom,
            onDismiss = { showEditAlbumsSheet = false },
            onSave = {
                onSaveTopAlbumsCustom(it)
                showEditAlbumsSheet = false
            }
        )
    }
}

private data class HomeDerivedSections(
    val allArtists: List<ArtistGroup> = emptyList(),
    val allAlbums: List<AlbumGroup> = emptyList(),
    val recentArtists: List<ArtistGroup> = emptyList(),
    val recentAlbums: List<AlbumGroup> = emptyList()
)

private data class EditableTopItem(
    val key: String,
    val label: String,
    val subtitle: String,
    val artworkRes: Int?,
    val artworkUri: String?,
    val glowHex: Long,
    val circular: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopSectionEditorSheet(
    title: String,
    allItems: List<EditableTopItem>,
    initialPinned: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    var pinned by remember(initialPinned) {
        mutableStateOf(initialPinned.filter { key -> allItems.any { it.key == key } })
    }
    val ordered = remember(allItems, pinned) {
        val byKey = allItems.associateBy { it.key }
        val p = pinned.mapNotNull { byKey[it] }
        val r = allItems.filter { it.key !in pinned }
        p + r
    }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                    Text(strings.pinnedCount(pinned.size), style = MaterialTheme.typography.bodySmall, color = palette.accent)
                }
                TextButton(
                    onClick = { pinned = emptyList() },
                    enabled = pinned.isNotEmpty()
                ) {
                    Text(strings.resetAutoOrder, color = if (pinned.isNotEmpty()) palette.textSecondary else palette.textMuted)
                }
            }
            Text(strings.topSectionEditHint, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(ordered, key = { "ed_${it.key}" }) { item ->
                    val pinIdx = pinned.indexOf(item.key)
                    val isPinned = pinIdx >= 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isPinned) palette.accent.copy(alpha = 0.14f) else palette.glassSurface)
                            .clickable {
                                pinned = if (isPinned) pinned - item.key else pinned + item.key
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            artworkRes = item.artworkRes,
                            artworkUri = item.artworkUri,
                            fallbackColor = Color(item.glowHex),
                            contentDescription = item.label,
                            modifier = Modifier
                                .size(42.dp)
                                .then(if (item.circular) Modifier.clip(CircleShape) else Modifier),
                            cornerRadius = if (item.circular) 21.dp else 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isPinned) {
                            IconButton(
                                onClick = {
                                    if (pinIdx > 0) {
                                        val m = pinned.toMutableList()
                                        val tmp = m[pinIdx - 1]
                                        m[pinIdx - 1] = m[pinIdx]
                                        m[pinIdx] = tmp
                                        pinned = m
                                    }
                                },
                                enabled = pinIdx > 0
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = if (pinIdx > 0) palette.textPrimary else palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (pinIdx < pinned.lastIndex) {
                                        val m = pinned.toMutableList()
                                        val tmp = m[pinIdx + 1]
                                        m[pinIdx + 1] = m[pinIdx]
                                        m[pinIdx] = tmp
                                        pinned = m
                                    }
                                },
                                enabled = pinIdx < pinned.lastIndex
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = if (pinIdx < pinned.lastIndex) palette.textPrimary else palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.textMuted.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = { onSave(pinned) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("save_top_section_button")
            ) {
                Text(strings.save, color = palette.onAccent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HomeQuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SurWave.colors
    GlassSurfaceBox(
        shape = RoundedCornerShape(50),
        containerColor = palette.glassSurface,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accentText,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeSectionRow(
    title: String,
    onArrowClick: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    editTestTag: String? = null
) {
    val palette = SurWave.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onArrowClick)
            .padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (onEditClick != null) {
            IconButton(
                onClick = onEditClick,
                modifier = if (editTestTag != null) Modifier.testTag(editTestTag) else Modifier
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit $title",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        IconButton(onClick = onArrowClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = title,
                tint = palette.accentText,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun HomeArtistCircleCard(
    artist: ArtistGroup,
    languageCode: String,
    onClick: () -> Unit
) {
    val palette = SurWave.colors
    Column(
        modifier = Modifier
            .width(118.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TrackArtwork(
            artworkRes = artist.artworkRes,
            artworkUri = artist.artworkUri,
            fallbackColor = Color(artist.primaryGlowHex),
            contentDescription = artist.name,
            modifier = Modifier
                .size(112.dp)
                .aspectRatio(1f)
                .clip(CircleShape),
            cornerRadius = 56.dp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (languageCode == "bn") artist.nameBn else artist.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun HomeAlbumSquareCard(
    album: AlbumGroup,
    onClick: () -> Unit
) {
    val palette = SurWave.colors
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        TrackArtwork(
            artworkRes = album.artworkRes,
            artworkUri = album.artworkUri,
            fallbackColor = Color(album.primaryGlowHex),
            contentDescription = album.name,
            modifier = Modifier.size(136.dp),
            cornerRadius = 16.dp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
