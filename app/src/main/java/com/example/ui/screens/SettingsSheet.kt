package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.playback.AdaptiveBufferPolicy
import com.example.playback.LivePlaybackCapabilities
import com.example.playback.LivePlaybackTier
import com.example.playback.OemFamily
import com.example.playback.PlaybackEngineBridge
import coil.compose.AsyncImage
import com.example.data.model.AccentPresets
import com.example.data.model.AppLanguage
import com.example.data.model.LibraryDensity
import com.example.data.model.NotificationStyleMode
import com.example.data.model.ThemeMode
import com.example.data.util.TimeFormat
import com.example.ui.components.AmbientAuraBackground
import com.example.ui.components.GlassSurfaceBox
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import com.example.ui.theme.VioletGlow

/**
 * Full-screen Lark-style Settings page matching Screenrecording_20261223_221219_64635df6.mp4:
 * - Soft tinted background with floating circular Back button and large bold "Settings" headline
 * - Group 1: Playtime, Backup & restore (JSON export/import)
 * - Group 2: Theme (opens interactive ThemeCustomizerScreen), Sleep timer
 * - Group 3: Hidden files, Playback settings (Hi-Res float audio, Stop-on-close, Speed, Glow, Rescan),
 *            Notification settings (opens system app notification settings), Language (English / বাংলা)
 * - Group 4: User Name (syncs with Home greeting!), About
 */
