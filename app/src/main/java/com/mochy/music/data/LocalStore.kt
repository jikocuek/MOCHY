package com.mochy.music.data

import android.content.Context
import com.mochy.music.BuildConfig
import com.mochy.music.domain.Item
import com.mochy.music.domain.Playlist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class Library(
    val liked: List<Item> = emptyList(), val recent: List<Item> = emptyList(),
    val saved: List<Item> = emptyList(), val playlists: List<Playlist> = emptyList(),
    val history: List<String> = emptyList()
)
data class Settings(
    val server: String = BuildConfig.API_URL, val amoled: Boolean = false,
    val autoScroll: Boolean = true, val lyricSize: Int = 20, val autoRelated: Boolean = true
)

class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("mochy", Context.MODE_PRIVATE)
    private val _library = MutableStateFlow(runCatching { readLibrary() }.getOrDefault(Library()))
    private val _settings = MutableStateFlow(Settings(
        prefs.getString("server", null) ?: BuildConfig.API_URL, prefs.getBoolean("amoled", false),
        prefs.getBoolean("autoScroll", true), prefs.getInt("lyricSize", 20),
        prefs.getBoolean("autoRelated", true)))
    val library = _library.asStateFlow()
    val settings = _settings.asStateFlow()

    fun update(change: (Library) -> Library) {
        _library.update(change)
        val l = _library.value
        prefs.edit().putString("library", JSONObject()
            .put("liked", l.liked.toJsonArray()).put("recent", l.recent.toJsonArray())
            .put("saved", l.saved.toJsonArray()).put("history", JSONArray(l.history))
            .put("playlists", JSONArray(l.playlists.map {
                JSONObject().put("name", it.name).put("songs", it.songs.toJsonArray())
            })).toString()).apply()
    }

    fun save(s: Settings) {
        _settings.value = s
        prefs.edit().putString("server", s.server).putBoolean("amoled", s.amoled)
            .putBoolean("autoScroll", s.autoScroll).putInt("lyricSize", s.lyricSize)
            .putBoolean("autoRelated", s.autoRelated).apply()
    }

    private fun readLibrary(): Library {
        val j = JSONObject(prefs.getString("library", null) ?: return Library())
        val h = j.optJSONArray("history") ?: JSONArray()
        return Library(j.optJSONArray("liked").items(), j.optJSONArray("recent").items(),
            j.optJSONArray("saved").items(),
            j.optJSONArray("playlists").objects().map {
                Playlist(it.getString("name"), it.optJSONArray("songs").items())
            }, List(h.length()) { h.getString(it) })
    }
}
