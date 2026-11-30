package com.mochy.music.presentation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mochy.music.core.Load
import com.mochy.music.domain.Item
import java.util.Calendar

private fun LazyListScope.songRows(vm: MainViewModel, list: List<Item>, addPlaylist: (Item) -> Unit) {
    itemsIndexed(list) { i, s ->
        ItemRow(s, { vm.play(list, i) }, listOf(
            "Tambah ke antrean" to { vm.addToQueue(s) },
            "Suka / batal suka" to { vm.toggleLike(s) },
            "Tambah ke playlist" to { addPlaylist(s) }))
    }
}

@Composable
private fun Shelf(list: List<Item>, onClick: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(list) { i, item ->
            Column(Modifier.width(132.dp).clickable { onClick(i) }) {
                Art(item.image, 132.dp, if (item.type == "artist") 66.dp else 12.dp)
                Spacer(Modifier.height(8.dp))
                OneLine(item.title); OneLine(item.subtitle, true)
            }
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel) {
    val home by vm.home.collectAsStateWithLifecycle()
    val library by vm.store.library.collectAsStateWithLifecycle()
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) { in 4..10 -> "Selamat pagi"; in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"; else -> "Selamat malam" }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Heading(greeting)
            TextButton(onClick = vm::refreshHome, Modifier.padding(start = 4.dp)) { Text("Muat ulang") }
        }
        if (library.recent.isNotEmpty()) item {
            Heading("Recently Played")
            Shelf(library.recent) { vm.play(library.recent, it) }
        }
        listOf("Trending", "Recommended For You", "New Releases", "Popular Artists").forEach { name ->
            val state = home[name] ?: return@forEach
            item {
                Heading(name)
                Loaded(state, vm::refreshHome) { list ->
                    if (list.isEmpty()) Note("Belum ada data.")
                    else Shelf(list) { if (list[it].type == "song") vm.play(list, it) else vm.open(list[it]) }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(vm: MainViewModel, addPlaylist: (Item) -> Unit) {
    val state by vm.search.collectAsStateWithLifecycle()
    val library by vm.store.library.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(state.query, { vm.search(it) }, Modifier.fillMaxWidth().padding(16.dp, 12.dp),
            placeholder = { Text("Judul, artis, atau album") }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.remember(state.query) }))
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("songs" to "Songs", "artists" to "Artists", "albums" to "Albums").forEach { (key, label) ->
                FilterChip(state.filter == key, { vm.search(state.query, key) }, { Text(label) })
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (state.query.isBlank()) {
                if (library.history.isNotEmpty()) {
                    item {
                        Heading("Riwayat pencarian")
                        TextButton({ vm.store.update { it.copy(history = emptyList()) } }) { Text("Hapus riwayat") }
                    }
                    items(library.history) { q ->
                        Text(q, Modifier.fillMaxWidth().clickable { vm.search(q) }.padding(16.dp, 12.dp))
                    }
                }
                // YT Music tidak menyediakan data "pencarian trending"; diambil dari judul di chart
                val top = (home["Trending"] as? Load.Ok)?.data.orEmpty().take(8)
                if (top.isNotEmpty()) {
                    item { Heading("Populer di chart") }
                    items(top) { s ->
                        Text(s.title, Modifier.fillMaxWidth().clickable { vm.search(s.title, "songs") }.padding(16.dp, 12.dp))
                    }
                }
            } else when (val r = state.result) {
                is Load.Ok -> {
                    if (r.data.isEmpty()) item { Note("Tidak ada hasil.") }
                    else if (state.filter == "songs") songRows(vm, r.data) { vm.remember(state.query); addPlaylist(it) }
                    else items(r.data) { ItemRow(it, { vm.remember(state.query); vm.open(it) }) }
                }
                else -> item { Loaded(r, { vm.search(state.query) }) { } }
            }
        }
    }
}

@Composable
fun DetailScreen(vm: MainViewModel, addPlaylist: (Item) -> Unit) {
    val state by vm.detail.collectAsStateWithLifecycle()
    BackHandler { vm.closeDetail() }
    Column(Modifier.fillMaxSize()) {
        IconButton(vm::closeDetail) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
        Loaded(state) { d ->
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Art(d.image, 180.dp, 14.dp); Heading(d.title); OneLine(d.subtitle, true)
                    }
                }
                songRows(vm, d.songs, addPlaylist)
                if (d.albums.isNotEmpty()) {
                    item { Heading("Album") }
                    items(d.albums) { ItemRow(it, { vm.open(it) }, listOf("Simpan / hapus" to { vm.toggleSave(it) })) }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(vm: MainViewModel, addPlaylist: (Item) -> Unit) {
    val library by vm.store.library.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf("Liked Songs") }
    var openName by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Heading("Library")
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Liked Songs", "Playlists", "Albums", "Artists", "Recently Played").forEach {
                FilterChip(tab == it, { tab = it; openName = null }, { Text(it) })
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            when (tab) {
                "Liked Songs", "Recently Played" -> {
                    val list = if (tab == "Liked Songs") library.liked else library.recent
                    if (list.isEmpty()) item { Note("Masih kosong.") }
                    songRows(vm, list, addPlaylist)
                }
                "Playlists" -> {
                    val open = library.playlists.firstOrNull { it.name == openName }
                    if (open != null) {
                        item { TextButton({ openName = null }) { Text("‹ Semua playlist") }; Heading(open.name) }
                        itemsIndexed(open.songs) { i, s ->
                            ItemRow(s, { vm.play(open.songs, i) }, listOf("Hapus dari playlist" to {
                                vm.store.update { l -> l.copy(playlists = l.playlists.map {
                                    if (it.name == open.name) it.copy(songs = it.songs.filter { x -> x.id != s.id }) else it
                                }) }
                            }))
                        }
                    } else {
                        if (library.playlists.isEmpty()) item { Note("Buat playlist dari menu ⋮ pada lagu.") }
                        items(library.playlists) { p ->
                            ItemRow(Item("playlist", p.name, p.name, "${p.songs.size} lagu",
                                p.songs.firstOrNull()?.image.orEmpty()), { openName = p.name },
                                listOf("Hapus playlist" to { vm.deletePlaylist(p.name) }))
                        }
                    }
                }
                else -> {
                    val type = if (tab == "Albums") "album" else "artist"
                    val list = library.saved.filter { it.type == type }
                    if (list.isEmpty()) item { Note("Simpan lewat menu ⋮ di hasil pencarian atau halaman artis.") }
                    items(list) { ItemRow(it, { vm.open(it) }, listOf("Hapus" to { vm.toggleSave(it) })) }
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(value, onChange)
    }

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.store.settings.collectAsStateWithLifecycle()
    var server by remember { mutableStateOf(s.server) }
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Heading("Server")
            OutlinedTextField(server, { server = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                label = { Text("Alamat backend") }, singleLine = true)
            TextButton({ vm.store.save(s.copy(server = server.trim())); vm.refreshHome() },
                Modifier.padding(start = 4.dp)) { Text("Simpan & hubungkan") }
            Heading("Appearance"); Toggle("Latar hitam AMOLED", s.amoled) { vm.store.save(s.copy(amoled = it)) }
            Heading("Audio Quality"); Note("Diatur otomatis oleh pemutar YouTube. IFrame tidak menyediakan pilihan kualitas.")
            Heading("Lyrics Settings"); Toggle("Auto-scroll lirik", s.autoScroll) { vm.store.save(s.copy(autoScroll = it)) }
            Text("Ukuran lirik: ${s.lyricSize}", Modifier.padding(horizontal = 16.dp))
            Slider(s.lyricSize.toFloat(), { vm.store.save(s.copy(lyricSize = it.toInt())) },
                Modifier.padding(horizontal = 16.dp), valueRange = 16f..30f)
            Heading("Playback Settings")
            Toggle("Lanjut lagu terkait saat antrean habis", s.autoRelated) { vm.store.save(s.copy(autoRelated = it)) }
            Heading("Cache Management")
            TextButton({ vm.clearCache { Toast.makeText(context, "Cache dibersihkan", Toast.LENGTH_SHORT).show() } },
                Modifier.padding(start = 4.dp)) { Text("Hapus cache") }
            Heading("About MOCHY")
            Note("MOCHY MUSIC 2.0. Metadata lewat ytmusicapi (tidak resmi, tidak berafiliasi dengan YouTube). " +
                "Pemutaran: IFrame YouTube. Lirik: LRCLIB.")
        }
    }
}
