package com.example.data.local

import android.content.Context
import com.example.data.model.Track
import org.json.JSONObject
import java.io.File

data class LyricsIndexEntry(
    val signature: String,
    val hasLocalLyrics: Boolean,
    val updatedAtMs: Long
)

/**
 * Lightweight persistent JSON index of local lyrics presence (embedded tags + sidecar files).
 *
 * Keyed by track ID + file signature (path, size, lastModified, duration) so unchanged files
 * are never re-read on subsequent launches, preserving instant cached-first startup.
 */
class LyricsIndexStore(
    context: Context? = null,
    customFile: File? = null
) {
    private val indexFile: File = customFile
        ?: requireNotNull(context) { "Either context or customFile must be provided" }
            .applicationContext.filesDir.resolve("surwave_lyrics_index.json")

    private val lock = Any()
    private var loaded = false
    private val entries = LinkedHashMap<String, LyricsIndexEntry>()

    companion object {
        private const val MAX_ENTRIES = 5_000

        fun buildSignature(
            filePath: String,
            uri: String,
            durationMs: Long,
            fileSize: Long,
            lastModifiedMs: Long
        ): String {
            val loc = filePath.ifBlank { uri }
            return "$loc|$durationMs|$fileSize|$lastModifiedMs"
        }

        fun resolveTrackSignature(track: Track): String {
            val file = track.filePath.takeIf { it.isNotBlank() }?.let { runCatching { File(it) }.getOrNull() }
            val size = if (file != null && file.exists() && file.isFile) file.length() else -1L
            val mod = if (file != null && file.exists() && file.isFile) file.lastModified() else -1L
            return buildSignature(
                filePath = track.filePath,
                uri = track.uri,
                durationMs = track.durationMs,
                fileSize = size,
                lastModifiedMs = mod
            )
        }
    }

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!indexFile.exists()) return
            val root = JSONObject(indexFile.readText(Charsets.UTF_8))
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                val sig = obj.optString("sig", "")
                if (sig.isEmpty()) continue
                entries[id] = LyricsIndexEntry(
                    signature = sig,
                    hasLocalLyrics = obj.optBoolean("has", false),
                    updatedAtMs = obj.optLong("at", 0L)
                )
            }
        }
    }

    fun getAllHitTrackIds(): Set<String> = synchronized(lock) {
        ensureLoadedLocked()
        entries.entries
            .asSequence()
            .filter { it.value.hasLocalLyrics }
            .map { it.key }
            .toSet()
    }

    fun getIfFresh(trackId: String, signature: String): LyricsIndexEntry? = synchronized(lock) {
        ensureLoadedLocked()
        val existing = entries[trackId] ?: return null
        if (existing.signature == signature) existing else null
    }

    fun putSingle(
        trackId: String,
        signature: String,
        hasLocalLyrics: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) = synchronized(lock) {
        ensureLoadedLocked()
        val prev = entries[trackId]
        if (prev != null && prev.signature == signature && prev.hasLocalLyrics == hasLocalLyrics) {
            return@synchronized
        }
        entries.remove(trackId)
        entries[trackId] = LyricsIndexEntry(signature, hasLocalLyrics, nowMs)
        trimAndPersistLocked()
    }

    fun putBatch(
        updates: Map<String, LyricsIndexEntry>
    ) = synchronized(lock) {
        if (updates.isEmpty()) return@synchronized
        ensureLoadedLocked()
        var changed = false
        for ((id, entry) in updates) {
            val prev = entries[id]
            if (prev == null || prev.signature != entry.signature || prev.hasLocalLyrics != entry.hasLocalLyrics) {
                entries.remove(id)
                entries[id] = entry
                changed = true
            }
        }
        if (changed) {
            trimAndPersistLocked()
        }
    }

    fun pruneMissing(validTrackIds: Set<String>) = synchronized(lock) {
        ensureLoadedLocked()
        val iterator = entries.entries.iterator()
        var removedAny = false
        while (iterator.hasNext()) {
            val next = iterator.next()
            if (next.key !in validTrackIds) {
                iterator.remove()
                removedAny = true
            }
        }
        if (removedAny) {
            persistLocked()
        }
    }

    fun clearMisses() = synchronized(lock) {
        ensureLoadedLocked()
        val iterator = entries.entries.iterator()
        var removedAny = false
        while (iterator.hasNext()) {
            if (!iterator.next().value.hasLocalLyrics) {
                iterator.remove()
                removedAny = true
            }
        }
        if (removedAny) {
            persistLocked()
        }
    }

    private fun trimAndPersistLocked() {
        while (entries.size > MAX_ENTRIES) {
            val oldest = entries.keys.firstOrNull() ?: break
            entries.remove(oldest)
        }
        persistLocked()
    }

    private fun persistLocked() {
        runCatching {
            indexFile.parentFile?.mkdirs()
            val root = JSONObject()
            entries.forEach { (id, entry) ->
                root.put(
                    id,
                    JSONObject().apply {
                        put("sig", entry.signature)
                        put("has", entry.hasLocalLyrics)
                        put("at", entry.updatedAtMs)
                    }
                )
            }
            indexFile.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
