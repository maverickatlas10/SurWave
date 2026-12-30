package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.AudioOutputBucket
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState
import com.example.data.model.Track
import com.example.ui.components.GlassSurfaceBox
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Redesigned 10-Band Equalizer Sheet matching Screenshot_2026_1224_024421_6faddb68.jpg:
 * - Active song mini header with artwork, title/artist, play/pause button & thin progress bar
 * - Bold "Equalizer" title + master pill Switch
 * - 10 crisp vertical sliders fitting full screen width without horizontal scroll (31..16K)
 * - Prominent 2×2 top booster cards (Custom, Bass booster, Vocal booster, Treble booster)
 *   where the selected card fills solid accent color with white icon & label!
 * - Subtle divider, then 2×6 genre preset cards (Normal, Pop, HipHop, Rock, Electronic,
 *   Heavy metal, R&B, Folk, Dance, Jazz, Classic, Latin)
 * - Compact Bass Boost & 3D Surround controls below
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEqualizerSheet(
    state: EqualizerState,
    currentTrack: Track? = null,
    isPlaying: Boolean = false,
    positionMsFlow: StateFlow<Long>? = null,
    durationMs: Long = 0L,
    onTogglePlayPause: () -> Unit = {},
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReset: () -> Unit = { onSelectPreset("normal") },
    activeOutputBucket: AudioOutputBucket = AudioOutputBucket.SPEAKER,
    autoEqEnabled: Boolean = true,
    onToggleAutoEq: (Boolean) -> Unit = {},
    onSelectDeviceBucket: (AudioOutputBucket) -> Unit = {},
    stereoBalance: Float = 0f,
    monoAudioEnabled: Boolean = false,
    skipSilenceEnabled: Boolean = false,
    loudnessNormEnabled: Boolean = false,
    onStereoBalanceChange: (Float) -> Unit = {},
    onToggleMonoAudio: (Boolean) -> Unit = {},
    onToggleSkipSilence: (Boolean) -> Unit = {},
    onToggleLoudnessNorm: (Boolean) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = SurWave.colors
    val bands = EqPresets.normalizeToTen(state.bandLevelsMb)
    val minMb = state.minBandLevelMb.toFloat()
    val maxMb = state.maxBandLevelMb.toFloat().coerceAtLeast(minMb + 1f)

    // Split presets to match screenshot: top 2x2 featured boosters, divider, then 2x6 genre grid
    val topIds = listOf("custom", "bass_booster", "vocal_booster", "treble_booster")
    val topPresets = topIds.mapNotNull { id -> EqPresets.ALL.firstOrNull { it.id == id } }
    val genrePresets = EqPresets.ALL.filter { it.id !in topIds }

    val primaryAccent = palette.accent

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Active song mini header with play button & thin progress line (matches top of screenshot!)
            if (currentTrack != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackArtwork(
                            artworkRes = currentTrack.artworkRes,
                            artworkUri = currentTrack.artworkUri,
                            fallbackColor = Color(currentTrack.primaryGlowHex),
                            contentDescription = currentTrack.localizedTitle(language),
                            modifier = Modifier.size(46.dp),
                            cornerRadius = 11.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack.localizedTitle(language),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack.localizedArtist(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.testTag("eq_mini_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    // Thin progress line right under song header
                    EqMiniProgressLine(positionMsFlow = positionMsFlow, durationMs = durationMs, accent = primaryAccent, track = palette.divider)
                }
            }

            // Bold "Equalizer" title + master pill toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.eqTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                    val headroomDb = remember(state.enabled, state.bandLevelsMb, state.bassBoost) {
                        com.example.playback.PlaybackEngineBridge.audioEffects.dspProcessor.estimateHeadroomDb(state)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.enabled && headroomDb < -0.05) {
                                val formatted = String.format("%.1f dB", headroomDb)
                                "${state.outputDeviceName} • ${strings.lyricsAutoPreamp(formatted)}"
                            } else {
                                state.outputDeviceName
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("eq_headroom_readout")
                        )
                    }
                }
                androidx.compose.material3.TextButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("eq_reset_button")
                ) {
                    Text(
                        text = if (language == AppLanguage.BANGLA) "রিসেট" else "Reset",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentText
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Switch(
                    checked = state.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = primaryAccent,
                        uncheckedTrackColor = palette.glassSurfaceStrong
                    ),
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }

            // Auto EQ per Audio Device profile switcher (Speaker / Bluetooth / Wired)
            GlassSurfaceBox(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.autoEqLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.autoEqSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = autoEqEnabled,
                            onCheckedChange = onToggleAutoEq,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = primaryAccent,
                                uncheckedTrackColor = palette.glassSurfaceStrong
                            ),
                            modifier = Modifier.testTag("eq_auto_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioOutputBucket.entries.forEach { bucket ->
                            val selected = bucket == activeOutputBucket
                            val icon = when (bucket) {
                                AudioOutputBucket.SPEAKER -> Icons.Rounded.Speaker
                                AudioOutputBucket.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                AudioOutputBucket.WIRED -> Icons.Rounded.Cable
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) primaryAccent.copy(alpha = 0.22f) else palette.glassSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) primaryAccent else palette.glassBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectDeviceBucket(bucket) }
                                    .testTag("eq_bucket_${bucket.code}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = if (language == AppLanguage.BANGLA) bucket.labelBn else bucket.labelEn,
                                        tint = if (selected) primaryAccent else palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (language == AppLanguage.BANGLA) bucket.labelBn else bucket.labelEn,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) palette.textPrimary else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 10 Vertical Sliders fitting FULL WIDTH with ZERO horizontal scrolling!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                bands.forEachIndexed { idx, levelMb ->
                    val hz = EqPresets.FREQUENCIES_10_HZ.getOrElse(idx) { 1000 }
                    val freqLabel = if (hz >= 1000) "${hz / 1000}K" else "$hz"
                    val dbInt = (levelMb / 100.0).roundToInt()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (dbInt > 0) "+$dbInt" else "$dbInt",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (state.enabled) palette.textPrimary else palette.textMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        VerticalEqFader(
                            value = levelMb.toFloat(),
                            min = minMb,
                            max = maxMb,
                            enabled = state.enabled,
                            accentColor = primaryAccent,
                            trackColor = palette.glassBorder,
                            onValueChange = { onBandChange(idx, it.toInt()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .testTag("eq_band_$idx")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = freqLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Prominent 2x2 Top Booster Cards (Selected card = SOLID accent fill + white icon/text!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                topPresets.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { preset ->
                            val selected = state.presetId == preset.id && state.enabled
                            val bg = if (selected) primaryAccent else palette.glassSurface
                            val contentTint = if (selected) palette.onAccent else palette.textPrimary
                            val border = if (selected) primaryAccent else palette.glassBorder
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = bg,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectPreset(preset.id) }
                                    .testTag("eq_preset_${preset.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    EqPresetLineIcon(
                                        presetId = preset.id,
                                        tint = if (selected) palette.onAccent else palette.textSecondary,
                                        size = 26.dp
                                    )
                                    Text(
                                        text = if (language == AppLanguage.BANGLA) preset.nameBn else preset.nameEn,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = contentTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
            )

            // 2x6 Genre Preset Cards Grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                genrePresets.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { preset ->
                            val selected = state.presetId == preset.id && state.enabled
                            val bg = if (selected) primaryAccent.copy(alpha = 0.22f) else palette.glassSurface
                            val border = if (selected) primaryAccent else palette.glassBorder
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bg,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectPreset(preset.id) }
                                    .testTag("eq_preset_${preset.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    EqPresetLineIcon(
                                        presetId = preset.id,
                                        tint = if (selected) palette.accentText else palette.textSecondary,
                                        size = 24.dp
                                    )
                                    Text(
                                        text = if (language == AppLanguage.BANGLA) preset.nameBn else preset.nameEn,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (selected) palette.textPrimary else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Bass Boost & 3D Surround Controls inside Liquid Crystal card
            GlassSurfaceBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                shape = RoundedCornerShape(20.dp),
                containerColor = palette.glassSurface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Speaker, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.bassBoost, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                        Spacer(modifier = Modifier.weight(1f))
                        Text("${state.bassBoost / 10}%", style = MaterialTheme.typography.labelLarge, color = palette.accentText)
                    }
                    Slider(
                        value = state.bassBoost.toFloat(),
                        onValueChange = { onBassBoostChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(thumbColor = primaryAccent, activeTrackColor = primaryAccent, inactiveTrackColor = palette.glassBorder),
                        modifier = Modifier.testTag("eq_bass_slider")
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.virtualizer, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                        Spacer(modifier = Modifier.weight(1f))
                        Text("${state.virtualizer / 10}%", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                    Slider(
                        value = state.virtualizer.toFloat(),
                        onValueChange = { onVirtualizerChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(thumbColor = palette.secondary, activeTrackColor = palette.secondary, inactiveTrackColor = palette.glassBorder),
                        modifier = Modifier.testTag("eq_virtualizer_slider")
                    )
                }
            }

            com.example.ui.components.AudioChannelControlsSection(
                stereoBalance = stereoBalance,
                monoAudioEnabled = monoAudioEnabled,
                skipSilenceEnabled = skipSilenceEnabled,
                loudnessNormEnabled = loudnessNormEnabled,
                onStereoBalanceChange = onStereoBalanceChange,
                onToggleMonoAudio = onToggleMonoAudio,
                onToggleSkipSilence = onToggleSkipSilence,
                onToggleLoudnessNorm = onToggleLoudnessNorm
            )

            Text(
                text = strings.eqHardwareNote,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                modifier = Modifier.padding(horizontal = 22.dp)
            )
        }
    }
}

@Composable
private fun EqMiniProgressLine(
    positionMsFlow: StateFlow<Long>?,
    durationMs: Long,
    accent: Color,
    track: Color
) {
    val pos = positionMsFlow?.collectAsStateWithLifecycle()?.value ?: 0L
    val frac = if (durationMs > 0L) (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(track)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(frac)
                .height(3.dp)
                .background(accent)
        )
    }
}

/**
 * Crisp ultra-slim custom vertical EQ fader matching Screenshot_2026_1224_024421_6faddb68.jpg
 * (thin vertical track + circular dot thumb; zero rotated-Slider padding overflow!)
 */
@Composable
private fun VerticalEqFader(
    value: Float,
    min: Float,
    max: Float,
    enabled: Boolean,
    accentColor: Color,
    trackColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val fraction = ((value - min) / (max - min).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val thumbColor = if (enabled) accentColor else trackColor
    val dotCenterColor = if (enabled) SurWave.colors.onAccent.copy(alpha = 0.90f) else Color.Transparent

    Canvas(
        modifier = modifier
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    val pad = 10.dp.toPx()
                    val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                    val frac = (1f - ((offset.y - pad) / usable)).coerceIn(0f, 1f)
                    latestOnValueChange(min + frac * (max - min))
                }
            }
            .pointerInput(min, max) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val pad = 10.dp.toPx()
                    val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                    val frac = (1f - ((change.position.y - pad) / usable)).coerceIn(0f, 1f)
                    latestOnValueChange(min + frac * (max - min))
                }
            }
    ) {
        val cx = size.width / 2f
        val pad = 10.dp.toPx()
        val topY = pad
        val bottomY = size.height - pad
        val midY = (topY + bottomY) / 2f
        val thumbY = bottomY - fraction * (bottomY - topY)

        // Full thin vertical background rail
        drawLine(
            color = trackColor,
            start = Offset(cx, topY),
            end = Offset(cx, bottomY),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Subtle 0dB center tick
        drawLine(
            color = trackColor,
            start = Offset(cx - 4.dp.toPx(), midY),
            end = Offset(cx + 4.dp.toPx(), midY),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        // 0dB active segment from center to thumb
        if (enabled) {
            drawLine(
                color = accentColor.copy(alpha = 0.80f),
                start = Offset(cx, midY),
                end = Offset(cx, thumbY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Crisp circular dot thumb
        drawCircle(
            color = thumbColor,
            radius = 6.5.dp.toPx(),
            center = Offset(cx, thumbY)
        )
        if (enabled) {
            drawCircle(
                color = dotCenterColor,
                radius = 2.2.dp.toPx(),
                center = Offset(cx, thumbY)
            )
        }
    }
}

private fun presetIcon(id: String): ImageVector = when (id) {
    "custom" -> Icons.Rounded.Tune
    "bass_booster" -> Icons.Rounded.Speaker
    "vocal_booster" -> Icons.Rounded.Mic
    "treble_booster" -> Icons.Rounded.GraphicEq
    "normal" -> Icons.Rounded.SentimentSatisfied
    "pop" -> Icons.Rounded.AutoAwesome
    "hiphop" -> Icons.Rounded.Headphones
    "rock" -> Icons.Rounded.Bolt
    "electronic" -> Icons.Rounded.ElectricBolt
    "heavy_metal" -> Icons.Rounded.Bolt
    "rnb" -> Icons.Rounded.QueueMusic
    "folk" -> Icons.Rounded.Album
    "dance" -> Icons.Rounded.Nightlife
    "jazz" -> Icons.Rounded.MusicNote
    "classic" -> Icons.Rounded.Piano
    else -> Icons.Rounded.MusicNote
}
