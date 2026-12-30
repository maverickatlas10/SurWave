package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalLibraryCache
import com.example.data.model.Track
import com.example.data.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LocalLibraryCacheTest {

    private fun sampleTrack(id: String, title: String, duration: Long = 200_000L) = Track(
        id = id,
        title = title,
        titleBn = title,
        artist = "Artist $id",
        artistBn = "Artist $id",
        album = "Album A",
        albumArtist = "Artist $id",
        folderName = "Music",
        folderPath = "/storage/emulated/0/Music",
        durationMs = duration,
        uri = "content://media/external/audio/media/$id",
        artworkUri = "content://media/external/audio/albumart/1",
        isDemo = false,
        dateAddedSec = 1_700_000_000L,
        formatLabel = "FLAC",
        filePath = "/storage/emulated/0/Music/$title.flac"
    )

    @Test
    fun tracksCache_roundTripsAndFiltersDemoItems() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = LocalLibraryCache(context)
        val local = listOf(
            sampleTrack("local_1", "Midnight Echo"),
            sampleTrack("local_2", "বাংলা সুর", duration = 245_000L)
        )
        val demo = sampleTrack("demo_1", "Demo Track").copy(isDemo = true)
        cache.saveTracks(local + demo)

        val loaded = cache.loadTracks()
        assertEquals(2, loaded.size)
        assertEquals("local_1", loaded[0].id)
        assertEquals("বাংলা সুর", loaded[1].title)
        assertEquals("FLAC", loaded[1].formatLabel)
        assertTrue(loaded.none { it.isDemo })
    }

    @Test
    fun videosCache_roundTripsWithFolders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = LocalLibraryCache(context)
        val videos = listOf(
            VideoItem(
                id = "local_vid_1",
                title = "Concert Clip",
                uri = "content://media/external/video/media/1",
                durationMs = 95_000L,
                formatLabel = "MP4",
                resolutionLabel = "1080P",
                isDemo = false,
                addedAt = 1_700_000_000_000L
            )
        )
        cache.saveVideos(videos, mapOf("local_vid_1" to "Downloads"))

        val loaded = cache.loadVideos()
        assertEquals(1, loaded.videos.size)
        assertEquals("Concert Clip", loaded.videos[0].title)
        assertEquals("Downloads", loaded.folderByVideoId["local_vid_1"])
    }

    @Test
    fun fingerprints_detectRealChangesAndStayStableWhenUnchanged() {
        val a = listOf(sampleTrack("1", "Song A"), sampleTrack("2", "Song B"))
        val aCopy = listOf(sampleTrack("1", "Song A"), sampleTrack("2", "Song B"))
        val renamed = listOf(sampleTrack("1", "Song A (Remix)"), sampleTrack("2", "Song B"))

        assertEquals(LocalLibraryCache.fingerprintTracks(a), LocalLibraryCache.fingerprintTracks(aCopy))
        assertNotEquals(LocalLibraryCache.fingerprintTracks(a), LocalLibraryCache.fingerprintTracks(renamed))
    }
}
