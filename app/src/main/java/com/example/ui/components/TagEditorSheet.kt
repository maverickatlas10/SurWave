package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Track
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurWave

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagEditorSheet(
    tracks: List<Track>,
    onDismiss: () -> Unit,
    onSave: (
        title: String?,
        artist: String?,
        album: String?,
        albumArtist: String?,
        genre: String?,
        coverUri: Uri?
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val isSingle = tracks.size == 1
    val first = tracks.first()

    var title by remember(tracks) { mutableStateOf(if (isSingle) first.title else "") }
    var album by remember(tracks) { mutableStateOf(if (isSingle) first.album else "") }
    var artist by remember(tracks) { mutableStateOf(if (isSingle) first.artist else "") }
    var albumArtist by remember(tracks) { mutableStateOf(if (isSingle) first.albumArtist else "") }
    var genre by remember(tracks) { mutableStateOf(if (isSingle) first.genre else "") }
    var pickedCoverUri by remember { mutableStateOf<Uri?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedCoverUri = uri }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.sheetBg,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header with Save pill (matching video 0:35)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.tagEditorTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    if (!isSingle) {
                        Text(strings.editingMultipleSongs(tracks.size), style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                    }
                }
                Button(
                    onClick = {
                        onSave(
                            if (isSingle) title.trim().ifBlank { null } else null,
                            artist.trim().ifBlank { null },
                            album.trim().ifBlank { null },
                            albumArtist.trim().ifBlank { null },
                            genre.trim().ifBlank { null },
                            pickedCoverUri
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("tag_editor_save_button")
                ) {
                    Text(strings.save, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            if (!isSingle) {
                Text(strings.tagBatchNote, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }

            if (isSingle) {
                TagField(strings.tagTitleLabel, title, { title = it })
            }
            TagField(strings.tagArtistLabel, artist, { artist = it })
            TagField(strings.tagAlbumLabel, album, { album = it })
            TagField(strings.tagAlbumArtistLabel, albumArtist, { albumArtist = it })
            TagField(strings.tagGenreLabel, genre, { genre = it })

            // Cover Art Picker matching video 0:35
            Text(strings.changeCover, style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.glassSurfaceStrong)
                        .clickable {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    TrackArtwork(
                        artworkRes = if (pickedCoverUri == null) first.artworkRes else null,
                        artworkUri = pickedCoverUri?.toString() ?: first.artworkUri,
                        fallbackColor = Color(first.primaryGlowHex),
                        contentDescription = strings.changeCover,
                        modifier = Modifier.matchParentSize(),
                        cornerRadius = 14.dp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.glassSurface,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier
                        .clickable {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .testTag("tag_editor_cover_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.changeCover, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            // Read-only File path box (matching video 0:35!)
            if (isSingle) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.glassSurface)
                        .padding(12.dp)
                ) {
                    Text(strings.filePathLabel, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (first.isDemo) "res://raw/${first.id}" else "${first.folderPath}/${first.title}.${first.formatLabel.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun TagField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    val palette = SurWave.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.glassBorder,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedLabelColor = palette.accent,
            unfocusedLabelColor = palette.textSecondary,
            cursorColor = palette.accent
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
