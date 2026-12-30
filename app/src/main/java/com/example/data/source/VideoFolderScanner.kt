package com.example.data.source

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.example.playback.SurWaveVideoPlayerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScannedVideoFile(
    val uri: Uri,
    val title: String,
    val formatLabel: String,
    val durationMs: Long,
    val resolutionLabel: String
)

/**
 * Zero-permission SAF folder scanner for local videos.
 * Recursively traverses a user-selected directory tree via DocumentsContract
 * without requesting broad READ_MEDIA_VIDEO or READ_EXTERNAL_STORAGE permissions.
 */
object VideoFolderScanner {

    private val VIDEO_EXTENSIONS = SurWaveVideoPlayerFactory.SUPPORTED_VIDEO_EXTENSIONS

    private const val MAX_DEPTH = 6
    private const val MAX_FILES = 300

    suspend fun scanTreeUri(context: Context, treeUri: Uri): List<ScannedVideoFile> =
        withContext(Dispatchers.IO) {
            val results = ArrayList<ScannedVideoFile>()
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return@withContext emptyList()
            val visitedDirs = HashSet<String>()
            walkDirectory(
                context = context,
                treeUri = treeUri,
                parentDocId = rootDocId,
                depth = 0,
                visitedDirs = visitedDirs,
                out = results
            )
            results
        }

    private fun walkDirectory(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        visitedDirs: MutableSet<String>,
        out: MutableList<ScannedVideoFile>
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES || !visitedDirs.add(parentDocId)) return

        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        }.getOrNull() ?: return

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
            if (cursor == null) return

            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

            val subDirs = ArrayList<String>()
            while (cursor.moveToNext() && out.size < MAX_FILES) {
                val docId = cursor.getString(idCol) ?: continue
                val displayName = cursor.getString(nameCol).orEmpty()
                val mimeType = cursor.getString(mimeCol).orEmpty()

                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (!displayName.startsWith(".")) {
                        subDirs.add(docId)
                    }
                    continue
                }

                val ext = displayName.substringAfterLast('.', "").lowercase()
                val isVideo = mimeType.startsWith("video/", ignoreCase = true) || ext in VIDEO_EXTENSIONS
                if (!isVideo) continue

                val docUri = runCatching {
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }.getOrNull() ?: continue

                val meta = extractMetadata(context, docUri, displayName, mimeType)
                out.add(meta)
            }

            cursor.close()
            cursor = null

            for (dirId in subDirs) {
                if (out.size >= MAX_FILES) break
                walkDirectory(context, treeUri, dirId, depth + 1, visitedDirs, out)
            }
        } catch (_: Throwable) {
            // Skip inaccessible or revoked folders safely without crashing
        } finally {
            runCatching { cursor?.close() }
        }
    }

    suspend fun extractMetadataAsync(
        context: Context,
        uri: Uri,
        displayNameHint: String = "",
        mimeHint: String = ""
    ): ScannedVideoFile = withContext(Dispatchers.IO) {
        extractMetadata(context, uri, displayNameHint, mimeHint)
    }

    private fun extractMetadata(
        context: Context,
        uri: Uri,
        displayNameHint: String,
        mimeHint: String
    ): ScannedVideoFile {
        var displayName = displayNameHint
        var mimeType = mimeHint

        if (displayName.isBlank()) {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        displayName = c.getString(0).orEmpty()
                    }
                }
            }
        }
        if (mimeType.isBlank()) {
            mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        }

        var durationMs = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
            // Keep safe defaults if vendor codec cannot inspect metadata
        } finally {
            runCatching { retriever.release() }
        }

        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "Video" }
        val formatLabel = SurWaveVideoPlayerFactory.resolveFormatLabel(displayName, mimeType)

        val maxDim = maxOf(width, height)
        val resolutionLabel = when {
            maxDim >= 3840 -> "4K"
            maxDim >= 2560 -> "2K"
            maxDim >= 1920 -> "1080P"
            maxDim >= 1280 -> "720P"
            maxDim > 0 -> "SD"
            else -> "HD"
        }

        return ScannedVideoFile(
            uri = uri,
            title = cleanTitle,
            formatLabel = formatLabel,
            durationMs = durationMs.coerceAtLeast(0L),
            resolutionLabel = resolutionLabel
        )
    }
}
