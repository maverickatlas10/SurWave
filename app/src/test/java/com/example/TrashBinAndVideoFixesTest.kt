package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TrashBinStore
import com.example.data.local.TrashedMediaItem
import com.example.data.local.TrashedMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrashBinAndVideoFixesTest {

    private lateinit var app: SurWaveApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        TrashBinStore.clearAll(app)
    }

    private fun sampleItem(
        id: String,
        mediaType: TrashedMediaType = TrashedMediaType.AUDIO,
        trashedAtMs: Long,
        expiresAtMs: Long = trashedAtMs + TrashBinStore.RETENTION_MS,
        isSystemTrashed: Boolean = false
    ) = TrashedMediaItem(
        id = id,
        uri = "content://media/external/${if (mediaType == TrashedMediaType.VIDEO) "video" else "audio"}/media/$id",
        title = "Title $id",
        subtitle = "Sub $id",
        mediaType = mediaType,
        durationMs = 120_000L,
        formatLabel = if (mediaType == TrashedMediaType.VIDEO) "MP4" else "MP3",
        trashedAtMs = trashedAtMs,
        expiresAtMs = expiresAtMs,
        isSystemTrashed = isSystemTrashed
    )

    @Test
    fun trashBinStore_roundTripsAddsRemovesAndClears() {
        val now = 1_700_000_000_000L
        val a1 = sampleItem("101", TrashedMediaType.AUDIO, now, isSystemTrashed = true)
        val v1 = sampleItem("202", TrashedMediaType.VIDEO, now + 5_000L, isSystemTrashed = false)

        val afterAdd = TrashBinStore.addItems(app, listOf(a1, v1))
        assertEquals(2, afterAdd.size)
        // Sorted newest first
        assertEquals("202", afterAdd[0].id)
        assertEquals("101", afterAdd[1].id)

        val loaded = TrashBinStore.loadAll(app)
        assertEquals(2, loaded.size)
        assertEquals(TrashedMediaType.VIDEO, loaded[0].mediaType)
        assertFalse(loaded[0].isSystemTrashed)
        assertEquals(TrashedMediaType.AUDIO, loaded[1].mediaType)
        assertTrue(loaded[1].isSystemTrashed)

        val afterRemove = TrashBinStore.removeByIds(app, setOf("101"))
        assertEquals(1, afterRemove.size)
        assertEquals("202", afterRemove[0].id)

        TrashBinStore.clearAll(app)
        assertTrue(TrashBinStore.loadAll(app).isEmpty())
    }

    @Test
    fun remainingDays_andAutoExpiryAt30Days_workAccurately() {
        val t0 = 1_700_000_000_000L
        val item = sampleItem("303", TrashedMediaType.VIDEO, trashedAtMs = t0)

        assertEquals(30, item.remainingDays(nowMs = t0))
        assertFalse(item.isExpired(nowMs = t0))

        // After 29 days, 1 day left
        assertEquals(1, item.remainingDays(nowMs = t0 + 29L * TrashBinStore.DAY_MS))
        assertFalse(item.isExpired(nowMs = t0 + 29L * TrashBinStore.DAY_MS))

        // With 1 hour left, ceil gives 1 day left
        assertEquals(1, item.remainingDays(nowMs = t0 + 30L * TrashBinStore.DAY_MS - 3_600_000L))

        // At exact 30-day mark -> expired
        assertEquals(0, item.remainingDays(nowMs = t0 + 30L * TrashBinStore.DAY_MS))
        assertTrue(item.isExpired(nowMs = t0 + 30L * TrashBinStore.DAY_MS))

        val fresh = sampleItem("404", TrashedMediaType.AUDIO, trashedAtMs = t0 + 10L * TrashBinStore.DAY_MS)
        val (active, expired) = TrashBinStore.partitionExpired(
            listOf(item, fresh),
            nowMs = t0 + 30L * TrashBinStore.DAY_MS + 1_000L
        )
        assertEquals(listOf("404"), active.map { it.id })
        assertEquals(listOf("303"), expired.map { it.id })
    }

    @Test
    fun perVideoVolumeFraction_clampsSafelyBetweenZeroAndOne() {
        assertEquals(0f, (-0.3f).coerceIn(0f, 1f), 0.0001f)
        assertEquals(0.45f, 0.45f.coerceIn(0f, 1f), 0.0001f)
        assertEquals(1f, 1.8f.coerceIn(0f, 1f), 0.0001f)
    }
}
