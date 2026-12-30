package com.glassplay.music.data

import org.json.JSONArray
import org.json.JSONObject

/** Put your free Jamendo client id here (https://devportal.jamendo.com). */
object Config {
    const val JAMENDO_CLIENT_ID = "PUT_YOUR_CLIENT_ID_HERE"

    /** true = online features (search/stream/download) work only on wifi. false = any internet. */
    const val ONLY_WIFI = true
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val image: String,
    val streamUrl: String,
    val downloadUrl: String,
    val genres: List<String> = emptyList(),
    val localPath: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("artist", artist); put("image", image)
        put("streamUrl", streamUrl); put("downloadUrl", downloadUrl)
        put("genres", JSONArray(genres)); put("localPath", localPath ?: "")
    }

    companion object {
        fun fromJson(o: JSONObject): Track {
            val g = o.optJSONArray("genres") ?: JSONArray()
            return Track(
                id = o.getString("id"),
                title = o.optString("title"),
                artist = o.optString("artist"),
                image = o.optString("image"),
                streamUrl = o.optString("streamUrl"),
                downloadUrl = o.optString("downloadUrl"),
                genres = List(g.length()) { g.getString(it) },
                localPath = o.optString("localPath").ifBlank { null },
            )
        }
    }
}

data class Artist(val id: String, val name: String, val image: String)

data class DeviceEvent(val id: Int, val label: String, val bluetooth: Boolean)
