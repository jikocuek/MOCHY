package com.mochy.music.domain

data class Item(
    val type: String, val id: String, val title: String,
    val subtitle: String = "", val image: String = "", val album: String = ""
)
data class Detail(
    val title: String, val subtitle: String, val image: String,
    val songs: List<Item>, val albums: List<Item> = emptyList()
)
data class LyricLine(val timeMs: Long, val text: String)
data class Lyrics(val synced: List<LyricLine>, val plain: String, val source: String)
data class Playlist(val name: String, val songs: List<Item>)

interface MusicRepository {
    suspend fun search(query: String, filter: String): List<Item>
    suspend fun list(path: String): List<Item>
    suspend fun detail(type: String, id: String): Detail
    suspend fun lyrics(title: String, artist: String): Lyrics?
}
