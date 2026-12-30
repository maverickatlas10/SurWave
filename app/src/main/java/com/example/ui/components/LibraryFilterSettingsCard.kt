package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LibraryFilterHelper
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave

/**
 * Modular Library Cleanup card embedded inside SettingsScreen:
 * - Minimum Audio Duration chips (Off, 15s, 30s, 60s, 2m) with live hidden track count badge
 * - Excluded Folders checklist (non-destructive, one-tap exclude/restore) + Rescan button
 */
@Composable
fun LibraryFilterSettingsCard(
    minDurationSec: Int,
    excludedFolders: Set<String>,
    availableFolders: List<Pair<String, String>>, // folderPath -> folderDisplayName
    hiddenCount: Int,
    onSelectMinDuration: (Int) -> Unit,
    onToggleExcludedFolder: (String) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.glassSurface,
        border = BorderStroke(1.dp, palette.glassBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = palette.accentText
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.libraryFiltersTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (hiddenCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = strings.hiddenTracksCountLabel(hiddenCount),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accentText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = strings.minDurationLabel,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilterHelper.DURATION_PRESETS_SEC.forEach { sec ->
                    val selected = minDurationSec == sec
                    val label = when (sec) {
                        0 -> strings.minDurationOff
                        120 -> "2m"
                        else -> "${sec}s"
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) palette.accent else palette.elevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) palette.accent else palette.glassBorder
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectMinDuration(sec) }
                            .testTag("filter_duration_$sec")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) palette.onAccent else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.divider.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOff,
                    contentDescription = null,
                    tint = palette.textSecondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.excludedFoldersTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRescan,
                    modifier = Modifier.testTag("filter_rescan_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.rescanNowLabel)
                }
            }

            if (availableFolders.isEmpty()) {
                Text(
                    text = strings.excludedFoldersEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    availableFolders.take(12).forEach { (path, name) ->
                        val isExcluded = excludedFolders.any {
                            LibraryFilterHelper.normalizeFolderPath(it) ==
                                LibraryFilterHelper.normalizeFolderPath(path)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onToggleExcludedFolder(path) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isExcluded,
                                onCheckedChange = { onToggleExcludedFolder(path) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = palette.accent,
                                    checkmarkColor = palette.onAccent
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = path,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
