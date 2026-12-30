package com.example.playback

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat

/**
 * Broad OEM skin families whose public media surfaces read standard AndroidX Media3
 * MediaSession + MediaStyle notifications (and Android 16 Live Updates on API 36+).
 *
 * Detection never grants private API access and never alters notification behavior
 * with undocumented flags or package spoofing.
 */
enum class OemFamily(val displayLabel: String) {
    VIVO_ORIGIN_OS("Vivo OriginOS"),
    SAMSUNG_ONE_UI("Samsung One UI"),
    XIAOMI_HYPER_OS("Xiaomi HyperOS"),
    OPPO_COLOR_OS("OPPO ColorOS"),
    REALME_UI("Realme UI"),
    ONEPLUS_OXYGEN_OS("OnePlus OxygenOS"),
    GOOGLE_PIXEL("Google Pixel"),
    GENERIC_ANDROID("Android")
}

/**
 * Honest runtime tier describing what the OS actually allows right now.
 */
enum class LivePlaybackTier {
    /** API 36+ with notifications enabled, channel >= IMPORTANCE_LOW, and promoted ongoing allowed. */
    ANDROID_16_LIVE_UPDATES,

    /** Recognized OEM device using standard public MediaSession + MediaStyle notification surface. */
    OEM_MEDIA_SESSION_SURFACE,

    /** Standard Android Media3 MediaSession + MediaStyle notification fallback. */
    STANDARD_MEDIA_STYLE
}

/**
 * Snapshot of detected device/OS media integration capabilities.
 */
