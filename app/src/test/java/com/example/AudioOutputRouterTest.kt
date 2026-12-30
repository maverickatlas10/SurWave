package com.example

import com.example.playback.AudioOutputRouter
import com.example.playback.PlaybackEngineBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AudioOutputRouterTest {

    @Test
    fun candidateActions_api35And30_prioritizeVolumePanelThenBluetoothThenSound() {
        val api35 = AudioOutputRouter.candidateActions(sdkInt = 35)
        assertEquals(
            listOf(
                AudioOutputRouter.ACTION_VOLUME_PANEL,
                AudioOutputRouter.ACTION_BLUETOOTH_SETTINGS,
                AudioOutputRouter.ACTION_SOUND_SETTINGS
            ),
            api35
        )

        val api29 = AudioOutputRouter.candidateActions(sdkInt = 29)
        assertEquals(api35, api29)
    }

    @Test
    fun candidateActions_api28AndBelow_omitVolumePanelAndUsePublicSettings() {
        val api28 = AudioOutputRouter.candidateActions(sdkInt = 28)
        assertFalse(api28.contains(AudioOutputRouter.ACTION_VOLUME_PANEL))
        assertEquals(
            listOf(
                AudioOutputRouter.ACTION_BLUETOOTH_SETTINGS,
                AudioOutputRouter.ACTION_SOUND_SETTINGS
            ),
            api28
        )
    }

    @Test
    fun playbackBridge_notificationCustomCommands_matchExpectedActions() {
        assertEquals(PlaybackEngineBridge.ACTION_OPEN_EQUALIZER, PlaybackEngineBridge.CMD_OPEN_EQUALIZER.customAction)
        assertEquals(PlaybackEngineBridge.ACTION_OPEN_AUDIO_OUTPUT, PlaybackEngineBridge.CMD_OPEN_AUDIO_OUTPUT.customAction)
        assertEquals(PlaybackEngineBridge.ACTION_STOP_PLAYBACK, PlaybackEngineBridge.CMD_STOP_PLAYBACK.customAction)
        assertTrue(PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER.isNotBlank())
    }
}
