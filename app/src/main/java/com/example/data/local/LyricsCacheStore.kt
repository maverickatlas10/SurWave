package com.example.data.local

import android.content.Context
import org.json.JSONObject
import java.io.File

data class CachedOnlineLyrics(
    val content: String,
    val isSynchronized: Boolean,
    val fetchedAtMs: Long,
    val isMiss: Boolean = false
)

/**
 * Lightweight persistent JSON cache for optional LRCLIB online lyrics lookups.
 * Avoids Room schema migrations and prevents repeated network calls for misses (24h miss TTL).
 */
class LyricsCacheStore(context: Context) {
    private val cacheFile = File(context.applicationContext.filesDir, "surwave_lyrics_cache.json")
    private val lock = Any()
    private var loaded = false
    private val entries = LinkedHashMap<String, CachedOnlineLyrics>()

    companion object {
        const val MISS_TTL_MS = 24L * 60L * 60L * 1000L
        private const val MAX_ENTRIES = 300
    }

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!cacheFile.exists()) return
            val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                entries[key] = CachedOnlineLyrics(
                    content = obj.optString("content", ""),
                    isSynchronized = obj.optBoolean("synced", false),
                    fetchedAtMs = obj.optLong("fetchedAt", 0L),
                    isMiss = obj.optBoolean("miss", false)
                )
            }
        }
    }

    fun get(trackId: String, nowMs: Long = System.currentTimeMillis()): CachedOnlineLyrics? = synchronized(lock) {
        ensureLoadedLocked()
        val entry = entries[trackId] ?: return null
        if (entry.isMiss && nowMs - entry.fetchedAtMs > MISS_TTL_MS) {
            entries.remove(trackId)
            return null
        }
        entry
    }

    fun putFound(trackId: String, content: String, isSynchronized: Boolean, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        ensureLoadedLocked()
        entries.remove(trackId)
        entries[trackId] = CachedOnlineLyrics(content = content, isSynchronized = isSynchronized, fetchedAtMs = nowMs, isMiss = false)
        trimAndPersistLocked()
    }

    fun putMiss(trackId: String, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        ensureLoadedLocked()
        if (entries[trackId]?.isMiss == false) return@synchronized // never overwrite found lyrics with miss
        entries.remove(trackId)
        entries[trackId] = CachedOnlineLyrics(content = "", isSynchronized = false, fetchedAtMs = nowMs, isMiss = true)
        trimAndPersistLocked()
    }

    fun getFoundTrackIds(): Set<String> = synchronized(lock) {
        ensureLoadedLocked()
        entries.entries
            .asSequence()
            .filter { !it.value.isMiss && it.value.content.isNotBlank() }
            .map { it.key }
            .toSet()
    }

    fun remove(trackId: String) = synchronized(lock) {
        ensureLoadedLocked()
        if (entries.remove(trackId) != null) {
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
            val root = JSONObject()
            entries.forEach { (k, v) ->
                root.put(
                    k,
                    JSONObject().apply {
                        put("content", v.content)
                        put("synced", v.isSynchronized)
                        put("fetchedAt", v.fetchedAtMs)
                        put("miss", v.isMiss)
                    }
                )
            }
            cacheFile.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
