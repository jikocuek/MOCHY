package com.mochy.music.data

data class Track(
    val id: String, val title: String, val artist: String,
    val album: String? = null, val artwork: String? = null,
    val durationMs: Long? = null, val playableUrl: String? = null,
    val provider: String? = null
)
data class SearchResponse(val tracks: List<Track> = emptyList())
data class LyricLine(val timeMs: Long, val text: String)
data class LyricsResponse(
    val trackId: String? = null, val synced: Boolean = false,
    val source: String? = null, val lines: List<LyricLine> = emptyList(),
    val plainLyrics: String? = null
)
data class Playlist(val id: String, val title: String, val description: String? = null, val tracks: List<Track> = emptyList())
