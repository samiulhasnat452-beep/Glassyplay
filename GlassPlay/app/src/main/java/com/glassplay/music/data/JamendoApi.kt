package com.glassplay.music.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Jamendo = free, legal music with a search API. No ads, no browser search. */
object JamendoApi {
    private const val BASE = "https://api.jamendo.com/v3.0"

    private fun get(path: String, params: Map<String, String>): JSONArray {
        val q = params.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        val url = "$BASE/$path/?client_id=${Config.JAMENDO_CLIENT_ID}&format=json&$q"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        return conn.inputStream.bufferedReader().use { JSONObject(it.readText()).getJSONArray("results") }
    }

    private fun parseTracks(arr: JSONArray): List<Track> = List(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        val genresJson = o.optJSONObject("musicinfo")?.optJSONObject("tags")?.optJSONArray("genres")
        Track(
            id = o.getString("id"),
            title = o.optString("name"),
            artist = o.optString("artist_name"),
            image = o.optString("image").ifBlank { o.optString("album_image") },
            streamUrl = o.optString("audio"),
            downloadUrl = if (o.optBoolean("audiodownload_allowed", true)) o.optString("audiodownload") else "",
            genres = genresJson?.let { g -> List(g.length()) { g.getString(it) } } ?: emptyList(),
        )
    }

    private val trackBase = mapOf("limit" to "30", "include" to "musicinfo", "imagesize" to "300")

    suspend fun search(text: String): List<Track> = withContext(Dispatchers.IO) {
        parseTracks(get("tracks", trackBase + mapOf("search" to text, "order" to "relevance")))
    }

    suspend fun byGenre(genre: String): List<Track> = withContext(Dispatchers.IO) {
        parseTracks(get("tracks", trackBase + mapOf("tags" to genre, "order" to "popularity_week", "limit" to "15")))
    }

    suspend fun byArtist(artistId: String): List<Track> = withContext(Dispatchers.IO) {
        parseTracks(get("tracks", trackBase + mapOf("artist_id" to artistId, "order" to "popularity_total")))
    }

    suspend fun popularArtists(): List<Artist> = withContext(Dispatchers.IO) {
        val arr = get("artists", mapOf("limit" to "14", "order" to "popularity_week", "imagesize" to "200"))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Artist(o.getString("id"), o.optString("name"), o.optString("image"))
        }
    }
}

object Downloader {
    /** Downloads the track into app storage and reports progress 0f..1f. Call off the main thread. */
    fun fetch(dir: File, t: Track, onProgress: (Float) -> Unit): File {
        dir.mkdirs()
        val out = File(dir, "${t.id}.mp3")
        val src = t.downloadUrl.ifBlank { t.streamUrl }
        val conn = URL(src).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.instanceFollowRedirects = true
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(16 * 1024)
                var read = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    read += n
                    if (total > 0) onProgress(read.toFloat() / total)
                }
            }
        }
        return out
    }
}
