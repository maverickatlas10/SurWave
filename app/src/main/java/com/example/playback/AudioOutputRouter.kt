package com.example.playback

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings

/**
 * Pure public-API Android audio output routing helper.
 *
 * Never creates a fake device selector and never relies on private/undocumented system APIs.
 * Resolves the best available system-supported audio output panel for switching between
 * Bluetooth devices, wired/USB headphones, and phone speakers.
 */
object AudioOutputRouter {

    const val ACTION_VOLUME_PANEL = Settings.Panel.ACTION_VOLUME
    const val ACTION_BLUETOOTH_SETTINGS = Settings.ACTION_BLUETOOTH_SETTINGS
    const val ACTION_SOUND_SETTINGS = Settings.ACTION_SOUND_SETTINGS

    /**
     * Pure JVM-testable ordered list of candidate public system intents to open
     * Android's native audio output / volume routing interface.
     */
    fun candidateActions(sdkInt: Int = Build.VERSION.SDK_INT): List<String> = buildList {
        if (sdkInt >= Build.VERSION_CODES.Q) {
            add(ACTION_VOLUME_PANEL)
        }
        add(ACTION_BLUETOOTH_SETTINGS)
        add(ACTION_SOUND_SETTINGS)
    }

    /**
     * Builds the highest-priority resolvable system intent for audio output selection.
     */
    fun resolveOutputSelectorIntent(context: Context): Intent? {
        val pm = context.packageManager
        for (action in candidateActions(Build.VERSION.SDK_INT)) {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.resolveActivity(intent, 0)
                }
            }.getOrNull()
            if (resolved != null) return intent
        }
        return null
    }

    /**
     * Launches the native Android audio output / volume panel safely from a Service or Activity.
     * Returns true if a valid system activity was opened.
     */
    fun openNativeAudioOutputSelector(context: Context): Boolean {
        val intent = resolveOutputSelectorIntent(context) ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Describes the current real hardware audio output route using public [AudioManager.getDevices]
     * (zero extra runtime permissions required).
     */
    fun describeActiveOutputRoute(context: Context): String {
        val am = context.getSystemService(AudioManager::class.java) ?: return "Phone Speaker"
        val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
            .getOrDefault(emptyArray())

        for (d in devices) {
            when (d.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST -> {
                    val name = d.productName?.toString()?.trim().orEmpty()
                    return if (name.isNotEmpty()) "Bluetooth • $name" else "Bluetooth Audio"
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> return "Wired Headphones"
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> return "USB Audio"
            }
        }
        return "Phone Speaker"
    }

    /**
     * Classifies the active hardware audio output into one of the three Auto-EQ buckets
     * (Bluetooth -> Wired/USB -> Speaker) using public [AudioManager.getDevices] APIs only.
     */
    fun resolveActiveOutputBucket(context: Context): com.example.data.model.AudioOutputBucket {
        val am = context.getSystemService(AudioManager::class.java)
            ?: return com.example.data.model.AudioOutputBucket.SPEAKER
        val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
            .getOrDefault(emptyArray())
        return classifyDeviceTypes(devices.map { it.type })
    }

    fun classifyDeviceTypes(deviceTypes: Iterable<Int>): com.example.data.model.AudioOutputBucket {
        var hasWired = false
        for (type in deviceTypes) {
            when (type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST -> {
                    return com.example.data.model.AudioOutputBucket.BLUETOOTH
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> {
                    hasWired = true
                }
            }
        }
        return if (hasWired) {
            com.example.data.model.AudioOutputBucket.WIRED
        } else {
            com.example.data.model.AudioOutputBucket.SPEAKER
        }
    }
}
