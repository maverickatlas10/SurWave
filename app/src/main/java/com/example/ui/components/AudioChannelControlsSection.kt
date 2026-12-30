package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LibraryFilterHelper
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import kotlin.math.abs

/**
 * Modular pro-audio Output & Channel controls panel embedded inside AudioEqualizerSheet:
 * - L/R Stereo Balance slider with tactile snap-to-center detent
 * - Mono Audio downmix toggle
 * - Skip Silence toggle
 * - Loudness Normalization (soft RMS AGC) toggle
 */
@Composable
fun AudioChannelControlsSection(
    stereoBalance: Float,
    monoAudioEnabled: Boolean,
    skipSilenceEnabled: Boolean,
    loudnessNormEnabled: Boolean,
    onStereoBalanceChange: (Float) -> Unit,
    onToggleMonoAudio: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onToggleLoudnessNorm: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val haptics = LocalHapticFeedback.current
    val balanceLabel = LibraryFilterHelper.formatStereoBalanceLabel(stereoBalance)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = palette.divider.copy(alpha = 0.7f))

        Text(
            text = strings.outputChannelSectionTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )

        // L/R Stereo Balance Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.glassSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Balance,
                        contentDescription = null,
                        tint = palette.accentText
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.stereoBalanceLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = balanceLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.accentText
                    )
                }

                Slider(
                    value = stereoBalance.coerceIn(-1f, 1f),
                    onValueChange = { raw ->
                        val snapped = if (abs(raw) < 0.04f) {
                            if (abs(stereoBalance) >= 0.04f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            0f
                        } else {
                            raw
                        }
                        onStereoBalanceChange(snapped)
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.glassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eq_stereo_balance_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("L", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Text("Center", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Text("R", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                }
            }
        }

        // Toggle rows
        ChannelToggleRow(
            icon = Icons.Rounded.Hearing,
            title = strings.monoAudioLabel,
            subtitle = strings.monoAudioSubtitle,
            checked = monoAudioEnabled,
            testTag = "eq_mono_toggle",
            onCheckedChange = onToggleMonoAudio
        )
        ChannelToggleRow(
            icon = Icons.Rounded.FastForward,
            title = strings.skipSilenceLabel,
            subtitle = strings.skipSilenceSubtitle,
            checked = skipSilenceEnabled,
            testTag = "eq_skip_silence_toggle",
            onCheckedChange = onToggleSkipSilence
        )
        ChannelToggleRow(
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            title = strings.loudnessNormLabel,
            subtitle = strings.loudnessNormSubtitle,
            checked = loudnessNormEnabled,
            testTag = "eq_loudness_norm_toggle",
            onCheckedChange = onToggleLoudnessNorm
        )
    }
}

@Composable
private fun ChannelToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = SurWave.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.glassSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) palette.accentText else palette.textSecondary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = palette.accent
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