@Composable
fun SettingsScreen(
    language: AppLanguage,
    @Suppress("UNUSED_PARAMETER") themeMode: ThemeMode,
    accentId: String,
    density: LibraryDensity,
    userName: String,
    userAvatarUri: String? = null,
    glowIntensity: Float,
    stopOnTaskRemove: Boolean,
    hiResFloatOutput: Boolean,
    notificationStyleMode: NotificationStyleMode = NotificationStyleMode.SYSTEM_MEDIA,
    playbackSpeed: Float,
    totalPlaytimeMs: Long,
    sleepRemainingMs: Long,
    sleepEndOfTrack: Boolean,
    hiddenCount: Int,
    trashedCount: Int = 0,
    localCount: Int,
    demoCount: Int,
    savedVideoFolderCount: Int = 0,
    onDismiss: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSaveUserName: (String) -> Unit,
    onPickUserAvatar: (Uri) -> Unit = {},
    onClearUserAvatar: () -> Unit = {},
    onOpenThemeCustomizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHiddenFiles: () -> Unit,
    onOpenTrashBin: () -> Unit = {},
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onGlowChange: (Float) -> Unit,
    onStopOnCloseChange: (Boolean) -> Unit,
    onHiResFloatChange: (Boolean) -> Unit,
    onNotificationStyleModeChange: (NotificationStyleMode) -> Unit = {},
    onSpeedChange: (Float) -> Unit,
    onRescanAudio: () -> Unit,
    onScanVideosAuto: () -> Unit = {},
    onScanVideoFolder: (Uri) -> Unit = {},
    onImportVideoUris: (List<Uri>) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    previewTrack: com.example.data.model.Track? = null,
    previewIsPlaying: Boolean = false,
    previewPositionMs: Long = 0L,
    previewDurationMs: Long = 0L,
    onPreviewTogglePlayPause: () -> Unit = {},
    onPreviewPrev: () -> Unit = {},
    onPreviewNext: () -> Unit = {},
    crossfadeDurationSec: Int = 0,
    crossfadeOnManualSkip: Boolean = true,
    adaptiveAudioBufferEnabled: Boolean = true,
    onCrossfadeChange: (Int, Boolean) -> Unit = { _, _ -> },
    onAdaptiveBufferChange: (Boolean) -> Unit = {},
    onTriggerManualCrossfade: () -> Unit = {},
    minAudioDurationSec: Int = 0,
    excludedAudioFolders: Set<String> = emptySet(),
    availableAudioFolders: List<Pair<String, String>> = emptyList(),
    hiddenByFilterCount: Int = 0,
    onSelectMinDuration: (Int) -> Unit = {},
    onToggleExcludedFolder: (String) -> Unit = {}
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    var showPlaybackExpanded by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var draftName by remember(userName) { mutableStateOf(userName) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickUserAvatar) }

    val videoMultiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportVideoUris(uris)
        }
    }

    val videoFolderScanner = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onScanVideoFolder(treeUri)
        }
    }

    val themeSummary = remember(accentId, density, language, strings) {
        val preset = AccentPresets.byId(accentId)
        val accentName = if (language == AppLanguage.BANGLA) preset.labelBn else preset.labelEn
        val dLabel = when (density) {
            LibraryDensity.SMALL -> strings.densitySmall
            LibraryDensity.MEDIUM -> strings.densityMedium
            LibraryDensity.BIG -> strings.densityBig
        }
        "$accentName / $dLabel"
    }

    val timerSummary = when {
        sleepRemainingMs > 0L -> TimeFormat.formatCountdown(sleepRemainingMs)
        sleepEndOfTrack -> strings.timerEndOfTrack
        else -> strings.timerOff
    }

    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    AmbientAuraBackground(
        primaryColor = palette.accent,
        secondaryColor = palette.secondary,
        intensity = 0.85f
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Floating circular Back button (matches video top-left!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (palette.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onDismiss)
                    .testTag("settings_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.back,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )

            // Scan Audio & Video Card (user requested scan option right inside Settings!)
            SettingsCardGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.scanAudioVideoLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                            Text(strings.scanAudioVideoSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRescanAudio,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("settings_scan_audio_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.scanAudioOnlyLabel, color = palette.onAccent, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        Button(
                            onClick = onScanVideosAuto,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.secondary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("settings_scan_videos_button")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = palette.onSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.scanVideosLabel, color = palette.onSecondary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { videoMultiPicker.launch(arrayOf("video/*")) },
                            border = BorderStroke(1.dp, palette.glassBorderBright),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("settings_import_videos_button")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importVideosLabel, color = palette.textPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { videoFolderScanner.launch(null) },
                            border = BorderStroke(1.dp, palette.glassBorderBright),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("settings_link_video_folder_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.tabFolders, color = palette.textPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    val statusText = if (savedVideoFolderCount > 0) {
                        "${strings.localSongsFound(localCount, demoCount)} • ${strings.videoFoldersCount(savedVideoFolderCount)}"
                    } else {
                        strings.localSongsFound(localCount, demoCount)
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            // Group 1: Playtime & Backup & restore
            SettingsCardGroup {
                SettingsRowItem(
                    icon = Icons.Rounded.PlayCircleOutline,
                    title = strings.playtimeLabel,
                    trailingText = TimeFormat.formatPlaytime(totalPlaytimeMs),
                    showChevron = true,
                    onClick = {}
                )
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))
                SettingsRowItem(
                    icon = Icons.Rounded.Backup,
                    title = strings.backupRestoreLabel,
                    showChevron = true,
                    onClick = { showBackupDialog = true },
                    modifier = Modifier.testTag("settings_backup_row")
                )
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))
                SettingsRowItem(
                    icon = Icons.Rounded.DeleteOutline,
                    title = strings.trashBinTitle,
                    trailingText = if (trashedCount > 0) strings.trashCountLabel(trashedCount) else "0",
                    showChevron = true,
                    onClick = onOpenTrashBin,
                    modifier = Modifier.testTag("settings_trash_bin_row")
                )
            }

            // Group 2: Theme & Sleep timer
            SettingsCardGroup {
                SettingsRowItem(
                    icon = Icons.Rounded.Checkroom,
                    title = strings.themeTitle,
                    trailingText = themeSummary,
                    showChevron = true,
                    onClick = onOpenThemeCustomizer,
                    modifier = Modifier.testTag("settings_theme_customizer_row")
                )
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))
                SettingsRowItem(
                    icon = Icons.Rounded.Bedtime,
                    title = strings.sleepTimer,
                    trailingText = timerSummary,
                    showChevron = true,
                    onClick = onOpenSleepTimer,
                    modifier = Modifier.testTag("settings_sleep_timer_row")
                )
            }

            // Group 3: Hidden files | Playback settings | Notification settings | Language
            SettingsCardGroup {
                SettingsRowItem(
                    icon = Icons.Rounded.VisibilityOff,
                    title = strings.hiddenFilesLabel,
                    trailingText = strings.hiddenFilesCount(hiddenCount),
                    showChevron = true,
                    onClick = {
                        onDismiss()
                        onOpenHiddenFiles()
                    },
                    modifier = Modifier.testTag("settings_hidden_files_row")
                )
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPlaybackExpanded = !showPlaybackExpanded }
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .testTag("settings_playback_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text(
                        text = strings.playbackSettingsLabel,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showPlaybackExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = palette.textMuted
                    )
                }

                AnimatedVisibility(visible = showPlaybackExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.background.copy(alpha = 0.52f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.hiResOutputLabel, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(strings.hiResOutputSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                            Switch(
                                checked = hiResFloatOutput,
                                onCheckedChange = onHiResFloatChange,
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent),
                                modifier = Modifier.testTag("settings_hires_switch")
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.stopOnCloseLabel, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(strings.stopOnCloseSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                            Switch(
                                checked = stopOnTaskRemove,
                                onCheckedChange = onStopOnCloseChange,
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent)
                            )
                        }

                        // Adaptive Battery Audio Buffer with live active tier badge
                        val activeBufferTier by PlaybackEngineBridge.activeBufferTier.collectAsStateWithLifecycle()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.adaptiveBufferLabel, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(
                                    text = if (adaptiveAudioBufferEnabled && activeBufferTier == AdaptiveBufferPolicy.BufferTier.BATTERY_SAVER) {
                                        strings.adaptiveBufferBatterySaver
                                    } else {
                                        strings.adaptiveBufferLowLatency
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = adaptiveAudioBufferEnabled,
                                onCheckedChange = onAdaptiveBufferChange,
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent),
                                modifier = Modifier.testTag("settings_adaptive_buffer_switch")
                            )
                        }

                        // Gapless & Crossfade (0–8s) + manual skip toggle + manual trigger
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.crossfadeLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (crossfadeDurationSec == 0) strings.crossfadeGapless else "${crossfadeDurationSec}s",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accentText
                                )
                            }
                            Slider(
                                value = crossfadeDurationSec.toFloat(),
                                onValueChange = { value ->
                                    val sec = value.toInt().coerceIn(0, 8)
                                    if (sec != crossfadeDurationSec) {
                                        onCrossfadeChange(sec, crossfadeOnManualSkip)
                                    }
                                },
                                valueRange = 0f..8f,
                                steps = 7,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.glassBorder
                                ),
                                modifier = Modifier.testTag("settings_crossfade_slider")
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = strings.crossfadeManualSkipLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = crossfadeOnManualSkip,
                                    onCheckedChange = { onCrossfadeChange(crossfadeDurationSec, it) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent),
                                    modifier = Modifier.testTag("settings_crossfade_manual_skip_switch")
                                )
                            }
                            OutlinedButton(
                                onClick = onTriggerManualCrossfade,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_crossfade_manual_button")
                            ) {
                                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.crossfadeTriggerNow, color = palette.accentText, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("${strings.playbackSpeed}: ${playbackSpeed}x", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                                    val active = kotlin.math.abs(playbackSpeed - sp) < 0.01f
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) palette.accent else palette.elevated,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSpeedChange(sp) }
                                    ) {
                                        Text(
                                            text = "${sp}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) palette.onAccent else palette.textPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VioletGlow, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.glowIntensityLabel, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
                                Text("${(glowIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.accentText)
                            }
                            Slider(
                                value = glowIntensity,
                                onValueChange = onGlowChange,
                                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent, inactiveTrackColor = palette.glassBorder)
                            )
                        }

                        Button(
                            onClick = onRescanAudio,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("rescan_library_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.rescanLibrary, color = palette.onAccent, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "${strings.localSongsFound(localCount, demoCount)} • ${strings.supportedFormatsNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        com.example.ui.components.LibraryFilterSettingsCard(
                            minDurationSec = minAudioDurationSec,
                            excludedFolders = excludedAudioFolders,
                            availableFolders = availableAudioFolders,
                            hiddenCount = hiddenByFilterCount,
                            onSelectMinDuration = onSelectMinDuration,
                            onToggleExcludedFolder = onToggleExcludedFolder,
                            onRescan = onRescanAudio
                        )
                    }
                }

                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))
                var liveStatusExpanded by remember { mutableStateOf(false) }
                val lifecycleOwner = LocalLifecycleOwner.current
                var capabilities by remember {
                    mutableStateOf(LivePlaybackCapabilities.inspect(context, PlaybackEngineBridge.CHANNEL_ID))
                }
                DisposableEffect(lifecycleOwner, context) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            capabilities = LivePlaybackCapabilities.inspect(context, PlaybackEngineBridge.CHANNEL_ID)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val liveDiagnostics by PlaybackEngineBridge.liveNotificationDiagnostics.collectAsStateWithLifecycle()
                val tierLabel = when (capabilities.tier) {
                    LivePlaybackTier.ANDROID_16_LIVE_UPDATES -> strings.livePlaybackTierAndroid16
                    LivePlaybackTier.OEM_MEDIA_SESSION_SURFACE -> strings.livePlaybackTierOemStandard
                    LivePlaybackTier.STANDARD_MEDIA_STYLE -> strings.livePlaybackTierStandard
                }
                val statusAccent = when (capabilities.tier) {
                    LivePlaybackTier.ANDROID_16_LIVE_UPDATES -> palette.accentText
                    LivePlaybackTier.OEM_MEDIA_SESSION_SURFACE -> palette.textSecondary
                    LivePlaybackTier.STANDARD_MEDIA_STYLE -> palette.textMuted
                }

                SettingsRowItem(
                    icon = Icons.Rounded.Notifications,
                    title = strings.notificationSettingsLabel,
                    showChevron = false,
                    onClick = { liveStatusExpanded = !liveStatusExpanded },
                    modifier = Modifier.testTag("settings_notifications_row")
                )
                AnimatedVisibility(visible = liveStatusExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 56.dp, end = 16.dp, bottom = 14.dp)
                            .testTag("live_playback_status_card")
                    ) {
                        Text(
                            text = strings.notificationStyleLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (palette.isDark) Color.White.copy(alpha = 0.08f)
                                    else Color.Black.copy(alpha = 0.05f)
                                )
                                .border(1.dp, palette.glassBorder, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                NotificationStyleMode.SYSTEM_MEDIA to strings.notificationStyleSystemMedia,
                                NotificationStyleMode.LIQUID_CRYSTAL to strings.notificationStyleLiquidCrystal
                            ).forEach { (mode, label) ->
                                val selected = notificationStyleMode == mode
                                val tag = if (mode == NotificationStyleMode.LIQUID_CRYSTAL) {
                                    "notif_style_liquid_crystal"
                                } else {
                                    "notif_style_system_media"
                                }
                                Surface(
                                    onClick = { onNotificationStyleModeChange(mode) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accent else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag(tag)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (selected) palette.onAccent else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = strings.notificationStyleHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Text(
                            text = strings.livePlaybackTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = capabilities.deviceSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = tierLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = statusAccent
                        )
                        Text(
                            text = if (capabilities.notificationsEnabled) strings.livePlaybackNotifOn else strings.livePlaybackNotifOff,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        if (capabilities.isPromotedApiAvailable) {
                            val promotedLine = if (capabilities.canPostPromotedNotifications) {
                                strings.livePlaybackPromotedOn
                            } else {
                                strings.livePlaybackPromotedOff
                            }
                            Text(
                                text = promotedLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            if (liveDiagnostics.isPromotedOngoing != null || liveDiagnostics.hasPromotableCharacteristics != null) {
                                val diagText = buildString {
                                    liveDiagnostics.hasPromotableCharacteristics?.let {
                                        append("Promotable: ${if (it) "Yes" else "No"}")
                                    }
                                    liveDiagnostics.isPromotedOngoing?.let {
                                        if (isNotEmpty()) append(" • ")
                                        append("Active pill: ${if (it) "Yes" else "No"}")
                                    }
                                }
                                if (diagText.isNotEmpty()) {
                                    Text(
                                        text = diagText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (capabilities.oemFamily == OemFamily.VIVO_ORIGIN_OS) {
                                strings.livePlaybackVivoNote
                            } else {
                                strings.livePlaybackOemNote
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Text(
                            text = strings.livePlaybackGlassStyleNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        if (previewTrack != null) {
                            val dynamicTint = liveDiagnostics.dynamicColorArgb?.let { androidx.compose.ui.graphics.Color(it) }
                                ?: androidx.compose.ui.graphics.Color(previewTrack.primaryGlowHex)
                            TranslucentMediaNotificationPreview(
                                track = previewTrack,
                                dynamicAccent = dynamicTint,
                                isPlaying = previewIsPlaying,
                                positionMs = previewPositionMs,
                                durationMs = previewDurationMs.coerceAtLeast(previewTrack.durationMs),
                                liquidCrystalMode = notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL,
                                onTogglePlayPause = onPreviewTogglePlayPause,
                                onPrev = onPreviewPrev,
                                onNext = onPreviewNext
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    context.startActivity(intent)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.glassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_notification_settings_button")
                        ) {
                            Text(
                                text = strings.livePlaybackOpenSettings,
                                color = palette.accentText,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))
                SettingsRowItem(
                    icon = Icons.Rounded.Language,
                    title = strings.languageLabel,
                    trailingText = language.nativeLabel,
                    showChevron = true,
                    onClick = { showLanguageDialog = true },
                    modifier = Modifier.testTag("settings_language_row")
                )
            }

            // Group 4: User Name & About
            SettingsCardGroup {
                SettingsRowItem(
                    icon = Icons.Rounded.AccountCircle,
                    title = strings.editNameTitle,
                    trailingText = userName.ifBlank { if (language == AppLanguage.BANGLA) "সেট করুন" else "Set name" },
                    showChevron = true,
                    onClick = {
                        draftName = userName
                        showNameDialog = true
                    },
                    modifier = Modifier.testTag("settings_user_name_row")
                )
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 56.dp))
                SettingsRowItem(
                    icon = Icons.Rounded.Info,
                    title = strings.aboutLabel,
                    trailingText = versionName,
                    showChevron = true,
                    onClick = { showAboutDialog = true },
                    modifier = Modifier.testTag("settings_about_row")
                )
            }
        }
    }
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            title = { Text(strings.backupRestoreLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showBackupDialog = false
                            onExportBackup()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("backup_export_button")
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.backupExport, color = palette.onAccent)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.glassSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showBackupDialog = false
                                onImportBackup()
                            }
                            .testTag("backup_import_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.backupImport, color = palette.textPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            title = { Text(strings.languageLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { option ->
                        val selected = option == language
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) palette.accent else palette.background,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectLanguage(option)
                                    showLanguageDialog = false
                                }
                                .testTag("settings_lang_${option.code}")
                        ) {
                            Text(
                                text = option.nativeLabel,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) palette.onAccent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            title = { Text(strings.editNameTitle) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(2.dp, palette.accent.copy(alpha = 0.6f), CircleShape)
                            .clickable {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!userAvatarUri.isNullOrBlank()) {
                            AsyncImage(
                                model = userAvatarUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = strings.changePhotoLabel, tint = palette.accentText, modifier = Modifier.size(30.dp))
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
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.changePhotoLabel, color = palette.accentText, style = MaterialTheme.typography.labelMedium)
                        }
                        if (!userAvatarUri.isNullOrBlank()) {
                            TextButton(onClick = onClearUserAvatar) {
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
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveUserName(draftName.trim())
                        showNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.save, color = palette.onAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            title = { Text("${strings.appName} v$versionName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.supportedFormatsNote, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    Text(strings.videosSubtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Text(strings.hiResOutputSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("OK", color = palette.accentText)
                }
            }
        )
    }
}

@Composable
private fun SettingsCardGroup(content: @Composable ColumnScope.() -> Unit) {
    val palette = SurWave.colors
    GlassSurfaceBox(
        shape = RoundedCornerShape(24.dp),
        containerColor = palette.glassSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    showChevron: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SurWave.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TranslucentMediaNotificationPreview(
    track: com.example.data.model.Track,
    dynamicAccent: Color,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    liquidCrystalMode: Boolean = true,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val language = com.example.ui.theme.LocalAppLanguage.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val cardShape = RoundedCornerShape(24.dp)
    val borderBrush = if (liquidCrystalMode) {
        androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(
                Color(0x996EE1FF),
                Color(0xB3FFFFFF),
                Color(0x88FFA856),
                Color(0x88FF5C80),
                Color(0x996E91FF)
            )
        )
    } else {
        androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    if (liquidCrystalMode) {
                        listOf(
                            dynamicAccent.copy(alpha = 0.56f),
                            Color(0xCC121520),
                            Color(0x9926222D)
                        )
                    } else {
                        listOf(
                            Color(0xEB1A1C24),
                            Color(0xEB12141B)
                        )
                    }
                )
            )
            .background(Color.Black.copy(alpha = if (liquidCrystalMode) 0.18f else 0.08f))
            .border(
                width = if (liquidCrystalMode) 1.5.dp else 1.dp,
                brush = borderBrush,
                shape = cardShape
            )
            .padding(14.dp)
            .testTag("translucent_media_preview_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.example.ui.components.TrackArtwork(
                    artworkRes = track.artworkRes,
                    artworkUri = track.artworkUri,
                    fallbackColor = dynamicAccent,
                    contentDescription = track.localizedTitle(language),
                    cornerRadius = 12.dp,
                    decodeSizePx = 144,
                    modifier = Modifier
                        .size(48.dp)
                        .border(
                            0.75.dp,
                            Color.White.copy(alpha = 0.32f),
                            RoundedCornerShape(12.dp)
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.localizedTitle(language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.localizedArtist(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(22.dp)
                )
            }

            // Progress bar + timestamps
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatPreviewMs(positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.80f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.24f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }
                Text(
                    text = formatPreviewMs(safeDuration),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.80f)
                )
            }

            // Centered glass circular Play/Pause flanked by Prev/Next (48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrev,
                    modifier = Modifier.testTag("preview_prev_button")
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.FastRewind,
                        contentDescription = "Previous",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.38f),
                            androidx.compose.foundation.shape.CircleShape
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("preview_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) {
                            androidx.compose.material.icons.Icons.Rounded.Pause
                        } else {
                            androidx.compose.material.icons.Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("preview_next_button")
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.FastForward,
                        contentDescription = "Next",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

private fun formatPreviewMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
