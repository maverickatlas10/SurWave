package com.example.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

enum class TrashedMediaType {
    AUDIO,
    VIDEO
}

data class TrashedMediaItem(
    val id: String,
    val uri: String,
    val title: String,
    val subtitle: String,
    val mediaType: TrashedMediaType,
    val durationMs: Long,
    val formatLabel: String,
    val trashedAtMs: Long,
    val expiresAtMs: Long,
    val isSystemTrashed: Boolean
) {
    fun remainingDays(nowMs: Long = System.currentTimeMillis()): Int {
        val diff = expiresAtMs - nowMs
        if (diff <= 0L) return 0
        val dayMs = TrashBinStore.DAY_MS.toDouble()
        return ceil(diff.toDouble() / dayMs).toInt().coerceIn(0, TrashBinStore.RETENTION_DAYS)
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uri)
        put("title", title)
        put("subtitle", subtitle)
        put("mediaType", mediaType.name)
        put("durationMs", durationMs)
        put("formatLabel", formatLabel)
        put("trashedAtMs", trashedAtMs)
        put("expiresAtMs", expiresAtMs)
        put("isSystemTrashed", isSystemTrashed)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrashedMediaItem? = runCatching {
            val type = runCatching { TrashedMediaType.valueOf(obj.optString("mediaType", "AUDIO")) }
                .getOrDefault(TrashedMediaType.AUDIO)
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val uri = obj.optString("uri").takeIf { it.isNotBlank() } ?: return null
            val trashedAt = obj.optLong("trashedAtMs", System.currentTimeMillis())
            val expiresAt = obj.optLong("expiresAtMs", trashedAt + TrashBinStore.RETENTION_MS)
            TrashedMediaItem(
                id = id,
                uri = uri,
                title = obj.optString("title", "Media"),
                subtitle = obj.optString("subtitle", ""),
                mediaType = type,
                durationMs = obj.optLong("durationMs", 0L),
                formatLabel = obj.optString("formatLabel", ""),
                trashedAtMs = trashedAt,
                expiresAtMs = expiresAt,
                isSystemTrashed = obj.optBoolean("isSystemTrashed", false)
            )
        }.getOrNull()
    }
}

/**
 * Persistent 30-day Trash Bin store (SharedPreferences JSON — zero Room DB migration risk).
 * Mirrors Android 11+ system-trashed items and soft-trashed legacy/SAF items alike.
 */
object TrashBinStore {
    private const val PREFS_NAME = "surwave_trash_bin_prefs"
    private const val KEY_ITEMS = "trashed_items_json"

    const val DAY_MS: Long = 24L * 60L * 60L * 1000L
    const val RETENTION_DAYS: Int = 30
    const val RETENTION_MS: Long = RETENTION_DAYS * DAY_MS

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(context: Context): List<TrashedMediaItem> {
        val raw = prefs(context).getString(KEY_ITEMS, null) ?: return emptyList()
        return parseJson(raw).sortedByDescending { it.trashedAtMs }
    }

    fun saveAll(context: Context, items: List<TrashedMediaItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    fun addItems(context: Context, newItems: List<TrashedMediaItem>): List<TrashedMediaItem> {
        if (newItems.isEmpty()) return loadAll(context)
        val existingById = loadAll(context).associateBy { it.id }.toMutableMap()
        newItems.forEach { existingById[it.id] = it }
        val updated = existingById.values.sortedByDescending { it.trashedAtMs }
        saveAll(context, updated)
        return updated
    }

    fun removeByIds(context: Context, ids: Set<String>): List<TrashedMediaItem> {
        if (ids.isEmpty()) return loadAll(context)
        val updated = loadAll(context).filterNot { it.id in ids }
        saveAll(context, updated)
        return updated
    }

    fun clearAll(context: Context) {
        prefs(context).edit().remove(KEY_ITEMS).apply()
    }

    /**
     * Purges any records whose 30-day retention window has elapsed.
     * Returns Pair(remainingItems, expiredItems).
     */
    fun partitionExpired(
        items: List<TrashedMediaItem>,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<List<TrashedMediaItem>, List<TrashedMediaItem>> {
        val expired = mutableListOf<TrashedMediaItem>()
        val active = mutableListOf<TrashedMediaItem>()
        items.forEach { if (it.isExpired(nowMs)) expired.add(it) else active.add(it) }
        return active to expired
    }

    fun parseJson(raw: String): List<TrashedMediaItem> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let(TrashedMediaItem::fromJson)?.let(::add)
            }
        }
    }.getOrDefault(emptyList())
}
