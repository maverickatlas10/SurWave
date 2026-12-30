package com.example.data.local

import android.content.Context
import com.example.data.model.AudioBookmark
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Atomic SharedPreferences JSON store for manual audio bookmarks and automatic
 * long-track resume positions (tracks > 10 min such as podcasts, audiobooks & live mixes).
 */
object AudioBookmarkStore {
    private const val PREFS_NAME = "surwave_audio_bookmarks"
    private const val KEY_BOOKMARKS_JSON = "bookmarks_json"
    private const val KEY_RESUME_POS_PREFIX = "long_pos_"
    private const val KEY_RESUME_DUR_PREFIX = "long_dur_"
    const val LONG_TRACK_THRESHOLD_MS = 10L * 60L * 1000L // 10 minutes
    private const val MIN_RESUME_SAVE_MS = 10_000L
    private const val END_CLEAR_RATIO = 0.96f
    private const val MAX_BOOKMARKS_PER_TRACK = 25
    private const val DUPLICATE_WINDOW_MS = 1_500L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isLongTrack(durationMs: Long): Boolean = durationMs >= LONG_TRACK_THRESHOLD_MS

    fun getAllBookmarksMap(context: Context): Map<String, List<AudioBookmark>> = runCatching {
        parseBookmarksJson(prefs(context).getString(KEY_BOOKMARKS_JSON, null))
    }.getOrDefault(emptyMap())

    fun getBookmarksForTrack(context: Context, trackId: String): List<AudioBookmark> {
        if (trackId.isBlank()) return emptyList()
        return getAllBookmarksMap(context)[trackId].orEmpty()
    }

    fun addBookmark(
        context: Context,
        trackId: String,
        positionMs: Long,
        label: String = "",
        createdAtMs: Long = System.currentTimeMillis()
    ): List<AudioBookmark> {
        if (trackId.isBlank()) return emptyList()
        val safePos = positionMs.coerceAtLeast(0L)
        val cleanLabel = label.trim().take(60)
        val map = getAllBookmarksMap(context).toMutableMap()
        val current = map[trackId].orEmpty().toMutableList()
        val duplicateIdx = current.indexOfFirst {
            kotlin.math.abs(it.positionMs - safePos) <= DUPLICATE_WINDOW_MS
        }
        val entry = AudioBookmark(
            id = UUID.randomUUID().toString(),
            trackId = trackId,
            positionMs = safePos,
            label = cleanLabel,
            createdAtMs = createdAtMs
        )
        if (duplicateIdx >= 0) {
            current[duplicateIdx] = entry.copy(id = current[duplicateIdx].id)
        } else {
            current.add(entry)
        }
        val sorted = current.sortedBy { it.positionMs }.takeLast(MAX_BOOKMARKS_PER_TRACK)
        map[trackId] = sorted
        saveBookmarksMap(context, map)
        return sorted
    }

    fun removeBookmark(context: Context, trackId: String, bookmarkId: String): List<AudioBookmark> {
        if (trackId.isBlank() || bookmarkId.isBlank()) return emptyList()
        val map = getAllBookmarksMap(context).toMutableMap()
        val updated = map[trackId].orEmpty().filterNot { it.id == bookmarkId }
        if (updated.isEmpty()) map.remove(trackId) else map[trackId] = updated
        saveBookmarksMap(context, map)
        return updated
    }

    fun saveLongTrackResumePosition(
        context: Context,
        trackId: String,
        positionMs: Long,
        durationMs: Long
    ) {
        if (trackId.isBlank() || !isLongTrack(durationMs)) return
        val safePos = positionMs.coerceAtLeast(0L)
        val nearEnd = safePos.toFloat() / durationMs.toFloat() >= END_CLEAR_RATIO
        runCatching {
            val editor = prefs(context).edit()
            if (safePos < MIN_RESUME_SAVE_MS || nearEnd) {
                editor.remove(KEY_RESUME_POS_PREFIX + trackId)
                editor.remove(KEY_RESUME_DUR_PREFIX + trackId)
            } else {
                editor.putLong(KEY_RESUME_POS_PREFIX + trackId, safePos)
                editor.putLong(KEY_RESUME_DUR_PREFIX + trackId, durationMs)
            }
            editor.apply()
        }
    }

    fun getLongTrackResumePosition(context: Context, trackId: String, durationMs: Long): Long {
        if (trackId.isBlank() || !isLongTrack(durationMs)) return 0L
        return runCatching {
            val p = prefs(context)
            val saved = p.getLong(KEY_RESUME_POS_PREFIX + trackId, 0L).coerceAtLeast(0L)
            if (saved < MIN_RESUME_SAVE_MS || saved.toFloat() / durationMs.toFloat() >= END_CLEAR_RATIO) {
                0L
            } else {
                saved.coerceAtMost(durationMs - 1_000L)
            }
        }.getOrDefault(0L)
    }

    private fun saveBookmarksMap(context: Context, map: Map<String, List<AudioBookmark>>) {
        runCatching {
            val encoded = encodeBookmarksJson(map)
            val editor = prefs(context).edit()
            if (encoded.isEmpty()) editor.remove(KEY_BOOKMARKS_JSON)
            else editor.putString(KEY_BOOKMARKS_JSON, encoded)
            editor.apply()
        }
    }

    internal fun encodeBookmarksJson(map: Map<String, List<AudioBookmark>>): String {
        if (map.isEmpty()) return ""
        val root = JSONObject()
        map.forEach { (trackId, list) ->
            if (list.isNotEmpty()) {
                val arr = JSONArray()
                list.forEach { b ->
                    arr.put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("pos", b.positionMs)
                            put("label", b.label)
                            put("ts", b.createdAtMs)
                        }
                    )
                }
                root.put(trackId, arr)
            }
        }
        return if (root.length() == 0) "" else root.toString()
    }

    internal fun parseBookmarksJson(raw: String?): Map<String, List<AudioBookmark>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val out = mutableMapOf<String, List<AudioBookmark>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val trackId = keys.next()
                val arr = root.optJSONArray(trackId) ?: continue
                val items = ArrayList<AudioBookmark>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    items.add(
                        AudioBookmark(
                            id = id,
                            trackId = trackId,
                            positionMs = obj.optLong("pos", 0L).coerceAtLeast(0L),
                            label = obj.optString("label", ""),
                            createdAtMs = obj.optLong("ts", 0L)
                        )
                    )
                }
                if (items.isNotEmpty()) out[trackId] = items.sortedBy { it.positionMs }
            }
            out
        }.getOrDefault(emptyMap())
    }
}
