package com.glassplay.music.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small on-device storage: downloaded songs, listening time, and favourite genres. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("glass_music", Context.MODE_PRIVATE)

    var listeningMs: Long
        get() = sp.getLong("listening_ms", 0L)
        set(v) { sp.edit().putLong("listening_ms", v).apply() }

    fun genreCounts(): Map<String, Int> {
        val o = JSONObject(sp.getString("genres", "{}") ?: "{}")
        return o.keys().asSequence().associateWith { o.getInt(it) }
    }

    fun bumpGenres(genres: List<String>) {
        if (genres.isEmpty()) return
        val o = JSONObject(sp.getString("genres", "{}") ?: "{}")
        genres.forEach { o.put(it, o.optInt(it, 0) + 1) }
        sp.edit().putString("genres", o.toString()).apply()
    }

    fun downloads(): List<Track> {
        val arr = JSONArray(sp.getString("downloads", "[]") ?: "[]")
        return List(arr.length()) { Track.fromJson(arr.getJSONObject(it)) }
            .filter { it.localPath != null && java.io.File(it.localPath).exists() }
    }

    fun saveDownloads(list: List<Track>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit().putString("downloads", arr.toString()).apply()
    }
}
