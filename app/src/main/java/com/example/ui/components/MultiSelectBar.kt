package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PlaylistSummary
import com.example.data.model.Track
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurWave

@Composable
fun MultiSelectBottomBar(
    selectedCount: Int,
    onOptions: () -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onSelectInBetween: () -> Unit,
    onInvert: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_select_bottom_bar"),
        shape = RoundedCornerShape(22.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
        tonalElevation = 10.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.selectedCount(selectedCount),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                MultiSelectChip(Icons.Rounded.SelectAll, strings.selectAll, onSelectAll)
                Spacer(modifier = Modifier.width(6.dp))
                MultiSelectChip(Icons.Rounded.UnfoldMore, strings.selectInBetween, onSelectInBetween)
                Spacer(modifier = Modifier.width(6.dp))
                MultiSelectChip(Icons.Rounded.SwapVert, strings.invertSelection, onInvert)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MultiBarButton(Icons.Rounded.MoreHoriz, strings.options, SuccessGreen, enabled = selectedCount > 0, onClick = onOptions)
                MultiBarButton(Icons.Rounded.Deselect, strings.deselectAll, palette.textSecondary, enabled = selectedCount > 0, onClick = onDeselectAll)
                MultiBarButton(Icons.Rounded.Close, strings.cancel, palette.textPrimary, enabled = true, onClick = onClose)
            }
        }
    }
}

@Composable
private fun MultiSelectChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SurWave.colors.glassSurface,
        border = BorderStroke(1.dp, SurWave.colors.glassBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = SurWave.colors.textPrimary, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = SurWave.colors.textPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun MultiBarButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val color = if (enabled) tint else SurWave.colors.textMuted
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiSelectOptionsSheet(
    selectedTracks: List<Track>,
    playlists: List<PlaylistSummary>,
    onDismiss: () -> Unit,
    onShuffleSelected: () -> Unit,
    onPlayNextSelected: () -> Unit,
    onAddToQueueSelected: () -> Unit,
    onAddToPlaylist: (PlaylistSummary) -> Unit,
    onCreatePlaylistWithTracks: (String) -> Unit,
    onAddFavorites: () -> Unit,
    onRemoveFavorites: () -> Unit,
    onEditTags: () -> Unit,
    onShareSelected: () -> Unit,
    onDeleteSelected: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }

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
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = strings.selectedCount(selectedTracks.size),
                style = MaterialTheme.typography.titleLarge,
                color = SuccessGreen
            )
            Spacer(modifier = Modifier.height(12.dp))

            MultiActionRow(Icons.Rounded.Shuffle, strings.advancedShuffle, SuccessGreen) {
                onShuffleSelected(); onDismiss()
            }
            MultiActionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, strings.playNext, palette.textPrimary) {
                onPlayNextSelected(); onDismiss()
            }
            MultiActionRow(Icons.AutoMirrored.Rounded.QueueMusic, strings.addToQueue, ElectricTeal) {
                onAddToQueueSelected(); onDismiss()
            }
            MultiActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, strings.addToPlaylist, palette.textPrimary) {
                showPlaylistPicker = true
            }
            MultiActionRow(Icons.Rounded.Favorite, strings.addFavoritesBatch, CrimsonRose) {
                onAddFavorites(); onDismiss()
            }
            MultiActionRow(Icons.Rounded.FavoriteBorder, strings.removeFavoritesBatch, palette.textSecondary) {
                onRemoveFavorites(); onDismiss()
            }
            MultiActionRow(Icons.Rounded.Edit, strings.editTags, palette.amber) {
                onDismiss(); onEditTags()
            }
            MultiActionRow(Icons.Rounded.Share, strings.share, ElectricTeal) {
                onShareSelected(); onDismiss()
            }
            if (onDeleteSelected != null && selectedTracks.any { !it.isDemo }) {
                MultiActionRow(
                    icon = androidx.compose.material.icons.Icons.Rounded.DeleteOutline,
                    label = strings.moveToTrashLabel,
                    tint = com.example.ui.theme.DangerRed
                ) {
                    onDismiss()
                    onDeleteSelected()
                }
            }
        }
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            title = { Text(strings.addToPlaylist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SuccessGreen.copy(alpha = 0.16f))
                            .clickable {
                                showPlaylistPicker = false
                                showCreateDialog = true
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = SuccessGreen)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.newPlaylist, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    }
                    playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.glassSurface)
                                .clickable {
                                    onAddToPlaylist(playlist)
                                    showPlaylistPicker = false
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = ElectricTeal)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(playlist.name, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = strings.newPlaylist,
            confirmLabel = strings.create,
            initialName = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreatePlaylistWithTracks(name)
                showCreateDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
private fun MultiActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = SurWave.colors.textPrimary)
    }
}
