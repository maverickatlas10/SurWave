package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.util.LrcParser
import com.example.data.util.TimeFormat
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurWave

private data class EditableLrcRow(
    val id: Int,
    val timeMs: Long?,
    val text: String
)

private enum class LrcEditorMode { SIMPLE, SYNCED }

@Composable
fun LrcStudioDialog(
    trackTitle: String,
    initialLrc: String,
    currentPositionMs: Long,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSave: (String) -> Unit,
    onExported: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val context = LocalContext.current

    var mode by remember { mutableStateOf(LrcEditorMode.SYNCED) }
    var simpleText by remember(initialLrc) { mutableStateOf(initialLrc) }
    var nextId by remember { mutableIntStateOf(1) }

    val syncedRows = remember(initialLrc) {
        val list = mutableStateListOf<EditableLrcRow>()
        val parsed = LrcParser.parse(initialLrc)
        if (parsed.isEmpty()) {
            list.add(EditableLrcRow(0, 0L, ""))
        } else {
            parsed.forEachIndexed { idx, line ->
                list.add(EditableLrcRow(idx + 1, line.timeMs, line.text))
            }
        }
        list
    }
    var activeRowIdx by remember { mutableIntStateOf(0) }

    fun buildLrcFromRows(): String =
        syncedRows.filter { it.text.isNotBlank() }.joinToString("\n") { row ->
            val stamp = LrcParser.formatTimestamp(row.timeMs ?: 0L)
            "[$stamp]${row.text.trim()}"
        }

    fun currentOutputLrc(): String =
        if (mode == LrcEditorMode.SIMPLE) simpleText.trim() else buildLrcFromRows()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let {
            val content = currentOutputLrc()
            runCatching {
                context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w ->
                    w.write(content)
                }
            }.onSuccess {
                onExported(strings.lrcExported)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar matching LRC Studio reference
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = palette.textPrimary)
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.glassSurface,
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf(
                                LrcEditorMode.SIMPLE to strings.lyricsSimpleMode,
                                LrcEditorMode.SYNCED to strings.lyricsSyncedMode
                            ).forEach { (m, label) ->
                                val selected = mode == m
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) palette.card else Color.Transparent)
                                        .clickable {
                                            if (m == LrcEditorMode.SYNCED && mode == LrcEditorMode.SIMPLE) {
                                                val parsed = LrcParser.parse(simpleText)
                                                syncedRows.clear()
                                                parsed.forEachIndexed { i, line ->
                                                    syncedRows.add(EditableLrcRow(nextId++, line.timeMs, line.text))
                                                }
                                                if (syncedRows.isEmpty()) {
                                                    syncedRows.add(EditableLrcRow(nextId++, 0L, ""))
                                                }
                                            } else if (m == LrcEditorMode.SIMPLE && mode == LrcEditorMode.SYNCED) {
                                                simpleText = buildLrcFromRows()
                                            }
                                            mode = m
                                        }
                                        .padding(horizontal = 16.dp, vertical = 7.dp)
                                        .testTag("lrc_mode_${m.name.lowercase()}")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.textPrimary else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            val safe = trackTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "lyrics" }
                            exportLauncher.launch("$safe.lrc")
                        }
                    ) {
                        Icon(Icons.Rounded.SaveAlt, contentDescription = strings.exportLrc, tint = ElectricTeal)
                    }

                    Surface(
                        shape = CircleShape,
                        color = SuccessGreen,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onSave(currentOutputLrc()) }
                            .testTag("lrc_save_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, contentDescription = strings.save, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (mode == LrcEditorMode.SIMPLE) {
                    OutlinedTextField(
                        value = simpleText,
                        onValueChange = { simpleText = it },
                        placeholder = { Text(strings.lyricsEditorHint, color = palette.textMuted) },
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SuccessGreen,
                            unfocusedBorderColor = palette.glassBorder,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = SuccessGreen
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("lrc_simple_input")
                    )
                } else {
                    Text(
                        text = strings.tapStampHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(syncedRows, key = { _, row -> row.id }) { idx, row ->
                            val isActive = idx == activeRowIdx
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActive) SuccessGreen.copy(alpha = 0.14f) else palette.card,
                                border = BorderStroke(
                                    1.dp,
                                    if (isActive) SuccessGreen else palette.glassBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeRowIdx = idx }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Tap stopwatch to stamp current playback time!
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (row.timeMs != null) SuccessGreen.copy(alpha = 0.2f) else palette.glassSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (row.timeMs != null) SuccessGreen else palette.glassBorder
                                        ),
                                        modifier = Modifier
                                            .clickable {
                                                syncedRows[idx] = row.copy(timeMs = currentPositionMs)
                                                activeRowIdx = (idx + 1).coerceAtMost(syncedRows.lastIndex)
                                            }
                                            .testTag("lrc_stamp_$idx")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Timer,
                                                contentDescription = "Stamp time",
                                                tint = if (row.timeMs != null) SuccessGreen else palette.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = row.timeMs?.let { LrcParser.formatTimestamp(it) } ?: "--:--",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (row.timeMs != null) SuccessGreen else palette.textMuted
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    OutlinedTextField(
                                        value = row.text,
                                        onValueChange = { updated ->
                                            syncedRows[idx] = row.copy(text = updated)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color.Transparent,
                                            unfocusedBorderColor = Color.Transparent,
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary,
                                            cursorColor = SuccessGreen
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )

                                    IconButton(
                                        onClick = {
                                            if (syncedRows.size > 1) syncedRows.removeAt(idx)
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = strings.delete,
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.glassSurface,
                                border = BorderStroke(1.dp, ElectricTeal.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        syncedRows.add(EditableLrcRow(nextId++, currentPositionMs, ""))
                                        activeRowIdx = syncedRows.lastIndex
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.addLine, color = ElectricTeal, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    // Bottom Mini Playback Transport Bar matching reference
                    Surface(
                        color = palette.elevated,
                        border = BorderStroke(1.dp, palette.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onTogglePlayPause,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(CrimsonRose)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = { onSeekTo((currentPositionMs - 2000L).coerceAtLeast(0L)) }) {
                                    Icon(Icons.Rounded.FastRewind, contentDescription = "-2s", tint = palette.textPrimary)
                                }
                                IconButton(onClick = { onSeekTo(currentPositionMs + 2000L) }) {
                                    Icon(Icons.Rounded.FastForward, contentDescription = "+2s", tint = palette.textPrimary)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SuccessGreen.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, SuccessGreen)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = LrcParser.formatTimestamp(currentPositionMs),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
