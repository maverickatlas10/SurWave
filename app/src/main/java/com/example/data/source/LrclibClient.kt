package com.example.data.source

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.model.LrclibCandidate
import com.example.data.util.LocalLyricsMatcher
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Lightweight, zero-dependency HTTPS client for LRCLIB (https://lrclib.net).
 * Respects API rules: explicit User-Agent, short timeouts, no API key required,
 * strict metadata/duration scoring to prevent wrong lyrics matches, and offline-safe errors.
 */
object LrclibClient {
    private const val BASE_URL = "https://lrclib.net"
    private const val USER_AGENT = "SurWave/1.0 (Android Music Player; contact@surwave.app)"
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 7_000

    fun isNetworkAvailable(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)

    /**
     * Strict automatic lookup: tries `/api/get` first, then falls back to `/api/search`
     * returning a candidate ONLY if it passes metadata & duration confidence checks (>= 60).
     */
    fun fetchBestAutomaticMatch(
        title: String,
        artist: String,
        album: String,
        durationMs: Long
    ): LrclibCandidate? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val cleanArtist = artist.trim().takeUnless { it.equals("Unknown Artist", true) || it.equals("unknown", true) }.orEmpty()
        val cleanAlbum = album.trim().takeUnless { it.equals("Single", true) || it.equals("Unknown Album", true) }.orEmpty()
        val durationSec = (durationMs / 1000L).toInt().takeIf { it > 0 }

        if (cleanArtist.isNotEmpty()) {
            val exact = fetchExact(cleanTitle, cleanArtist, cleanAlbum, durationSec)
            if (exact != null && exact.bestContent.isNotBlank()) {
                return exact
            }
        }

        val query = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
        val candidates = search(
            query = query,
            targetTitle = cleanTitle,
            targetArtist = cleanArtist,
            targetDurationMs = durationMs
        )
        return candidates.firstOrNull { it.score >= 60 && it.bestContent.isNotBlank() }
    }

    fun fetchExact(
        trackName: String,
        artistName: String,
        albumName: String = "",
        durationSec: Int? = null
    ): LrclibCandidate? = runCatching {
        val params = buildList {
            add("track_name=${encode(trackName)}")
            add("artist_name=${encode(artistName)}")
            if (albumName.isNotBlank()) add("album_name=${encode(albumName)}")
            if (durationSec != null && durationSec > 0) add("duration=$durationSec")
        }.joinToString("&")
        val body = httpGet("$BASE_URL/api/get?$params") ?: return null
        val obj = JSONObject(body)
        parseRecord(obj, trackName, artistName, durationSec?.toLong()?.times(1000L) ?: 0L)
    }.getOrNull()

    fun search(
        query: String,
        targetTitle: String = query,
        targetArtist: String = "",
        targetDurationMs: Long = 0L
    ): List<LrclibCandidate> = runCatching {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val body = httpGet("$BASE_URL/api/search?q=${encode(q)}") ?: return emptyList()
        parseSearchResults(body, targetTitle, targetArtist, targetDurationMs)
    }.getOrDefault(emptyList())

    fun parseSearchResults(
        jsonBody: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long
    ): List<LrclibCandidate> = runCatching {
        val arr = JSONArray(jsonBody)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parseRecord(obj, targetTitle, targetArtist, targetDurationMs)?.let(::add)
            }
        }.sortedWith(
            compareByDescending<LrclibCandidate> { it.score }
                .thenByDescending { it.isSynchronized }
        )
    }.getOrDefault(emptyList())

    fun parseRecord(
        obj: JSONObject,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long
    ): LrclibCandidate? {
        val id = obj.optLong("id", 0L)
        val trackName = obj.optString("trackName", obj.optString("name", "")).trim()
        val artistName = obj.optString("artistName", "").trim()
        val albumName = obj.optString("albumName", "").trim()
        val durationSec = obj.optDouble("duration", 0.0)
        val synced = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val plain = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val instrumental = obj.optBoolean("instrumental", false)
        if (instrumental || (synced == null && plain == null)) return null
        val score = scoreCandidate(
            candTitle = trackName,
            candArtist = artistName,
            candDurationSec = durationSec,
            hasSynced = synced != null,
            targetTitle = targetTitle,
            targetArtist = targetArtist,
            targetDurationMs = targetDurationMs
        )
        return LrclibCandidate(
            id = id,
            trackName = trackName,
            artistName = artistName,
            albumName = albumName,
            durationSec = durationSec,
            syncedLyrics = synced,
            plainLyrics = plain,
            score = score
        )
    }

    /**
     * Metadata verification score (0..100+): prevents matching wrong covers/remixes/same-title tracks.
     */
    fun scoreCandidate(
        candTitle: String,
        candArtist: String,
        candDurationSec: Double,
        hasSynced: Boolean,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long
    ): Int {
        val normTargetTitle = LocalLyricsMatcher.normalizeForMatch(targetTitle)
        val normCandTitle = LocalLyricsMatcher.normalizeForMatch(candTitle)
        val normTargetArtist = LocalLyricsMatcher.normalizeForMatch(targetArtist)
            .takeUnless { it == "unknown artist" || it == "unknown" }.orEmpty()
        val normCandArtist = LocalLyricsMatcher.normalizeForMatch(candArtist)

        var score = 0
        when {
            normTargetTitle.isNotEmpty() && normCandTitle == normTargetTitle -> score += 50
            normTargetTitle.length >= 3 &&
                (normCandTitle.contains(normTargetTitle) || normTargetTitle.contains(normCandTitle)) -> score += 30
            else -> score -= 25
        }

        if (normTargetArtist.isNotEmpty()) {
            when {
                normCandArtist == normTargetArtist -> score += 35
                normCandArtist.contains(normTargetArtist) || normTargetArtist.contains(normCandArtist) -> score += 22
                else -> score -= 20
            }
        } else {
            score += 10
        }

        val targetSec = targetDurationMs / 1000.0
        if (targetSec > 5.0 && candDurationSec > 5.0) {
            val diff = abs(targetSec - candDurationSec)
            when {
                diff <= 2.5 -> score += 20
                diff <= 6.0 -> score += 10
                diff <= 12.0 -> score += 0
                else -> score -= 28
            }
        }

        if (hasSynced) score += 8
        return score
    }

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code == 200) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
