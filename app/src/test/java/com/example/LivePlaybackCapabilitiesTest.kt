package com.example

import android.app.NotificationManager
import android.os.Bundle
import com.example.playback.LivePlaybackCapabilities
import com.example.playback.LivePlaybackTier
import com.example.playback.OemFamily
import com.example.playback.SurWaveMediaNotificationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LivePlaybackCapabilitiesTest {

    @Test
    fun classifyOem_recognizesAllRequestedManufacturers() {
        assertEquals(
            OemFamily.VIVO_ORIGIN_OS,
            LivePlaybackCapabilities.classifyOem("vivo", "vivo", "V2408A", "OriginOS 6")
        )
        assertEquals(
            OemFamily.VIVO_ORIGIN_OS,
            LivePlaybackCapabilities.classifyOem("vivo", "iQOO", "I2401", "")
        )
        assertEquals(
            OemFamily.SAMSUNG_ONE_UI,
            LivePlaybackCapabilities.classifyOem("samsung", "samsung", "SM-S938B", "")
        )
        assertEquals(
            OemFamily.XIAOMI_HYPER_OS,
            LivePlaybackCapabilities.classifyOem("Xiaomi", "Redmi", "24090RA29G", "OS2.0")
        )
        assertEquals(
            OemFamily.OPPO_COLOR_OS,
            LivePlaybackCapabilities.classifyOem("OPPO", "OPPO", "CPH2651", "ColorOS 15")
        )
        assertEquals(
            OemFamily.REALME_UI,
            LivePlaybackCapabilities.classifyOem("realme", "realme", "RMX3990", "")
        )
        assertEquals(
            OemFamily.ONEPLUS_OXYGEN_OS,
            LivePlaybackCapabilities.classifyOem("OnePlus", "OnePlus", "CPH2649", "OxygenOS 15")
        )
        assertEquals(
            OemFamily.GOOGLE_PIXEL,
            LivePlaybackCapabilities.classifyOem("Google", "google", "Pixel 9 Pro", "")
        )
        assertEquals(
            OemFamily.GENERIC_ANDROID,
            LivePlaybackCapabilities.classifyOem("Fairphone", "Fairphone", "FP5", "")
        )
    }

    @Test
    fun detect_selectsAndroid16LiveUpdatesOnlyWhenAllRequirementsMet() {
        val eligible = LivePlaybackCapabilities.detect(
            manufacturer = "vivo",
            brand = "vivo",
            model = "V2408A",
            sdkInt = 36,
            androidRelease = "16",
            notificationsEnabled = true,
            channelImportance = NotificationManager.IMPORTANCE_LOW,
            canPostPromoted = true
        )
        assertEquals(LivePlaybackTier.ANDROID_16_LIVE_UPDATES, eligible.tier)
        assertTrue(eligible.isPromotedApiAvailable)
        assertTrue(eligible.channelEligibleForPromotion)
        assertTrue(eligible.deviceSummary.contains("Vivo OriginOS"))

        // IMPORTANCE_MIN disqualifies Android 16 Live Updates promotion
        val minImportance = LivePlaybackCapabilities.detect(
            manufacturer = "vivo",
            brand = "vivo",
            model = "V2408A",
            sdkInt = 36,
            androidRelease = "16",
            notificationsEnabled = true,
            channelImportance = NotificationManager.IMPORTANCE_MIN,
            canPostPromoted = true
        )
        assertEquals(LivePlaybackTier.STANDARD_MEDIA_STYLE, minImportance.tier)
        assertFalse(minImportance.channelEligibleForPromotion)

        // Revoked promoted-ongoing permission falls back cleanly to OEM standard MediaSession surface
        val promotedDenied = LivePlaybackCapabilities.detect(
            manufacturer = "samsung",
            brand = "samsung",
            model = "SM-S938B",
            sdkInt = 36,
            androidRelease = "16",
            notificationsEnabled = true,
            channelImportance = NotificationManager.IMPORTANCE_LOW,
            canPostPromoted = false
        )
        assertEquals(LivePlaybackTier.OEM_MEDIA_SESSION_SURFACE, promotedDenied.tier)

        // Disabled notifications always fall back to standard tier (never claim Live Updates)
        val notifOff = LivePlaybackCapabilities.detect(
            manufacturer = "Google",
            brand = "google",
            model = "Pixel 9",
            sdkInt = 36,
            androidRelease = "16",
            notificationsEnabled = false,
            channelImportance = NotificationManager.IMPORTANCE_LOW,
            canPostPromoted = true
        )
        assertEquals(LivePlaybackTier.STANDARD_MEDIA_STYLE, notifOff.tier)
    }

    @Test
    fun detect_preApi36DevicesNeverClaimAndroid16LiveUpdates() {
        val samsung15 = LivePlaybackCapabilities.detect(
            manufacturer = "samsung",
            brand = "samsung",
            model = "SM-S928B",
            sdkInt = 35,
            androidRelease = "15",
            notificationsEnabled = true,
            channelImportance = NotificationManager.IMPORTANCE_LOW,
            canPostPromoted = true // even if true mistakenly, SDK < 36 must guard
        )
        assertFalse(samsung15.isPromotedApiAvailable)
        assertEquals(LivePlaybackTier.OEM_MEDIA_SESSION_SURFACE, samsung15.tier)

        val generic14 = LivePlaybackCapabilities.detect(
            manufacturer = "UnknownOEM",
            brand = "Unknown",
            model = "X1",
            sdkInt = 34,
            androidRelease = "14",
            notificationsEnabled = true,
            channelImportance = NotificationManager.IMPORTANCE_LOW,
            canPostPromoted = false
        )
        assertEquals(LivePlaybackTier.STANDARD_MEDIA_STYLE, generic14.tier)
    }

    @Test
    fun liveUpdateMetadata_respectsSdkAndPlaybackState() {
        val playing36 = Bundle()
        assertTrue(SurWaveMediaNotificationProvider.applyLiveUpdateMetadata(playing36, isPlaying = true, sdkInt = 36))
        assertTrue(playing36.getBoolean(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING))

        val paused36 = Bundle().apply {
            putBoolean(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }
        assertFalse(SurWaveMediaNotificationProvider.applyLiveUpdateMetadata(paused36, isPlaying = false, sdkInt = 36))
        assertFalse(paused36.containsKey(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING))

        val playing35 = Bundle()
        assertFalse(SurWaveMediaNotificationProvider.applyLiveUpdateMetadata(playing35, isPlaying = true, sdkInt = 35))
        assertFalse(playing35.containsKey(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING))
    }
}
