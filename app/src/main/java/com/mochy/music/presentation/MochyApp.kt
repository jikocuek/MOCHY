package com.mochy.music.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mochy.music.core.Load
import com.mochy.music.domain.Item
import com.mochy.music.player.YouTubePlayer

@Composable
fun MochyApp(vm: MainViewModel = viewModel()) {
    val settings by vm.store.settings.collectAsStateWithLifecycle()
    val background = if (settings.amoled) Color.Black else Color(0xFF101014)
    MaterialTheme(darkColorScheme(
        primary = Color(0xFFE9A9C7), onPrimary = Color(0xFF101014),
        background = background, onBackground = Color.White,
        surface = Color(0xFF19191F), onSurface = Color.White, surfaceContainer = Color(0xFF19191F),
        onSurfaceVariant = Color(0xFF9999A5), secondaryContainer = Color(0xFF33252E)
    )) {
        Surface(Modifier.fillMaxSize(), color = background) { Content(vm) }
    }
}

@Composable
private fun Content(vm: MainViewModel) {
    val context = LocalContext.current
    val queue by vm.queue.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()
    val library by vm.store.library.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var playlistSong by remember { mutableStateOf<Item?>(null) }
    val addPlaylist: (Item) -> Unit = { playlistSong = it }
    val player = remember { YouTubePlayer(context, vm::onPlayerState, vm::onPlayerTime, vm::onPlayerError) }
    DisposableEffect(player) { onDispose { player.destroy() } }

    val song = queue.current
    LaunchedEffect(song?.id) { song?.let { player.load(it.id) } }
    LaunchedEffect(Unit) { vm.replay.collect { player.seek(0); player.toggle() } }
    // Pemutar YouTube hanya boleh berjalan saat terlihat
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }
    BackHandler(expanded) { expanded = false }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (expanded) IconButton({ expanded = false }) { Icon(Icons.Default.KeyboardArrowDown, "Tutup") }
        // Satu WebView dipakai untuk mini dan full player, selalu terlihat (min. 200dp)
        if (song != null) AndroidView({ player }, Modifier.fillMaxWidth().height(220.dp))
        if (expanded && song != null) {
            PlayerControls(vm, player::toggle, player::seek, addPlaylist, Modifier.weight(1f))
        } else {
            Box(Modifier.weight(1f)) {
                if (detail != Load.Idle) DetailScreen(vm, addPlaylist)
                else when (tab) {
                    0 -> HomeScreen(vm)
                    1 -> SearchScreen(vm, addPlaylist)
                    2 -> LibraryScreen(vm, addPlaylist)
                    else -> SettingsScreen(vm)
                }
            }
            if (song != null) Surface(Modifier.padding(horizontal = 8.dp), shape = MaterialTheme.shapes.medium) {
                Row(Modifier.clickable { expanded = true }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Art(song.image, 44.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) { OneLine(song.title); OneLine(song.subtitle, true) }
                    IconButton(player::toggle) {
                        Icon(if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Putar/Jeda")
                    }
                }
            }
            NavigationBar {
                listOf("Home" to Icons.Default.Home, "Search" to Icons.Default.Search,
                    "Library" to Icons.Default.LibraryMusic, "Settings" to Icons.Default.Settings)
                    .forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(tab == i, { tab = i; vm.closeDetail() },
                            { Icon(icon, label) }, label = { Text(label) })
                    }
            }
        }
    }

    playlistSong?.let { target ->
        var name by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { playlistSong = null },
            title = { Text("Tambah ke playlist") },
            text = {
                Column {
                    library.playlists.take(6).forEach { p ->
                        TextButton({ vm.addToPlaylist(p.name, target); playlistSong = null }) { Text(p.name) }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Playlist baru") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton({ vm.addToPlaylist(name, target); playlistSong = null }, enabled = name.isNotBlank()) { Text("Buat") }
            },
            dismissButton = { TextButton({ playlistSong = null }) { Text("Batal") } })
    }
}
