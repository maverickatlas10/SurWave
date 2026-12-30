package com.example.data.local

import android.content.Context
import com.example.data.model.RepeatModeState
import org.json.JSONArray
import org.json.JSONObject

data class SavedQueueSnapshot(
    val trackIds: List<String> = emptyList(),
    val activeIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val shuffleOrder: List<String> = emptyList(),
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val positionMs: Long = 0L,
    val savedAtMs: Long = 0L
)

/**
 * Lightweight atomic persistence for the full playback queue across cold restarts.
 * Keeps up to 1,500 track IDs in a single compact JSON blob inside SharedPreferences
 * so cold launch stays instant and restores exact queue order without auto-playing.
 */
object QueuePersistenceStore {
    private const val PREFS_NAME = "surwave_saved_queue"
    private const val KEY_SNAPSHOT = "queue_snapshot_json"
    private const val MAX_QUEUE_SIZE = 1_500

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSnapshot(context: Context, snapshot: SavedQueueSnapshot) {
        if (snapshot.trackIds.isEmpty()) {
            clearSnapshot(context)
            return
        }
        runCatching {
            val encoded = encodeSnapshot(snapshot)
            prefs(context).edit().putString(KEY_SNAPSHOT, encoded).apply()
        }
    }

    fun loadSnapshot(context: Context): SavedQueueSnapshot? = runCatching {
        decodeSnapshot(prefs(context).getString(KEY_SNAPSHOT, null))
    }.getOrNull()

    fun clearSnapshot(context: Context) {
        runCatching { prefs(context).edit().remove(KEY_SNAPSHOT).apply() }
    }

    fun pruneMissingTracks(
        snapshot: SavedQueueSnapshot,
        availableTrackIds: Set<String>
    ): SavedQueueSnapshot? {
        if (snapshot.trackIds.isEmpty() || availableTrackIds.isEmpty()) return null
        val oldActiveId = snapshot.trackIds.getOrNull(snapshot.activeIndex)
        val filtered = snapshot.trackIds.filter { it in availableTrackIds }
        if (filtered.isEmpty()) return null
        val newActiveIdx = oldActiveId?.let { filtered.indexOf(it) }?.takeIf { it >= 0 }
            ?: snapshot.activeIndex.coerceIn(0, filtered.lastIndex)
        val filteredShuffle = snapshot.shuffleOrder.filter { it in availableTrackIds }
        val sameTrack = oldActiveId != null && filtered.getOrNull(newActiveIdx) == oldActiveId
        return snapshot.copy(
            trackIds = filtered,
            activeIndex = newActiveIdx,
            shuffleOrder = filteredShuffle,
            positionMs = if (sameTrack) snapshot.positionMs.coerceAtLeast(0L) else 0L
        )
    }

    internal fun encodeSnapshot(snapshot: SavedQueueSnapshot): String {
        val limitedIds = snapshot.trackIds.take(MAX_QUEUE_SIZE)
        val limitedShuffle = snapshot.shuffleOrder.take(MAX_QUEUE_SIZE)
        val root = JSONObject().apply {
            put("ids", JSONArray(limitedIds))
            put("idx", snapshot.activeIndex.coerceIn(0, (limitedIds.size - 1).coerceAtLeast(0)))
            put("shuf", snapshot.shuffleEnabled)
            if (limitedShuffle.isNotEmpty()) put("shufOrder", JSONArray(limitedShuffle))
            put("rep", snapshot.repeatMode.name)
            put("pos", snapshot.positionMs.coerceAtLeast(0L))
            put("ts", if (snapshot.savedAtMs > 0L) snapshot.savedAtMs else System.currentTimeMillis())
        }
        return root.toString()
    }

    internal fun decodeSnapshot(raw: String?): SavedQueueSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val idsArr = root.optJSONArray("ids") ?: return null
            val ids = ArrayList<String>(idsArr.length())
            for (i in 0 until idsArr.length()) {
                val id = idsArr.optString(i)
                if (id.isNotBlank()) ids.add(id)
            }
            if (ids.isEmpty()) return null
            val shufArr = root.optJSONArray("shufOrder")
            val shufOrder = ArrayList<String>(shufArr?.length() ?: 0)
            if (shufArr != null) {
                for (i in 0 until shufArr.length()) {
                    val id = shufArr.optString(i)
                    if (id.isNotBlank()) shufOrder.add(id)
                }
            }
            val repName = root.optString("rep", RepeatModeState.OFF.name)
            val rep = runCatching { RepeatModeState.valueOf(repName) }.getOrDefault(RepeatModeState.OFF)
            SavedQueueSnapshot(
                trackIds = ids,
                activeIndex = root.optInt("idx", 0).coerceIn(0, ids.lastIndex),
                shuffleEnabled = root.optBoolean("shuf", false),
                shuffleOrder = shufOrder,
                repeatMode = rep,
                positionMs = root.optLong("pos", 0L).coerceAtLeast(0L),
                savedAtMs = root.optLong("ts", 0L)
            )
        }.getOrNull()
    }
}