data class LivePlaybackCapabilities(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val sdkInt: Int,
    val androidRelease: String,
    val oemFamily: OemFamily,
    val tier: LivePlaybackTier,
    val notificationsEnabled: Boolean,
    val channelImportance: Int,
    val isPromotedApiAvailable: Boolean,
    val canPostPromotedNotifications: Boolean,
    val channelEligibleForPromotion: Boolean
) {
    val deviceSummary: String
        get() {
            val base = oemFamily.displayLabel.takeIf { oemFamily != OemFamily.GENERIC_ANDROID }
                ?: manufacturer.replaceFirstChar { it.uppercase() }.ifBlank { "Android" }
            return "$base • Android $androidRelease (API $sdkInt)"
        }

    companion object {
        private const val IMPORTANCE_MIN_COMPAT = 1
        private const val IMPORTANCE_LOW_COMPAT = 2
        private const val IMPORTANCE_UNKNOWN = -1000

        /**
         * Pure, JVM-testable OEM classification based on public Build properties.
         */
        fun classifyOem(
            manufacturer: String,
            brand: String,
            model: String = "",
            romDisplay: String = ""
        ): OemFamily {
            val m = manufacturer.lowercase().trim()
            val b = brand.lowercase().trim()
            val mod = model.lowercase().trim()
            val rom = romDisplay.lowercase().trim()
            return when {
                m.contains("vivo") || b.contains("vivo") || b.contains("iqoo") || m.contains("iqoo") ||
                    rom.contains("originos") || rom.contains("funtouch") -> OemFamily.VIVO_ORIGIN_OS
                m.contains("samsung") || b.contains("samsung") -> OemFamily.SAMSUNG_ONE_UI
                m.contains("xiaomi") || b.contains("xiaomi") || b.contains("redmi") || b.contains("poco") ||
                    rom.contains("hyperos") || rom.contains("miui") -> OemFamily.XIAOMI_HYPER_OS
                m.contains("oneplus") || b.contains("oneplus") || rom.contains("oxygenos") -> OemFamily.ONEPLUS_OXYGEN_OS
                m.contains("realme") || b.contains("realme") -> OemFamily.REALME_UI
                m.contains("oppo") || b.contains("oppo") || rom.contains("coloros") -> OemFamily.OPPO_COLOR_OS
                (m.contains("google") || b.contains("google")) &&
                    (mod.contains("pixel") || m.contains("google")) -> OemFamily.GOOGLE_PIXEL
                else -> OemFamily.GENERIC_ANDROID
            }
        }

        /**
         * Pure capability resolver so unit tests can verify every OS/OEM/permission matrix.
         * Never claims ANDROID_16_LIVE_UPDATES unless API >= 36, notifications are enabled,
         * channel importance is >= IMPORTANCE_LOW (never IMPORTANCE_MIN or NONE),
         * and the OS grants promoted ongoing notifications.
         */
        fun detect(
            manufacturer: String,
            brand: String,
            model: String = "",
            sdkInt: Int,
            androidRelease: String,
            notificationsEnabled: Boolean,
            channelImportance: Int,
            canPostPromoted: Boolean,
            romDisplay: String = ""
        ): LivePlaybackCapabilities {
            val oemFamily = classifyOem(manufacturer, brand, model, romDisplay)
            val isPromotedApiAvailable = sdkInt >= 36
            val channelEligible = notificationsEnabled &&
                (channelImportance == IMPORTANCE_UNKNOWN || channelImportance >= IMPORTANCE_LOW_COMPAT) &&
                channelImportance != IMPORTANCE_MIN_COMPAT &&
                channelImportance != 0

            val tier = when {
                isPromotedApiAvailable && canPostPromoted && channelEligible ->
                    LivePlaybackTier.ANDROID_16_LIVE_UPDATES
                notificationsEnabled && channelEligible && oemFamily != OemFamily.GENERIC_ANDROID ->
                    LivePlaybackTier.OEM_MEDIA_SESSION_SURFACE
                else ->
                    LivePlaybackTier.STANDARD_MEDIA_STYLE
            }

            return LivePlaybackCapabilities(
                manufacturer = manufacturer,
                brand = brand,
                model = model,
                sdkInt = sdkInt,
                androidRelease = androidRelease,
                oemFamily = oemFamily,
                tier = tier,
                notificationsEnabled = notificationsEnabled,
                channelImportance = channelImportance,
                isPromotedApiAvailable = isPromotedApiAvailable,
                canPostPromotedNotifications = canPostPromoted,
                channelEligibleForPromotion = channelEligible
            )
        }

        /**
         * Inspects the real running Android device using public APIs only.
         */
        fun inspect(context: Context, channelId: String): LivePlaybackCapabilities {
            val appContext = context.applicationContext
            val notificationsEnabled = runCatching {
                NotificationManagerCompat.from(appContext).areNotificationsEnabled()
            }.getOrDefault(false)

            val channelImportance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    val nm = appContext.getSystemService(NotificationManager::class.java)
                    nm?.getNotificationChannel(channelId)?.importance ?: IMPORTANCE_UNKNOWN
                }.getOrDefault(IMPORTANCE_UNKNOWN)
            } else {
                IMPORTANCE_UNKNOWN
            }

            val canPostPromoted = SurWaveMediaNotificationProvider.canPostPromotedUpdates(appContext)
            val romDisplay = runCatching { Build.DISPLAY.orEmpty() }.getOrDefault("")

            return detect(
                manufacturer = Build.MANUFACTURER.orEmpty(),
                brand = Build.BRAND.orEmpty(),
                model = Build.MODEL.orEmpty(),
                sdkInt = Build.VERSION.SDK_INT,
                androidRelease = Build.VERSION.RELEASE.orEmpty(),
                notificationsEnabled = notificationsEnabled,
                channelImportance = channelImportance,
                canPostPromoted = canPostPromoted,
                romDisplay = romDisplay
            )
        }
    }
}

/**
 * Event-driven runtime diagnostics captured when Media3 builds a playback notification.
 * Updated only when notification state actually changes (zero background polling).
 */
data class LiveNotificationDiagnostics(
    val hasPromotableCharacteristics: Boolean? = null,
    val isPromotedOngoing: Boolean? = null,
    val isPlaying: Boolean = false,
    val dynamicColorArgb: Int? = null
)
