package com.mochy.music.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.mochy.music.core.Load
import com.mochy.music.data.*
import com.mochy.music.domain.*
import com.mochy.music.network.ApiClient
import com.mochy.music.player.PlayQueue
import com.mochy.music.player.Repeat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class Playback(
    val playing: Boolean = false, val position: Long = 0, val duration: Long = 0, val error: String? = null
)
data class Search(val query: String = "", val filter: String = "songs", val result: Load<List<Item>> = Load.Idle)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val store = LocalStore(app)
    private val api = ApiClient(app.cacheDir) { store.settings.value.server }
    private val repo: MusicRepository = RemoteMusicRepository(api)

    val home = MutableStateFlow<Map<String, Load<List<Item>>>>(emptyMap())
    val search = MutableStateFlow(Search())
    val detail = MutableStateFlow<Load<Detail>>(Load.Idle)
    val queue = MutableStateFlow(PlayQueue())
    val playback = MutableStateFlow(Playback())
    val lyrics = MutableStateFlow<Load<Lyrics?>>(Load.Idle)
    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var lyricsJob: Job? = null
    private var relatedJob: Job? = null
    private var homeJob: Job? = null

    init { refreshHome() }

    private suspend fun <T> load(block: suspend () -> T): Load<T> = try {
        Load.Ok(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Load.Fail(e.message ?: "Terjadi kesalahan")
    }

    fun refreshHome() {
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            val paths = linkedMapOf("Trending" to "/trending", "New Releases" to "/new-releases",
                "Popular Artists" to "/artists/popular")
            store.library.value.recent.firstOrNull()?.let {
                paths["Recommended For You"] = "/recommendations/${it.id}"
            }
            home.value = paths.mapValues { Load.Loading }
            paths.forEach { (name, path) ->
                launch { val r = load { repo.list(path) }; home.update { it + (name to r) } }
            }
        }
    }

    fun search(query: String, filter: String = search.value.filter) {
        searchJob?.cancel()
        search.value = Search(query, filter, if (query.isBlank()) Load.Idle else Load.Loading)
        if (query.isBlank()) return
        searchJob = viewModelScope.launch {
            delay(450)
            val r = load { repo.search(query.trim(), filter) }
            search.update { it.copy(result = r) }
        }
    }

    fun remember(query: String) {
        val q = query.trim()
        if (q.isNotEmpty()) store.update { it.copy(history = (listOf(q) + (it.history - q)).take(10)) }
    }

    fun open(item: Item) {
        detailJob?.cancel()
        detail.value = Load.Loading
        detailJob = viewModelScope.launch { detail.value = load { repo.detail(item.type, item.id) } }
    }
    fun closeDetail() { detailJob?.cancel(); detail.value = Load.Idle }

    fun play(songs: List<Item>, index: Int) {
        relatedJob?.cancel()
        start(PlayQueue(songs, shuffle = queue.value.shuffle, repeat = queue.value.repeat).at(index))
    }

    private fun start(q: PlayQueue) {
        queue.value = q
        val song = q.current ?: return
        playback.value = Playback()
        store.update { l -> l.copy(recent = (listOf(song) + l.recent.filter { it.id != song.id }).take(30)) }
        loadLyrics()
    }

    fun loadLyrics() {
        val song = queue.value.current ?: return
        lyricsJob?.cancel()
        lyrics.value = Load.Loading
        lyricsJob = viewModelScope.launch { lyrics.value = load { repo.lyrics(song.title, song.subtitle) } }
    }

    fun jump(i: Int) { if (i != queue.value.index) start(queue.value.at(i)) }
    fun previous() = jump(queue.value.previous().index)
    fun next() {
        val q = queue.value
        q.next()?.let { start(it); return }
        val last = q.current ?: return
        if (!store.settings.value.autoRelated || relatedJob?.isActive == true) return
        relatedJob = viewModelScope.launch {
            when (val r = load { repo.list("/recommendations/${last.id}") }) {
                is Load.Ok -> {
                    val added = r.data.fold(queue.value) { acc, s -> acc.add(s) }
                    added.next()?.let { start(it) }
                }
                is Load.Fail -> playback.update { it.copy(error = r.message) }
                else -> Unit
            }
        }
    }

    fun toggleShuffle() = queue.update { it.copy(shuffle = !it.shuffle, played = setOf(it.index)) }
    fun cycleRepeat() = queue.update { it.copy(repeat = Repeat.entries[(it.repeat.ordinal + 1) % 3]) }
    fun addToQueue(song: Item) = queue.update { it.add(song) }
    fun removeFromQueue(i: Int) = queue.update { it.remove(i) }

    fun toggleLike(song: Item) = store.update { l ->
        l.copy(liked = if (l.liked.any { it.id == song.id }) l.liked.filter { it.id != song.id } else listOf(song) + l.liked)
    }
    fun toggleSave(item: Item) = store.update { l ->
        l.copy(saved = if (l.saved.any { it.id == item.id }) l.saved.filter { it.id != item.id } else listOf(item) + l.saved)
    }
    fun addToPlaylist(name: String, song: Item) = store.update { l ->
        val n = name.trim()
        if (n.isEmpty()) l
        else if (l.playlists.none { it.name == n }) l.copy(playlists = l.playlists + Playlist(n, listOf(song)))
        else l.copy(playlists = l.playlists.map {
            if (it.name == n && it.songs.none { s -> s.id == song.id }) it.copy(songs = it.songs + song) else it
        })
    }
    fun deletePlaylist(name: String) = store.update { l -> l.copy(playlists = l.playlists.filter { it.name != name }) }

    fun onPlayerState(state: Int) {
        playback.update { it.copy(playing = state == 1, error = if (state == 1) null else it.error) }
        if (state == 0) {
            val q = queue.value
            if (q.repeat == Repeat.ONE || (q.repeat == Repeat.ALL && q.songs.size == 1)) replay.tryEmit(Unit) else next()
        }
    }
    val replay = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    fun onPlayerTime(position: Long, duration: Long) =
        playback.update { it.copy(position = position, duration = duration) }
    fun onPlayerError(code: Int) = playback.update {
        it.copy(playing = false, error = when (code) {
            101, 150 -> "Pemilik video tidak mengizinkan diputar di aplikasi lain."
            100 -> "Video tidak tersedia."
            -1 -> "Pemutar gagal dimuat. Periksa koneksi lalu buka ulang aplikasi."
            else -> "Pemutar YouTube error ($code)."
        })
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearCache(done: () -> Unit) = viewModelScope.launch {
        api.clearCache()
        val images = getApplication<Application>().imageLoader
        images.memoryCache?.clear()
        withContext(Dispatchers.IO) { images.diskCache?.clear() }
        done()
    }
}
