package com.example.data.source

import android.content.Context
import com.example.R
import com.example.data.model.Track
import com.example.data.model.VideoItem

object DemoTrackCatalog {

    fun buildTracks(@Suppress("UNUSED_PARAMETER") context: Context): List<Track> = emptyList()

    fun buildDemoVideos(context: Context): List<VideoItem> {
        val pkg = context.packageName
        return listOf(
            VideoItem(
                id = "demo_mv_midnight_pulse",
                title = "Midnight Pulse (Official Visualizer)",
                uri = "android.resource://$pkg/${R.raw.demo_surwave_mv}",
                durationMs = 18_000L,
                formatLabel = "MP4",
                thumbnailRes = R.drawable.img_art_midnight_pulse,
                isDemo = true
            )
        )
    }
}
