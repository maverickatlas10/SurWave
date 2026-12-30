package com.example

import com.example.data.local.LyricsCacheStore
import com.example.data.local.LyricsIndexEntry
import com.example.data.local.LyricsIndexStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class LyricsIndexStoreTest {

    @Test
    fun indexStore_persistsHitsAndMissesAcrossReloads_andInvalidatesOnSignatureChange() {
        val tempFile = File.createTempFile("surwave_lyrics_index_test", ".json")
        try {
            val sigA = LyricsIndexStore.buildSignature("/music/hero.mp3", "content://1", 210_000L, 4_000_000L, 1000L)
            val sigB = LyricsIndexStore.buildSignature("/music/chogada.mp3", "content://2", 240_000L, 5_000_000L, 2000L)
            val sigAModified = LyricsIndexStore.buildSignature("/music/hero.mp3", "content://1", 210_000L, 4_000_512L, 3000L)

            val store1 = LyricsIndexStore(customFile = tempFile)
            store1.putBatch(
                mapOf(
                    "t1" to LyricsIndexEntry(sigA, hasLocalLyrics = true, updatedAtMs = 100L),
                    "t2" to LyricsIndexEntry(sigB, hasLocalLyrics = false, updatedAtMs = 100L)
                )
            )

            // Reload from disk to verify persistence across app restarts
            val store2 = LyricsIndexStore(customFile = tempFile)
            assertEquals(setOf("t1"), store2.getAllHitTrackIds())
            assertNotNull(store2.getIfFresh("t1", sigA))
            assertTrue(store2.getIfFresh("t1", sigA)!!.hasLocalLyrics)
            assertNotNull(store2.getIfFresh("t2", sigB))
            assertFalse(store2.getIfFresh("t2", sigB)!!.hasLocalLyrics)
            // Changed file size / mtime must invalidate cache entry
            assertNull(store2.getIfFresh("t1", sigAModified))

            // clearMisses drops negative cache entries while preserving known hits
            store2.clearMisses()
            assertNull(store2.getIfFresh("t2", sigB))
            assertNotNull(store2.getIfFresh("t1", sigA))

            // pruneMissing removes deleted library tracks cleanly
            store2.pruneMissing(setOf("t3"))
            assertTrue(store2.getAllHitTrackIds().isEmpty())
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun lyricsCacheStore_getFoundTrackIds_excludesMissesAndBlankEntries() {
        val context = RuntimeEnvironment.getApplication()
        val store = LyricsCacheStore(context)
        store.putFound("online_hit_1", "[00:01.00] Hello world", isSynchronized = true)
        store.putMiss("online_miss_1")
        store.putFound("online_blank_1", "   ", isSynchronized = false)

        val found = store.getFoundTrackIds()
        assertTrue(found.contains("online_hit_1"))
        assertFalse(found.contains("online_miss_1"))
        assertFalse(found.contains("online_blank_1"))

        store.remove("online_hit_1")
        store.remove("online_miss_1")
        store.remove("online_blank_1")
    }
}
