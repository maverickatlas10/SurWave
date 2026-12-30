package com.example.playback

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R

/**
 * Android Quick Settings tile providing instant one-tap Play/Pause control from the shade.
 * When no track is loaded yet, tapping opens SurWave so the user can start playback cleanly.
 */
@RequiresApi(Build.VERSION_CODES.N)
class SurWaveTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val snap = SurWaveWidgetProvider.getLastSnapshot(applicationContext)
        if (snap.title.isBlank()) {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = android.app.PendingIntent.getActivity(
                        this,
                        4011,
                        openIntent,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(openIntent)
                }
            }
            return
        }

        val toggleIntent = Intent(this, SurWavePlaybackService::class.java).apply {
            action = PlaybackEngineBridge.ACTION_PLAY_PAUSE
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(toggleIntent)
            } else {
                startService(toggleIntent)
            }
        }
        // Optimistically update visual state immediately; service push confirms exact state.
        qsTile?.let { tile ->
            val nextPlaying = !snap.isPlaying
            tile.state = if (nextPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(
                this,
                if (nextPlaying) R.drawable.ic_lc_pause else R.drawable.ic_lc_play
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = snap.title
            }
            tile.updateTile()
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val snap = SurWaveWidgetProvider.getLastSnapshot(applicationContext)
        tile.label = getString(R.string.app_name)
        tile.state = if (snap.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(
            this,
            if (snap.isPlaying) R.drawable.ic_lc_pause else R.drawable.ic_lc_play
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = snap.title.ifBlank { getString(R.string.widget_idle_subtitle) }
        }
        tile.updateTile()
    }
}
