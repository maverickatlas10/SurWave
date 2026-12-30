package com.example.data.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.model.Track

sealed interface RingtoneResult {
    data object Success : RingtoneResult
    data object NeedsPermission : RingtoneResult
    data class Error(val message: String) : RingtoneResult
}

object RingtoneHelper {

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun openWriteSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun setTrackAsRingtone(context: Context, track: Track): RingtoneResult {
        if (!canWriteSettings(context)) {
            return RingtoneResult.NeedsPermission
        }
        return runCatching {
            val targetUri = if (track.uri.startsWith("content://")) {
                Uri.parse(track.uri)
            } else {
                // Copy bundled demo audio to MediaStore Ringtones cleanly
                val safeName = track.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "surwave_ringtone" }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "${safeName}.wav")
                    put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.TITLE, track.title)
                    put(MediaStore.Audio.Media.ARTIST, track.artist)
                    put(MediaStore.Audio.Media.IS_RINGTONE, true)
                    put(MediaStore.Audio.Media.IS_MUSIC, false)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "Ringtones/SurWave")
                    }
                }
                val resolver = context.contentResolver
                val inserted = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return RingtoneResult.Error("Could not register ringtone")
                resolver.openInputStream(Uri.parse(track.uri))?.use { input ->
                    resolver.openOutputStream(inserted)?.use { output ->
                        input.copyTo(output)
                    }
                }
                inserted
            }
            RingtoneManager.setActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE,
                targetUri
            )
            RingtoneResult.Success
        }.getOrElse { err ->
            RingtoneResult.Error(err.message ?: "Failed to set ringtone")
        }
    }
}
