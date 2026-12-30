package com.example

import android.app.Notification
import android.graphics.Color
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.example.data.model.NotificationStyleMode
import com.example.playback.AlbumArtworkStyleHelper
import com.example.playback.LiquidCrystalCardRenderer
import com.example.playback.PlaybackEngineBridge
import com.example.playback.SurWaveMediaNotificationProvider
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiquidCrystalNotificationTest {

    @Test
    fun notificationStyleMode_roundTripsAndDefaultsToSystemMedia() {
        assertEquals(NotificationStyleMode.SYSTEM_MEDIA, NotificationStyleMode.fromCode(null))
        assertEquals(NotificationStyleMode.SYSTEM_MEDIA, NotificationStyleMode.fromCode("unknown"))
        assertEquals(NotificationStyleMode.LIQUID_CRYSTAL, NotificationStyleMode.fromCode("liquid_crystal"))
        assertEquals(NotificationStyleMode.SYSTEM_MEDIA, NotificationStyleMode.fromCode("system_media"))
    }

    @Test
    fun computeProgressPermille_handlesBoundariesSafely() {
        assertEquals(0, SurWaveMediaNotificationProvider.computeProgressPermille(0L, 0L))
        assertEquals(0, SurWaveMediaNotificationProvider.computeProgressPermille(10_000L, 0L))
        assertEquals(0, SurWaveMediaNotificationProvider.computeProgressPermille(-500L, 100_000L))
        assertEquals(500, SurWaveMediaNotificationProvider.computeProgressPermille(50_000L, 100_000L))
        assertEquals(1000, SurWaveMediaNotificationProvider.computeProgressPermille(150_000L, 100_000L))
    }

    @Test
    fun shouldFlushPlaytime_batchesUntilThirtySeconds() {
        assertFalse(PlaybackEngineBridge.shouldFlushPlaytime(0L))
        assertFalse(PlaybackEngineBridge.shouldFlushPlaytime(5_000L))
        assertFalse(PlaybackEngineBridge.shouldFlushPlaytime(29_999L))
        assertTrue(PlaybackEngineBridge.shouldFlushPlaytime(30_000L))
        assertTrue(PlaybackEngineBridge.shouldFlushPlaytime(45_000L))
    }

    @Test
    fun liquidCrystalBackdrop_hasRoundedTransparentCornersAndCachesResult() {
        val styled = AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
        val exp = LiquidCrystalCardRenderer.renderCardBackdrop(
            width = 480,
            height = 210,
            cornerRadius = 32f,
            styled = styled,
            compact = false
        )
        assertEquals(480, exp.width)
        assertEquals(210, exp.height)
        assertEquals(0, Color.alpha(exp.getPixel(0, 0)))
        assertEquals(0, Color.alpha(exp.getPixel(479, 0)))
        assertEquals(0, Color.alpha(exp.getPixel(0, 209)))
        assertEquals(0, Color.alpha(exp.getPixel(479, 209)))
        assertTrue(Color.alpha(exp.getPixel(240, 105)) > 180)

        val cachedA = LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(styled)
        val cachedB = LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(styled)
        assertSame(cachedA, cachedB)

        val disc = LiquidCrystalCardRenderer.getOrRenderGlassPlayDisc(120)
        assertEquals(120, disc.width)
        assertEquals(120, disc.height)
        assertEquals(0, Color.alpha(disc.getPixel(0, 0)))
        assertTrue(Color.alpha(disc.getPixel(60, 60)) > 20)
    }

    @Test
    fun provider_switchesCleanlyBetweenLiquidCrystalAndSystemMedia() {
        val context = RuntimeEnvironment.getApplication()
        val player = ExoPlayer.Builder(context).build()
        val session = MediaSession.Builder(context, player)
            .setId("lc_switch_test_${System.nanoTime()}")
            .build()
        val provider = SurWaveMediaNotificationProvider(
            context = context,
            channelId = PlaybackEngineBridge.CHANNEL_ID,
            smallIconResId = R.drawable.ic_stat_surwave
        )
        val previousMode = PlaybackEngineBridge.notificationStyleMode
        try {
            val item = MediaItem.Builder()
                .setMediaId("lc_track_1")
                .setUri("file:///music/syndrom.mp3")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Syndrom")
                        .setArtist("Viktor Sheen")
                        .setDurationMs(152_000L)
                        .build()
                )
                .build()
            player.setMediaItem(item)

            val fakeFactory = object : MediaNotification.ActionFactory {
                override fun createMediaAction(
                    mediaSession: MediaSession,
                    icon: IconCompat,
                    title: CharSequence,
                    command: Int
                ): NotificationCompat.Action = NotificationCompat.Action.Builder(icon, title, null).build()

                override fun createCustomAction(
                    mediaSession: MediaSession,
                    icon: IconCompat,
                    title: CharSequence,
                    customAction: String,
                    extras: Bundle
                ): NotificationCompat.Action = NotificationCompat.Action.Builder(icon, title, null).build()

                override fun createCustomActionFromCustomCommandButton(
                    mediaSession: MediaSession,
                    customCommandButton: androidx.media3.session.CommandButton
                ): NotificationCompat.Action = NotificationCompat.Action.Builder(
                    IconCompat.createWithResource(context, android.R.drawable.ic_media_play),
                    customCommandButton.displayName,
                    null
                ).build()

                override fun createMediaActionPendingIntent(
                    mediaSession: MediaSession,
                    command: Long
                ): android.app.PendingIntent = android.app.PendingIntent.getActivity(
                    context,
                    command.toInt(),
                    android.content.Intent(),
                    android.app.PendingIntent.FLAG_IMMUTABLE
                )
            }

            // 1. LIQUID_CRYSTAL mode uses custom RemoteViews under single ID 2048
            PlaybackEngineBridge.notificationStyleMode = NotificationStyleMode.LIQUID_CRYSTAL
            val lcNotif = provider.createNotification(
                mediaSession = session,
                customLayout = ImmutableList.of(),
                actionFactory = fakeFactory,
                onNotificationChangedCallback = MediaNotification.Provider.Callback {}
            )
            assertEquals(2048, lcNotif.notificationId)
            val nLc = lcNotif.notification
            assertEquals(Notification.CATEGORY_SERVICE, nLc.category)
            assertEquals(Notification.VISIBILITY_PUBLIC, nLc.visibility)
            assertNotNull(nLc.contentView)
            assertNotNull(nLc.bigContentView)
            assertNotNull(nLc.headsUpContentView)
            assertEquals(R.layout.notification_liquid_crystal_compact, nLc.contentView.layoutId)
            assertEquals(R.layout.notification_liquid_crystal_expanded, nLc.bigContentView.layoutId)

            // Guard against Android's 1 MB Binder TransactionTooLargeException silently dropping custom cards
            val styled = AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
            val expBytes = LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(styled).allocationByteCount
            val cmpBytes = LiquidCrystalCardRenderer.getOrRenderCompactBackdrop(styled).allocationByteCount
            val thmBytes = LiquidCrystalCardRenderer.getOrRenderNotifThumb(styled).allocationByteCount
            val orbBmp = LiquidCrystalCardRenderer.getOrRenderProgressOrbBar(500)
            assertEquals(240, orbBmp.width)
            assertEquals(18, orbBmp.height)
            assertTrue(Color.alpha(orbBmp.getPixel(120, 9)) > 180)
            val totalBinderBytes = expBytes + cmpBytes + thmBytes + orbBmp.allocationByteCount
            assertTrue("Expected Binder bitmap payload <= 450 KB, got $totalBinderBytes B", totalBinderBytes <= 450_000)

            // 2. SYSTEM_MEDIA mode uses native MediaStyle without custom RemoteViews under same ID 2048
            PlaybackEngineBridge.notificationStyleMode = NotificationStyleMode.SYSTEM_MEDIA
            val sysNotif = provider.createNotification(
                mediaSession = session,
                customLayout = ImmutableList.of(),
                actionFactory = fakeFactory,
                onNotificationChangedCallback = MediaNotification.Provider.Callback {}
            )
            assertEquals(2048, sysNotif.notificationId)
            val nSys = sysNotif.notification
            assertNull(nSys.contentView)
            assertEquals(5, nSys.actions.size)
        } finally {
            PlaybackEngineBridge.notificationStyleMode = previousMode
            provider.release()
            session.release()
            player.release()
        }
    }
}
