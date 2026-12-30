package com.example

import android.app.Notification
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.example.data.source.DemoTrackCatalog
import com.example.playback.AlbumArtworkStyleHelper
import com.example.playback.PlaybackEngineBridge
import com.example.playback.SurWaveMediaNotificationProvider
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SurWaveMediaNotificationProviderTest {

    @Test
    fun demoTrackCatalog_hasZeroBundledAudioTracks() {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(DemoTrackCatalog.buildTracks(context).isEmpty())
    }

    @Test
    fun notificationIdsAndChannels_replaceLegacyValuesCleanly() {
        assertNotEquals(
            SurWaveMediaNotificationProvider.NOTIFICATION_ID,
            SurWaveMediaNotificationProvider.LEGACY_NOTIFICATION_ID
        )
        assertEquals(2048, SurWaveMediaNotificationProvider.NOTIFICATION_ID)
        assertEquals(1001, SurWaveMediaNotificationProvider.LEGACY_NOTIFICATION_ID)
        assertEquals("surwave_playback_v3", PlaybackEngineBridge.CHANNEL_ID)
        assertEquals("surwave_playback_v2", PlaybackEngineBridge.LEGACY_CHANNEL_ID_V2)
        assertEquals("surwave_playback_channel", PlaybackEngineBridge.LEGACY_CHANNEL_ID)
    }

    @Test
    fun defaultArtworkBytes_returnsNonEmptyJpegBytes() {
        val bytes = AlbumArtworkStyleHelper.getOrCreateDefaultArtworkBytes()
        assertNotNull(bytes)
        assertTrue("Expected non-empty JPEG artwork bytes", bytes!!.size > 200)
        // JPEG magic header FF D8
        assertEquals(0xFF.toByte(), bytes[0])
        assertEquals(0xD8.toByte(), bytes[1])
    }

    @Test
    fun standaloneNotificationProvider_publishes5ActionsCompactViewAndMetadata() {
        val context = RuntimeEnvironment.getApplication()
        val player = ExoPlayer.Builder(context).build()
        val session = MediaSession.Builder(context, player)
            .setId("test_surwave_session_${System.nanoTime()}")
            .build()
        val provider = SurWaveMediaNotificationProvider(
            context = context,
            channelId = PlaybackEngineBridge.CHANNEL_ID,
            smallIconResId = R.drawable.ic_stat_surwave
        )
        val previousMode = PlaybackEngineBridge.notificationStyleMode
        PlaybackEngineBridge.notificationStyleMode = com.example.data.model.NotificationStyleMode.SYSTEM_MEDIA
        try {
            val item = MediaItem.Builder()
                .setMediaId("track_1")
                .setUri("file:///music/midnight_sky.mp3")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Midnight Sky")
                        .setArtist("Arjun Sen")
                        .setAlbumTitle("Nocturne")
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

            val mediaNotif = provider.createNotification(
                mediaSession = session,
                customLayout = ImmutableList.of(),
                actionFactory = fakeFactory,
                onNotificationChangedCallback = MediaNotification.Provider.Callback {}
            )

            assertEquals(SurWaveMediaNotificationProvider.NOTIFICATION_ID, mediaNotif.notificationId)
            val n = mediaNotif.notification
            assertEquals(Notification.CATEGORY_TRANSPORT, n.category)
            assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
            assertEquals("Midnight Sky", n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
            assertEquals("Arjun Sen", n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
            assertEquals("Nocturne", n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString())
            assertNotNull(n.contentIntent)
            assertNotNull(n.deleteIntent)
            assertNotNull(n.getLargeIcon())
            assertEquals(5, n.actions.size)
            assertEquals("Previous", n.actions[0].title.toString())
            assertEquals("Play", n.actions[1].title.toString())
            assertEquals("Next", n.actions[2].title.toString())
            assertEquals(context.getString(R.string.equalizer_action_label), n.actions[3].title.toString())
            assertEquals(context.getString(R.string.audio_output_action_label), n.actions[4].title.toString())
            assertArrayEquals(intArrayOf(0, 1, 2), n.extras.getIntArray(Notification.EXTRA_COMPACT_ACTIONS))
        } finally {
            PlaybackEngineBridge.notificationStyleMode = previousMode
            provider.release()
            session.release()
            player.release()
        }
    }
}
