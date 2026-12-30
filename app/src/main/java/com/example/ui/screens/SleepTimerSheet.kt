package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.util.TimeFormat
import com.example.ui.components.GlassSurfaceBox
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import com.example.ui.theme.VioletGlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    sleepRemainingMs: Long,
    sleepEndOfTrack: Boolean,
    onDismiss: () -> Unit,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
    shakeToExtendEnabled: Boolean = true,
    onToggleShakeToExtend: (Boolean) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val presets = listOf(10, 15, 30, 45, 60)
    var customMinutes by remember { mutableFloatStateOf(20f) }
    val isActive = sleepRemainingMs > 0L || sleepEndOfTrack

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
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = VioletGlow, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(strings.timerTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(strings.timerSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }

            if (isActive) {
                GlassSurfaceBox(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = VioletGlow.copy(alpha = 0.16f),
                    borderColor = VioletGlow.copy(alpha = 0.48f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (sleepEndOfTrack) {
                                strings.timerEndTrackActive
                            } else {
                                strings.timerActiveRemaining(TimeFormat.formatCountdown(sleepRemainingMs))
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onCancelTimer()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("timer_cancel_button")
                        ) {
                            Text(strings.timerCancel, color = CrimsonRose, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.forEach { mins ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.glassSurface,
                        border = BorderStroke(1.dp, palette.glassBorder),
                        modifier = Modifier
                            .clickable {
                                onStartMinutes(mins)
                                onDismiss()
                            }
                            .testTag("timer_preset_$mins")
                    ) {
                        Text(
                            text = strings.timerMinutes(mins),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricTeal.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ElectricTeal.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .clickable {
                            onStartEndOfTrack()
                            onDismiss()
                        }
                        .testTag("timer_end_of_track")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.timerEndOfTrack, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }

            // 10s fade-out note & Shake to Extend (+5 min) toggle
            GlassSurfaceBox(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = VioletGlow,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.sleepShakeExtendLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${strings.sleepFadeNote} • ${strings.sleepShakeExtendSubtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = shakeToExtendEnabled,
                        onCheckedChange = onToggleShakeToExtend,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = VioletGlow,
                            uncheckedTrackColor = palette.glassSurfaceStrong
                        ),
                        modifier = Modifier.testTag("sleep_shake_switch")
                    )
                }
            }

            GlassSurfaceBox(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.timerMinutes(customMinutes.toInt()),
                            style = MaterialTheme.typography.titleMedium,
                            color = VioletGlow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Slider(
                        value = customMinutes,
                        onValueChange = { customMinutes = it },
                        valueRange = 5f..120f,
                        steps = 22,
                        colors = SliderDefaults.colors(
                            thumbColor = VioletGlow,
                            activeTrackColor = VioletGlow,
                            inactiveTrackColor = palette.glassBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onStartMinutes(customMinutes.toInt())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletGlow),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("timer_start_custom_button")
                    ) {
                        Text(strings.timerStart, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
