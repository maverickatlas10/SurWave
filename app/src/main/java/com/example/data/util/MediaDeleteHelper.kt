package com.example.data.util

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File

sealed interface MediaDeleteOutcome {
    data object Deleted : MediaDeleteOutcome
    data class NeedsUserConsent(val intentSender: IntentSender) : MediaDeleteOutcome
    data object Failed : MediaDeleteOutcome
}

object MediaDeleteHelper {

    fun isMediaStoreUri(uri: Uri): Boolean =
        uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY

    fun isSystemTrashSupportedForUris(uriStrings: List<String>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return uriStrings.any { str ->
            val uri = runCatching { Uri.parse(str) }.getOrNull()
            uri != null && isMediaStoreUri(uri)
        }
    }

    /**
     * Moves one or more audio/video files to Android's real 30-day Trash Bin on API 30+
     * via MediaStore.createTrashRequest(..., true). For legacy / SAF / non-MediaStore URIs,
     * returns Deleted so the app-managed 30-day TrashBinStore hides & tracks them cleanly.
     */
    fun requestMoveToTrashBatch(context: Context, uriStrings: List<String>): MediaDeleteOutcome {
        val mediaUris = uriStrings.mapNotNull { str ->
            runCatching { Uri.parse(str) }.getOrNull()?.takeIf { isMediaStoreUri(it) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaUris.isNotEmpty()) {
            return runCatching {
                val pi = MediaStore.createTrashRequest(context.contentResolver, mediaUris, true)
                MediaDeleteOutcome.NeedsUserConsent(pi.intentSender)
            }.getOrElse {
                // Fallback to app-managed Trash Bin if provider rejects the request
                MediaDeleteOutcome.Deleted
            }
        }
        return MediaDeleteOutcome.Deleted
    }

    /**
     * Restores one or more audio/video files from Android's 30-day Trash Bin on API 30+
     * via MediaStore.createTrashRequest(..., false).
     */
    fun requestRestoreFromTrashBatch(context: Context, uriStrings: List<String>): MediaDeleteOutcome {
        val mediaUris = uriStrings.mapNotNull { str ->
            runCatching { Uri.parse(str) }.getOrNull()?.takeIf { isMediaStoreUri(it) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaUris.isNotEmpty()) {
            return runCatching {
                val pi = MediaStore.createTrashRequest(context.contentResolver, mediaUris, false)
                MediaDeleteOutcome.NeedsUserConsent(pi.intentSender)
            }.getOrElse {
                MediaDeleteOutcome.Deleted
            }
        }
        return MediaDeleteOutcome.Deleted
    }

    /**
     * Permanently deletes one or more audio/video files across Android 7–15+.
     */
    fun requestPermanentDeleteBatch(context: Context, uriStrings: List<String>): MediaDeleteOutcome {
        val parsed = uriStrings.mapNotNull { str -> runCatching { Uri.parse(str) }.getOrNull() }
        val mediaUris = parsed.filter { isMediaStoreUri(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaUris.isNotEmpty()) {
            return runCatching {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, mediaUris)
                MediaDeleteOutcome.NeedsUserConsent(pi.intentSender)
            }.getOrElse {
                deleteNonMediaStoreBatch(context, parsed)
            }
        }
        return deleteNonMediaStoreBatch(context, parsed)
    }

    fun requestDelete(context: Context, uriString: String): MediaDeleteOutcome =
        requestPermanentDeleteBatch(context, listOf(uriString))

    fun trySilentDelete(context: Context, uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return runCatching {
            when {
                uri.scheme == "android.resource" -> false
                uri.scheme == "file" -> {
                    val f = uri.path?.let(::File) ?: return false
                    !f.exists() || f.delete()
                }
                DocumentsContract.isDocumentUri(context, uri) ->
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                else -> context.contentResolver.delete(uri, null, null) > 0
            }
        }.getOrDefault(false)
    }

    private fun deleteNonMediaStoreBatch(context: Context, uris: List<Uri>): MediaDeleteOutcome {
        var anyDeleted = false
        for (uri in uris) {
            if (uri.scheme == "android.resource") continue
            if (uri.scheme == "file") {
                val f = uri.path?.let(::File)
                if (f != null && (!f.exists() || f.delete())) anyDeleted = true
                continue
            }
            if (runCatching { DocumentsContract.isDocumentUri(context, uri) }.getOrDefault(false)) {
                if (runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)) {
                    anyDeleted = true
                    continue
                }
            }
            when (val res = attemptDirectDelete(context, uri)) {
                is MediaDeleteOutcome.NeedsUserConsent -> return res
                MediaDeleteOutcome.Deleted -> anyDeleted = true
                MediaDeleteOutcome.Failed -> Unit
            }
        }
        return if (anyDeleted) MediaDeleteOutcome.Deleted else MediaDeleteOutcome.Failed
    }

    private fun attemptDirectDelete(context: Context, uri: Uri): MediaDeleteOutcome {
        return try {
            val rows = context.contentResolver.delete(uri, null, null)
            if (rows > 0) MediaDeleteOutcome.Deleted else MediaDeleteOutcome.Failed
        } catch (sec: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                MediaDeleteOutcome.NeedsUserConsent(sec.userAction.actionIntent.intentSender)
            } else {
                MediaDeleteOutcome.Failed
            }
        } catch (_: Throwable) {
            MediaDeleteOutcome.Failed
        }
    }
}
